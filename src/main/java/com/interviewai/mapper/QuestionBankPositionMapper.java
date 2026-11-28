package com.interviewai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interviewai.entity.QuestionBankPosition;
import org.apache.ibatis.annotations.Mapper;

/**
 * 题目-岗位关联 Mapper
 */
@Mapper
public interface QuestionBankPositionMapper extends BaseMapper<QuestionBankPosition> {
}
