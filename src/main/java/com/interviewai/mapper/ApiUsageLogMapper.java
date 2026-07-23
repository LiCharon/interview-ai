package com.interviewai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interviewai.entity.ApiUsageLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ApiUsageLogMapper extends BaseMapper<ApiUsageLog> {
}
