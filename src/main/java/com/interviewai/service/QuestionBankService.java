package com.interviewai.service;

import com.interviewai.dto.request.QuestionBankSaveRequest;
import com.interviewai.vo.QuestionBankDetailVO;
import com.interviewai.vo.QuestionBankItemVO;

import java.util.List;

/**
 * 题库维护服务 — 仅资料维护者调用，写操作在 Controller 层做角色校验。
 */
public interface QuestionBankService {

    /** 维护者视角的题库列表，含草稿与已下架 */
    List<QuestionBankItemVO> listForManage(String positionCode, String questionType, int limit);

    /** 编辑回填用的题目详情，含全部岗位设置 */
    QuestionBankDetailVO getDetail(Long id);

    /** 新增题目及其岗位设置，返回题库ID */
    Long create(QuestionBankSaveRequest request, Long operatorId);

    /** 修改题目；版本号自增，历史报告不受影响 */
    void update(Long id, QuestionBankSaveRequest request, Long operatorId);

    /** 发布 / 下架；下架只改状态，不出现在学生端列表 */
    void updateStatus(Long id, String status, Long operatorId);
}
