package com.interviewai.controller;

import com.interviewai.common.Result;
import com.interviewai.entity.JobPosition;
import com.interviewai.service.CatalogService;
import com.interviewai.vo.QuestionBankItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.List;

/**
 * 岗位与题库查询 — 学生只读
 */
@Validated
@RestController
@RequestMapping("/api")
@Tag(name = "岗位与题库", description = "三个岗位的字典与公共题库浏览")
public class CatalogController {

    @Resource
    private CatalogService catalogService;

    @GetMapping("/positions")
    @Operation(summary = "岗位列表", description = "返回启用中的岗位，供创建页下拉使用")
    public Result<List<JobPosition>> positions() {
        return Result.success(catalogService.listPositions());
    }

    @GetMapping("/bank/questions")
    @Operation(summary = "公共题库浏览", description = "按岗位查询已发布题目，含该岗位下的优先级与评分要点")
    public Result<List<QuestionBankItemVO>> questions(
            @Parameter(description = "岗位编码") @RequestParam String positionCode,
            @Parameter(description = "题型，可选") @RequestParam(required = false) String questionType,
            @Parameter(description = "返回条数，默认 50") @RequestParam(defaultValue = "50")
            @Min(1) @Max(100) int limit) {
        return Result.success(catalogService.listPublishedQuestions(positionCode, questionType, limit));
    }
}
