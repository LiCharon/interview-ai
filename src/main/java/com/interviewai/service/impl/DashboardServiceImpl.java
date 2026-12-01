package com.interviewai.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.service.DashboardService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 仪表盘服务实现 — 聚合面试统计数据
 */
@Slf4j
@Service
public class DashboardServiceImpl implements DashboardService {
    private static final int GROWTH_POINT_LIMIT = 10;

    @Resource
    private InterviewRecordMapper recordMapper;

    @Resource
    private InterviewQuestionMapper questionMapper;

    @Override
    public Map<String, Object> getDashboard(Long userId) {
        // 查询用户所有面试记录
        List<InterviewRecord> allRecords = recordMapper.selectList(
                new LambdaQueryWrapper<InterviewRecord>()
                        .eq(InterviewRecord::getUserId, userId)
                        .orderByDesc(InterviewRecord::getCreatedAt));

        // 统计卡片
        int totalInterviews = allRecords.size();
        List<InterviewRecord> completedRecords = allRecords.stream()
                .filter(r -> "COMPLETED".equals(r.getStatus()))
                .collect(Collectors.toList());
        int completedCount = completedRecords.size();
        int inProgressCount = (int) allRecords.stream()
                .filter(r -> "IN_PROGRESS".equals(r.getStatus()))
                .count();

        BigDecimal avgScore = completedRecords.stream()
                .filter(r -> r.getAvgScore() != null)
                .map(InterviewRecord::getAvgScore)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (!completedRecords.isEmpty() && completedRecords.stream().anyMatch(r -> r.getAvgScore() != null)) {
            avgScore = avgScore.divide(
                    new BigDecimal(completedRecords.stream().filter(r -> r.getAvgScore() != null).count()),
                    1, RoundingMode.HALF_UP);
        }

        // 分数分布
        Map<String, Integer> scoreDistribution = new LinkedHashMap<>();
        scoreDistribution.put("excellent", 0); // >=85
        scoreDistribution.put("good", 0);      // 70-84
        scoreDistribution.put("average", 0);   // 60-69
        scoreDistribution.put("poor", 0);      // <60
        for (InterviewRecord r : completedRecords) {
            if (r.getAvgScore() == null) continue;
            int s = r.getAvgScore().intValue();
            if (s >= 85) scoreDistribution.merge("excellent", 1, Integer::sum);
            else if (s >= 70) scoreDistribution.merge("good", 1, Integer::sum);
            else if (s >= 60) scoreDistribution.merge("average", 1, Integer::sum);
            else scoreDistribution.merge("poor", 1, Integer::sum);
        }

        // 近6月趋势（按月份统计平均分）
        List<Map<String, Object>> trend = buildTrend(completedRecords);

        // 高频薄弱点 Top 5
        List<Map<String, Object>> weakTopics = buildWeakTopics(completedRecords);

        // 最近5次面试
        List<Map<String, Object>> recentInterviews = allRecords.stream()
                .limit(5)
                .map(r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("position", r.getPosition());
                    m.put("company", r.getCompany());
                    m.put("mode", r.getMode());
                    m.put("avgScore", r.getAvgScore());
                    m.put("status", r.getStatus());
                    m.put("startedAt", r.getStartedAt());
                    m.put("finishedAt", r.getFinishedAt());
                    return m;
                })
                .collect(Collectors.toList());

        // 构建响应
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalInterviews", totalInterviews);
        result.put("avgScore", avgScore);
        result.put("completedCount", completedCount);
        result.put("inProgressCount", inProgressCount);
        result.put("scoreDistribution", scoreDistribution);
        result.put("trend", trend);
        result.put("positionGrowth", buildPositionGrowth(userId, completedRecords));
        result.put("weakTopics", weakTopics);
        result.put("recentInterviews", recentInterviews);

