package com.interviewai.controller;

import com.interviewai.annotation.RateLimit;
import com.interviewai.common.BusinessException;
import com.interviewai.common.JdSource;
import com.interviewai.common.Result;
import com.interviewai.common.ResultCode;
import com.interviewai.dto.request.AnswerSubmitRequest;
import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.AnswerResultResponse;
import com.interviewai.dto.response.FollowUpResultResponse;
import com.interviewai.dto.response.InterviewStartResponse;
import com.interviewai.dto.response.WeakTopicResponse;
import com.interviewai.entity.JobPosition;
import com.interviewai.service.AiService;
import com.interviewai.service.CatalogService;
import com.interviewai.service.InterviewService;
import com.interviewai.vo.InterviewDetailVO;
import com.interviewai.vo.KnowledgeVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 面试控制器 — 模拟面试的核心 API
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/interview")
@Tag(name = "面试模块", description = "AI 模拟面试：创建面试、作答、评分、报告")
public class InterviewController {

    @Resource
    private InterviewService interviewService;

    @Resource
    private AiService aiService;

    @Resource
    private CatalogService catalogService;

    // ========== 1. 创建面试（AI 出题） ==========

    @PostMapping("/start")
    @Operation(summary = "开始面试", description = "提交 JD + 简历 + 配置，AI 生成个性化面试题")
    @RateLimit(key = "interview_start", count = 10, time = 1, message = "今日面试次数已达上限(10次/天)，请明天再试")
    public Result<InterviewStartResponse> startInterview(
            HttpServletRequest request,
            @Validated @RequestBody InterviewStartRequest req) {
        Long userId = (Long) request.getAttribute("userId");

        // 岗位收敛为三选一：不存在 → 7002，停用 → 7005；同时用字典名覆盖前端传入的岗位名
        JobPosition position = catalogService.requireEnabledPosition(req.getPositionCode());
        req.setPosition(position.getName());

        // JD：真实 JD 可选；缺失时必须先生成并确认训练用 JD，不能空着进面试
        String jdContent = req.getJdContent();
        if (jdContent == null || jdContent.trim().isEmpty()) {
            throw new BusinessException(ResultCode.GENERATED_JD_NOT_CONFIRMED,
                    "请先生成训练用 JD 并确认后再开始面试");
        }
        boolean generatedJd = jdContent.contains(JdSource.MARK);
        if (generatedJd && !Boolean.TRUE.equals(req.getJdConfirmed())) {
            throw new BusinessException(ResultCode.GENERATED_JD_NOT_CONFIRMED);
        }

        InterviewStartResponse response = interviewService.startInterview(userId, req);
        return Result.success("AI 已生成 " + response.getQuestions().size() + " 道面试题", response);
    }

    // ========== 2. 提交回答（AI 评分） ==========

    @PostMapping("/{recordId}/questions/{questionId}/answer")
    @Operation(summary = "提交回答", description = "提交某道题的回答，AI 评分并给出反馈")
    @RateLimit(key = "answer_submit", count = 30, time = 1, message = "答题频率过高，请稍后再试")
    public Result<AnswerResultResponse> submitAnswer(
            HttpServletRequest request,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId,
            @Parameter(description = "题目ID") @PathVariable Long questionId,
            @Validated @RequestBody AnswerSubmitRequest req) {
        Long userId = (Long) request.getAttribute("userId");
        AnswerResultResponse response = interviewService.submitAnswer(
                userId, recordId, questionId, req.getAnswer());
        return Result.success(response);
    }

    // ========== 2.5 流式提交回答（SSE） ==========

