package com.interviewai.dto.response;

import com.interviewai.vo.KnowledgeVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 薄弱知识点分析结果
 */
@Data
@Builder
@Schema(description = "薄弱知识点分析")
public class WeakTopicResponse {

    @Schema(description = "薄弱知识点名称")
    private String topic;

    @Schema(description = "薄弱程度: HIGH/MEDIUM/LOW")
    private String weaknessLevel;

    @Schema(description = "AI 改进建议")
    private String suggestion;

    @Schema(description = "知识库中匹配到的相关笔记数")
    private Integer matchedNoteCount;

    @Schema(description = "知识库中匹配到的相关笔记")
    private List<KnowledgeVO> matchedNotes;
}
