package com.interviewai.controller;

import com.interviewai.common.Result;
import com.interviewai.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * 仪表盘控制器 — 面试数据看板
 */
@Slf4j
@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "仪表盘", description = "面试数据统计与分析看板")
public class DashboardController {

    @Resource
    private DashboardService dashboardService;

    @GetMapping
    @Operation(summary = "仪表盘数据", description = "获取用户面试统计数据：总次数、平均分、分布、趋势、薄弱点等")
    public Result<Map<String, Object>> getDashboard(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        Map<String, Object> data = dashboardService.getDashboard(userId);
        return Result.success(data);
    }
}