    @PostMapping("/{recordId}/questions/{questionId}/answer-stream")
    @Operation(summary = "流式提交回答", description = "提交回答后，AI 边评分边通过 SSE 推送反馈文本")
    @RateLimit(key = "answer_submit", count = 30, time = 1, message = "答题频率过高，请稍后再试")
    public SseEmitter submitAnswerStream(
            HttpServletRequest request,
            HttpServletResponse response,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId,
            @Parameter(description = "题目ID") @PathVariable Long questionId,
            @Validated @RequestBody AnswerSubmitRequest req) {
        Long userId = (Long) request.getAttribute("userId");
        response.setBufferSize(0);
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-cache, no-transform");

        SseEmitter emitter = new SseEmitter(120_000L);

        CompletableFuture.runAsync(() -> {
            try {
                emitter.send(SseEmitter.event()
                        .name("connected")
                        .data("SSE 连接已建立，AI 正在评分..."));

                AnswerResultResponse result = interviewService.submitAnswerStream(
                        userId, recordId, questionId, req.getAnswer(),
                        chunk -> {
                            try {
                                emitter.send(SseEmitter.event()
                                        .name("content")
                                        .data(chunk));
                            } catch (Exception ignored) {}
                        });

                emitter.send(SseEmitter.event()
                        .name("result")
                        .data(result));
                emitter.complete();

            } catch (Exception e) {
                log.error("流式评分失败: recordId={}, questionId={}", recordId, questionId, e);
                try {
                    emitter.send(SseEmitter.event()
                            .name("error")
                            .data(Map.of("message", e.getMessage() != null ? e.getMessage() : "评分失败")));
                    emitter.completeWithError(e);
                } catch (Exception ignored) {
                    emitter.completeWithError(e);
                }
            }
        });

        return emitter;
    }

    // ========== 3. 结束面试（AI 生成报告） ==========

    @PostMapping("/{recordId}/finish")
    @Operation(summary = "结束面试", description = "结束当前面试，AI 生成完整评估报告")
    @RateLimit(key = "interview_finish", count = 10, time = 1, message = "操作过快，请稍后再试")
    public Result<Map<String, Object>> finishInterview(
            HttpServletRequest request,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId) {
        Long userId = (Long) request.getAttribute("userId");
        String report = interviewService.finishInterview(userId, recordId);
        return Result.success(Map.of("report", report, "message", "面试报告已生成"));
    }

    // ========== 3.5 流式结束面试（SSE） ==========

    @PostMapping("/{recordId}/finish-stream")
    @Operation(summary = "流式结束面试", description = "结束面试，AI 边生成报告边通过 SSE 推送给前端，实现打字机效果")
    @RateLimit(key = "interview_finish", count = 10, time = 1, message = "操作过快，请稍后再试")
    public SseEmitter finishInterviewStream(
            HttpServletRequest request,
            HttpServletResponse response,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId) {
        Long userId = (Long) request.getAttribute("userId");

        // 关键：设置响应缓冲区为 0，确保每个 SSE 事件立即推送到客户端
        // 否则 Tomcat 默认 8KB 缓冲区会导致小数据块被合并
        response.setBufferSize(0);
        // 告诉中间代理不要缓冲 SSE 响应
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-cache, no-transform");

        // 超时时间设为 2 分钟（AI 生成报告最长可能 60 秒）
        SseEmitter emitter = new SseEmitter(120_000L);

        // 先发一个心跳事件，确认 SSE 连接已建立
        CompletableFuture.runAsync(() -> {
            try {
                // 发送初始连接确认事件
                emitter.send(SseEmitter.event()
                        .name("connected")
                        .data("SSE 连接已建立，开始生成报告..."));

                String avgScore = interviewService.finishInterviewStream(
                        userId, recordId,
                        chunk -> {
                            // 每收到一段文本就推送给前端
                            try {
                                emitter.send(SseEmitter.event()
                                        .name("content")
                                        .data(chunk));
                            } catch (Exception e) {
                                // 前端断开连接时忽略
                            }
                        });

                // 报告生成完毕，发送完成事件
                emitter.send(SseEmitter.event()
                        .name("done")
                        .data(Map.of("avgScore", avgScore, "message", "报告生成完成")));
                emitter.complete();

            } catch (Exception e) {
                log.error("流式生成报告失败: recordId={}", recordId, e);
                try {
                    emitter.send(SseEmitter.event()
                            .name("error")
                            .data(Map.of("message", e.getMessage() != null ? e.getMessage() : "报告生成失败")));
                    emitter.completeWithError(e);
                } catch (Exception ignored) {
                    emitter.completeWithError(e);
                }
            }
        });

        return emitter;
    }

