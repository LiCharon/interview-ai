package com.interviewai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interviewai.entity.InterviewExperience;
import org.apache.ibatis.annotations.Mapper;

/**
 * 面经 Mapper
 */
@Mapper
public interface ExperienceMapper extends BaseMapper<InterviewExperience> {
}
