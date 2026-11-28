package com.interviewai.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.interviewai.common.BusinessException;
import com.interviewai.common.PageResult;
import com.interviewai.common.ResultCode;
import com.interviewai.dto.request.CreateKnowledgeRequest;
import com.interviewai.dto.request.UpdateKnowledgeRequest;
import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.service.AiService;
import com.interviewai.service.EmbeddingService;
import com.interviewai.service.HybridSearchService;
import com.interviewai.service.KnowledgeService;
import com.interviewai.service.SemanticCacheService;
import com.interviewai.utils.Bm25Index;
import com.interviewai.utils.ContentCleaner;
import com.interviewai.vo.KnowledgeVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识库笔记服务实现
 */
@Slf4j
@Service
public class KnowledgeServiceImpl implements KnowledgeService {

    @Resource
    private KnowledgeEntryMapper knowledgeEntryMapper;

    @Resource
    private AiService aiService;

    @Resource
    private EmbeddingService embeddingService;

    @Resource
    private Bm25Index bm25Index;

    @Resource
    private HybridSearchService hybridSearchService;

    @Resource
    private com.interviewai.utils.EmbeddingClient embeddingClient;

    @Resource
    private SemanticCacheService semanticCacheService;

    @Override
    public PageResult<KnowledgeVO> list(Long userId, String category, String keyword, int page, int size) {
        LambdaQueryWrapper<KnowledgeEntry> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeEntry::getUserId, userId);

        if (StrUtil.isNotBlank(category)) {
            wrapper.eq(KnowledgeEntry::getCategory, category);
        }
        if (StrUtil.isNotBlank(keyword)) {
            wrapper.and(w -> w
                    .like(KnowledgeEntry::getTitle, keyword)
                    .or()
                    .like(KnowledgeEntry::getContent, keyword));
        }
        wrapper.orderByDesc(KnowledgeEntry::getCreatedAt);

        Page<KnowledgeEntry> pageResult = knowledgeEntryMapper.selectPage(new Page<>(page, size), wrapper);

        List<KnowledgeVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(java.util.stream.Collectors.toList());

