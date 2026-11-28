package com.interviewai.controller;

import com.interviewai.annotation.RequireRole;
import com.interviewai.common.Result;
import com.interviewai.common.UserRole;
import com.interviewai.dto.request.QuestionBankSaveRequest;
import com.interviewai.service.QuestionBankService;
import com.interviewai.vo.QuestionBankDetailVO;
import com.interviewai.vo.QuestionBankItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.List;

/**
 * 题库维护接口 — 仅资料维护者可用。
 * 学生浏览走 CatalogController 的只读接口，两者分开，避免误把草稿暴露给学生。
 */
@Validated
@RestController
@RequestMapping("/api/bank")
@RequireRole(UserRole.MAINTAINER)
@Tag(name = "题库维护", description = "资料维护者新增、编辑、发布与下架题目")
public class QuestionBankAdminController {

    @Resource
    private QuestionBankService questionBankService;

    @GetMapping("/manage/questions")
    @Operation(summary = "维护者题库列表", description = "含草稿与已下架题目")
    public Result<List<QuestionBankItemVO>> list(
            @Parameter(description = "岗位编码") @RequestParam String positionCode,
            @Parameter(description = "题型，可选") @RequestParam(required = false) String questionType,
            @Parameter(description = "返回条数") @RequestParam(defaultValue = "100")
            @Min(1) @Max(200) int limit) {
        return Result.success(questionBankService.listForManage(positionCode, questionType, limit));
    }

    @PostMapping("/questions")
    @Operation(summary = "新增题目", description = "题目本体 + 各岗位的考察优先级、追问方向与评分要点")
    public Result<Long> create(HttpServletRequest request,
                               @Validated @RequestBody QuestionBankSaveRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        return Result.success("新增成功", questionBankService.create(body, userId));
    }

    @GetMapping("/questions/{id}")
    @Operation(summary = "题目详情", description = "编辑时回填，含全部岗位设置")
    public Result<QuestionBankDetailVO> detail(@Parameter(description = "题库ID") @PathVariable Long id) {
        return Result.success(questionBankService.getDetail(id));
    }

    @PutMapping("/questions/{id}")
    @Operation(summary = "编辑题目", description = "版本号自增；历史面试记录按当时的快照回看")
    public Result<Void> update(HttpServletRequest request,
                               @Parameter(description = "题库ID") @PathVariable Long id,
                               @Validated @RequestBody QuestionBankSaveRequest body) {
        Long userId = (Long) request.getAttribute("userId");
        questionBankService.update(id, body, userId);
        return Result.success("已保存", null);
    }

    @PutMapping("/questions/{id}/status")
    @Operation(summary = "发布/下架题目", description = "只改状态，不物理删除")
    public Result<Void> updateStatus(HttpServletRequest request,
                                     @Parameter(description = "题库ID") @PathVariable Long id,
                                     @Parameter(description = "PUBLISHED / UNPUBLISHED / DRAFT") @RequestParam String status) {
        Long userId = (Long) request.getAttribute("userId");
        questionBankService.updateStatus(id, status, userId);
        return Result.success("状态已更新", null);
    }
}
