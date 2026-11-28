package com.interviewai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interviewai.entity.JobPosition;
import org.apache.ibatis.annotations.Mapper;

/**
 * 岗位字典 Mapper
 */
@Mapper
public interface JobPositionMapper extends BaseMapper<JobPosition> {
}