        return PageResult.of(
                pageResult.getTotal(), pageResult.getPages(),
                pageResult.getCurrent(), pageResult.getSize(),
                records);
    }

    @Override
    public KnowledgeVO getDetail(Long id, Long userId) {
        KnowledgeEntry entry = knowledgeEntryMapper.selectById(id);
        if (entry == null) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_FOUND);
        }
        // 仅本人可查看私有笔记
        if (entry.getIsPublic() == 0 && !entry.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_BELONG);
        }
        // 浏览数 +1
        entry.setViewCount(entry.getViewCount() + 1);
        knowledgeEntryMapper.updateById(entry);
        return toVO(entry);
    }

    @Override
    public KnowledgeVO create(CreateKnowledgeRequest request, Long userId) {
        KnowledgeEntry entry = new KnowledgeEntry();
        entry.setUserId(userId);
        entry.setTitle(request.getTitle());
        entry.setContent(request.getContent());
        entry.setCategory(request.getCategory() != null ? request.getCategory() : "INTERVIEW_NOTE");
        entry.setSubcategory(request.getSubcategory());
        entry.setSourceUrl(request.getSourceUrl());
        entry.setIsPublic(request.getIsPublic() != null ? request.getIsPublic() : 0);
        entry.setViewCount(0);

        knowledgeEntryMapper.insert(entry);
        log.info("知识库笔记创建成功: id={}, title={}", entry.getId(), entry.getTitle());

        // 增量更新 BM25 索引（清洗 Markdown 噪声后建索引，按用户隔离）
        bm25Index.addOrUpdateDocument(entry.getUserId(), entry.getId(),
                ContentCleaner.forEmbedding(entry.getTitle() + " " + entry.getContent()));

        // 异步生成 embedding（不阻塞创建响应）
        embeddingService.generateAndSave(entry);

        // 笔记变更 → 历史问答失效（简单版全清：单用户缓存量小，毫秒级）
        semanticCacheService.clearUserCache(userId);

        return toVO(entry);
    }

    @Override
    public KnowledgeVO update(UpdateKnowledgeRequest request, Long userId) {
        KnowledgeEntry entry = knowledgeEntryMapper.selectById(request.getId());
        if (entry == null) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_FOUND);
        }
        if (!entry.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_BELONG);
        }

        // 只更新传入的非空字段
        if (StrUtil.isNotBlank(request.getTitle())) {
            entry.setTitle(request.getTitle());
        }
        if (request.getContent() != null) {
            entry.setContent(request.getContent());
        }
        if (request.getCategory() != null) {
            entry.setCategory(request.getCategory());
        }
        if (request.getSubcategory() != null) {
            entry.setSubcategory(request.getSubcategory());
        }
        if (request.getSourceUrl() != null) {
            entry.setSourceUrl(request.getSourceUrl());
        }
        if (request.getIsPublic() != null) {
            entry.setIsPublic(request.getIsPublic());
        }

        knowledgeEntryMapper.updateById(entry);
        log.info("知识库笔记更新成功: id={}", entry.getId());

        // 如果标题或内容变了，增量更新 BM25 索引 + 重新生成 embedding
        if (request.getTitle() != null || request.getContent() != null) {
            bm25Index.addOrUpdateDocument(entry.getUserId(), entry.getId(),
                    ContentCleaner.forEmbedding(entry.getTitle() + " " + entry.getContent()));
        }
        if (request.getContent() != null) {
            embeddingService.generateAndSave(entry);
        }

        // 笔记变更 → 历史问答失效（简单版全清：单用户缓存量小，毫秒级）
        semanticCacheService.clearUserCache(userId);

        return toVO(entry);
    }

    @Override
    public void delete(Long id, Long userId) {
        KnowledgeEntry entry = knowledgeEntryMapper.selectById(id);
        if (entry == null) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_FOUND);
        }
        if (!entry.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_BELONG);
        }
        knowledgeEntryMapper.deleteById(id);
        bm25Index.removeDocument(id);

        // 笔记变更 → 历史问答失效（简单版全清：单用户缓存量小，毫秒级）
        semanticCacheService.clearUserCache(userId);

        log.info("知识库笔记删除成功: id={}", id);
    }

    @Override
    public List<KnowledgeVO> ragSearch(String keyword, Long userId, int topK) {
        // 委托给多查询混合检索：LLM Query Rewrite → 多路召回 → RRF → Reranker
        return hybridSearchService.hybridSearchWithRewrite(keyword, userId, topK);
    }

    @Override
    public void togglePublic(Long id, Long userId) {
        KnowledgeEntry entry = knowledgeEntryMapper.selectById(id);
        if (entry == null) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_FOUND);
        }
        if (!entry.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_BELONG);
        }
        entry.setIsPublic(entry.getIsPublic() == 1 ? 0 : 1);
        knowledgeEntryMapper.updateById(entry);
        log.info("笔记公开状态切换: id={}, isPublic={}", id, entry.getIsPublic());
    }

    @Override
    public void updatePublishStatus(Long id, String status, Long operatorId) {
        if (!"PUBLISHED".equals(status) && !"UNPUBLISHED".equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能是 PUBLISHED 或 UNPUBLISHED");
        }
        KnowledgeEntry entry = knowledgeEntryMapper.selectById(id);
        if (entry == null) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_FOUND);
        }
        entry.setStatus(status);
        // 公开与发布状态保持一致：下架后不再出现在公共列表
        entry.setIsPublic("PUBLISHED".equals(status) ? 1 : 0);
        entry.setVersion(entry.getVersion() == null ? 1 : entry.getVersion() + 1);
        entry.setCreatedBy(operatorId);
        knowledgeEntryMapper.updateById(entry);
        log.info("公共笔记状态变更: id={}, status={}, operator={}", id, status, operatorId);
    }

    @Override
    public Object ragSearchWithSummary(String keyword, Long userId, int topK) {
        // Step 0: 语义缓存（三层缓存中的第 2 层）
        // 开放问答问法多变，精确 key 命中率低 → query 向量与缓存历史 query 比余弦，
        // ≥ 阈值(0.90) 直接复用完整回答：跳过 LLM 改写 + 多路召回 + Reranker + AI 总结。
        // 阈值宁严勿松：漏命中走全链路可接受，错命中返回过时回答不可接受。
        // fail-open：Redis/embedding 异常按未命中处理——缓存是辅助功能，不能拖死主链路（与限流/幂等同策略）
        SemanticCacheService.SemanticCacheEntry cached = null;
        try {
            cached = semanticCacheService.lookup(keyword, userId);
        } catch (Exception e) {
            log.warn("语义缓存查询异常，按未命中处理: userId={}, query={}", userId, keyword, e);
        }
        if (cached != null) {
            Map<String, Object> hit = new HashMap<>();
            hit.put("results", cached.getSources());
            hit.put("aiAnswer", cached.getAnswer());
            hit.put("cacheHit", true); // 调试/验收可见，前端不消费该字段
            return hit;
        }

        List<KnowledgeVO> results = ragSearch(keyword, userId, topK);
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("results", results);

        // 检查用户是否有笔记（区分"库是空的"和"有笔记但不相关"）
        boolean hasNotes = knowledgeEntryMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeEntry>()
                        .eq(KnowledgeEntry::getUserId, userId)) > 0;

        if (!results.isEmpty()) {
            // 拼接笔记全文内容供 LLM 阅读理解
            StringBuilder ctx = new StringBuilder();
            for (int i = 0; i < results.size(); i++) {
                KnowledgeVO vo = results.get(i);
                ctx.append("【笔记").append(i + 1).append("】标题：").append(vo.getTitle()).append("\n");
                String content = vo.getContent();
                if (content != null && !content.isEmpty()) {
                    // 清洗 Markdown 噪声 + 智能截断（在段落边界截）
                    ctx.append("内容：")
                            .append(ContentCleaner.forLLM(content, 1500))
                            .append("\n\n");
                }
            }
            try {
                String aiAnswer = aiService.ragSearchSummary(keyword, ctx.toString());
                resultMap.put("aiAnswer", aiAnswer);
                // 回答成功 → 写入语义缓存（query 向量 + 完整回答 + 来源），下次同义问法直接复用
                semanticCacheService.save(keyword, aiAnswer, buildSources(results), userId);
            } catch (Exception e) {
                log.error("AI 搜索问答生成失败", e);
                resultMap.put("aiAnswer", "AI 回答生成失败，请稍后重试");
            }
        } else {
            // 相关性门控后无结果：区分"库空"和"有笔记但不相关"
            if (!hasNotes) {
                resultMap.put("aiAnswer", "你的知识库还是空的，先去创建一些笔记吧。创建后就可以用自然语言搜索和提问了。");
            } else {
                resultMap.put("aiAnswer", "你的知识库中暂未找到与「" + keyword + "」直接相关的内容。"
                        + "试试换个关键词或换个角度提问？"
                        + "如果这个问题确实重要，可以考虑补充相关笔记。");
            }
        }

        return resultMap;
    }

    /**
     * 来源笔记 → 缓存用精简字段（只存展示字段，不含 content 正文，控制缓存体积）
     */
    private List<Map<String, Object>> buildSources(List<KnowledgeVO> results) {
        return results.stream().map(vo -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", vo.getId());
            m.put("title", vo.getTitle());
            m.put("similarityScore", vo.getSimilarityScore());
            m.put("category", vo.getCategory());
            m.put("categoryName", vo.getCategoryName());
            m.put("tags", vo.getTags());
            m.put("isPublic", vo.getIsPublic());
            m.put("updatedAt", vo.getUpdatedAt() != null ? vo.getUpdatedAt().toString() : null);
            return m;
        }).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public List<KnowledgeVO> getRelated(Long id, Long userId) {
        KnowledgeEntry current = knowledgeEntryMapper.selectById(id);
        if (current == null) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_FOUND);
        }
        if (!current.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_BELONG);
        }

        // 获取用户其他笔记（排除当前笔记）
        LambdaQueryWrapper<KnowledgeEntry> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeEntry::getUserId, userId)
                .ne(KnowledgeEntry::getId, id);
        List<KnowledgeEntry> others = knowledgeEntryMapper.selectList(wrapper);

        if (others.isEmpty()) {
            return List.of();
        }

        // 用 AI 发现关联
        String candidatesJson = cn.hutool.json.JSONUtil.toJsonStr(
                others.stream().map(e -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", e.getId());
                    m.put("title", e.getTitle());
                    return m;
                }).collect(java.util.stream.Collectors.toList())
        );

        try {
            cn.hutool.json.JSONArray related = aiService.discoverRelated(
                    current.getTitle(), current.getContent(), candidatesJson);
            if (related == null || related.isEmpty()) {
                return List.of();
            }
            // 根据 AI 返回的 id 加载笔记
            List<KnowledgeVO> result = new ArrayList<>();
            for (int i = 0; i < related.size(); i++) {
                cn.hutool.json.JSONObject item = related.getJSONObject(i);
                Long relatedId = item.getLong("id");
                KnowledgeEntry entry = knowledgeEntryMapper.selectById(relatedId);
                if (entry != null) {
                    KnowledgeVO vo = toVO(entry);
                    result.add(vo);
                }
            }
            return result;
        } catch (Exception e) {
            log.error("关联知识发现失败", e);
            return List.of();
        }
    }

    @Override
    public KnowledgeVO enrich(Long id, Long userId) {
        KnowledgeEntry entry = knowledgeEntryMapper.selectById(id);
        if (entry == null) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_FOUND);
        }
        if (!entry.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_BELONG);
        }

        // 调 AI 打标签
        try {
            cn.hutool.json.JSONArray tags = aiService.autoTag(entry.getTitle(), entry.getContent());
            if (tags != null && !tags.isEmpty()) {
                List<String> tagList = new ArrayList<>();
                for (int i = 0; i < tags.size(); i++) {
                    tagList.add(tags.getStr(i));
                }
                entry.setTags(String.join(",", tagList));
            }
        } catch (Exception e) {
            log.error("AI 打标签失败: id={}", id, e);
        }

        // 调 AI 写摘要
        try {
            String summary = aiService.summarize(entry.getContent());
            if (summary != null && !summary.isEmpty()) {
                entry.setAiSummary(summary);
            }
        } catch (Exception e) {
            log.error("AI 写摘要失败: id={}", id, e);
        }

        knowledgeEntryMapper.updateById(entry);
        log.info("AI 富化完成: id={}", id);
        return toVO(entry);
    }

    @Override
    public PageResult<KnowledgeVO> getPublicList(int page, int size) {
        LambdaQueryWrapper<KnowledgeEntry> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeEntry::getIsPublic, 1)
                .eq(KnowledgeEntry::getStatus, "PUBLISHED")
                .orderByDesc(KnowledgeEntry::getViewCount);

        Page<KnowledgeEntry> pageResult = knowledgeEntryMapper.selectPage(new Page<>(page, size), wrapper);

        List<KnowledgeVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(java.util.stream.Collectors.toList());

        return PageResult.of(
                pageResult.getTotal(), pageResult.getPages(),
                pageResult.getCurrent(), pageResult.getSize(),
                records);
    }

    @Override
    public PageResult<KnowledgeVO> managePublicList(String status, int page, int size) {
        LambdaQueryWrapper<KnowledgeEntry> wrapper = new LambdaQueryWrapper<>();
        // 学生点了「公开」但还没发布，以及维护者下架过的笔记，都要出现在维护列表里；
        // 否则下架后 is_public 被置 0，无法再找到并重发。
        wrapper.and(w -> w.eq(KnowledgeEntry::getIsPublic, 1)
                .or().in(KnowledgeEntry::getStatus, "PUBLISHED", "UNPUBLISHED"));
        if (StrUtil.isNotBlank(status)) {
            wrapper.eq(KnowledgeEntry::getStatus, status.trim().toUpperCase());
        }
        wrapper.orderByDesc(KnowledgeEntry::getUpdatedAt);

        Page<KnowledgeEntry> pageResult = knowledgeEntryMapper.selectPage(new Page<>(page, size), wrapper);
        List<KnowledgeVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(java.util.stream.Collectors.toList());
        return PageResult.of(
                pageResult.getTotal(), pageResult.getPages(),
                pageResult.getCurrent(), pageResult.getSize(),
                records);
    }

    @Override
    public int repairEmbeddings(Long userId) {
        LambdaQueryWrapper<KnowledgeEntry> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeEntry::getUserId, userId)
                .and(w -> w.isNull(KnowledgeEntry::getEmbedding).or().eq(KnowledgeEntry::getEmbedding, ""));
        List<KnowledgeEntry> entries = knowledgeEntryMapper.selectList(wrapper);
        int count = 0;
        for (KnowledgeEntry entry : entries) {
            try {
                // 使用同步方法，确保 embedding 写入 DB 后再继续
                // generateAndSave() 是 @Async 的，不等待会导致 repair 返回时 embedding 还没写进去
                embeddingService.generateAndSaveSync(entry);
                count++;
            } catch (Exception e) {
                log.error("修复 embedding 失败: entryId={}", entry.getId(), e);
            }
        }
        log.info("修复 embedding: 共 {} 条笔记需要处理，成功 {}", entries.size(), count);
        return count;
    }

    @Override
    public Map<String, Object> syncEmbedding(Long id, Long userId) {
        KnowledgeEntry entry = knowledgeEntryMapper.selectById(id);
        if (entry == null) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_FOUND);
        }
        if (!entry.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_BELONG);
        }

        Map<String, Object> debug = new HashMap<>();
        debug.put("contentLength", entry.getContent().length());

        try {
            float[] embedding = embeddingClient.embed(entry.getContent());
            debug.put("embeddingDim", embedding.length);
            entry.setEmbedding(embeddingService.serializeEmbedding(embedding));
            knowledgeEntryMapper.updateById(entry);
            debug.put("status", "SUCCESS");
        } catch (Exception e) {
            log.error("同步生成 embedding 失败: entryId={}", id, e);
            debug.put("status", "FAILED");
            // 只回传异常类型，不把内部消息（可能含 SQL/密钥/堆栈细节）暴露给客户端
            debug.put("errorType", e.getClass().getSimpleName());
        }
        return debug;
    }

    @Override
    public KnowledgeVO getPublicDetail(Long id) {
        KnowledgeEntry entry = knowledgeEntryMapper.selectById(id);
        if (entry == null || entry.getIsPublic() != 1) {
            throw new BusinessException(ResultCode.KNOWLEDGE_NOT_FOUND);
        }
        entry.setViewCount(entry.getViewCount() + 1);
        knowledgeEntryMapper.updateById(entry);
        return toVO(entry);
    }

    /**
     * Entity → VO 转换
     */
    private KnowledgeVO toVO(KnowledgeEntry entry) {
        KnowledgeVO vo = new KnowledgeVO();
        BeanUtil.copyProperties(entry, vo);
        vo.setCategoryName(KnowledgeVO.categoryToName(entry.getCategory()));
        return vo;
    }
}
