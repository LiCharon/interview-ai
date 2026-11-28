package com.interviewai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.entity.JobPosition;
import com.interviewai.mapper.JobPositionMapper;
import com.interviewai.mapper.QuestionBankMapper;
import com.interviewai.service.CatalogService;
import com.interviewai.vo.QuestionBankItemVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;

/**
 * 岗位与题库只读服务实现
 */
@Slf4j
@Service
public class CatalogServiceImpl implements CatalogService {

    @Resource
    private JobPositionMapper jobPositionMapper;

    @Resource
    private QuestionBankMapper questionBankMapper;

    @Override
    public List<JobPosition> listPositions() {
        return jobPositionMapper.selectList(
                new LambdaQueryWrapper<JobPosition>()
                        .eq(JobPosition::getIsEnabled, 1)
                        .orderByAsc(JobPosition::getSortNo));
    }

    @Override
    public List<QuestionBankItemVO> listPublishedQuestions(String positionCode, String questionType, int limit) {
        requireEnabledPosition(positionCode);
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return questionBankMapper.selectPublishedByPosition(positionCode, questionType, safeLimit);
    }

    @Override
    public JobPosition requireEnabledPosition(String positionCode) {
        if (positionCode == null || positionCode.trim().isEmpty()) {
            throw new BusinessException(ResultCode.POSITION_NOT_SUPPORTED);
        }
        JobPosition position = jobPositionMapper.selectById(positionCode.trim());
        if (position == null) {
            throw new BusinessException(ResultCode.POSITION_NOT_SUPPORTED);
        }
        if (position.getIsEnabled() == null || position.getIsEnabled() != 1) {
            throw new BusinessException(ResultCode.POSITION_DISABLED);
        }
        return position;
    }
}
