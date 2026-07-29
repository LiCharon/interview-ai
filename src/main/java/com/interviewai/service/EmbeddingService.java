package com.interviewai.service;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import com.interviewai.entity.KnowledgeChunk;
import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.mapper.KnowledgeChunkMapper;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.utils.EmbeddingClient;
import com.interviewai.utils.ContentCleaner;
import com.interviewai.vo.KnowledgeVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Embedding 向量服务 — 文本嵌入 + 余弦相似度搜索
 * <p>
 * RAG 核心：把用户查询和笔记内容都转成向量，用余弦相似度做语义匹配。
 * 不需要向量数据库，几百条笔记 × 1024 维在 Java 内存中毫秒级完成。
 */
@Slf4j
@Service
public class EmbeddingService {

    @Resource
    private EmbeddingClient embeddingClient;

    @Resource
    private KnowledgeEntryMapper knowledgeEntryMapper;

    @Resource
    private KnowledgeChunkMapper knowledgeChunkMapper;

    @Resource
    private AiService aiService;

    /**
     * 将文本转为向量 (1024 维)
     */
    public float[] embed(String text) {
        return embeddingClient.embed(text);
    }

    /**
     * 计算两个向量的余弦相似度
     * <p>
     * 余弦相似度 = A·B / (|A| × |B|)
     * 值域 [-1, 1]，越接近 1 表示语义越相近
     *
     * @param a 向量 A
     * @param b 向量 B
     * @return 余弦相似度 (-1 ~ 1)
     */
    public double cosineSimilarity(float[] a, float[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("向量维度不一致: " + a.length + " vs " + b.length);
        }
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        if (denom == 0) {
            return 0;
        }
        return dot / denom;
    }

    /**
     * 从 JSON 字符串解析向量
     */
    public float[] parseEmbedding(String embeddingJson) {
        if (embeddingJson == null || embeddingJson.isEmpty()) {
            return null;
        }
        try {
            // JSONUtil.toBean 只能解析 {...} 对象，不能解析 [...] 数组
            // 必须用 parseArray 来解析 JSON 数组格式的向量
            JSONArray arr = JSONUtil.parseArray(embeddingJson);
            float[] result = new float[arr.size()];
            for (int i = 0; i < arr.size(); i++) {
                result[i] = arr.getFloat(i).floatValue();
            }
            return result;
        } catch (Exception e) {
            log.error("解析 embedding 失败", e);
            return null;
        }
    }

    /**
     * 将向量序列化为 JSON 字符串存入数据库
     */
    public String serializeEmbedding(float[] embedding) {
        return JSONUtil.toJsonStr(embedding);
    }

    /**
     * RAG 语义搜索：将查询转为向量 → 与所有候选笔记的向量做余弦相似度 → 返回 Top K
     *
     * @param queryText  用户查询文本
     * @param candidates 候选笔记列表（需已包含 embedding 字段）
     * @param topK       返回最相关的前 K 条
     * @return 按相似度降序排列的笔记（附相似度分数）
     */
    public List<KnowledgeVO> semanticSearch(String queryText, List<KnowledgeEntry> candidates, int topK) {
        // Step 1: 把查询文本转成向量
        float[] queryEmbedding = embed(queryText);

        // Step 2: 计算与每条笔记的余弦相似度
        List<KnowledgeVO> scored = new ArrayList<>();
        for (KnowledgeEntry entry : candidates) {
            float[] entryEmbedding = parseEmbedding(entry.getEmbedding());
            if (entryEmbedding == null) {
                continue; // 跳过尚未生成向量的笔记
            }
            double score = cosineSimilarity(queryEmbedding, entryEmbedding);
            KnowledgeVO vo = toVO(entry);
            vo.setSimilarityScore(score);
            scored.add(vo);
        }

        // Step 3: 按相似度降序排列，取 Top K
        scored.sort((a, b) -> Double.compare(b.getSimilarityScore(), a.getSimilarityScore()));
        return scored.stream().limit(topK).collect(Collectors.toList());
    }

