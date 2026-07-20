package com.interviewai.service;

import java.util.Map;

/**
 * 仪表盘服务 — 面试数据统计与分析
 */
public interface DashboardService {

    /**
     * 获取用户仪表盘数据
     *
     * @return Map 包含统计卡片、趋势图、分布图、最近面试等数据
     */
    Map<String, Object> getDashboard(Long userId);
}
