package com.interviewai.service;

import com.interviewai.vo.KnowledgeVO;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 混合检索服务 — BM25 关键词 + Embedding 向量 → 合并去重 → Reranker 精排
 */
public interface HybridSearchService {

    /**
     * 混合检索：BM25 + 向量 → 合并去重 → Reranker 精排
     *
     * @param keyword 搜索查询
     * @param userId  用户ID
     * @param topK    返回条数
     * @return 精排后的笔记列表
     */
    List<KnowledgeVO> hybridSearch(String keyword, Long userId, int topK);

    /**
     * 三路检索对比：同时返回 BM25 / 向量 / 混合 三路结果 + 耗时
     *
     * @param keyword 搜索查询
     * @param userId  用户ID
     * @param topK    每路返回条数
     * @return 三路对比结果 Map
     */
    Map<String, Object> searchCompare(String keyword, Long userId, int topK);

    /**
     * 检索质量评估：基于标注数据集计算 recall@K 和 MRR
     *
     * @param userId    用户ID
     * @param evalGroup 评估分组
     * @param topK      评估的 Top K
     * @return 评估报告
     */
    Map<String, Object> evalRecall(Long userId, String evalGroup, int topK);

    /**
     * RAGAS 四维评估：基于标注数据集，对比三路检索的
     * Faithfulness / AnswerRelevancy / ContextPrecision / ContextRecall
     *
     * @param userId       用户ID
     * @param evalGroup    评估分组
     * @param topK         评估的 TopK
     * @param generateAnswers 是否为每条 query 生成 AI 回答（开启后耗时较长）
     * @return 四维 × 三路对比报告
     */
    Map<String, Object> evalRagas(Long userId, String evalGroup, int topK,
                                   boolean generateAnswers);

    /**
     * 混合检索 + AI 流式问答
     * <p>
     * 先检索召回 Top-K 笔记，然后 DeepSeek 流式生成 AI 回答。
     *
     * @param keyword  搜索查询
     * @param userId   用户ID
     * @param topK     召回条数
     * @param onSources 检索完成后回调（推送来源列表）
     * @param onChunk  AI 逐 token 回调
     * @param onDone   生成完成回调
     */
    void hybridSearchAndAnswerStream(String keyword, Long userId, int topK,
                                     Consumer<String> onSources,
                                     Consumer<String> onChunk,
                                     Consumer<String> onDone);

    /**
     * 多查询混合检索：LLM 改写 query → 多路召回 → RRF 合并 → 单次 Reranker
     * <p>
     * 把用户的自然语言问题改写为 2-3 个不同角度的搜索查询，分别做 BM25 + 向量召回，
     * 所有召回结果 RRF 合并后，只跑一次 Reranker 精排。
     *
     * @param keyword 用户原始搜索词
     * @param userId  用户ID
     * @param topK    返回条数
     * @return 精排后的笔记列表
     */
    List<KnowledgeVO> hybridSearchWithRewrite(String keyword, Long userId, int topK);

    /**
     * HyDE 混合检索：假想答案 + 查询改写 → 多路召回 → RRF 合并 → 单次 Reranker
     * <p>
     * 在改写版基础上，额外让 LLM 生成一段"假想答案"（与笔记正文同语体），
     * 将假想答案也作为一条查询参与召回——解决 query 与文档关键词零重叠时向量距离过远的问题。
     * 假想答案生成失败时按改写版降级。
     *
     * @param keyword 用户原始搜索词
     * @param userId  用户ID
     * @param topK    返回条数
     * @return 精排后的笔记列表
     */
    List<KnowledgeVO> hybridSearchWithHyde(String keyword, Long userId, int topK);
}
