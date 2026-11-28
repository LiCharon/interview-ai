package com.interviewai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.dto.request.QuestionBankSaveRequest;
import com.interviewai.entity.JobPosition;
import com.interviewai.entity.QuestionBank;
import com.interviewai.entity.QuestionBankPosition;
import com.interviewai.mapper.JobPositionMapper;
import com.interviewai.mapper.QuestionBankMapper;
import com.interviewai.mapper.QuestionBankPositionMapper;
import com.interviewai.service.QuestionBankService;
import com.interviewai.vo.QuestionBankDetailVO;
import com.interviewai.vo.QuestionBankItemVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 题库维护服务实现。
 * 题目本体与岗位差异化设置分两张表，保存时整组替换岗位设置，避免残留旧关联。
 */
@Slf4j
@Service
public class QuestionBankServiceImpl implements QuestionBankService {

    private static final Set<String> ALLOWED_TYPES = new HashSet<>(Arrays.asList(
            "TECH_BASIC", "PROJECT", "SCENARIO", "BEHAVIOR", "RESUME_DEEP_DIVE", "JD_GAP"));

    private static final Set<String> ALLOWED_STATUS = new HashSet<>(Arrays.asList(
            "DRAFT", "PUBLISHED", "UNPUBLISHED"));

    @Resource
    private QuestionBankMapper questionBankMapper;

    @Resource
    private QuestionBankPositionMapper questionBankPositionMapper;

    @Resource
    private JobPositionMapper jobPositionMapper;

    @Override
    public List<QuestionBankItemVO> listForManage(String positionCode, String questionType, int limit) {
        if (positionCode == null || positionCode.trim().isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择岗位后再查询题库");
        }
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return questionBankMapper.selectByPositionForManage(
                positionCode.trim(), questionType, safeLimit);
    }

