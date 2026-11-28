package com.interviewai.service;

import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.dto.request.QuestionBankSaveRequest;
import com.interviewai.entity.JobPosition;
import com.interviewai.entity.QuestionBank;
import com.interviewai.entity.QuestionBankPosition;
import com.interviewai.mapper.JobPositionMapper;
import com.interviewai.mapper.QuestionBankMapper;
import com.interviewai.mapper.QuestionBankPositionMapper;
import com.interviewai.service.impl.QuestionBankServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 题库维护：写接口只对维护者开放，保存规则与版本控制在这里兜底。
 * 重点是「岗位必须存在」「岗位不能重复」「改版要留版本号」，否则脏数据会进公共题库。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("QuestionBankService")
class QuestionBankServiceTest {

    @Mock
    private QuestionBankMapper questionBankMapper;
    @Mock
    private QuestionBankPositionMapper questionBankPositionMapper;
    @Mock
    private JobPositionMapper jobPositionMapper;

    @InjectMocks
    private QuestionBankServiceImpl service;

    private static final Long OPERATOR_ID = 9L;

    private QuestionBankSaveRequest request() {
        QuestionBankSaveRequest req = new QuestionBankSaveRequest();
        req.setQuestion("订单接口变慢怎么排查？");
        req.setQuestionType("scenario");
        req.setKnowledgePoint("性能排查");
        req.setPositions(Arrays.asList(
                setting("JAVA_BACKEND", 1),
                setting("AI_APP", 2)));
        return req;
    }

    private QuestionBankSaveRequest.PositionSetting setting(String code, Integer priority) {
        QuestionBankSaveRequest.PositionSetting s = new QuestionBankSaveRequest.PositionSetting();
        s.setPositionCode(code);
        s.setPriority(priority);
        s.setFollowUpDirection("追问方向");
        s.setScoringPoints("[\"拆解\",\"取舍\"]");
        return s;
    }

    private void givenPositionsExist(String... codes) {
        for (String code : codes) {
            JobPosition p = new JobPosition();
            p.setCode(code);
            when(jobPositionMapper.selectById(code)).thenReturn(p);
        }
    }

    @Nested
    @DisplayName("create")
    class Create {

        @Test
        @DisplayName("合法入参：题目落库、岗位关联逐条写入、默认草稿且版本为 1")
        void createsBankAndPositions() {
            givenPositionsExist("JAVA_BACKEND", "AI_APP");
            when(questionBankMapper.insert(any(QuestionBank.class))).thenAnswer(inv -> {
                inv.getArgument(0, QuestionBank.class).setId(100L);
                return 1;
            });

            Long id = service.create(request(), OPERATOR_ID);

            assertThat(id).isEqualTo(100L);

            ArgumentCaptor<QuestionBank> captor = ArgumentCaptor.forClass(QuestionBank.class);
            verify(questionBankMapper).insert(captor.capture());
            QuestionBank saved = captor.getValue();
            assertThat(saved.getQuestionType()).isEqualTo("SCENARIO");
            assertThat(saved.getStatus()).isEqualTo("DRAFT");
            assertThat(saved.getVersion()).isEqualTo(1);
            assertThat(saved.getCreatedBy()).isEqualTo(OPERATOR_ID);

            ArgumentCaptor<QuestionBankPosition> row = ArgumentCaptor.forClass(QuestionBankPosition.class);
            verify(questionBankPositionMapper, times(2)).insert(row.capture());
            List<QuestionBankPosition> rows = row.getAllValues();
            assertThat(rows.get(0).getBankId()).isEqualTo(100L);
            assertThat(rows.get(0).getPositionCode()).isEqualTo("JAVA_BACKEND");
            assertThat(rows.get(0).getPriority()).isEqualTo(1);
            assertThat(rows.get(1).getPriority()).isEqualTo(2);
        }

        @Test
        @DisplayName("题型不在白名单：拒绝写入")
        void rejectsUnknownType() {
            QuestionBankSaveRequest req = request();
            req.setQuestionType("ESSAY");

            assertThatThrownBy(() -> service.create(req, OPERATOR_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("题型不合法");
            verify(questionBankMapper, never()).insert(any(QuestionBank.class));
        }

        @Test
        @DisplayName("岗位不存在：拒绝，避免关联到已删岗位")
        void rejectsUnknownPosition() {
            when(jobPositionMapper.selectById("JAVA_BACKEND")).thenReturn(new JobPosition());
            when(jobPositionMapper.selectById("AI_APP")).thenReturn(null);

            assertThatThrownBy(() -> service.create(request(), OPERATOR_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("岗位不存在");
            verify(questionBankMapper, never()).insert(any(QuestionBank.class));
        }

        @Test
        @DisplayName("同一岗位重复出现：拒绝，避免复合主键冲突")
        void rejectsDuplicatePosition() {
            QuestionBankSaveRequest req = request();
            req.setPositions(Arrays.asList(setting("JAVA_BACKEND", 1), setting("JAVA_BACKEND", 2)));
            when(jobPositionMapper.selectById("JAVA_BACKEND")).thenReturn(new JobPosition());

            assertThatThrownBy(() -> service.create(req, OPERATOR_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("岗位重复");
        }
    }

    @Nested
    @DisplayName("update")
    class Update {

        @Test
        @DisplayName("编辑已有题目：版本加一，岗位设置整组替换")
        void bumpsVersionAndReplacesPositions() {
            QuestionBank existing = new QuestionBank();
            existing.setId(100L);
            existing.setVersion(3);
            when(questionBankMapper.selectById(100L)).thenReturn(existing);
            givenPositionsExist("JAVA_BACKEND", "AI_APP");

            service.update(100L, request(), OPERATOR_ID);

            assertThat(existing.getVersion()).isEqualTo(4);
            verify(questionBankMapper).updateById(existing);
            verify(questionBankPositionMapper).delete(any());
            verify(questionBankPositionMapper, times(2)).insert(any(QuestionBankPosition.class));
        }

        @Test
        @DisplayName("题目不存在：返回 2004")
        void rejectsMissingBank() {
            when(questionBankMapper.selectById(999L)).thenReturn(null);

            assertThatThrownBy(() -> service.update(999L, request(), OPERATOR_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining(ResultCode.QUESTION_NOT_FOUND.getMessage());
        }
    }

    @Nested
    @DisplayName("updateStatus")
    class UpdateStatus {

        @Test
        @DisplayName("下架只改状态并加版本，不删除数据")
        void unpublishesWithoutDeleting() {
            QuestionBank existing = new QuestionBank();
            existing.setId(100L);
            existing.setVersion(1);
            when(questionBankMapper.selectById(100L)).thenReturn(existing);

            service.updateStatus(100L, "unpublished", OPERATOR_ID);

            assertThat(existing.getStatus()).isEqualTo("UNPUBLISHED");
            assertThat(existing.getVersion()).isEqualTo(2);
            verify(questionBankMapper, never()).deleteById(any(java.io.Serializable.class));
        }

        @Test
        @DisplayName("非法状态：拒绝")
        void rejectsUnknownStatus() {
            assertThatThrownBy(() -> service.updateStatus(1L, "DELETED", OPERATOR_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("状态不合法");
        }
    }
}
