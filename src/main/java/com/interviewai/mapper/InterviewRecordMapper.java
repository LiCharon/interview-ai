package com.interviewai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interviewai.entity.InterviewRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 面试记录 Mapper
 */
@Mapper
public interface InterviewRecordMapper extends BaseMapper<InterviewRecord> {
}
