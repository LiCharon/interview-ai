package com.interviewai.service;

import com.interviewai.common.PageResult;
import com.interviewai.dto.request.CreateKnowledgeRequest;
import com.interviewai.dto.request.UpdateKnowledgeRequest;
import com.interviewai.vo.KnowledgeVO;

import java.util.List;
import java.util.Map;

/**
 * 知识库笔记服务接口
 */
public interface KnowledgeService {

    /** 分页查询当前用户的笔记列表 */
    PageResult<KnowledgeVO> list(Long userId, String category, String keyword, int page, int size);

    /** 笔记详情 */
    KnowledgeVO getDetail(Long id, Long userId);

    /** 创建笔记 */
    KnowledgeVO create(CreateKnowledgeRequest request, Long userId);

    /** 更新笔记 */
    KnowledgeVO update(UpdateKnowledgeRequest request, Long userId);

    /** 删除笔记 */
    void delete(Long id, Long userId);

    /** RAG 语义搜索（Phase 2） */
    List<KnowledgeVO> ragSearch(String keyword, Long userId, int topK);

    /** 切换公开/私有状态 */
    void togglePublic(Long id, Long userId);

    /**
     * 发布 / 下架公共笔记（资料维护者）。
     * 下架只改状态，个人数据与历史引用不受影响。
     */
    void updatePublishStatus(Long id, String status, Long operatorId);

    /** RAG 语义搜索 + AI 总结 */
    Object ragSearchWithSummary(String keyword, Long userId, int topK);

    /** 发现与指定笔记关联的其他笔记 */
    List<KnowledgeVO> getRelated(Long id, Long userId);

    /** 手动触发 AI 富化（打标签 + 写摘要） */
    KnowledgeVO enrich(Long id, Long userId);

    /** 公开笔记列表（免登录） */
    PageResult<KnowledgeVO> getPublicList(int page, int size);

    /** 维护者视角的公共笔记列表：含已下架与学生提交待发布的内容 */
    PageResult<KnowledgeVO> managePublicList(String status, int page, int size);

    /** 公开笔记详情（免登录） */
    KnowledgeVO getPublicDetail(Long id);

    /** 修复缺失的 embedding（对所有笔记） */
    int repairEmbeddings(Long userId);

    /** 同步生成单条笔记的 embedding 并返回调试信息（仅 dev 调试接口用） */
    Map<String, Object> syncEmbedding(Long id, Long userId);
}
