package com.interviewai.controller;

import com.interviewai.annotation.RateLimit;
import com.interviewai.common.Result;
import com.interviewai.dto.request.CreateKnowledgeRequest;
import com.interviewai.dto.request.UpdateKnowledgeRequest;
import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.service.EmbeddingService;
import com.interviewai.service.HybridSearchService;
import com.interviewai.service.KnowledgeService;
import com.interviewai.utils.EmbeddingClient;
import com.interviewai.vo.KnowledgeVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 个人知识库控制器
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/knowledge")
@Tag(name = "个人知识库", description = "个人面试笔记与简历素材管理，支持 RAG 语义搜索")
public class KnowledgeController {

    @Resource
    private KnowledgeService knowledgeService;

    @Resource
    private KnowledgeEntryMapper knowledgeEntryMapper;

    @Resource
    private EmbeddingClient embeddingClient;

    @Resource
    private EmbeddingService embeddingService;

    @Resource
    private HybridSearchService hybridSearchService;

    @GetMapping("/list")
    @Operation(summary = "笔记列表", description = "分页查询当前用户的笔记，可按分类/关键词筛选")
    public Result<Object> list(
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId,
            @Parameter(description = "分类: INTERVIEW_NOTE / RESUME_MATERIAL") @RequestParam(required = false) String category,
            @Parameter(description = "关键词搜索") @RequestParam(required = false) String keyword,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return Result.success(knowledgeService.list(userId, category, keyword, page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "笔记详情", description = "查看笔记全文，浏览数 +1")
    public Result<KnowledgeVO> getDetail(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId) {
        return Result.success(knowledgeService.getDetail(id, userId));
    }

    @PostMapping
    @Operation(summary = "创建笔记", description = "创建一篇笔记，后台异步生成 embedding 向量")
    public Result<KnowledgeVO> create(
            @Valid @RequestBody CreateKnowledgeRequest request,
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId) {
        return Result.success("笔记创建成功，正在后台生成语义索引...",
                knowledgeService.create(request, userId));
    }

    @PutMapping
    @Operation(summary = "更新笔记", description = "更新笔记内容，如果内容有变化则重新生成 embedding")
    public Result<KnowledgeVO> update(
            @Valid @RequestBody UpdateKnowledgeRequest request,
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId) {
        return Result.success(knowledgeService.update(request, userId));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除笔记")
    public Result<Void> delete(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId) {
        knowledgeService.delete(id, userId);
        return Result.success("笔记已删除", null);
    }

    @RateLimit(key = "knowledge_search", count = 30, time = 1, timeUnit = TimeUnit.DAYS,
               message = "今日 AI 搜索次数已用完，请明天再试")
    @GetMapping("/rag-search")
    @Operation(summary = "RAG 语义搜索", description = "用 Embedding 向量做语义相似度搜索，返回最相关的笔记")
    public Result<List<KnowledgeVO>> ragSearch(
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId,
            @Parameter(description = "搜索查询（自然语言）", example = "HashMap 底层原理和线程安全") @RequestParam String keyword,
            @Parameter(description = "返回条数") @RequestParam(defaultValue = "5") @Min(1) @Max(20) int topK) {
        return Result.success(knowledgeService.ragSearch(keyword, userId, topK));
    }

    @PutMapping("/{id}/toggle-public")
    @Operation(summary = "切换公开/私有", description = "公开后笔记将展示在面经库的公共笔记区")
    public Result<Void> togglePublic(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId) {
        knowledgeService.togglePublic(id, userId);
        return Result.success(null);
    }

    @RateLimit(key = "knowledge_search", count = 30, time = 1, timeUnit = TimeUnit.DAYS,
               message = "今日 AI 搜索次数已用完，请明天再试")
    @GetMapping("/rag-search/ai")
    @Operation(summary = "RAG 语义搜索 + AI 总结", description = "用 Embedding 做语义搜索，AI 生成搜索总结（Markdown）")
    public Result<Object> ragSearchWithAi(
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId,
            @Parameter(description = "搜索查询（自然语言）") @RequestParam String keyword,
            @Parameter(description = "返回条数") @RequestParam(defaultValue = "5") @Min(1) @Max(20) int topK) {
        return Result.success(knowledgeService.ragSearchWithSummary(keyword, userId, topK));
    }

    // ==================== 混合检索（BM25 + 向量 + Reranker） ====================

    @RateLimit(key = "knowledge_search", count = 30, time = 1, timeUnit = TimeUnit.DAYS,
               message = "今日 AI 搜索次数已用完，请明天再试")
    @GetMapping("/hybrid-search")
    @Operation(summary = "混合检索", description = "BM25 关键词 + Embedding 向量 → 合并去重 → Reranker 精排，返回 Top K 结果")
    public Result<List<KnowledgeVO>> hybridSearch(
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId,
            @Parameter(description = "搜索查询（自然语言）") @RequestParam String keyword,
            @Parameter(description = "返回条数") @RequestParam(defaultValue = "5") @Min(1) @Max(20) int topK) {
        return Result.success(hybridSearchService.hybridSearch(keyword, userId, topK));
    }

    @RateLimit(key = "knowledge_eval", count = 10, time = 1, timeUnit = TimeUnit.DAYS,
               message = "评估接口每日限 10 次")
    @GetMapping("/search-compare")
    @Operation(summary = "三路检索对比", description = "同时返回 BM25 / 向量 / 混合 三路检索结果 + 耗时统计，用于评估检索质量")
    public Result<Object> searchCompare(
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId,
            @Parameter(description = "搜索查询（自然语言）") @RequestParam String keyword,
            @Parameter(description = "返回条数") @RequestParam(defaultValue = "5") @Min(1) @Max(20) int topK) {
        return Result.success(hybridSearchService.searchCompare(keyword, userId, topK));
    }

    @RateLimit(key = "knowledge_eval", count = 10, time = 1, timeUnit = TimeUnit.DAYS,
               message = "评估接口每日限 10 次")
    @GetMapping("/eval-recall")
    @Operation(summary = "检索质量评估", description = "基于标注数据集计算三路检索的 recall@K 和 MRR")
    public Result<Object> evalRecall(
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId,
            @Parameter(description = "评估分组（默认 baseline）") @RequestParam(defaultValue = "baseline") String evalGroup,
            @Parameter(description = "Top K") @RequestParam(defaultValue = "5") @Min(1) @Max(20) int topK) {
        return Result.success(hybridSearchService.evalRecall(userId, evalGroup, topK));
    }

    @RateLimit(key = "knowledge_eval", count = 10, time = 1, timeUnit = TimeUnit.DAYS,
               message = "评估接口每日限 10 次")
    @GetMapping("/eval-ragas")
    @Operation(summary = "RAGAS 四维评估",
            description = "基于标注数据集，从 Faithfulness / AnswerRelevancy / ContextPrecision / ContextRecall "
                    + "四个维度评估三路检索质量。generateAnswers=true 时含生成质量评估（较慢）。")
    public Result<Object> evalRagas(
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId,
            @Parameter(description = "评估分组（默认 baseline）") @RequestParam(defaultValue = "baseline") String evalGroup,
            @Parameter(description = "Top K") @RequestParam(defaultValue = "5") @Min(1) @Max(20) int topK,
            @Parameter(description = "是否生成AI回答用于评估生成质量") @RequestParam(defaultValue = "false") boolean generateAnswers) {
        return Result.success(hybridSearchService.evalRagas(userId, evalGroup, topK, generateAnswers));
    }

    @GetMapping("/{id}/related")
    @Operation(summary = "关联笔记发现", description = "AI 分析当前笔记，从用户其他笔记中发现知识关联")
    public Result<List<KnowledgeVO>> getRelated(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId) {
        return Result.success(knowledgeService.getRelated(id, userId));
    }

    @PostMapping("/{id}/enrich")
    @Operation(summary = "手动 AI 富化", description = "调用 AI 为笔记自动打标签并生成摘要")
    public Result<KnowledgeVO> enrich(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId) {
        return Result.success("AI 分析完成", knowledgeService.enrich(id, userId));
    }

    // ==================== 公开接口（免登录） ====================

    @GetMapping("/public/list")
    @Operation(summary = "公开笔记列表", description = "浏览所有公开分享的知识库笔记，无需登录")
    public Result<Object> publicList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return Result.success(knowledgeService.getPublicList(page, size));
    }

    @GetMapping("/public/{id}")
    @Operation(summary = "公开笔记详情", description = "查看公开笔记全文，无需登录")
    public Result<KnowledgeVO> publicDetail(
            @Parameter(description = "笔记ID") @PathVariable Long id) {
        return Result.success(knowledgeService.getPublicDetail(id));
    }

    @RateLimit(key = "knowledge_repair", count = 5, time = 1, timeUnit = TimeUnit.DAYS,
               message = "修复接口每日限 5 次")
    @PostMapping("/repair-embeddings")
    @Operation(summary = "修复缺失的 Embedding", description = "为所有缺失 embedding 向量的笔记重新生成向量")
    public Result<String> repairEmbeddings(
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId) {
        int count = knowledgeService.repairEmbeddings(userId);
        return Result.success("正在后台为 " + count + " 条笔记生成向量，请稍后刷新页面验证");
    }

    @RateLimit(key = "knowledge_debug", count = 10, time = 1, timeUnit = TimeUnit.DAYS,
               message = "调试接口每日限 10 次")
    @PostMapping("/{id}/sync-embed")
    @Operation(summary = "同步生成 Embedding（调试用）", description = "直接调用硅基流动生成向量并返回结果，用于排查问题")
    public Result<Object> syncEmbed(
            @Parameter(description = "笔记ID") @PathVariable Long id,
            @Parameter(description = "用户ID（从Token解析）") @RequestAttribute("userId") Long userId) {
        KnowledgeEntry entry = knowledgeEntryMapper.selectById(id);
        if (entry == null) {
            return Result.fail(404, "笔记不存在");
        }
        if (!entry.getUserId().equals(userId)) {
            return Result.fail(403, "无权访问");
        }

        Map<String, Object> debug = new HashMap<>();
        debug.put("contentLength", entry.getContent().length());

        try {
            float[] embedding = embeddingClient.embed(entry.getContent());
            debug.put("embeddingDim", embedding.length);
            // 保存
            entry.setEmbedding(embeddingService.serializeEmbedding(embedding));
            knowledgeEntryMapper.updateById(entry);
            debug.put("status", "SUCCESS");
        } catch (Exception e) {
            debug.put("status", "FAILED");
            debug.put("error", e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        return Result.success(debug);
    }
}
