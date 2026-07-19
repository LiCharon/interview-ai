package com.interviewai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interviewai.entity.KnowledgeEntry;
import org.apache.ibatis.annotations.Mapper;

/**
 * 知识库笔记 Mapper
 */
@Mapper
public interface KnowledgeEntryMapper extends BaseMapper<KnowledgeEntry> {
}
