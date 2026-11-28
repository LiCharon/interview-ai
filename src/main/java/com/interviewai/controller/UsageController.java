package com.interviewai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.interviewai.annotation.RequireRole;
import com.interviewai.common.Result;
import com.interviewai.common.UserRole;
import com.interviewai.entity.ApiUsageLog;
import com.interviewai.mapper.ApiUsageLogMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;

/**
 * API Token 用量查询
 */
@RestController
@RequestMapping("/api/admin/usage")
@RequireRole(UserRole.MAINTAINER)
@Tag(name = "Token用量", description = "DeepSeek API Token 消耗统计与明细查询（仅资料维护者）")
public class UsageController {

    @Resource
    private ApiUsageLogMapper apiUsageLogMapper;

    /**
     * 按用途汇总 — 查看每类操作各花了多少 token
     */
    @GetMapping("/summary")
    @Operation(summary = "按用途汇总 Token 消耗")
    public Result<List<Map<String, Object>>> summary(
            @Parameter(description = "最近 N 天，默认 7") @RequestParam(defaultValue = "7") int days) {

        LocalDateTime since = LocalDateTime.now().minusDays(days);
        List<ApiUsageLog> logs = apiUsageLogMapper.selectList(
                new LambdaQueryWrapper<ApiUsageLog>()
                        .ge(ApiUsageLog::getCreatedAt, since));

        // 按 purpose 分组聚合
        Map<String, Map<String, Object>> grouped = new LinkedHashMap<>();
        for (ApiUsageLog log : logs) {
            String purpose = log.getPurpose();
            grouped.putIfAbsent(purpose, new HashMap<>(Map.of(
                    "purpose", purpose,
                    "calls", 0L,
                    "promptTokens", 0L,
                    "completionTokens", 0L,
                    "totalTokens", 0L
            )));
            Map<String, Object> g = grouped.get(purpose);
            g.put("calls", (Long) g.get("calls") + 1);
            g.put("promptTokens", (Long) g.get("promptTokens") + nullable(log.getPromptTokens()));
            g.put("completionTokens", (Long) g.get("completionTokens") + nullable(log.getCompletionTokens()));
            g.put("totalTokens", (Long) g.get("totalTokens") + nullable(log.getTotalTokens()));
        }

        // 按 totalTokens 降序
        List<Map<String, Object>> result = new ArrayList<>(grouped.values());
        result.sort((a, b) -> Long.compare(
                (Long) b.get("totalTokens"), (Long) a.get("totalTokens")));

        return Result.success(result);
    }

    /**
     * 明细查询 — 按时间倒序，支持按用途筛选
     */
    @GetMapping("/detail")
    @Operation(summary = "Token 消耗明细（分页）")
    public Result<Map<String, Object>> detail(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "用途筛选") @RequestParam(required = false) String purpose,
            @Parameter(description = "最近 N 天") @RequestParam(defaultValue = "7") int days) {

        LocalDateTime since = LocalDateTime.now().minusDays(days);
        LambdaQueryWrapper<ApiUsageLog> wrapper = new LambdaQueryWrapper<ApiUsageLog>()
                .ge(ApiUsageLog::getCreatedAt, since)
                .orderByDesc(ApiUsageLog::getCreatedAt);

        if (purpose != null && !purpose.isEmpty()) {
            wrapper.eq(ApiUsageLog::getPurpose, purpose);
        }

        Page<ApiUsageLog> resultPage = apiUsageLogMapper.selectPage(
                new Page<>(page, size), wrapper);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", resultPage.getRecords());
        result.put("total", resultPage.getTotal());
        result.put("page", page);
        result.put("size", size);

        return Result.success(result);
    }

    private long nullable(Integer v) {
        return v == null ? 0L : v.longValue();
    }
}