    // ========== 4. 查看面试详情 ==========

    @GetMapping("/{recordId}")
    @Operation(summary = "面试详情", description = "查看某次面试的完整信息（含所有题目和回答）")
    public Result<InterviewDetailVO> getDetail(
            HttpServletRequest request,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId) {
        Long userId = (Long) request.getAttribute("userId");
        InterviewDetailVO detail = interviewService.getInterviewDetail(userId, recordId);
        return Result.success(detail);
    }

    // ========== 5. 面试历史 ==========

    @GetMapping("/history")
    @Operation(summary = "面试历史", description = "分页查询当前用户的面试记录列表")
    public Result<Object> getHistory(
            HttpServletRequest request,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        Long userId = (Long) request.getAttribute("userId");
        return Result.success(interviewService.getHistory(userId, page, size));
    }

    // ========== 6. 删除面试记录 ==========

    @DeleteMapping("/{recordId}")
    @Operation(summary = "删除面试记录", description = "删除指定面试记录及其所有题目")
    @RateLimit(key = "interview_delete", count = 5, time = 1, message = "删除操作过快，请稍后再试")
    public Result<Void> deleteInterview(
            HttpServletRequest request,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId) {
        Long userId = (Long) request.getAttribute("userId");
        interviewService.deleteInterview(userId, recordId);
        return Result.success("删除成功", null);
    }

    // ========== 7. 追问回答 ==========

    @PostMapping("/{recordId}/questions/{questionId}/follow-up")
    @Operation(summary = "提交追问回答", description = "提交 AI 追问的回答，AI 评分并给出反馈")
    @RateLimit(key = "answer_submit", count = 30, time = 1, message = "答题频率过高，请稍后再试")
    public Result<FollowUpResultResponse> submitFollowUp(
            HttpServletRequest request,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId,
            @Parameter(description = "题目ID") @PathVariable Long questionId,
            @Validated @RequestBody AnswerSubmitRequest req) {
        Long userId = (Long) request.getAttribute("userId");
        FollowUpResultResponse response = interviewService.submitFollowUp(
                userId, recordId, questionId, req.getAnswer());
        return Result.success(response);
    }

    // ========== 7.5 流式提交追问（SSE） ==========

    @PostMapping("/{recordId}/questions/{questionId}/follow-up-stream")
    @Operation(summary = "流式提交追问", description = "提交追问回答后，AI 边评分边通过 SSE 推送反馈")
    @RateLimit(key = "answer_submit", count = 30, time = 1, message = "答题频率过高，请稍后再试")
    public SseEmitter submitFollowUpStream(
            HttpServletRequest request,
            HttpServletResponse response,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId,
            @Parameter(description = "题目ID") @PathVariable Long questionId,
            @Validated @RequestBody AnswerSubmitRequest req) {
        Long userId = (Long) request.getAttribute("userId");
        response.setBufferSize(0);
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-cache, no-transform");

        SseEmitter emitter = new SseEmitter(120_000L);

        CompletableFuture.runAsync(() -> {
            try {
                emitter.send(SseEmitter.event()
                        .name("connected")
                        .data("SSE 连接已建立，AI 正在评分追问..."));

                FollowUpResultResponse result = interviewService.submitFollowUpStream(
                        userId, recordId, questionId, req.getAnswer(),
                        chunk -> {
                            try {
                                emitter.send(SseEmitter.event()
                                        .name("content")
                                        .data(chunk));
                            } catch (Exception ignored) {}
                        });

                emitter.send(SseEmitter.event()
                        .name("result")
                        .data(result));
                emitter.complete();

            } catch (Exception e) {
                log.error("流式追问评分失败: recordId={}, questionId={}", recordId, questionId, e);
                try {
                    emitter.send(SseEmitter.event()
                            .name("error")
                            .data(Map.of("message", e.getMessage() != null ? e.getMessage() : "评分失败")));
                    emitter.completeWithError(e);
                } catch (Exception ignored) {
                    emitter.completeWithError(e);
                }
            }
        });

        return emitter;
    }

