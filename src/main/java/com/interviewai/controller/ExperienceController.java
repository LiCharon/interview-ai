package com.interviewai.controller;

import com.interviewai.annotation.RateLimit;
import com.interviewai.annotation.RequireRole;
import com.interviewai.common.Result;
import com.interviewai.common.UserRole;
import com.interviewai.entity.InterviewExperience;
import com.interviewai.service.ExperienceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.List;
import java.util.Map;

/**
 * 面经控制器
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/experience")
@Tag(name = "面经模块", description = "面经知识库：搜索、浏览、录入")
public class ExperienceController {

    @Resource
    private ExperienceService experienceService;

    @GetMapping("/list")
    @Operation(summary = "面经列表", description = "分页查询面经，可按公司/岗位筛选")
    public Result<Object> list(
            @Parameter(description = "公司名（可选）") @RequestParam(required = false) String company,
            @Parameter(description = "岗位（可选）") @RequestParam(required = false) String position,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(experienceService.list(company, position, page, size));
    }

    @GetMapping("/manage/list")
    @Operation(summary = "维护者面经列表", description = "含草稿与已下架，仅资料维护者可用")
    @RequireRole(UserRole.MAINTAINER)
    public Result<Object> manageList(
            @Parameter(description = "公司名（可选）") @RequestParam(required = false) String company,
            @Parameter(description = "状态（可选）：PUBLISHED / UNPUBLISHED / DRAFT") @RequestParam(required = false) String status,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(experienceService.manageList(company, status, page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "面经详情", description = "查看面经全文，浏览数自动 +1")
    public Result<InterviewExperience> getDetail(
            @Parameter(description = "面经ID") @PathVariable Long id) {
        return Result.success(experienceService.getDetail(id));
    }

    @PostMapping
    @Operation(summary = "录入面经", description = "添加一篇面经（仅资料维护者）")
    @RateLimit(key = "experience_create", count = 5, time = 1, message = "录入频率过高，请稍后再试")
    @RequireRole(UserRole.MAINTAINER)
    public Result<Void> create(HttpServletRequest request,
                               @Validated @RequestBody InterviewExperience experience) {
        Long userId = (Long) request.getAttribute("userId");
        experience.setCreatedBy(userId);
        experience.setStatus("PUBLISHED");
        experienceService.create(experience);
        return Result.success("面经录入成功", null);
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "发布/下架面经", description = "只改状态，不物理删除；历史记录仍可回看（仅资料维护者）")
    @RequireRole(UserRole.MAINTAINER)
    public Result<Void> updateStatus(
            @Parameter(description = "面经ID") @PathVariable Long id,
            @Parameter(description = "PUBLISHED 或 UNPUBLISHED") @RequestParam String status) {
        experienceService.updateStatus(id, status);
        return Result.success("状态已更新", null);
    }

    @GetMapping("/search")
    @Operation(summary = "智能搜索面经", description = "关键词搜索面经，AI 自动总结高频题和面试风格")
    @RateLimit(key = "experience_search", count = 30, time = 1, message = "AI 搜索次数已达上限，请明天再试")
    public Result<Map<String, Object>> search(
            @Parameter(description = "搜索关键词", example = "字节跳动 Java 实习")
            @RequestParam String keyword) {
        return Result.success(experienceService.search(keyword));
    }

    @GetMapping("/hot")
    @Operation(summary = "热门面经", description = "获取浏览数最高的面经")
    public Result<List<InterviewExperience>> getHot(
            @Parameter(description = "条数") @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return Result.success(experienceService.getHot(limit));
    }
}
