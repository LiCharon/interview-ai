package com.interviewai.service.impl;

import com.interviewai.entity.InterviewRecord;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardGrowthTest {
    @Mock
    private InterviewRecordMapper recordMapper;
    @Mock
    private InterviewQuestionMapper questionMapper;
    @InjectMocks
    private DashboardServiceImpl dashboardService;

    @Test
    @SuppressWarnings("unchecked")
    void growthKeepsOnlyNewestTenScoredFinishesFromTheSamePositionModeAndDifficulty() {
        List<InterviewRecord> records = LongStream.rangeClosed(1, 11)
                .mapToObj(id -> interview(id, "JAVA_BACKEND", "PIPELINE", "MEDIUM"))
                .collect(Collectors.toCollection(ArrayList::new));
        records.add(interview(12, "JAVA_BACKEND", "AGENT", "MEDIUM"));
        records.add(interview(13, "JAVA_BACKEND", "PIPELINE", "HARD"));
        records.add(interview(14, "WEB_FRONTEND", "PIPELINE", "MEDIUM"));
        records.add(interview(15, null, "PIPELINE", "MEDIUM"));
        records.add(interview(16, "JAVA_BACKEND", "PIPELINE", "MEDIUM")); // 无评分回答
        InterviewRecord unfinished = interview(17, "JAVA_BACKEND", "PIPELINE", "MEDIUM");
        unfinished.setStatus("IN_PROGRESS");
        records.add(unfinished);
        when(recordMapper.selectList(any())).thenReturn(records);
        when(questionMapper.selectScoredInterviewIds(7L)).thenReturn(LongStream.rangeClosed(1, 17)
                .filter(id -> id != 16).boxed().collect(Collectors.toList()));

        List<Map<String, Object>> groups = (List<Map<String, Object>>) dashboardService
                .getDashboard(7L).get("positionGrowth");
        assertThat(groups).hasSize(4);
        Map<String, Object> mediumPipeline = groups.stream()
                .filter(group -> "JAVA_BACKEND".equals(group.get("positionCode")))
                .filter(group -> "PIPELINE".equals(group.get("mode")))
                .filter(group -> "MEDIUM".equals(group.get("difficulty")))
                .findFirst().orElseThrow();
        assertThat(mediumPipeline.get("sampleCount")).isEqualTo(11);
        assertThat((List<Map<String, Object>>) mediumPipeline.get("points"))
                .extracting(point -> point.get("recordId")).containsExactly(2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L);
    }

    private InterviewRecord interview(long id, String code, String mode, String difficulty) {
        InterviewRecord record = new InterviewRecord();
        record.setId(id);
        record.setPosition("岗位 " + code);
        record.setPositionCode(code);
        record.setMode(mode);
        record.setDifficulty(difficulty);
        record.setStatus("COMPLETED");
        record.setAvgScore(BigDecimal.valueOf(id));
        record.setFinishedAt(LocalDateTime.of(2026, 11, 1, 9, 0).plusDays(id));
        return record;
    }
}
