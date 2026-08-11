package com.interviewai.service.impl;

import com.interviewai.common.BusinessException;
import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.service.AiService;
import com.interviewai.service.EmbeddingService;
import com.interviewai.service.HybridSearchService;
import com.interviewai.service.SemanticCacheService;
import com.interviewai.utils.Bm25Index;
import com.interviewai.utils.EmbeddingClient;
import com.interviewai.vo.KnowledgeVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * syncEmbedding（dev 调试接口下沉）单元测试
 * 业务后果：Controller 不再直操作 Mapper；异常详情不外泄（只回传异常类型）
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("KnowledgeServiceImpl.syncEmbedding")
class KnowledgeServiceImplSyncEmbedTest {

    @Mock
    private KnowledgeEntryMapper knowledgeEntryMapper;
    @Mock
    private AiService aiService;
    @Mock
    private EmbeddingService embeddingService;
    @Mock
    private Bm25Index bm25Index;
    @Mock
    private HybridSearchService hybridSearchService;
    @Mock
    private SemanticCacheService semanticCacheService;
    @Mock
    private EmbeddingClient embeddingClient;

    @InjectMocks
    private KnowledgeServiceImpl service;

    private KnowledgeEntry entry;

    @BeforeEach
    void setUp() {
        entry = new KnowledgeEntry();
        entry.setId(1L);
        entry.setUserId(100L);
        entry.setContent("HashMap 底层原理");
    }

    @Test
    @DisplayName("笔记不存在 → KNOWLEDGE_NOT_FOUND")
    void entryNotFoundShouldThrow() {
        when(knowledgeEntryMapper.selectById(1L)).thenReturn(null);
        BusinessException e = assertThrows(BusinessException.class, () -> service.syncEmbedding(1L, 100L));
        assertEquals(6001, e.getCode());
    }

    @Test
    @DisplayName("非本人访问 → KNOWLEDGE_NOT_BELONG")
    void notOwnerShouldThrow() {
        when(knowledgeEntryMapper.selectById(1L)).thenReturn(entry);
        BusinessException e = assertThrows(BusinessException.class, () -> service.syncEmbedding(1L, 999L));
        assertEquals(6002, e.getCode());
    }

    @Test
    @DisplayName("成功路径 → 生成向量并落库")
    void successShouldGenerateAndSave() {
        when(knowledgeEntryMapper.selectById(1L)).thenReturn(entry);
        when(embeddingClient.embed(entry.getContent())).thenReturn(new float[]{0.1f, 0.2f, 0.3f});
        when(embeddingService.serializeEmbedding(any())).thenReturn("serialized");

        Map<String, Object> debug = service.syncEmbedding(1L, 100L);

        assertEquals("SUCCESS", debug.get("status"));
        assertEquals(3, debug.get("embeddingDim"));
        assertEquals(entry.getContent().length(), debug.get("contentLength"));
        verify(knowledgeEntryMapper).updateById(entry);
        assertEquals("serialized", entry.getEmbedding());
    }

    @Test
    @DisplayName("embed 抛异常 → FAILED 且只暴露异常类型（不含 message）")
    void embedFailureShouldNotLeakMessage() {
        when(knowledgeEntryMapper.selectById(1L)).thenReturn(entry);
        when(embeddingClient.embed(any())).thenThrow(new RuntimeException("jdbc:mysql://secret-db/connection details"));

        Map<String, Object> debug = service.syncEmbedding(1L, 100L);

        assertEquals("FAILED", debug.get("status"));
        assertEquals("RuntimeException", debug.get("errorType"));
        assertNull(debug.get("error"), "不得暴露异常 message");
        verify(knowledgeEntryMapper, never()).updateById(any());
    }

    @Test
    @DisplayName("语义缓存 lookup 抛异常 → fail-open 按未命中处理，问答主链路照常")
    void lookupExceptionShouldFailOpen() {
        // Redis 挂 / embedding API 超时 → 缓存异常不能拖死问答主链路（与限流/幂等同策略）
        when(semanticCacheService.lookup(any(), any())).thenThrow(new RuntimeException("Redis 连接失败"));
        KnowledgeVO vo = new KnowledgeVO();
        vo.setTitle("Redis 缓存穿透");
        vo.setContent("布隆过滤器");
        when(hybridSearchService.hybridSearchWithRewrite("q", 100L, 5)).thenReturn(List.of(vo));
        when(knowledgeEntryMapper.selectCount(any())).thenReturn(1L);
        when(aiService.ragSearchSummary(any(), any())).thenReturn("完整回答");

        Map<String, Object> result = (Map<String, Object>) service.ragSearchWithSummary("q", 100L, 5);

        // 未当命中处理（无 cacheHit），返回全链路 AI 回答
        assertNull(result.get("cacheHit"));
        assertEquals("完整回答", result.get("aiAnswer"));
        // 回答成功仍正常写缓存
        verify(semanticCacheService).save(any(), any(), any(), any());
    }
}
