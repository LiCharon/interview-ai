package com.interviewai.service;

import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.entity.InterviewExperience;
import com.interviewai.mapper.ExperienceMapper;
import com.interviewai.service.impl.ExperienceServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ExperienceService 单元测试 — 面经知识库核心行为
 * <p>
 * 面经是公开数据源。浏览数错误影响热门排序的公平性，
 * 搜索失败影响用户发现相关面经的能力。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ExperienceService")
class ExperienceServiceTest {

    @Mock
    private ExperienceMapper experienceMapper;

    @Mock
    private AiService aiService;

    @InjectMocks
    private ExperienceServiceImpl experienceService;

    // ==================== 详情 ====================

    @Nested
    @DisplayName("getDetail — 面经详情与浏览数")
    class GetDetail {

        @Test
        @DisplayName("不存在的面经→拒绝：ID 不存在时返回 null 导致 viewCount++ 触发 NPE，"
                + "应提前抛出异常给出明确错误码而非 500")
        void throwsExceptionOnNonExistentId() {
            when(experienceMapper.selectById(999L)).thenReturn(null);

            assertThatThrownBy(() -> experienceService.getDetail(999L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining(ResultCode.EXPERIENCE_NOT_FOUND.getMessage());
        }

        @Test
        @DisplayName("浏览数精确 +1：每次查看 viewCount 递增 1，如果 +1 丢失或重复 +1，"
                + "热门排序将被人为操控或排序失效")
        void incrementsViewCountByExactlyOne() {
            InterviewExperience exp = new InterviewExperience();
            exp.setId(1L);
            exp.setTitle("字节面经");
            exp.setViewCount(10);

            when(experienceMapper.selectById(1L)).thenReturn(exp);

            experienceService.getDetail(1L);

            ArgumentCaptor<InterviewExperience> captor =
                    ArgumentCaptor.forClass(InterviewExperience.class);
            verify(experienceMapper).updateById(captor.capture());
            assertThat(captor.getValue().getViewCount()).isEqualTo(11);
        }
    }

    // ==================== 录入 ====================

    @Nested
    @DisplayName("create — 面经录入")
    class Create {

        @Test
        @DisplayName("新面经浏览数初始化为 0：create 应强制 viewCount=0，"
                + "如果调用方传入非零值，会导致刷排行")
        void forcesViewCountToZero() {
            InterviewExperience exp = new InterviewExperience();
            exp.setTitle("测试面经");
            exp.setViewCount(999); // 调用方尝试刷数据

            experienceService.create(exp);

            ArgumentCaptor<InterviewExperience> captor =
                    ArgumentCaptor.forClass(InterviewExperience.class);
            verify(experienceMapper).insert(captor.capture());
            assertThat(captor.getValue().getViewCount()).isEqualTo(0);
        }
    }

    // ==================== 搜索 ====================

    @Nested
    @DisplayName("search — RAG 智能搜索")
    class Search {

        @Test
        @DisplayName("有结果时调用 AI 总结：搜索命中面经后必须调 AI 生成总结，"
                + "如果只返回原始面经列表，用户需要逐篇阅读，失去了 RAG 的价值")
        void callsAiWhenResultsFound() {
            InterviewExperience exp = new InterviewExperience();
            exp.setTitle("Java 面经");
            when(experienceMapper.selectList(any()))
                    .thenReturn(List.of(exp));
            when(aiService.searchExperiences(eq("Java"), anyString()))
                    .thenReturn("AI 总结：字节面试高频题...");

            Map<String, Object> result = experienceService.search("Java");

            verify(aiService).searchExperiences(eq("Java"), anyString());
            assertThat(result.get("experiences")).isNotNull();
            assertThat(result.get("aiSummary")).isEqualTo("AI 总结：字节面试高频题...");
        }

        @Test
        @DisplayName("无结果时不调 AI 返回提示：搜索无匹配时不应调 AI（浪费 API 额度），"
                + "应返回兜底提示让用户知道没有结果")
        void returnsFallbackMessageWhenNoResults() {
            when(experienceMapper.selectList(any())).thenReturn(List.of());

            Map<String, Object> result = experienceService.search("不存在的关键词");

            verifyNoInteractions(aiService);
            assertThat(result.get("aiSummary").toString()).contains("暂无相关面经");
            assertThat(result.get("total")).isEqualTo(0);
        }
    }
}
