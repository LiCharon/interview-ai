package com.interviewai.service;

import com.interviewai.entity.JobPosition;
import com.interviewai.vo.QuestionBankItemVO;

import java.util.List;

/**
 * 岗位与题库只读服务 — 学生侧浏览用，写操作留给资料维护者入口（后续阶段）。
 */
public interface CatalogService {

    /** 启用中的岗位，按展示顺序返回 */
    List<JobPosition> listPositions();

    /** 按岗位查询已发布题目 */
    List<QuestionBankItemVO> listPublishedQuestions(String positionCode, String questionType, int limit);

    /**
     * 校验岗位可用：不存在 → 7002，停用 → 7005。
     * 创建面试与题库查询共用这一处判断。
     */
    JobPosition requireEnabledPosition(String positionCode);
}
