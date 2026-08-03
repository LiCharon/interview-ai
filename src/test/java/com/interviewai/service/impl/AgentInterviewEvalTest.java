package com.interviewai.service.impl;

import cn.hutool.json.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.AgentChatResponse;
import com.interviewai.entity.ApiUsageLog;
import com.interviewai.entity.InterviewQuestion;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.mapper.ApiUsageLogMapper;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.service.AgentInterviewService;
import com.interviewai.utils.DeepSeekClient;
import com.interviewai.utils.InterviewEvalJudge;
import com.interviewai.utils.InterviewEvalMetrics;
import com.interviewai.utils.SyntheticCandidate;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Agent 面试评测闭环（方向①）— 离线跑 N 场真实链路面试，LLM-as-judge 量化三指标
 * <p>
 * 被测对象零侵入：候选人回答经真实 startAgentInterview → agentChat 链路，评测产物全部后置从 DB 读取
 * （顺带验证追问链存储修复）。放 service.impl 包以复用包内静态方法
 * {@link AgentInterviewServiceImpl#loadFollowUps} / {@link AgentInterviewServiceImpl#getCurrentFollowUpQuestion}。
 * <p>
 * 三个指标：
 * 1. 追问相关性 — judge 评每条追问（针对性 60 + 价值 40）
 * 2. 评分偏差 — 实际评分 vs 该档目标分（MAE + 命中率 ±10）
 * 3. 题目-JD 匹配 — judge 批量评主问题（预期偏低 = Interviewer 未注入 JD 的系统缺陷证据）
 * <p>
 * 触发：默认 @Disabled；手动开 = 删注解 → {@code mvn test -Dtest=AgentInterviewEvalTest}（需 dev 库 + 真 API）
 * 清理：@AfterAll 删本测试创建的 record/question + api_usage_log id 窗口删除。
 */
@Slf4j
@SpringBootTest
@ActiveProfiles("dev")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Disabled("离线评测：需 dev 库 + 真实 DeepSeek API。开启 = 删注解 → mvn test -Dtest=AgentInterviewEvalTest，跑完恢复")
@DisplayName("Agent面试评测闭环")
class AgentInterviewEvalTest {

    @Resource
    private AgentInterviewService agentService;
    @Resource
    private InterviewRecordMapper recordMapper;
    @Resource
    private InterviewQuestionMapper questionMapper;
    @Resource
    private ApiUsageLogMapper usageLogMapper;
    @Resource
    private DeepSeekClient deepSeekClient;

    private Long userId;
    private long maxUsageIdBefore;
    private final List<Long> createdRecordIds = new ArrayList<>();
    private final List<InterviewResult> results = new ArrayList<>();

    // 首轮实测：GOOD 档 9 题 17 追问 = 26 轮才结束，25 不够 → 32
    private static final int MAX_TURNS = 32;
    private static final int REPS_PER_TIER = 2;
    private static final String POSITION = "Java后端开发工程师";
    private static final String DIFFICULTY = "MEDIUM";

    /** 固定 JD 夹具 — 技术点明确（并发/JVM/MySQL/Redis/Spring），供 JD 匹配度判定 */
    private static final String JD = "【岗位职责】\n" +
            "1. 负责公司核心业务系统的后端开发与维护，参与需求评审与技术方案设计\n" +
            "2. 基于 Spring Boot/Spring Cloud 搭建微服务，完成接口设计与联调\n" +
            "3. 负责 MySQL 表设计、SQL 优化与慢查询治理，保障数据一致性\n" +
            "4. 使用 Redis 完成缓存、分布式锁、限流等场景落地\n" +
            "5. 参与系统性能调优：JVM 参数调优、GC 问题排查、高并发接口优化\n" +
            "6. 负责线上问题排查与稳定性保障，输出技术文档\n\n" +
            "【任职要求】\n" +
            "1. 本科及以上学历，计算机相关专业，3年以上 Java 后端开发经验\n" +
            "2. 熟练掌握 Java 并发编程：线程池、synchronized/ReentrantLock、volatile、AQS、ThreadLocal\n" +
            "3. 深入理解 JVM：内存模型、垃圾回收算法与收集器、类加载机制，有线上调优经验\n" +
            "4. 熟悉 Spring Boot 常用组件与 Spring 核心原理（IOC/AOP/事务），了解 Spring Cloud 微服务体系\n" +
            "5. 熟悉 MySQL：索引原理与优化（B+树、覆盖索引、explain）、事务隔离级别、锁与 MVCC、分库分表\n" +
            "6. 熟悉 Redis：数据结构与使用场景、缓存穿透/击穿/雪崩解决方案、分布式锁实现、持久化与淘汰策略\n" +
            "7. 熟悉常见消息队列（Kafka/RabbitMQ）的使用场景\n" +
            "8. 有高并发、分布式系统设计经验者优先\n" +
            "9. 良好的编码习惯与文档能力，具备团队协作与沟通能力";

    /** 简历夹具 — 与 JD 技术栈有重叠但缺 Spring Cloud/Kafka/分库分表（留 JD 缺口） */
    private static final String RESUME = "张三，男，3年 Java 后端开发经验\n\n" +
            "工作经历：某电商公司 后端开发工程师（2023.06 - 至今）\n\n" +
            "项目一：电商订单系统（核心系统，日订单量 50 万）\n" +
            "技术栈：Spring Boot、MySQL、Redis、RabbitMQ\n" +
            "- 负责订单创建/支付回调/超时关单模块开发，使用 Redis 分布式锁保证订单幂等\n" +
            "- 订单超时关单：延迟队列 + 定时任务兜底，解决重复关单问题\n" +
            "- 接口平均响应从 800ms 优化到 200ms：SQL 慢查询治理、Redis 缓存热点数据\n" +
            "- 使用 canal 同步订单数据到 Elasticsearch 支持后台查询\n\n" +
            "项目二：优惠券系统\n" +
            "技术栈：Spring Boot、Redis、MySQL\n" +
            "- 秒杀场景下使用 Redis Lua 脚本保证库存扣减原子性\n" +
            "- 使用布隆过滤器解决缓存穿透\n" +
            "- 通过异步化（消息队列削峰）应对瞬时流量\n\n" +
            "技能：\n" +
            "- Java：集合、并发（线程池、锁）、JVM 调优基础\n" +
            "- Spring Boot / Spring MVC，事务管理\n" +
            "- MySQL：索引优化、事务、锁\n" +
            "- Redis：缓存、分布式锁\n" +
            "- 消息队列：RabbitMQ";

    /** 一场面试的评测产物 */
    static class InterviewResult {
        SyntheticCandidate.QualityTier tier;
        boolean completed;
        int turns;
        int mainQuestions;
        int followUps;
        final List<Integer> actualScores = new ArrayList<>();
        final List<Integer> jdMatchScores = new ArrayList<>();
        final List<FollowUpCase> followUpCases = new ArrayList<>();
    }

    /** 一条追问相关性评测样本 */
    static class FollowUpCase {
        String originalQuestion;
        String followUpQuestion;
        int relevanceScore;
    }

    @BeforeAll
    void init() {
        List<InterviewRecord> records = recordMapper.selectList(null);
        userId = records.isEmpty() ? 1L : records.get(0).getUserId();
        List<ApiUsageLog> logs = usageLogMapper.selectList(
                new LambdaQueryWrapper<ApiUsageLog>().orderByDesc(ApiUsageLog::getId).last("limit 1"));
        maxUsageIdBefore = logs.isEmpty() ? 0L : logs.get(0).getId();
        System.out.println("[评测] userId=" + userId + ", api_usage_log 水位 id=" + maxUsageIdBefore);
    }

    @Test
    @DisplayName("运行评测闭环：好/中/差 × 2 场，输出 ASCII 报告")
    void runEvalLoop() {
        SyntheticCandidate candidate = new SyntheticCandidate(deepSeekClient);
        InterviewEvalJudge judge = new InterviewEvalJudge(deepSeekClient);

        for (SyntheticCandidate.QualityTier tier : SyntheticCandidate.QualityTier.values()) {
            for (int rep = 0; rep < REPS_PER_TIER; rep++) {
                runOneInterview(tier, rep, candidate, judge);
            }
        }
        printReport();
    }

    /**
     * 跑一场完整面试 + 后置评测，单场失败跳过不拖垮全场。
     * 已知预期：API 偶发失败可能触发 resilience4j 熔断（10 次窗口 50% 失败率，open 30s 自动恢复），
     * 被跳过场次属正常容错，重跑即可补齐；startAgentInterview 有 @Transactional，失败自动回滚无残留。
     */
    private void runOneInterview(SyntheticCandidate.QualityTier tier, int rep,
                                 SyntheticCandidate candidate, InterviewEvalJudge judge) {
        InterviewResult r = new InterviewResult();
        r.tier = tier;
        String tag = tier.name() + "#" + rep;
        System.out.println("\n===== 评测场次: " + tag + " =====");
        try {
            InterviewStartRequest req = new InterviewStartRequest();
            req.setPosition(POSITION);
            req.setCompany("某互联网公司");
            req.setDifficulty(DIFFICULTY);
            req.setJobType("FULLTIME");
            req.setQuestionCount(5);
            req.setJdContent(JD);
            req.setResumeContent(RESUME);

            AgentChatResponse resp = agentService.startAgentInterview(userId, req);
            Long recordId = resp.getRecordId();
            createdRecordIds.add(recordId);

            for (int turn = 0; turn < MAX_TURNS; turn++) {
                r.turns++;
                // 从 DB 读当前在等的题目（单一数据源，零侵入）
                List<InterviewQuestion> questions = questionMapper.selectList(
                        new LambdaQueryWrapper<InterviewQuestion>()
                                .eq(InterviewQuestion::getRecordId, recordId)
                                .orderByAsc(InterviewQuestion::getQuestionOrder));
                InterviewQuestion pending = findPendingQuestion(questions);
                if (pending == null) {
                    break; // 全答完且无待答追问（理论不出现，防御）
                }
                String fuQuestion = AgentInterviewServiceImpl.getCurrentFollowUpQuestion(pending);
                String answer = candidate.generateAnswer(
                        fuQuestion != null ? fuQuestion : pending.getQuestion(),
                        pending.getExpectedPoints(), tier, POSITION, DIFFICULTY);

                resp = agentService.agentChat(userId, recordId, answer);
                if ("COMPLETED".equals(resp.getStatus())) {
                    r.completed = true;
                    break;
                }
            }
            collectAndJudge(r, recordId, judge);
        } catch (Exception e) {
            System.out.println("[跳过本场] " + tag + ": " + e.getMessage());
            log.warn("评测场次失败，跳过: {}", tag, e);
        }
        results.add(r);
    }

    /** 找到当前在等的题：追问未答优先（链上最后一项），其次主回答未答，倒序找最新 */
    private InterviewQuestion findPendingQuestion(List<InterviewQuestion> questions) {
        if (questions == null || questions.isEmpty()) return null;
        for (int i = questions.size() - 1; i >= 0; i--) {
            InterviewQuestion q = questions.get(i);
            if (AgentInterviewServiceImpl.getCurrentFollowUpQuestion(q) != null) return q;
        }
        for (int i = questions.size() - 1; i >= 0; i--) {
            InterviewQuestion q = questions.get(i);
            if (q.getUserAnswer() == null) return q;
        }
        return null;
    }

    /** 后置评测：全部从 DB 读取（record + questions + followUps 链），对被测代码零侵入 */
    private void collectAndJudge(InterviewResult r, Long recordId, InterviewEvalJudge judge) {
        List<InterviewQuestion> questions = questionMapper.selectList(
                new LambdaQueryWrapper<InterviewQuestion>()
                        .eq(InterviewQuestion::getRecordId, recordId)
                        .orderByAsc(InterviewQuestion::getQuestionOrder));
        List<String> mainQuestions = new ArrayList<>();

        for (InterviewQuestion q : questions) {
            mainQuestions.add(q.getQuestion());
            if (q.getScore() != null) r.actualScores.add(q.getScore().intValue());

            List<JSONObject> followUps = AgentInterviewServiceImpl.loadFollowUps(q);
            r.followUps += followUps.size();
            for (int i = 0; i < followUps.size(); i++) {
                JSONObject fu = followUps.get(i);
                String fuQuestion = fu.getStr("question");
                Integer fuScore = fu.getInt("score");
                if (fuScore != null && fuScore >= 0) r.actualScores.add(fuScore);
                if (fuQuestion == null) continue;

                // 追问相关性评测：第 1 层针对主回答，第 2 层针对第 1 层回答
                String contextAnswer = i == 0 ? q.getUserAnswer() : followUps.get(i - 1).getStr("answer");
                String contextFeedback = i == 0 ? q.getFeedback() : followUps.get(i - 1).getStr("feedback");
                FollowUpCase c = new FollowUpCase();
                c.originalQuestion = q.getQuestion();
                c.followUpQuestion = fuQuestion;
                // 注：follow_up_assessment.suggestion 未落库，此处传 null，judge 只评"针对性+价值"
                c.relevanceScore = judge.scoreFollowUpRelevance(
                        q.getQuestion(), contextAnswer, contextFeedback, null, fuQuestion);
                r.followUpCases.add(c);
            }
        }

        r.mainQuestions = mainQuestions.size();
        // JD 匹配：只评主问题（批量，一次 LLM 调用）
        Map<Integer, Integer> jdScores = judge.scoreJdMatchBatch(JD, POSITION, mainQuestions);
        r.jdMatchScores.addAll(jdScores.values());
    }

    /** 输出 ASCII 评测报告 */
    private void printReport() {
        System.out.println();
        System.out.println("=".repeat(96));
        System.out.println("  Agent 面试评测报告（离线 LLM-as-judge）");
        System.out.println("=".repeat(96));

        // 场次明细
        System.out.printf("%-8s %-6s %-6s %-6s %-6s %-6s %-10s %-14s%n",
                "场次", "档位", "完成", "轮数", "主题数", "追问数", "实际均分", "MAE vs 目标");
        for (int i = 0; i < results.size(); i++) {
            InterviewResult r = results.get(i);
            double avg = InterviewEvalMetrics.mean(r.actualScores);
            double mae = InterviewEvalMetrics.mae(r.actualScores, r.tier.targetScore);
            System.out.printf("%-8d %-6s %-6s %-6d %-6d %-6d %-10s %-14s%n",
                    i + 1, r.tier.name(), r.completed ? "完成" : "超时",
                    r.turns, r.mainQuestions, r.followUps,
                    fmt(avg), fmt(mae));
        }

        // 指标 1：追问相关性
        System.out.println();
        System.out.println("[指标1] 追问相关性（judge 0-100，针对性60+价值40）：");
        List<Integer> relScores = new ArrayList<>();
        for (InterviewResult r : results) {
            for (FollowUpCase c : r.followUpCases) relScores.add(c.relevanceScore);
        }
        System.out.println("  样本数 n=" + relScores.size() + "，均值=" + fmt(InterviewEvalMetrics.mean(relScores)));
        for (int i = 0; i < results.size(); i++) {
            for (FollowUpCase c : results.get(i).followUpCases) {
                System.out.printf("  场%d: 追问[%s] 原题[%s] → %d%n",
                        i + 1, truncate(c.followUpQuestion, 38), truncate(c.originalQuestion, 26),
                        c.relevanceScore);
            }
        }

        // 指标 2：评分偏差（分档）
        System.out.println();
        System.out.println("[指标2] 评分偏差 vs 目标分档（命中率口径 |diff|<=10）：");
        for (SyntheticCandidate.QualityTier tier : SyntheticCandidate.QualityTier.values()) {
            List<Integer> all = new ArrayList<>();
            int n = 0;
            for (InterviewResult r : results) {
                if (r.tier == tier) {
                    all.addAll(r.actualScores);
                    n += r.actualScores.size();
                }
            }
            double mae = InterviewEvalMetrics.mae(all, tier.targetScore);
            double hit = InterviewEvalMetrics.hitRate(all, tier.targetScore, 10);
            System.out.printf("  %-5s 目标=%d  n=%d  MAE=%s  命中率=%s%n",
                    tier.name(), tier.targetScore, n, fmt(mae), fmtPct(hit));
        }

        // 指标 3：题目-JD 匹配
        System.out.println();
        List<Integer> jdAll = new ArrayList<>();
        for (InterviewResult r : results) jdAll.addAll(r.jdMatchScores);
        System.out.println("[指标3] 题目-JD匹配度（judge 0-100，n=" + jdAll.size() + "）：均值="
                + fmt(InterviewEvalMetrics.mean(jdAll)));
        System.out.println("  解读：Interviewer 出题 prompt 不注入 JD 原文，题目只能靠简历间接贴合 JD；"
                + "此均值为后续『JD 注入/工具化』改造的对比基线");
        System.out.println("=".repeat(96));
    }

    @AfterAll
    void cleanup() {
        System.out.println();
        System.out.println("[清理] 删除评测创建的面试数据...");
        for (Long recordId : createdRecordIds) {
            questionMapper.delete(new LambdaQueryWrapper<InterviewQuestion>()
                    .eq(InterviewQuestion::getRecordId, recordId));
            recordMapper.deleteById(recordId);
        }
        System.out.println("[清理] 已删 " + createdRecordIds.size() + " 条面试记录（含题目）");

        // api_usage_log：sleep 等异步落盘后按 id 窗口删除（不用 purpose 过滤，避免误删真实日志）
        try {
            Thread.sleep(3000);
        } catch (InterruptedException ignored) {
        }
        int removed = usageLogMapper.delete(new LambdaQueryWrapper<ApiUsageLog>()
                .gt(ApiUsageLog::getId, maxUsageIdBefore));
        System.out.println("[清理] api_usage_log 删除 " + removed + " 条（id > " + maxUsageIdBefore + "）");
    }

    private static String fmt(double v) {
        return Double.isNaN(v) ? "N/A" : String.format("%.1f", v);
    }

    private static String fmtPct(double v) {
        return Double.isNaN(v) ? "N/A" : String.format("%.0f%%", v * 100);
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) return "";
        return s.length() > maxLen ? s.substring(0, maxLen) + "…" : s;
    }
}