    /**
     * 重算所有长笔记的 entry.embedding：从已有子块向量 mean pooling
     * <p>
     * 只更新 chunks 已存在的笔记（跳过短文本、未分块的笔记）。
     * 不调 API，直接读子块向量计算。
     *
     * @return 更新条数
     */
    public int recomputeAllEntryEmbeddings() {
        List<KnowledgeEntry> entries = knowledgeEntryMapper.selectList(null);
        int updated = 0;

        for (KnowledgeEntry entry : entries) {
            List<KnowledgeChunk> chunks = knowledgeChunkMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<KnowledgeChunk>()
                            .eq(KnowledgeChunk::getEntryId, entry.getId())
                            .eq(KnowledgeChunk::getChunkType, "CHILD")
                            .isNotNull(KnowledgeChunk::getEmbedding)
                            .ne(KnowledgeChunk::getEmbedding, ""));

            if (chunks.isEmpty()) continue;

            List<float[]> embeddings = new ArrayList<>();
            for (KnowledgeChunk c : chunks) {
                float[] emb = parseEmbedding(c.getEmbedding());
                if (emb != null) embeddings.add(emb);
            }
            if (embeddings.isEmpty()) continue;

            entry.setEmbedding(serializeEmbedding(meanPool(embeddings)));
            knowledgeEntryMapper.updateById(entry);
            updated++;
        }