    // ========== 8. 薄弱知识点分析 ==========

    @GetMapping("/{recordId}/weak-topics")
    @Operation(summary = "薄弱知识点分析", description = "AI 基于全部作答识别候选人的薄弱知识领域")
    public Result<List<WeakTopicResponse>> getWeakTopics(
            HttpServletRequest request,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId) {
        Long userId = (Long) request.getAttribute("userId");
        return Result.success(interviewService.getWeakTopics(userId, recordId));
    }

    // ========== 9. 薄弱点匹配知识库 ==========

    @GetMapping("/{recordId}/match-knowledge")
    @Operation(summary = "薄弱点匹配知识库", description = "将面试薄弱点与用户知识库进行匹配，推荐相关笔记供复习")
    public Result<Object> matchKnowledgeNotes(
            HttpServletRequest request,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId) {
        Long userId = (Long) request.getAttribute("userId");
        return Result.success(interviewService.matchKnowledgeNotes(userId, recordId));
    }

    // ========== 10. 保存反馈到知识库 ==========

    @PostMapping("/{recordId}/questions/{questionId}/save-to-knowledge")
    @Operation(summary = "保存反馈到知识库", description = "将 AI 对某道题的反馈和补充知识点保存为知识库笔记")
    @RateLimit(key = "knowledge_save", count = 20, time = 1, message = "保存频率过高，请稍后再试")
    public Result<KnowledgeVO> saveFeedbackToKnowledge(
            HttpServletRequest request,
            @Parameter(description = "面试记录ID") @PathVariable Long recordId,
            @Parameter(description = "题目ID") @PathVariable Long questionId) {
        Long userId = (Long) request.getAttribute("userId");
        KnowledgeVO vo = interviewService.saveFeedbackToKnowledge(userId, recordId, questionId);
        return Result.success("已保存到知识库", vo);
    }

    // ========== 11. AI 生成模拟 JD（增强功能） ==========

    @GetMapping("/jd-search")
    @Operation(summary = "AI 生成模拟JD", description = "输入岗位（公司可选），AI 生成一份带训练用标识的模拟岗位JD")
    @RateLimit(key = "jd_search", count = 20, time = 1, message = "JD生成频率过高，请稍后再试")
    public Result<Map<String, String>> jdSearch(
            @Parameter(description = "公司名（可选）") @RequestParam(required = false) String company,
            @Parameter(description = "岗位") @RequestParam String position,
            @Parameter(description = "实习类型") @RequestParam(defaultValue = "DAILY_INTERN") String jobType) {
        String jd = aiService.generateJd(company, position, jobType);
        // 统一加标识：生成内容是训练设定，不是企业真实招聘信息
        String markedJd = jd.startsWith(JdSource.MARK) ? jd : JdSource.MARK + "\n\n" + jd;
        return Result.success(Map.of(
                "jd", markedJd,
                "source", JdSource.GENERATED,
                "notice", "以上 JD 由 AI 生成，仅用于训练，不代表任何企业的真实招聘要求"
        ));
    }

    // ========== 12. AI 简历分析 ==========

    @PostMapping("/resume/analyze")
    @Operation(summary = "AI 简历分析", description = "分析简历质量，给出评分、亮点、不足和改进建议")
    @RateLimit(key = "resume_analyze", count = 10, time = 1, message = "简历分析频率过高，请稍后再试")
    public Result<Map<String, Object>> analyzeResume(
            HttpServletRequest request,
            @Parameter(description = "简历文本") @RequestParam String resumeContent,
            @Parameter(description = "目标岗位（可选）") @RequestParam(required = false) String position) {
        Long userId = (Long) request.getAttribute("userId");
        log.info("用户 {} 请求简历分析, position={}", userId, position);
        cn.hutool.json.JSONObject result = aiService.analyzeResume(resumeContent, position);
        return Result.success("简历分析完成", result);
    }
}
