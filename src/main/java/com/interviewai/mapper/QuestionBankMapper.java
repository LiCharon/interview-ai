package com.interviewai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interviewai.entity.QuestionBank;
import com.interviewai.vo.QuestionBankItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 公共题库 Mapper
 */
@Mapper
public interface QuestionBankMapper extends BaseMapper<QuestionBank> {

    /**
     * 按岗位查询已发布题目（学生只读）。
     * 题目与岗位的差异化信息来自 question_bank_position，未在该岗位下的题目不会返回。
     */
    @Select("<script>"
            + "SELECT q.id, q.question, q.question_type AS questionType, q.knowledge_point AS knowledgePoint, "
            + "       q.difficulty, q.source, q.source_ref AS sourceRef, "
            + "       p.priority, p.follow_up_direction AS followUpDirection, p.scoring_points AS scoringPoints "
            + "FROM question_bank q "
            + "JOIN question_bank_position p ON p.bank_id = q.id "
            + "WHERE q.status = 'PUBLISHED' AND p.position_code = #{positionCode} "
            + "<if test='questionType != null and questionType != \"\"'>"
            + "  AND q.question_type = #{questionType} "
            + "</if>"
            + "ORDER BY p.priority ASC, q.id ASC "
            + "LIMIT #{limit}"
            + "</script>")
    List<QuestionBankItemVO> selectPublishedByPosition(@Param("positionCode") String positionCode,
                                                       @Param("questionType") String questionType,
                                                       @Param("limit") int limit);

    /**
     * 维护者视角：按岗位查全部状态（含草稿与已下架）。
     */
    @Select("<script>"
            + "SELECT q.id, q.question, q.question_type AS questionType, q.knowledge_point AS knowledgePoint, "
            + "       q.difficulty, q.source, q.source_ref AS sourceRef, q.status, q.version, "
            + "       p.priority, p.follow_up_direction AS followUpDirection, p.scoring_points AS scoringPoints "
            + "FROM question_bank q "
            + "JOIN question_bank_position p ON p.bank_id = q.id "
            + "WHERE p.position_code = #{positionCode} "
            + "<if test='questionType != null and questionType != \"\"'>"
            + "  AND q.question_type = #{questionType} "
            + "</if>"
            + "ORDER BY q.id DESC "
            + "LIMIT #{limit}"
            + "</script>")
    List<QuestionBankItemVO> selectByPositionForManage(@Param("positionCode") String positionCode,
                                                       @Param("questionType") String questionType,
                                                       @Param("limit") int limit);

    /**
     * 按知识点取已发布题目的参考材料，用于评分时提供事实依据。
     */
    @Select("SELECT `reference_material` FROM `question_bank` "
            + "WHERE `status` = 'PUBLISHED' "
            + "AND (`knowledge_point` LIKE CONCAT('%', #{knowledgePoint}, '%') "
            + "     OR #{knowledgePoint} LIKE CONCAT('%', `knowledge_point`, '%')) "
            + "AND `reference_material` IS NOT NULL AND `reference_material` <> '' "
            + "ORDER BY `id` ASC LIMIT #{limit}")
    List<String> selectReferenceByKnowledgePoint(@Param("knowledgePoint") String knowledgePoint,
                                                 @Param("limit") int limit);

    /**
     * 按岗位与题型取已发布题目的参考材料（题目未带知识点时的回落）。
     */
    @Select("SELECT q.`reference_material` FROM `question_bank` q "
            + "JOIN `question_bank_position` p ON p.`bank_id` = q.`id` "
            + "WHERE q.`status` = 'PUBLISHED' AND p.`position_code` = #{positionCode} "
            + "AND q.`question_type` = #{questionType} "
            + "AND q.`reference_material` IS NOT NULL AND q.`reference_material` <> '' "
            + "ORDER BY p.`priority` ASC, q.`id` ASC LIMIT #{limit}")
    List<String> selectReferenceByPositionType(@Param("positionCode") String positionCode,
                                               @Param("questionType") String questionType,
                                               @Param("limit") int limit);

    /**
     * 按岗位取已发布题目的参考材料（不限题型，作为最后一级回落）。
     */
    @Select("SELECT q.`reference_material` FROM `question_bank` q "
            + "JOIN `question_bank_position` p ON p.`bank_id` = q.`id` "
            + "WHERE q.`status` = 'PUBLISHED' AND p.`position_code` = #{positionCode} "
            + "AND q.`reference_material` IS NOT NULL AND q.`reference_material` <> '' "
            + "ORDER BY p.`priority` ASC, q.`id` ASC LIMIT #{limit}")
    List<String> selectReferenceByPosition(@Param("positionCode") String positionCode,
                                           @Param("limit") int limit);
}
