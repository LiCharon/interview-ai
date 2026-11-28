package com.interviewai.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.interviewai.common.PageResult;
import com.interviewai.entity.InterviewExperience;
import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.mapper.ExperienceMapper;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.service.impl.ExperienceServiceImpl;
import com.interviewai.service.impl.KnowledgeServiceImpl;
import com.interviewai.vo.KnowledgeVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 维护者视角的公共内容列表测试。
 * 学生列表只查 PUBLISHED，维护者必须能翻出已下架内容，否则无法重新发布。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("公共资料维护")
class PublicContentManageTest {

    @Mock
    private ExperienceMapper experienceMapper;

    @InjectMocks
    private ExperienceServiceImpl experienceService;

    @Mock
    private KnowledgeEntryMapper knowledgeEntryMapper;

    @Mock
    private AiService aiService;

    @Mock
    private EmbeddingService embeddingService;

    @Mock
    private HybridSearchService hybridSearchService;

    @Mock
    private com.interviewai.utils.EmbeddingClient embeddingClient;

    @Mock
    private SemanticCacheService semanticCacheService;

    @Mock
    private com.interviewai.utils.Bm25Index bm25Index;

    @InjectMocks
    private KnowledgeServiceImpl knowledgeService;

    @BeforeAll
    static void initMybatisPlusTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                InterviewExperience.class);
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                KnowledgeEntry.class);
    }

    @Test
    @DisplayName("面经维护列表：不过滤状态，已下架内容仍能查出")
    void experienceManageListIncludesUnpublished() {
        InterviewExperience row = new InterviewExperience();
        row.setId(9L);
        row.setTitle("已下架面经");
        row.setStatus("UNPUBLISHED");

        when(experienceMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> {
            Page<InterviewExperience> page = invocation.getArgument(0);
            page.setRecords(List.of(row));
            page.setTotal(1);
            return page;
        });

        PageResult<InterviewExperience> result = experienceService.manageList("", "", 1, 10);

        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getRecords().get(0).getStatus()).isEqualTo("UNPUBLISHED");
        assertThat(result.getTotal()).isEqualTo(1);

        @SuppressWarnings("rawtypes")
        ArgumentCaptor<Wrapper> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(experienceMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).doesNotContain("status =");
    }

    @Test
    @DisplayName("面经维护列表：传状态时按状态过滤")
    void experienceManageListAppliesStatusFilter() {
        when(experienceMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> {
            Page<InterviewExperience> page = invocation.getArgument(0);
            page.setRecords(List.of());
            return page;
        });

        experienceService.manageList("字节", "unpublished", 1, 10);

        @SuppressWarnings("rawtypes")
        ArgumentCaptor<Wrapper> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(experienceMapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("company LIKE").contains("status =");
    }

    @Test
    @DisplayName("公共笔记维护列表：含学生待发布和已下架，VO 带状态供前端渲染")
    void knowledgeManageListIncludesDraftAndUnpublished() {
        KnowledgeEntry pending = new KnowledgeEntry();
        pending.setId(3L);
        pending.setTitle("待发布笔记");
        pending.setIsPublic(1);
        pending.setStatus("DRAFT");
        pending.setCategory("INTERVIEW_NOTE");

        when(knowledgeEntryMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> {
            Page<KnowledgeEntry> page = invocation.getArgument(0);
            page.setRecords(List.of(pending));
            page.setTotal(1);
            return page;
        });

        PageResult<KnowledgeVO> result = knowledgeService.managePublicList("", 1, 10);

        assertThat(result.getRecords()).hasSize(1);
        KnowledgeVO vo = result.getRecords().get(0);
        assertThat(vo.getStatus()).isEqualTo("DRAFT");
        assertThat(vo.getIsPublic()).isEqualTo(1);

        @SuppressWarnings("rawtypes")
        ArgumentCaptor<Wrapper> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(knowledgeEntryMapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("is_public =").contains("status IN");
    }

    @Test
    @DisplayName("公共笔记发布：状态、公开标记与版本同步更新")
    void publishNoteUpdatesStatusAndVersion() {
        KnowledgeEntry entry = new KnowledgeEntry();
        entry.setId(5L);
        entry.setStatus("UNPUBLISHED");
        entry.setIsPublic(0);
        entry.setVersion(2);
        when(knowledgeEntryMapper.selectById(5L)).thenReturn(entry);

        knowledgeService.updatePublishStatus(5L, "PUBLISHED", 7L);

        ArgumentCaptor<KnowledgeEntry> captor = ArgumentCaptor.forClass(KnowledgeEntry.class);
        verify(knowledgeEntryMapper).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("PUBLISHED");
        assertThat(captor.getValue().getIsPublic()).isEqualTo(1);
        assertThat(captor.getValue().getVersion()).isEqualTo(3);
        assertThat(captor.getValue().getCreatedBy()).isEqualTo(7L);
    }
}