        log.info("仪表盘数据查询完成: userId={}, totalInterviews={}, avgScore={}", userId, totalInterviews, avgScore);
        return result;
    }

    private List<Map<String, Object>> buildPositionGrowth(Long userId, List<InterviewRecord> completedRecords) {
        List<InterviewRecord> candidates = completedRecords.stream()
                .filter(r -> r.getPositionCode() != null && !r.getPositionCode().isBlank())
                .filter(r -> r.getAvgScore() != null && r.getFinishedAt() != null)
                .sorted(Comparator.comparing(InterviewRecord::getFinishedAt)
                        .thenComparing(InterviewRecord::getId).reversed())
                .collect(Collectors.toList());
        if (candidates.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> scoredIds = new HashSet<>(questionMapper.selectScoredInterviewIds(userId));
        Map<List<String>, List<InterviewRecord>> groups = new LinkedHashMap<>();
        for (InterviewRecord record : candidates) {
            if (scoredIds.contains(record.getId())) {
                String mode = record.getMode() == null ? "PIPELINE" : record.getMode();
                List<String> key = Arrays.asList(record.getPositionCode(), mode, record.getDifficulty());
                groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(record);
            }
        }

        List<Map<String, Object>> growth = new ArrayList<>();
        for (Map.Entry<List<String>, List<InterviewRecord>> entry : groups.entrySet()) {
            List<String> key = entry.getKey();
            List<InterviewRecord> records = entry.getValue();
            List<Map<String, Object>> points = new ArrayList<>();
            for (int index = Math.min(GROWTH_POINT_LIMIT, records.size()) - 1; index >= 0; index--) {
                InterviewRecord record = records.get(index);
                Map<String, Object> point = new LinkedHashMap<>();
                point.put("recordId", record.getId());
                point.put("finishedAt", record.getFinishedAt());
                point.put("avgScore", record.getAvgScore());
                points.add(point);
            }

            Map<String, Object> group = new LinkedHashMap<>();
            group.put("positionCode", key.get(0));
            group.put("position", records.get(0).getPosition());
            group.put("mode", key.get(1));
            group.put("difficulty", key.get(2));
            group.put("sampleCount", records.size());
            group.put("points", points);
            growth.add(group);
        }
        return growth;
    }

    /**
     * 近6月趋势 — 按月份统计平均分
     */
    private List<Map<String, Object>> buildTrend(List<InterviewRecord> completedRecords) {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM");
        LocalDateTime sixMonthsAgo = LocalDateTime.now().minusMonths(6);

        Map<String, List<BigDecimal>> monthly = new TreeMap<>();
        for (InterviewRecord r : completedRecords) {
            if (r.getFinishedAt() == null || r.getFinishedAt().isBefore(sixMonthsAgo)) continue;
            if (r.getAvgScore() == null) continue;
            String month = r.getFinishedAt().format(fmt);
            monthly.computeIfAbsent(month, k -> new ArrayList<>()).add(r.getAvgScore());
        }

        List<Map<String, Object>> trend = new ArrayList<>();
        for (Map.Entry<String, List<BigDecimal>> entry : monthly.entrySet()) {
            BigDecimal sum = entry.getValue().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal avg = sum.divide(new BigDecimal(entry.getValue().size()), 1, RoundingMode.HALF_UP);
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", entry.getKey());
            point.put("avgScore", avg);
            point.put("count", entry.getValue().size());
            trend.add(point);
        }
        return trend;
    }

    /**
     * 高频薄弱点 — 从已缓存的 weakTopicsJson 中统计
     */
    private List<Map<String, Object>> buildWeakTopics(List<InterviewRecord> completedRecords) {
        Map<String, Integer> topicCount = new LinkedHashMap<>();
        for (InterviewRecord r : completedRecords) {
            if (r.getWeakTopicsJson() == null || r.getWeakTopicsJson().isEmpty()) continue;
            try {
                JSONArray arr = JSONUtil.parseArray(r.getWeakTopicsJson());
                for (int i = 0; i < arr.size(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    String topic = obj.getStr("topic");
                    if (topic != null && !topic.isEmpty()) {
                        topicCount.merge(topic, 1, Integer::sum);
                    }
                }
            } catch (Exception ignored) {}
        }

        return topicCount.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(5)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("topic", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                })
                .collect(Collectors.toList());
    }
}
