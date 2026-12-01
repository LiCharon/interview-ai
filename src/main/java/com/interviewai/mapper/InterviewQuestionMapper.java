package com.interviewai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interviewai.entity.InterviewQuestion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 面试题目 Mapper
 */
@Mapper
public interface InterviewQuestionMapper extends BaseMapper<InterviewQuestion> {
    @Select("SELECT DISTINCT q.record_id FROM interview_question q "
            + "JOIN interview_record r ON r.id = q.record_id "
            + "WHERE r.user_id = #{userId} AND r.status = 'COMPLETED' AND r.position_code IS NOT NULL "
            + "AND q.score IS NOT NULL AND q.user_answer IS NOT NULL")
    List<Long> selectScoredInterviewIds(@Param("userId") Long userId);
}
