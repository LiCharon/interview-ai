package com.interviewai.service;

import com.interviewai.common.PageResult;
import com.interviewai.entity.InterviewExperience;

import java.util.List;
import java.util.Map;

/**
 * 面经服务接口
 */
public interface ExperienceService {

    /**
     * 分页查询面经列表（可按公司/岗位筛选）
     */
    PageResult<InterviewExperience> list(String company, String position, int page, int size);

    /**
     * 面经详情（浏览数 +1）
     */
    InterviewExperience getDetail(Long id);

    /**
     * 录入面经
     */
    void create(InterviewExperience experience);

    /**
     * RAG 智能搜索 — 全文检索 + AI 总结
     */
    Map<String, Object> search(String keyword);

    /**
     * 热门面经 Top N
     */
    List<InterviewExperience> getHot(int limit);
}
