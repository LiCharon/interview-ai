package com.interviewai.controller;

import com.interviewai.annotation.RateLimit;
import com.interviewai.common.Result;
import com.interviewai.service.KnowledgeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 知识库调试接口（仅 dev 环境注册，生产不暴露）
 * 原 sync-embed 在 KnowledgeController 内直操作 Mapper，已下沉 Service 并隔离到本类
 */
@Slf4j
@Profile("dev")
@RestController
@RequestMapping("/api/knowledge")
@Tag(name = "知识库调试（仅 dev）", description = "排查用调试接口，生产环境不注册")
public class KnowledgeDebugController {

    @Resource
    private KnowledgeService knowledgeService;

    @RateLimit(key = "knowledge_debug", count = 10, time = 1, timeUnit = TimeUnit.DAYS,
               message = "调试接口每日限 10 次")
    @PostMapping("/{id}/sync-embed")
    @Operation(summary = "同步生成 Embedding（调试用）", description = "直接调用硅基流动生成向量并返回结果，用于排查问题（仅 dev）")
    public Result<Object> syncEmbed(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId) {
        Map<String, Object> debug = knowledgeService.syncEmbedding(id, userId);
        return Result.success(debug);
    }
}