        log.info("Entry embedding mean pooling 重算完成: {} 条更新", updated);
        return updated;
    }

    /**
     * 异步 AI 富化：语义切分 + embedding + 打标签 + 写摘要
     * <p>
     * 长笔记（≥300字）AI 语义切分后逐块生成 embedding；
     * 短笔记保持整篇一个 embedding（兼容旧逻辑）。
     */
    @Async("embeddingExecutor")
    public void generateAndSave(KnowledgeEntry entry) {
        String content = entry.getContent();
        if (content == null || content.trim().isEmpty()) {
            log.warn("笔记内容为空，跳过 embedding 生成: entryId={}", entry.getId());
            return;
        }

        try {
            // Step 1: 语义切分（长文本）或整篇嵌入（短文本）
            if (content.length() < 300) {
                // 短文本：整篇一个 embedding（先清洗 Markdown 噪声）
                log.info("短笔记整篇嵌入: entryId={}, length={}", entry.getId(), content.length());
                String cleaned = ContentCleaner.forEmbedding(content);
                float[] embedding = embeddingClient.embed(cleaned);
                entry.setEmbedding(serializeEmbedding(embedding));
            } else {
                // 长文本：父子双层分块
                // Step 1: 删除旧 chunk
                knowledgeChunkMapper.delete(
                        new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<KnowledgeChunk>()
                                .eq(KnowledgeChunk::getEntryId, entry.getId()));

                // Step 2: LLM 语义切分 → 父块（PARENT，不存向量，存完整段落）
                JSONArray parentChunks = aiService.chunkSemantically(content);
                if (parentChunks == null || parentChunks.isEmpty()) {
                    parentChunks = new JSONArray();
                    parentChunks.add(content);
                }
                log.info("LLM 语义切分父块完成: entryId={}, parentCount={}", entry.getId(), parentChunks.size());

                List<float[]> allChildEmbeddings = new ArrayList<>();
                int globalChildIdx = 0;

                for (int p = 0; p < parentChunks.size(); p++) {
                    String parentContent = parentChunks.getStr(p);
                    if (parentContent == null || parentContent.trim().isEmpty()) continue;

                    // 父块入库（无 embedding）
                    KnowledgeChunk parent = new KnowledgeChunk();
                    parent.setEntryId(entry.getId());
                    parent.setChunkIndex(p);
                    parent.setContent(parentContent);
                    parent.setChunkType("PARENT");
                    knowledgeChunkMapper.insert(parent);

                    // Step 3: 递归规则拆分子块（CHILD，存向量用于检索）
                    List<String> children = recursiveSplit(parentContent, 300);
                    for (int c = 0; c < children.size(); c++) {
                        try {
                            float[] childEmb = embeddingClient.embed(
                                    ContentCleaner.forEmbedding(children.get(c)));
                            KnowledgeChunk child = new KnowledgeChunk();
                            child.setEntryId(entry.getId());
                            child.setChunkIndex(c);
                            child.setContent(children.get(c));
                            child.setEmbedding(serializeEmbedding(childEmb));
                            child.setChunkType("CHILD");
                            child.setParentId(parent.getId());
                            knowledgeChunkMapper.insert(child);

                            allChildEmbeddings.add(childEmb);
                            globalChildIdx++;
                        } catch (Exception e) {
                            log.error("子块 embedding 生成失败: entryId={}, parent={}, child={}",
                                    entry.getId(), p, c, e);
                        }
                    }
                }

                log.info("父子分块完成: entryId={}, parentCount={}, childCount={}",
                        entry.getId(), parentChunks.size(), globalChildIdx);

                // entry.embedding = 所有子块向量的 mean pooling
                if (!allChildEmbeddings.isEmpty()) {
                    entry.setEmbedding(serializeEmbedding(meanPool(allChildEmbeddings)));
                }
            }
            log.info("Embedding 生成完成: entryId={}", entry.getId());
        } catch (Exception e) {
            log.error("Embedding 生成失败: entryId={}", entry.getId(), e);
        }

        try {
            // Step 2: AI 自动打标签
            JSONArray tags = aiService.autoTag(entry.getTitle(), content);
            if (tags != null && !tags.isEmpty()) {
                List<String> tagList = new ArrayList<>();
                for (int i = 0; i < tags.size(); i++) {
                    tagList.add(tags.getStr(i));
                }
                entry.setTags(String.join(",", tagList));
                log.info("AI 打标签成功: entryId={}, tags={}", entry.getId(), entry.getTags());
            }
        } catch (Exception e) {
            log.error("AI 打标签失败: entryId={}", entry.getId(), e);
        }

        try {
            // Step 3: AI 生成摘要
            String summary = aiService.summarize(content);
            if (summary != null && !summary.isEmpty()) {
                entry.setAiSummary(summary);
                log.info("AI 摘要生成成功: entryId={}", entry.getId());
            }
        } catch (Exception e) {
            log.error("AI 摘要生成失败: entryId={}", entry.getId(), e);
        }

        // 统一保存所有 AI 结果
        knowledgeEntryMapper.updateById(entry);
        log.info("AI 富化全部完成: entryId={}", entry.getId());
    }

    /**
     * 同步生成并保存 embedding（调试用，会抛出异常）
     */
    public void generateAndSaveSync(KnowledgeEntry entry) {
        float[] embedding = embeddingClient.embed(entry.getContent());
        entry.setEmbedding(serializeEmbedding(embedding));
        knowledgeEntryMapper.updateById(entry);
        log.info("Embedding 同步生成成功: entryId={}, dimensions={}", entry.getId(), embedding.length);
    }

    /**
     * 递归拆分子块 — 按分隔符层级逐级拆分，保证每块不超过 targetSize
     * <p>
     * 优先级: \\n\\n → \\n → 。 → ； → ，
     */
    private List<String> recursiveSplit(String text, int targetSize) {
        if (text.length() <= targetSize) {
            return Collections.singletonList(text);
        }
        String sep = findBestSeparator(text);
        if (sep == null) {
            // 无合适分隔符，只能硬截断
            return Collections.singletonList(text);
        }
        int mid = text.indexOf(sep, text.length() / 2);
        if (mid < 0) {
            return Collections.singletonList(text);
        }
        int end = mid + sep.length();
        List<String> result = new ArrayList<>();
        result.addAll(recursiveSplit(text.substring(0, end), targetSize));
        result.addAll(recursiveSplit(text.substring(end), targetSize));
        return result;
    }

    /** 按优先级找第一个在文本中部出现的分隔符 */
    private String findBestSeparator(String text) {
        String[] seps = {"\n\n", "\n", "。", "；", "，"};
        for (String sep : seps) {
            int mid = text.length() / 2;
            int idx = text.indexOf(sep, mid - 100);
            if (idx >= 0 && idx < mid + 100) return sep;
            // 如果中部没找到，在全文找
            idx = text.indexOf(sep);
            if (idx > 0 && idx < text.length() - sep.length()) return sep;
        }
        return null;
    }

    /**
     * 多个等长向量的平均池化，生成一个代表全文的向量
     */
    private float[] meanPool(List<float[]> embeddings) {
        if (embeddings.isEmpty()) return new float[0];
        int dim = embeddings.get(0).length;
        float[] pooled = new float[dim];
        for (float[] emb : embeddings) {
            for (int i = 0; i < dim; i++) {
                pooled[i] += emb[i] / embeddings.size();
            }
        }
        return pooled;
    }

    /**
     * Entity → VO 转换（不含 embedding）
     */
    private KnowledgeVO toVO(KnowledgeEntry entry) {
        KnowledgeVO vo = new KnowledgeVO();
        vo.setId(entry.getId());
        vo.setUserId(entry.getUserId());
        vo.setTitle(entry.getTitle());
        vo.setContent(entry.getContent());
        vo.setCategory(entry.getCategory());
        vo.setCategoryName(KnowledgeVO.categoryToName(entry.getCategory()));
        vo.setSubcategory(entry.getSubcategory());
        vo.setTags(entry.getTags());
        vo.setSourceUrl(entry.getSourceUrl());
        vo.setIsPublic(entry.getIsPublic());
        vo.setAiSummary(entry.getAiSummary());
        vo.setViewCount(entry.getViewCount());
        vo.setCreatedAt(entry.getCreatedAt());
        vo.setUpdatedAt(entry.getUpdatedAt());
        return vo;
    }
}