    @Override
    public QuestionBankDetailVO getDetail(Long id) {
        QuestionBank bank = questionBankMapper.selectById(id);
        if (bank == null) {
            throw new BusinessException(ResultCode.QUESTION_NOT_FOUND);
        }
        List<QuestionBankPosition> rows = questionBankPositionMapper.selectList(
                new LambdaQueryWrapper<QuestionBankPosition>()
                        .eq(QuestionBankPosition::getBankId, id)
                        .orderByAsc(QuestionBankPosition::getPriority));

        QuestionBankDetailVO vo = new QuestionBankDetailVO();
        vo.setId(bank.getId());
        vo.setQuestion(bank.getQuestion());
        vo.setQuestionType(bank.getQuestionType());
        vo.setKnowledgePoint(bank.getKnowledgePoint());
        vo.setDifficulty(bank.getDifficulty());
        vo.setSource(bank.getSource());
        vo.setSourceRef(bank.getSourceRef());
        vo.setReferenceMaterial(bank.getReferenceMaterial());
        vo.setStatus(bank.getStatus());
        vo.setVersion(bank.getVersion());
        vo.setPositions(rows.stream().map(row -> {
            QuestionBankDetailVO.PositionSettingVO p = new QuestionBankDetailVO.PositionSettingVO();
            p.setPositionCode(row.getPositionCode());
            p.setPriority(row.getPriority());
            p.setFollowUpDirection(row.getFollowUpDirection());
            p.setScoringPoints(row.getScoringPoints());
            return p;
        }).collect(java.util.stream.Collectors.toList()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(QuestionBankSaveRequest request, Long operatorId) {
        validate(request);

        QuestionBank bank = new QuestionBank();
        fillBank(bank, request);
        bank.setStatus(normalizeStatus(request.getStatus()));
        bank.setVersion(1);
        bank.setCreatedBy(operatorId);
        questionBankMapper.insert(bank);

        savePositions(bank.getId(), request.getPositions());
        log.info("题库新增: id={}, type={}, status={}, positions={}, operator={}",
                bank.getId(), bank.getQuestionType(), bank.getStatus(),
                request.getPositions().size(), operatorId);
        return bank.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, QuestionBankSaveRequest request, Long operatorId) {
        // 先判存在再校验入参：不存在的题目应返回 2004，而不是被参数错误掩盖
        QuestionBank bank = questionBankMapper.selectById(id);
        if (bank == null) {
            throw new BusinessException(ResultCode.QUESTION_NOT_FOUND);
        }
        validate(request);

        fillBank(bank, request);
        if (request.getStatus() != null && !request.getStatus().isEmpty()) {
            bank.setStatus(normalizeStatus(request.getStatus()));
        }
        bank.setVersion(bank.getVersion() == null ? 2 : bank.getVersion() + 1);
        questionBankMapper.updateById(bank);

        // 岗位设置整组替换：先清空再写，避免旧岗位残留
        questionBankPositionMapper.delete(
                new LambdaQueryWrapper<QuestionBankPosition>()
                        .eq(QuestionBankPosition::getBankId, id));
        savePositions(id, request.getPositions());

        log.info("题库修改: id={}, version={}, operator={}", id, bank.getVersion(), operatorId);
    }

    @Override
    public void updateStatus(Long id, String status, Long operatorId) {
        String normalized = normalizeStatus(status);
        QuestionBank bank = questionBankMapper.selectById(id);
        if (bank == null) {
            throw new BusinessException(ResultCode.QUESTION_NOT_FOUND);
        }
        bank.setStatus(normalized);
        bank.setVersion(bank.getVersion() == null ? 2 : bank.getVersion() + 1);
        questionBankMapper.updateById(bank);
        log.info("题库状态变更: id={}, status={}, operator={}", id, normalized, operatorId);
    }

    // ==================== 内部方法 ====================

    private void fillBank(QuestionBank bank, QuestionBankSaveRequest request) {
        bank.setQuestion(request.getQuestion().trim());
        bank.setQuestionType(request.getQuestionType().trim().toUpperCase());
        bank.setKnowledgePoint(trimToNull(request.getKnowledgePoint()));
        bank.setDifficulty(isBlank(request.getDifficulty()) ? "MEDIUM" : request.getDifficulty().trim().toUpperCase());
        bank.setSource(isBlank(request.getSource()) ? "PUBLIC_MATERIAL" : request.getSource().trim().toUpperCase());
        bank.setSourceRef(trimToNull(request.getSourceRef()));
        bank.setReferenceMaterial(trimToNull(request.getReferenceMaterial()));
    }

    private void savePositions(Long bankId, List<QuestionBankSaveRequest.PositionSetting> positions) {
        for (QuestionBankSaveRequest.PositionSetting setting : positions) {
            QuestionBankPosition row = new QuestionBankPosition();
            row.setBankId(bankId);
            row.setPositionCode(setting.getPositionCode().trim().toUpperCase());
            int priority = setting.getPriority() == null ? 3 : setting.getPriority();
            row.setPriority(Math.max(1, Math.min(priority, 3)));
            row.setFollowUpDirection(trimToNull(setting.getFollowUpDirection()));
            row.setScoringPoints(trimToNull(setting.getScoringPoints()));
            questionBankPositionMapper.insert(row);
        }
    }

    private void validate(QuestionBankSaveRequest request) {
        String type = request.getQuestionType() == null ? "" : request.getQuestionType().trim().toUpperCase();
        if (!ALLOWED_TYPES.contains(type)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "题型不合法：" + request.getQuestionType());
        }
        normalizeStatus(request.getStatus());

        List<QuestionBankSaveRequest.PositionSetting> positions = request.getPositions();
        if (positions == null || positions.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "至少选择一个适用岗位");
        }

        Set<String> seen = new HashSet<>();
        for (QuestionBankSaveRequest.PositionSetting setting : positions) {
            String code = setting.getPositionCode() == null ? "" : setting.getPositionCode().trim().toUpperCase();
            if (code.isEmpty()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "岗位编码不能为空");
            }
            if (!seen.add(code)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "岗位重复：" + code);
            }
            JobPosition position = jobPositionMapper.selectById(code);
            if (position == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "岗位不存在：" + code);
            }
        }
    }

    private String normalizeStatus(String status) {
        if (status == null || status.trim().isEmpty()) {
            return "DRAFT";
        }
        String normalized = status.trim().toUpperCase();
        if (!ALLOWED_STATUS.contains(normalized)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态不合法：" + status);
        }
        return normalized;
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private String trimToNull(String s) {
        return isBlank(s) ? null : s.trim();
    }
}
