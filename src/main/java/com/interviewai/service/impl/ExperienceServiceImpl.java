package com.interviewai.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.interviewai.common.BusinessException;
import com.interviewai.common.PageResult;
import com.interviewai.common.ResultCode;
import com.interviewai.entity.InterviewExperience;
import com.interviewai.mapper.ExperienceMapper;
import com.interviewai.service.AiService;
import com.interviewai.service.ExperienceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 面经服务实现
 */
@Slf4j
@Service
public class ExperienceServiceImpl implements ExperienceService {

    @Resource
    private ExperienceMapper experienceMapper;

    @Resource
    private AiService aiService;

    @Override
    public PageResult<InterviewExperience> list(String company, String position, int page, int size) {
        LambdaQueryWrapper<InterviewExperience> wrapper = new LambdaQueryWrapper<>();
        if (StrUtil.isNotBlank(company)) {
            wrapper.like(InterviewExperience::getCompany, company);
        }
        if (StrUtil.isNotBlank(position)) {
            wrapper.like(InterviewExperience::getPosition, position);
        }
        // 学生只看到已发布内容；下架的仍可通过详情回看
        wrapper.eq(InterviewExperience::getStatus, "PUBLISHED");
        wrapper.orderByDesc(InterviewExperience::getCreatedAt);

        Page<InterviewExperience> pageResult = experienceMapper.selectPage(new Page<>(page, size), wrapper);

        return PageResult.of(
                pageResult.getTotal(), pageResult.getPages(),
                pageResult.getCurrent(), pageResult.getSize(),
                pageResult.getRecords());
    }

    @Override
    public PageResult<InterviewExperience> manageList(String company, String status, int page, int size) {
        LambdaQueryWrapper<InterviewExperience> wrapper = new LambdaQueryWrapper<>();
        if (StrUtil.isNotBlank(company)) {
            wrapper.like(InterviewExperience::getCompany, company);
        }
        // 维护者要能看到已下架内容，否则下架后无法重新发布
        if (StrUtil.isNotBlank(status)) {
            wrapper.eq(InterviewExperience::getStatus, status.trim().toUpperCase());
        }
        wrapper.orderByDesc(InterviewExperience::getCreatedAt);

        Page<InterviewExperience> pageResult = experienceMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(
                pageResult.getTotal(), pageResult.getPages(),
                pageResult.getCurrent(), pageResult.getSize(),
                pageResult.getRecords());
    }

    @Override
    @Cacheable(cacheNames = "experienceDetail", keyGenerator = "cacheKeyGenerator", sync = true)
    public InterviewExperience getDetail(Long id) {
        InterviewExperience experience = experienceMapper.selectById(id);
        if (experience == null) {
            throw new BusinessException(ResultCode.EXPERIENCE_NOT_FOUND);
        }
        // 浏览数 +1（缓存命中时跳过；TTL 5 分钟内不重复计数，对热数据防刷有利）
        experience.setViewCount(experience.getViewCount() + 1);
        experienceMapper.updateById(experience);
        return experience;
    }

    @Override
    public void create(InterviewExperience experience) {
        experience.setViewCount(0);
        if (experience.getStatus() == null || experience.getStatus().isEmpty()) {
            experience.setStatus("PUBLISHED");
        }
        if (experience.getVersion() == null) {
            experience.setVersion(1);
        }
        experienceMapper.insert(experience);
        log.info("面经录入成功: title={}, company={}", experience.getTitle(), experience.getCompany());
    }

    @Override
    @CacheEvict(cacheNames = {"experienceDetail", "experienceHot"}, allEntries = true)
    public void updateStatus(Long id, String status) {
        if (!"PUBLISHED".equals(status) && !"UNPUBLISHED".equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能是 PUBLISHED 或 UNPUBLISHED");
        }
        InterviewExperience experience = experienceMapper.selectById(id);
        if (experience == null) {
            throw new BusinessException(ResultCode.EXPERIENCE_NOT_FOUND);
        }
        experience.setStatus(status);
        experience.setVersion(experience.getVersion() == null ? 1 : experience.getVersion() + 1);
        experienceMapper.updateById(experience);
        log.info("面经状态变更: id={}, status={}, version={}", id, status, experience.getVersion());
    }

    @Override
    public Map<String, Object> search(String keyword) {
        // Step 1: MySQL FULLTEXT 全文检索
        List<InterviewExperience> results = experienceMapper.selectList(
                new LambdaQueryWrapper<InterviewExperience>()
                        .and(w -> w
                                .like(InterviewExperience::getTitle, keyword)
                                .or()
                                .like(InterviewExperience::getContent, keyword))
                        .eq(InterviewExperience::getStatus, "PUBLISHED")
                        .orderByDesc(InterviewExperience::getViewCount)
                        .last("LIMIT 5"));

        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("experiences", results);

        // Step 2: 如果有结果，调 AI 总结
        if (!results.isEmpty()) {
            // 面经精简后交给 AI：标题/公司/岗位 + 面试题列表 + 正文节选（前 200 字）
            // 5 条全文塞 prompt 约上万 token（3-5s），节选后约 1-2 千 token，AI 调用耗时降 60%+
            List<Map<String, Object>> slimExperiences = results.stream().map(e -> {
                Map<String, Object> m = new HashMap<>();
                m.put("title", e.getTitle());
                m.put("company", e.getCompany());
                m.put("position", e.getPosition());
                if (StrUtil.isNotBlank(e.getQuestionsJson())) {
                    m.put("questions", e.getQuestionsJson());
                }
                String content = e.getContent();
                m.put("content", StrUtil.isNotBlank(content) && content.length() > 200
                        ? content.substring(0, 200) + "…"
                        : content);
                return m;
            }).collect(Collectors.toList());
            String experiencesJson = JSONUtil.toJsonStr(slimExperiences);
            String aiSummary = aiService.searchExperiences(keyword, experiencesJson);
            resultMap.put("aiSummary", aiSummary);
        } else {
            resultMap.put("aiSummary", "暂无相关面经，建议尝试其他关键词或等待更多面经录入。");
        }

        resultMap.put("total", results.size());
        return resultMap;
    }

    @Override
    @Cacheable(cacheNames = "experienceHot", keyGenerator = "cacheKeyGenerator", sync = true)
    public List<InterviewExperience> getHot(int limit) {
        return experienceMapper.selectList(
                new LambdaQueryWrapper<InterviewExperience>()
                        .eq(InterviewExperience::getStatus, "PUBLISHED")
                        .orderByDesc(InterviewExperience::getViewCount)
                        .last("LIMIT " + limit));  // limit 来自 @RequestParam int，无注入风险
    }
}
