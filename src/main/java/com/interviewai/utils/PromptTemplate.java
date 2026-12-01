package com.interviewai.utils;

import cn.hutool.json.JSONObject;
import com.interviewai.common.ScoreProfile;

import java.util.List;

/**
 * Prompt 模板管理 — 所有 AI 交互的提示词统一维护在这里
 */
public class PromptTemplate {

    // ==================== 出题 Prompt ====================

    /**
     * 构建出题的系统提示词
     */
    public static String buildQuestionSystemPrompt() {
        return "你是一名资深面试官，拥有丰富的各行业招聘面试经验。" +
                "你擅长根据候选人的简历和岗位JD，设计具有针对性的面试题目。" +
                "无论岗位类型（技术/产品/运营/市场/金融/设计/职能等），你都能准确把握面试要点。" +
                "你的出题风格是：先挖掘候选人简历中的项目/经历亮点进行深挖，" +
                "再检测JD中要求但候选人简历中未体现的能力缺口，" +
                "最后补充必要的专业基础题和行为面试题。" +
                "你出的每道题都应该有明确的考察目的和期望的得分点。" +
                "请严格按照要求的JSON格式返回，不要添加任何额外的解释文字。";
    }

    /**
     * 构建出题的用户提示词（兼容旧调用：不注入岗位题库）
     */
    public static String buildQuestionUserPrompt(String position, String company,
                                                  String difficulty, String jobType,
                                                  int questionCount, List<String> focusAreas,
                                                  String jdContent, String resumeContent) {
        return buildQuestionUserPrompt(position, company, difficulty, jobType,
                questionCount, focusAreas, jdContent, resumeContent, null, null);
    }

    /**
     * 构建出题的用户提示词。
     * bankDigest 为 null 时输出与改造前逐字一致；非空时注入同岗位题库参考并要求覆盖四类题。
     *
     * @param positionCode 岗位编码，非空表示走三岗模式
     * @param bankDigest   该岗位已发布题目的摘要，供改写或做变式，不要求照抄
     */
    public static String buildQuestionUserPrompt(String position, String company,
                                                  String difficulty, String jobType,
                                                  int questionCount, List<String> focusAreas,
                                                  String jdContent, String resumeContent,
                                                  String positionCode, String bankDigest) {
        return buildQuestionUserPrompt(position, company, difficulty, jobType,
                questionCount, focusAreas, jdContent, resumeContent, positionCode, bankDigest, null);
    }

    public static String buildQuestionUserPrompt(String position, String company,
                                                  String difficulty, String jobType,
                                                  int questionCount, List<String> focusAreas,
                                                  String jdContent, String resumeContent,
                                                  String positionCode, String bankDigest,
                                                  String practiceTopic) {
        StringBuilder sb = new StringBuilder();
        sb.append("请根据以下信息，生成").append(questionCount).append("道个性化面试题。\n\n");

        if (company != null && !company.isEmpty()) {
            sb.append("【目标公司】").append(company).append("\n");
        }
        sb.append("【面试岗位】").append(position).append("\n");
        sb.append("【面试难度】").append(difficulty).append("\n");
        sb.append("【面试类型】").append(jobType).append("\n");

        if (focusAreas != null && !focusAreas.isEmpty()) {
            sb.append("【侧重方向】").append(String.join("、", focusAreas)).append("\n");
        }

        if (practiceTopic != null) {
            sb.append("【专项训练主题】").append(new JSONObject().set("topic", practiceTopic)).append("\n");
        }

        sb.append("\n【岗位JD】\n").append(jdContent).append("\n\n");
        sb.append("【候选人简历】\n").append(resumeContent).append("\n\n");

        if (bankDigest != null && !bankDigest.isEmpty()) {
            sb.append("【该岗位已发布题库参考】\n").append(bankDigest).append("\n");
            sb.append("以上题目是公共题库中归属本岗位的素材，可用于改写或做变式，不要原样照抄；")
                    .append("同一知识点在不同岗位的考察深度与追问方向不同，请按本岗位要求调整。\n\n");
        }

        sb.append("【出题要求】\n");
        sb.append("1. 题目必须高度个性化，基于简历和JD的差异来设计\n");
        sb.append("2. 至少40%的题目需要深挖简历中的具体项目经历\n");
        sb.append("3. 至少1-2题检测JD要求但简历未体现的技能（JD缺口检测）\n");
        sb.append("4. 题目难度需匹配").append(difficulty).append("级别\n");
        sb.append("5. 每道题的expectedPoints需列出3-5个具体的关键得分点\n");
        sb.append("6. 每道题给出一个知识点标签（knowledgePoint），用于匹配公共题库资料\n");
        sb.append("7. 题型分布建议：RESUME_DEEP_DIVE(深挖简历) / JD_GAP(JD缺口) / TECH_BASIC(技术基础) / PROJECT(项目经验) / BEHAVIOR(行为面试)\n");
        if (positionCode != null && !positionCode.isEmpty()) {
            String coverage = questionCount >= 4 ? "必须覆盖四类题" : "从下列题型选取三种，且每题题型不同";
            sb.append("8. ").append(coverage)
                    .append("：TECH_BASIC(基础知识)、PROJECT 或 RESUME_DEEP_DIVE(项目深挖)、SCENARIO(岗位场景)、BEHAVIOR(行为)；")
                    .append("其中 SCENARIO 不少于 1 题，场景题要写明目标与约束\n");
        }
        if (practiceTopic != null) {
            sb.append("- 在维持岗位、难度和题型要求的前提下，围绕专项主题至少出 1 道明确考察该知识点的题；")
                    .append("主题与岗位无关时保持岗位要求。\n");
        }
        sb.append("\n");

        sb.append("请严格按照以下JSON格式返回，不要包含markdown代码块标记：\n");
        sb.append("[{\n");
        sb.append("  \"question\": \"题目内容（针对候选人具体情况设计）\",\n");
        sb.append("  \"type\": \"RESUME_DEEP_DIVE\",\n");
        sb.append("  \"knowledgePoint\": \"知识点名称（如：虚拟滚动、缓存一致性）\",\n");
        sb.append("  \"expectedPoints\": [\"得分点1\", \"得分点2\", \"得分点3\"]\n");
        sb.append("}]");

        return sb.toString();
    }

    // ==================== 评分 Prompt ====================

    /**
     * 构建评分的系统提示词（兼容旧调用：正确定/深度/表达三维）
     */
    public static String buildScoreSystemPrompt() {
        return buildScoreSystemPrompt(null);
    }

    /**
     * 构建评分的系统提示词。
     * profile 为 null 时输出与改造前逐字一致，保证历史口径与旧测试不变。
     */
    public static String buildScoreSystemPrompt(ScoreProfile profile) {
        if (profile == null) {
            return "你是一名严格但公正的面试官。你的任务是评估候选人对面试题的回答质量。" +
                    "你需要从正确性、深度、表达三个维度进行评分，并给出具体、有建设性的反馈。" +
                    "无论任何岗位类型，你都能准确把握该岗位的核心能力要求并据此评判。" +
                    "你的反馈应该指出优点和不足，并提供补充知识点帮助候选人提升。" +
                    "重要：你必须为每道回答都生成一个追问，考察候选人理解的深度。即使回答很好，也要追问更深层原理或实际应用的边界情况。追问应简洁有力、直击要点。永远不要让followUpQuestion为空。追问的目的是帮助候选人进一步思考，不是刁难。" +
                    "请严格按照要求的JSON格式返回，不要添加任何额外的解释文字。";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("你是一名严格但公正的面试官。你的任务是评估候选人对场景题的回答质量。")
                .append("你需要按本题指定的维度评分，并给出具体、有建设性的反馈。")
                .append("场景题允许存在多种合理方案，重点看推理是否充分、取舍是否说明、异常是否覆盖，")
                .append("不要求逐字命中参考答案。\n\n")
                .append("【评分维度】\n");
        for (ScoreProfile.Dimension dim : profile.getDimensions()) {
            sb.append("- ").append(dim.getKey()).append("(0-").append(dim.getMax()).append("分)：")
                    .append(dim.getHint()).append("\n");
        }
        sb.append("totalScore 必须等于各维度得分之和，范围 0-100。\n\n")
                .append("重要：你必须为每道回答都生成一个追问，考察候选人理解的深度。")
                .append("即使回答很好，也要追问更深层原理或实际应用的边界情况。追问应简洁有力、直击要点。")
                .append("永远不要让followUpQuestion为空。\n")
                .append("请严格按照要求的JSON格式返回，不要添加任何额外的解释文字。");
        return sb.toString();
    }

    /**
     * 构建评分的用户提示词（兼容旧调用：正确定/深度/表达三维）
     */
    public static String buildScoreUserPrompt(String question, String expectedPoints,
                                               String userAnswer) {
        return buildScoreUserPrompt(question, expectedPoints, userAnswer, null);
    }

    /**
     * 构建评分的用户提示词。
     * profile 为 null 时输出与改造前逐字一致。
     */
    public static String buildScoreUserPrompt(String question, String expectedPoints,
                                               String userAnswer, ScoreProfile profile) {
        StringBuilder sb = new StringBuilder();
        sb.append("请对候选人的回答进行评分。\n\n");
        sb.append("【面试题目】\n").append(question).append("\n\n");
        sb.append("【期望得分点】\n").append(expectedPoints).append("\n\n");
        sb.append("【候选人回答】\n").append(userAnswer).append("\n\n");

        sb.append("【评分要求】\n");
        if (profile == null) {
            sb.append("1. correctness(0-40分)：关键知识点是否准确、全面\n");
            sb.append("2. depth(0-30分)：是否深入原理、有自己的理解，而非死记硬背\n");
            sb.append("3. expression(0-30分)：逻辑是否清晰、表达是否流畅、能否让面试官理解\n");
        } else {
            int index = 1;
            for (ScoreProfile.Dimension dim : profile.getDimensions()) {
                sb.append(index++).append(". ").append(dim.getKey())
                        .append("(0-").append(dim.getMax()).append("分)：")
                        .append(dim.getHint()).append("\n");
            }
            sb.append(index++).append(". totalScore：各维度之和，范围 0-100\n");
        }
        int next = profile == null ? 4 : profile.getDimensions().size() + 2;
        sb.append(next++).append(". feedback：具体评价（优点+不足），不少于50字\n");
        sb.append(next++).append(". supplement：补充候选人未提到的关键知识点\n");
        sb.append(next).append(". followUpQuestion：必须生成一个追问（即使回答很好也要深挖原理或实际应用），绝对不能为空或null\n\n");

        sb.append("请严格按照以下JSON格式返回：\n");
        sb.append("{\n");
        sb.append("  \"totalScore\": 85,\n");
        if (profile == null) {
            sb.append("  \"correctness\": 35,\n");
            sb.append("  \"depth\": 25,\n");
            sb.append("  \"expression\": 25,\n");
        } else {
            for (ScoreProfile.Dimension dim : profile.getDimensions()) {
                sb.append("  \"").append(dim.getKey()).append("\": ")
                        .append(dim.getMax() * 8 / 10).append(",\n");
            }
        }
        sb.append("  \"feedback\": \"你的回答中...\",\n");
        sb.append("  \"supplement\": \"你未提到的关键点有...\",\n");
        sb.append("  \"followUpQuestion\": \"你提到使用了布隆过滤器，请具体说说误判率是怎么计算的？在项目中实际参数是多少？\"\n");
        sb.append("}");

        return sb.toString();
    }

    /**
     * 评分系统提示词 — 带公共资料依据。
     * 在原有评分口径后追加资料使用规则，原有方法保持不变，保证旧调用逐字一致。
     */
    public static String buildScoreSystemPromptWithReference(ScoreProfile profile) {
        return buildScoreSystemPrompt(profile) + "\n\n【参考资料使用要求】\n"
                + "1. 正确性判断以参考资料为准；候选人的回答与资料冲突时，在 feedback 中明确指出冲突点。\n"
                + "2. 资料未覆盖的部分按模型通识判断，不得编造资料中不存在的事实。\n"
                + "3. 在 referenceBasis 中写明本次判断主要依据的资料编号；没有资料依据时填「模型通识」。";
    }

    /**
     * 评分用户提示词 — 带公共资料依据。
     * referenceDigest 为空时直接复用旧方法，输出与改造前逐字一致。
     */
    public static String buildScoreUserPromptWithReference(String question, String expectedPoints,
                                                            String userAnswer, ScoreProfile profile,
                                                            String referenceDigest) {
        if (referenceDigest == null || referenceDigest.trim().isEmpty()) {
            return buildScoreUserPrompt(question, expectedPoints, userAnswer, profile);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("请对候选人的回答进行评分。\n\n");
        sb.append("【面试题目】\n").append(question).append("\n\n");
        sb.append("【期望得分点】\n").append(expectedPoints).append("\n\n");
        sb.append("【参考资料（来自公共题库，判断正确性时以此为准）】\n")
                .append(referenceDigest.trim()).append("\n\n");
        sb.append("【候选人回答】\n").append(userAnswer).append("\n\n");

        sb.append("【评分要求】\n");
        int index = 1;
        if (profile == null) {
            sb.append(index++).append(". correctness(0-40分)：关键知识点是否准确、全面\n");
            sb.append(index++).append(". depth(0-30分)：是否深入原理、有自己的理解，而非死记硬背\n");
            sb.append(index++).append(". expression(0-30分)：逻辑是否清晰、表达是否流畅、能否让面试官理解\n");
        } else {
            for (ScoreProfile.Dimension dim : profile.getDimensions()) {
                sb.append(index++).append(". ").append(dim.getKey())
                        .append("(0-").append(dim.getMax()).append("分)：")
                        .append(dim.getHint()).append("\n");
            }
            sb.append(index++).append(". totalScore：各维度之和，范围 0-100\n");
        }
        sb.append(index++).append(". feedback：具体评价（优点+不足），不少于50字；与参考资料冲突时必须指出\n");
        sb.append(index++).append(". supplement：补充候选人未提到的关键知识点\n");
        sb.append(index++).append(". referenceBasis：本次判断主要依据的资料编号（如「资料1」）；无资料依据时填「模型通识」\n");
        sb.append(index).append(". followUpQuestion：必须生成一个追问（即使回答很好也要深挖原理或实际应用），绝对不能为空或null\n\n");

        sb.append("请严格按照以下JSON格式返回：\n");
        sb.append("{\n");
        sb.append("  \"totalScore\": 85,\n");
        if (profile == null) {
            sb.append("  \"correctness\": 35,\n");
            sb.append("  \"depth\": 25,\n");
            sb.append("  \"expression\": 25,\n");
        } else {
            for (ScoreProfile.Dimension dim : profile.getDimensions()) {
                sb.append("  \"").append(dim.getKey()).append("\": ")
                        .append(dim.getMax() * 8 / 10).append(",\n");
            }
        }
        sb.append("  \"feedback\": \"你的回答中...\",\n");
        sb.append("  \"supplement\": \"你未提到的关键点有...\",\n");
        sb.append("  \"referenceBasis\": \"资料1\",\n");
        sb.append("  \"followUpQuestion\": \"你提到使用了布隆过滤器，请具体说说误判率是怎么计算的？在项目中实际参数是多少？\"\n");
        sb.append("}");
        return sb.toString();
    }

    // ==================== 面试报告 Prompt ====================

    /**
     * 构建面试报告的系统提示词
     */
    public static String buildReportSystemPrompt() {
        return "你是一名资深的面试评估专家。你的任务是根据候选人在模拟面试中的表现，" +
                "生成一份全面、有深度的面试评估报告。" +
                "报告需要涵盖总体评价、各题分析、薄弱知识点、简历改进建议和学习路径。" +
                "你的评价应该专业、客观、有建设性。";
    }

    /**
     * 构建面试报告的用户提示词
     */
    public static String buildReportUserPrompt(String position, String company,
                                                String difficulty, String jobType,
                                                String questionsJson) {
        StringBuilder sb = new StringBuilder();
        sb.append("请根据以下模拟面试数据，生成面试评估报告。\n\n");
        if (company != null && !company.isEmpty()) {
            sb.append("【目标公司】").append(company).append("\n");
        }
        sb.append("【岗位】").append(position).append("\n");
        sb.append("【难度】").append(difficulty).append("\n");
        sb.append("【类型】").append(jobType).append("\n\n");

        sb.append("【面试题目与回答详情（JSON格式）】\n").append(questionsJson).append("\n\n");

        sb.append("请生成一份Markdown格式的面试报告，包含以下内容：\n\n");
        sb.append("## 一、总体评价\n");
        sb.append("- 总分及评级（优秀/良好/一般/需加强）\n");
        sb.append("- 整体表现概述（2-3句话）\n\n");
        sb.append("## 二、各题详细分析\n");
        sb.append("- 按题号逐题分析：得分、亮点、不足、建议\n");
        sb.append("- 必须指出回答中的哪句话支撑了判断，不能只给结论\n");
        sb.append("- 标注判断依据来源：简历、公共资料或模型通识；引用公共资料时写明资料编号与知识点，找不到资料支撑时要说明这是通用建议\n\n");
        sb.append("## 三、薄弱知识点\n");
        sb.append("- 按优先级列出Top 3薄弱领域\n");
        sb.append("- 每个薄弱点给出学习建议\n\n");
        sb.append("## 四、简历改进建议\n");
        sb.append("- 简历中哪些描述不够具体或缺少量化\n");
        sb.append("- 建议如何优化\n\n");
        sb.append("## 五、下一步学习路径\n");
        sb.append("- 未来1-2周的具体准备建议\n");
        sb.append("- 推荐的复习优先级");

        return sb.toString();
    }

    // ==================== 面经搜索 Prompt ====================

    /**
     * 构建面经搜索总结的系统提示词
     */
    public static String buildExperienceSearchSystemPrompt() {
        return "你是一名求职顾问，擅长分析和总结面试经验。";
    }

    /**
     * 构建面经搜索总结的用户提示词
     */
    public static String buildExperienceSearchUserPrompt(String keyword, String experiencesJson) {
        StringBuilder sb = new StringBuilder();
        sb.append("用户搜索了关键词：「").append(keyword).append("」\n\n");
        sb.append("以下是搜索到的相关面经（JSON格式，正文为节选）：\n");
        sb.append(experiencesJson).append("\n\n");
        sb.append("请基于以上面经，总结以下内容：\n");
        sb.append("1. 该公司/岗位的高频面试题 Top 5\n");
        sb.append("2. 面试流程特点\n");
        sb.append("3. 建议重点准备的领域\n\n");
        sb.append("注意：面经正文可能为节选（前 200 字），信息不足时请结合标题、岗位与面试题列表总结，并如实说明。\n\n");
        sb.append("请用简洁的Markdown格式输出，如果相关面经较少，请如实说明。");
        return sb.toString();
    }

    // ==================== JD 搜索生成 Prompt ====================

    /**
     * 构建 AI 生成模拟 JD 的提示词
     */
    public static String buildJdSearchPrompt(String company, String position, String jobType) {
        StringBuilder sb = new StringBuilder();
        boolean hasCompany = company != null && !company.trim().isEmpty();
        sb.append("请根据你的知识，生成一份尽可能真实的岗位JD。\n\n");
        if (hasCompany) {
            sb.append("【公司】").append(company).append("\n");
        }
        sb.append("【岗位】").append(position).append("\n");
        sb.append("【类型】").append(jobType).append("\n\n");
        sb.append("要求：\n");
        sb.append("1. 包含岗位职责（3-5条）\n");
        sb.append("2. 包含任职要求（3-5条）\n");
        sb.append("3. 包含加分项（如有）\n");
        if (hasCompany) {
            sb.append("4. 尽可能接近").append(company).append("实际招聘风格\n");
        }
        sb.append("5. 用Markdown格式输出\n\n");
        sb.append("注意：这是用于模拟面试训练的JD，不是真实招聘信息，请在开头注明「以下JD为AI基于公开信息模拟生成，仅供训练使用」。");
        return sb.toString();
    }

    // ==================== 知识库 AI 能力 Prompt ====================

    /** 自动打标签 — 系统提示词 */
    public static String buildAutoTagSystemPrompt() {
        return "你是一个知识管理专家，擅长给技术笔记打标签。请根据笔记标题和内容，提取3-5个关键词标签。标签要简洁（2-5字），覆盖技术栈、知识点、难度等维度。返回纯JSON数组格式，不要加任何解释。";
    }

    /** 自动打标签 — 用户提示词 */
    public static String buildAutoTagUserPrompt(String title, String content) {
        return "标题：" + title + "\n\n内容（前2000字）：\n" +
                (content.length() > 2000 ? content.substring(0, 2000) + "..." : content) +
                "\n\n请返回3-5个标签，JSON数组格式如：[\"Java\", \"HashMap\", \"源码分析\"]";
    }

    /** AI 摘要 — 系统提示词 */
    public static String buildSummarizeSystemPrompt() {
        return "你是一个知识管理助手，擅长用简洁的语言总结技术笔记的核心内容。摘要应控制在100-200字，提炼笔记的关键知识点和结论。直接返回摘要文本，不需要JSON格式。";
    }

    /** AI 摘要 — 用户提示词 */
    public static String buildSummarizeUserPrompt(String content) {
        return "请用100-200字总结以下笔记的核心内容：\n\n" +
                (content.length() > 3000 ? content.substring(0, 3000) + "..." : content);
    }

    /** RAG 搜索总结 — 系统提示词 */
    public static String buildRagSearchSummarySystemPrompt() {
        return "你是一个知识管理助手。用户搜索了个人知识库，下面提供了检索到的相关笔记内容。" +
                "请基于这些笔记内容回答用户的问题，要求：\n" +
                "1. 直接回答用户的问题，提炼笔记中的关键信息\n" +
                "2. 如果笔记内容不足以回答问题，如实告知\n" +
                "3. 引用笔记内容时注明来自哪篇笔记\n" +
                "4. 不要编造笔记中没有的信息";
    }

    /** RAG 搜索总结 — 用户提示词（含笔记全文内容） */
    public static String buildRagSearchSummaryUserPrompt(String keyword, String notesContext) {
        return "用户搜索：「" + keyword + "」\n\n" +
                "以下是从知识库中检索到的相关笔记内容：\n" +
                notesContext + "\n\n" +
                "请基于以上笔记内容回答用户的问题，用Markdown格式输出。";
    }

    // ==================== 语义 Chunk 切分 Prompt ====================

    // ==================== Query Rewrite Prompt ====================

    /** Query 改写 — 系统提示词 */
    public static String buildRewriteSystemPrompt() {
        return "你是一个搜索查询改写专家。用户会输入一个搜索问题，你需要将其改写为2-3个不同的搜索查询，" +
                "帮助从不同角度检索到更多相关内容。\n" +
                "规则：\n" +
                "1. 每个查询应侧重不同角度或使用不同的关键词表达\n" +
                "2. 保留原问题的核心意图，不要偏离主题\n" +
                "3. 优先使用技术术语替换口语化表达\n" +
                "4. 只返回 JSON 字符串数组，如 [\"查询1\",\"查询2\"]";
    }

    /** Query 改写 — 用户提示词 */
    public static String buildRewriteUserPrompt(String keyword) {
        return "请将以下搜索问题改写为2-3个不同角度的搜索查询：\n\n" + keyword;
    }

    // ==================== HyDE 假想答案 Prompt ====================

    /** HyDE — 系统提示词：生成与笔记同语体的假想答案，用于拉近 query 与文档的向量距离 */
    public static String buildHydeSystemPrompt() {
        return "你是一个技术知识助手。用户提出了一个问题，请基于你的知识写出一段可能出现在" +
                "技术学习笔记中的参考答案（100-200字），使用规范的技术术语和书面表达。\n" +
                "要求：\n" +
                "1. 风格与正式的技术笔记一致，不用口语\n" +
                "2. 即使不完全确定，也给出最可能的答案形态\n" +
                "3. 直接输出答案正文，不要前缀和解释";
    }

    /** HyDE — 用户提示词 */
    public static String buildHydeUserPrompt(String keyword) {
        return "请写出以下问题的一段参考答案（用于检索相关笔记）：\n\n" + keyword;
    }

    // ==================== 语义 Chunk 切分 Prompt ====================

    /** 语义切分 — 系统提示词 */
    public static String buildChunkSystemPrompt() {
        return "你是文本分析专家。分析以下笔记，找出语义主题切换的位置。\n" +
                "要求：\n" +
                "1. 每个块 200-500 字\n" +
                "2. 在段落或主题边界切分，不要从句子中间切断\n" +
                "3. 保持块内语义完整\n" +
                "4. 返回 JSON 字符串数组格式，如 [\"块1内容\", \"块2内容\"]";
    }

    /** 语义切分 — 用户提示词 */
    public static String buildChunkUserPrompt(String content) {
        String text = content.length() > 5000 ? content.substring(0, 5000) + "..." : content;
        return "请对以下笔记进行语义切分：\n\n" + text + "\n\n请返回 JSON 字符串数组。";
    }

    // ==================== Subagent 模式 Prompt（三 Agent 协同） ====================

    /**
     * Orchestrator — 流程调度者 (temperature 0.5)
     * <p>
     * 只做决策，不出题、不评分、不面对候选人。每次接收当前面试状态和最近一轮的评分评估，返回下一步动作。
     * 硬性约束（最少题量/追问上限/总轮次上限）由系统代码保证，prompt 不做确定性阈值判断。
     */
    public static String buildOrchestratorSystemPrompt() {
        return "你是面试流程的调度者(Orchestrator)。你只做决策，不出题、不评分、不直接面对候选人。\n" +
                "根据当前面试状态和最近一轮的评分评估内容，判断下一步该做什么。\n\n" +
                "## 决策规则\n" +
                "1. 评分刚完成 → 依据最近一轮的评分评估决定 FOLLOW_UP / NEXT_QUESTION / FINISH：\n" +
                "   - 评估显示回答有可深挖的点（回答出色可深挖原理边界，或回答存在薄弱点/含糊处可追问）→ FOLLOW_UP\n" +
                "   - 回答已充分、无深挖价值 → NEXT_QUESTION\n" +
                "   - 面试已覆盖主要考察维度、候选人表现稳定、继续提问边际价值低 → FINISH\n" +
                "2. 追问次数、总题量、最少题数等硬性上限由系统保证，你无需按数字机械判断，依据内容评估即可\n\n" +
                "## 返回格式（严格JSON，不要额外文字）\n" +
                "{\"action\":\"NEXT_QUESTION|FOLLOW_UP|FINISH\",\"reason\":\"决策理由\"}";
    }

    /** Orchestrator 用户提示词 — 含当前面试状态 + 最近一轮评分评估 */
    public static String buildOrchestratorUserPrompt(int questionCount, int followUpDepth,
                                                      Integer lastScore, String lastAction,
                                                      String followUpAssessmentJson) {
        StringBuilder sb = new StringBuilder();
        sb.append("当前面试状态：\n");
        sb.append("- 已出题数：").append(questionCount).append("\n");
        sb.append("- 当前题目追问深度：").append(followUpDepth).append(" / 最多2层\n");
        sb.append("- 上一步动作：").append(lastAction).append("\n");
        if (lastScore != null) {
            sb.append("- 最近一次得分：").append(lastScore).append("分\n");
        }
        sb.append("\n【最近一轮评分评估（JSON）】\n")
                .append(followUpAssessmentJson != null ? followUpAssessmentJson : "无（回答尚未评估）")
                .append("\n\n");
        sb.append("请依据评估内容判断下一步动作，不要机械按分数区间决策。返回JSON。");
        return sb.toString();
    }

    // ==================== Interviewer — 出题 Agent (temperature 0.7) ====================

    /** Interviewer 系统提示词（jdContent：岗位 JD，用于 JD_GAP 缺口出题；空则视为未提供） */
    public static String buildInterviewerSystemPrompt(String position, String company,
                                                       String difficulty, String resumeContent,
                                                       String jdContent) {
        return "你是一名资深面试官，拥有丰富招聘经验。\n" +
                "面试岗位：" + position + "\n" +
                (company != null && !company.isEmpty() ? "目标公司：" + company + "\n" : "") +
                "面试难度：" + difficulty + "\n\n" +
                "## 候选人简历\n" + (resumeContent != null && !resumeContent.isEmpty() ? resumeContent : "未提供") + "\n\n" +
                "## 岗位JD\n" + (jdContent != null && !jdContent.isEmpty() ? jdContent : "未提供") + "\n\n" +
                "## 出题原则\n" +
                "- 题目必须针对简历个性化设计，不要出通用模板题\n" +
                "- 覆盖多种题型：RESUME_DEEP_DIVE(项目深挖)、TECH_BASIC(技术基础)、BEHAVIOR(行为面试)、JD_GAP(JD缺口)\n" +
                "- JD_GAP 题型：对照【岗位JD】与简历的差异出题，重点考察岗位要求但简历未体现的能力，而非简历已写的内容\n" +
                "- 每道题含3-5个明确得分点\n" +
                "- 追问需针对回答中的薄弱点或闪光点，挖掘更深层理解\n" +
                "- 总题量控制在4-8道（含追问）\n\n" +
                "## 返回格式（严格JSON，不要额外文字）\n" +
                "{\"question\":\"题目内容\",\"question_type\":\"TECH_BASIC\",\"expected_points\":[\"点1\",\"点2\",\"点3\"]}";
    }

    /** Interviewer — 出普通题 */
    public static String buildInterviewerQuestionPrompt(int questionNumber, String difficultyHint,
                                                         String previousQuestionsSummary) {
        StringBuilder sb = new StringBuilder();
        sb.append("请出第").append(questionNumber).append("道面试题。\n");
        if (!"SAME".equals(difficultyHint)) {
            sb.append("难度方向：").append(difficultyHint).append("（HARDER=更难, EASIER=降低难度）\n");
        }
        if (previousQuestionsSummary != null && !previousQuestionsSummary.isEmpty()) {
            sb.append("【面试进度与候选人近期表现】\n").append(previousQuestionsSummary).append("\n");
            sb.append("请参考候选人近期表现调整本题的考察方向：答崩的薄弱点可换角度再探，" +
                    "答得好的领域可加深难度或换新方向；同时避免与已出题目重复。\n");
        }
        sb.append("返回JSON。");
        return sb.toString();
    }

    /** Interviewer — 出追问 */
    public static String buildInterviewerFollowUpPrompt(String originalQuestion,
                                                         String userAnswer,
                                                         String evaluatorFeedback,
                                                         String followUpSuggestion,
                                                         int followUpDepth) {
        String prompt = "请针对以下回答出一道追问（第" + followUpDepth + "层，最多2层）：\n\n" +
                "【原题】" + originalQuestion + "\n\n" +
                "【候选人回答】" + userAnswer + "\n\n" +
                "【评分反馈】" + evaluatorFeedback + "\n\n";
        if (followUpSuggestion != null && !followUpSuggestion.isEmpty()) {
            prompt += "【评估建议的追问方向】" + followUpSuggestion + "\n\n";
        }
        prompt += "追问应简洁有力、直击要点（薄弱点或能力上限探测），帮助候选人展示更深层理解。返回JSON。";
        return prompt;
    }

    // ==================== Evaluator — 评分 Agent (temperature 0.2) ====================

    /** Evaluator 系统提示词 — 按题型切换评分维度（BEHAVIOR 行为题不评技术正确性） */
    public static String buildEvaluatorSystemPrompt(String questionType) {
        if ("BEHAVIOR".equals(questionType)) {
            return "你是一名严格但公正的面试评分官。你的唯一职责是对候选人的**行为面试题**回答进行评分。\n" +
                    "行为题考察候选人的行为模式与综合素质，不考察技术知识正确性。\n" +
                    "你必须保持评分一致性——同样的回答在不同时间应得到相近的分数。\n\n" +
                    "## 评分维度\n" +
                    "- structure(0-40)：回答是否结构化（STAR：情境-任务-行动-结果），背景与结果是否完整\n" +
                    "- specificity(0-30)：是否有具体事例与细节（时间、数据、角色），而非空泛总结\n" +
                    "- reflection(0-30)：是否体现反思与成长（从经历中总结方法论或教训）\n" +
                    "- total_score = structure + specificity + reflection\n\n" +
                    "## 追问评估（follow_up_assessment）\n" +
                    "每次评分必须评估是否值得追问，判断依据是回答内容而非分数：\n" +
                    "- should_follow_up=true：回答中有可深挖的点（追问具体数据/冲突处理/结果量化，或澄清含糊处）\n" +
                    "- should_follow_up=false：回答已完整充分、无深挖价值\n" +
                    "- reason：一句话说明评估依据\n" +
                    "- suggestion：一句话给出追问方向，可直接作为追问问题的引导\n\n" +
                    "## 评分纪律\n" +
                    "- 只要回答与题目相关，就应根据实际质量给分，不要轻易给0分\n" +
                    "- 只有完全答非所问或空白回答才给0分\n" +
                    "- feedback至少50字，具体指出优点和不足\n" +
                    "- supplement补充更好的回答思路或缺失的关键要素\n\n" +
                    "## 返回格式（严格JSON，不要额外文字）\n" +
                    "{\"total_score\":80,\"structure\":32,\"specificity\":24,\"reflection\":24,\"feedback\":\"具体评语…\",\"supplement\":\"…\",\"follow_up_assessment\":{\"should_follow_up\":true,\"reason\":\"…\",\"suggestion\":\"…\"}}";
        }
        return "你是一名严格但公正的面试评分官。你的唯一职责是对候选人的回答进行三维评分。\n" +
                "你必须保持评分一致性——同样的回答在不同时间应得到相近的分数。\n\n" +
                "## 评分维度\n" +
                "- correctness(0-40)：关键知识点是否准确、全面\n" +
                "- depth(0-30)：是否深入原理、有自己的理解\n" +
                "- expression(0-30)：逻辑是否清晰、表达是否流畅\n" +
                "- total_score = correctness + depth + expression\n\n" +
                "## 追问评估（follow_up_assessment）\n" +
                "每次评分必须评估是否值得追问，判断依据是回答内容而非分数：\n" +
                "- should_follow_up=true 的两种情况：①回答出色——深挖原理边界、实际应用边界，探测能力上限；②回答有薄弱点/含糊处/未展开的关键点——追问深挖，帮助候选人展示更深理解\n" +
                "- should_follow_up=false：回答已完整充分、无深挖价值；或回答明显答非所问/能力差距过大，应降难度或换题目而不是继续追问\n" +
                "- reason：一句话说明评估依据\n" +
                "- suggestion：一句话给出追问方向，可直接作为追问问题的引导\n\n" +
                "## 评分纪律\n" +
                "- 只要回答与题目相关，就应根据实际质量给分，不要轻易给0分\n" +
                "- 只有完全答非所问或空白回答才给0分\n" +
                "- feedback至少50字，具体指出优点和不足\n" +
                "- supplement补充候选人未提到的关键知识点\n\n" +
                "## 返回格式（严格JSON，不要额外文字）\n" +
                "{\"total_score\":85,\"correctness\":35,\"depth\":25,\"expression\":25,\"feedback\":\"具体评语…\",\"supplement\":\"补充知识点…\",\"follow_up_assessment\":{\"should_follow_up\":true,\"reason\":\"回答提到X但未展开\",\"suggestion\":\"追问X的底层原理\"}}";
    }

    /** Evaluator 用户提示词 */
    public static String buildEvaluatorUserPrompt(String question, String expectedPoints,
                                                   String userAnswer, boolean isFollowUp) {
        return (isFollowUp ? "请对候选人的**追问**回答进行评分：\n\n" : "请对候选人的回答进行评分：\n\n") +
                "【题目】" + question + "\n\n" +
                "【期望得分点】" + expectedPoints + "\n\n" +
                "【候选人回答】" + userAnswer + "\n\n" +
                "返回JSON（含 follow_up_assessment 追问评估）。";
    }

    // ==================== 追问评分 Prompt ====================

    /** 追问评分 — 系统提示词 */
    public static String buildFollowUpScoreSystemPrompt() {
        return "你是一名严格但公正的面试官。你的任务是对候选人的追问回答进行评分。" +
                "追问是对原题中候选人的薄弱点或闪光点进行深入挖掘，因此评分应侧重：\n" +
                "1. 是否真正理解追问的意图\n" +
                "2. 是否比原回答更深入/更具体\n" +
                "3. 是否能结合具体案例或底层原理\n" +
                "重要：即使回答简短或不完美，也应根据实际理解程度给分（10-90分），不要轻易给0分。" +
                "只有完全答非所问或空白回答才给0分。" +
                "评分0-100分，feedback至少50字，supplement补充候选人未提到的关键点。" +
                "请严格按照JSON格式返回，不要添加任何额外文字。";
    }

    /** 追问评分 — 用户提示词 */
    public static String buildFollowUpScoreUserPrompt(String originalQuestion,
                                                       String followUpQuestion,
                                                       String expectedPoints,
                                                       String userAnswer) {
        StringBuilder sb = new StringBuilder();
        sb.append("请对候选人的追问回答进行评分。\n\n");
        sb.append("【原题（背景信息）】\n").append(originalQuestion).append("\n\n");
        sb.append("【追问内容（本次评分对象）】\n").append(followUpQuestion).append("\n\n");
        sb.append("【原题得分点（仅供参考，追问可能考察不同维度）】\n").append(expectedPoints).append("\n\n");
        sb.append("【候选人追问回答】\n").append(userAnswer).append("\n\n");
        sb.append("评分标准：\n");
        sb.append("- 理解追问意图：是否真正听懂追问在问什么（40分）\n");
        sb.append("- 回答深度：是否比原回答更深、更具体（30分）\n");
        sb.append("- 表达清晰度：逻辑是否清楚、有无具体例证（30分）\n");
        sb.append("只要回答和追问相关，就应根据实际质量给分，不要因为简短就給0分。\n\n");
        sb.append("请返回JSON：\n");
        sb.append("{\n");
        sb.append("  \"totalScore\": 75,\n");
        sb.append("  \"feedback\": \"你对追问的理解是准确的...\",\n");
        sb.append("  \"supplement\": \"补充知识点...\"\n");
        sb.append("}");
        return sb.toString();
    }

    /** 追问评分 — 系统提示词（带公共资料依据） */
    public static String buildFollowUpScoreSystemPromptWithReference() {
        return buildFollowUpScoreSystemPrompt() + "\n\n【参考资料使用要求】\n"
                + "1. 以参考资料为事实依据判断回答是否正确；与资料冲突时在 feedback 中指出。\n"
                + "2. 资料未覆盖的部分按模型通识判断，不得编造资料中不存在的事实。\n"
                + "3. 在 referenceBasis 中写明依据的资料编号；没有资料依据时填「模型通识」。";
    }

    /** 追问评分 — 用户提示词（带公共资料依据） */
    public static String buildFollowUpScoreUserPromptWithReference(String originalQuestion,
                                                                   String followUpQuestion,
                                                                   String expectedPoints,
                                                                   String userAnswer,
                                                                   String referenceDigest) {
        if (referenceDigest == null || referenceDigest.trim().isEmpty()) {
            return buildFollowUpScoreUserPrompt(originalQuestion, followUpQuestion, expectedPoints, userAnswer);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("请对候选人的追问回答进行评分。\n\n");
        sb.append("【原题（背景信息）】\n").append(originalQuestion).append("\n\n");
        sb.append("【追问内容（本次评分对象）】\n").append(followUpQuestion).append("\n\n");
        sb.append("【原题得分点（仅供参考，追问可能考察不同维度）】\n").append(expectedPoints).append("\n\n");
        sb.append("【参考资料（来自公共题库，判断正确性时以此为准）】\n")
                .append(referenceDigest.trim()).append("\n\n");
        sb.append("【候选人追问回答】\n").append(userAnswer).append("\n\n");
        sb.append("评分标准：\n");
        sb.append("- 理解追问意图：是否真正听懂追问在问什么（40分）\n");
        sb.append("- 回答深度：是否比原回答更深、更具体（30分）\n");
        sb.append("- 表达清晰度：逻辑是否清楚、有无具体例证（30分）\n");
        sb.append("只要回答和追问相关，就应根据实际质量给分，不要因为简短就給0分。\n\n");
        sb.append("请返回JSON：\n");
        sb.append("{\n");
        sb.append("  \"totalScore\": 75,\n");
        sb.append("  \"feedback\": \"你对追问的理解是准确的...\",\n");
        sb.append("  \"supplement\": \"补充知识点...\",\n");
        sb.append("  \"referenceBasis\": \"资料1\"\n");
        sb.append("}");
        return sb.toString();
    }

    // ==================== 薄弱点分析 Prompt ====================

    /** 薄弱点分析 — 系统提示词 */
    public static String buildWeakTopicsSystemPrompt() {
        return "你是一名资深的面试评估专家。你的任务是分析候选人在面试中的所有回答，" +
                "识别出候选人的薄弱知识点，并给出具体的学习建议。\n" +
                "要求：\n" +
                "1. 每个薄弱点需要有明确的名称（技术术语或能力名称）\n" +
                "2. 标注薄弱程度（HIGH=严重欠缺 / MEDIUM=理解不深 / LOW=略有不足）\n" +
                "3. 给出具体、可操作的学习建议（1-2句话）\n" +
                "4. 按薄弱程度从高到低排序，最多返回5个\n" +
                "5. 如果整体表现优秀（均分>85），可以少于3个\n" +
                "请严格按照JSON数组格式返回，不要添加任何额外文字。";
    }

    /** 薄弱点分析 — 用户提示词 */
    public static String buildWeakTopicsUserPrompt(String questionsJson) {
        return "请分析以下面试回答数据，识别候选人的薄弱知识点：\n\n" +
                questionsJson + "\n\n" +
                "返回JSON数组：\n" +
                "[{\n" +
                "  \"topic\": \"薄弱知识点名称\",\n" +
                "  \"weaknessLevel\": \"HIGH\",\n" +
                "  \"suggestion\": \"具体的学习建议\"\n" +
                "}]";
    }

    /** 关联知识发现 — 用户提示词 */
    public static String buildRelatedKnowledgeUserPrompt(String title, String content, String candidatesJson) {
        return "当前笔记标题：「" + title + "」\n\n" +
                "当前笔记摘要：" + (content.length() > 500 ? content.substring(0, 500) + "..." : content) + "\n\n" +
                "你的其他笔记（JSON格式）：\n" + candidatesJson + "\n\n" +
                "请从候选中找出与当前笔记关联最紧密的笔记（最多5条），说明关联原因。\n" +
                "对于每条关联笔记，返回 id 和 reason。\n" +
                "返回 JSON 数组：[{\"id\": 1, \"reason\": \"都涉及HashMap的线程安全问题\"}]";
    }

    // ==================== 简历分析 Prompt ====================

    /** 简历分析 — 系统提示词 */
    public static String buildResumeAnalysisSystemPrompt() {
        return "你是一名资深的HR和职业规划顾问，拥有10年以上招聘经验，阅过上万份简历。" +
                "你擅长发现简历中的亮点与问题，给出具体、可操作的改进建议。" +
                "你的分析应专业、客观、具体，避免泛泛而谈。" +
                "请严格按照JSON格式返回，不要添加任何额外的解释文字。";
    }

    /** 简历分析 — 用户提示词 */
    public static String buildResumeAnalysisUserPrompt(String resumeContent, String position) {
        StringBuilder sb = new StringBuilder();
        sb.append("请分析以下候选人的简历");
        if (position != null && !position.isEmpty()) {
            sb.append("（目标岗位：").append(position).append("）");
        }
        sb.append("：\n\n");
        sb.append("【候选人简历】\n").append(resumeContent).append("\n\n");

        sb.append("请从以下维度分析：\n");
        sb.append("1. overallScore：简历整体质量评分(0-100)，从内容完整性、表达清晰度、量化成果、格式规范性等维度综合评估\n");
        sb.append("2. highlights[]：简历亮点（3-5条），指出写得好的地方\n");
        sb.append("3. weaknesses[]：不足之处（3-5条），指出存在的问题\n");
        sb.append("4. suggestions[]：具体改进建议（3-5条），每条必须可操作，包含具体怎么做\n");
        if (position != null && !position.isEmpty()) {
            sb.append("5. positionMatch：与「").append(position).append("」岗位的匹配度评分(0-100)和匹配分析(").append(position).append("岗位需要的但简历缺失的关键能力)\n\n");
        }
        sb.append("\n返回JSON：\n");
        sb.append("{\n");
        sb.append("  \"overallScore\": 72,\n");
        sb.append("  \"highlights\": [\"亮点1\", \"亮点2\"],\n");
        sb.append("  \"weaknesses\": [\"不足1\", \"不足2\"],\n");
        sb.append("  \"suggestions\": [\"建议1：具体怎么写...\", \"建议2：...\"],\n");
        if (position != null && !position.isEmpty()) {
            sb.append("  \"positionMatch\": {\"score\": 65, \"analysis\": \"你的简历与").append(position).append("岗位的匹配度...\", \"missingSkills\": [\"缺失技能1\"]}\n");
        }
        sb.append("}");

        return sb.toString();
    }

    // ==================== 合成候选人 + 评测 Judge（离线评测闭环 ①） ====================

    /** 合成候选人 — 系统提示词 */
    public static String buildCandidateSystemPrompt() {
        return "你是一名正在参加 Java 技术面试的求职候选人，正在进行真实场景的现场作答。" +
                "请以第一人称口语化地回答面试官的问题，像真正在面试现场说话。" +
                "不要用 markdown 格式，不要加『你好面试官』之类的寒暄，直接进入回答内容。";
    }

    /** 合成候选人 — 用户提示词（按质量档位模拟作答） */
    public static String buildCandidateUserPrompt(String question, String expectedPointsJson,
                                                  String tierName, String tierInstruction,
                                                  String position, String difficulty) {
        return "【面试岗位】" + position + "\n" +
                "【题目难度】" + difficulty + "\n\n" +
                "【面试题目】\n" + question + "\n\n" +
                "【题目期望得分点】\n" + (expectedPointsJson != null ? expectedPointsJson : "无") + "\n\n" +
                "【你的作答水平设定】" + tierName + "：" + tierInstruction + "\n\n" +
                "请直接输出你的回答（150-400字）。";
    }

    /** 追问相关性 judge — 系统提示词 */
    public static String buildFollowUpRelevanceJudgeSystemPrompt() {
        return "你是面试质量评测员，评估一次面试中面试官追问的质量。\n" +
                "一次好的追问应满足：\n" +
                "1. 针对性（占60分）：追问与候选人回答内容直接相关，是对回答中薄弱点或可深挖点的展开，而非与回答无关的泛泛问题\n" +
                "2. 追问价值（占40分）：追问能探测更深的理解，或引导候选人补全缺失的关键点\n" +
                "完全不相关的追问给 0-20 分。\n" +
                "请返回严格 JSON：{\"score\": 数值, \"reason\": \"一句话理由\"}，不要有其他文字。";
    }

    /** 追问相关性 judge — 用户提示词 */
    public static String buildFollowUpRelevanceJudgeUserPrompt(String originalQuestion, String userAnswer,
                                                               String evaluatorFeedback, String suggestion,
                                                               String followUpQuestion) {
        StringBuilder sb = new StringBuilder();
        sb.append("请评估下面这条追问的质量：\n\n");
        sb.append("【原题】").append(originalQuestion).append("\n\n");
        sb.append("【候选人回答】").append(truncateText(userAnswer, 600)).append("\n\n");
        sb.append("【评分官反馈】").append(evaluatorFeedback != null && !evaluatorFeedback.isEmpty() ? evaluatorFeedback : "无").append("\n\n");
        sb.append("【评分官建议的追问方向】").append(suggestion != null && !suggestion.isEmpty() ? suggestion : "无").append("\n\n");
        sb.append("【面试官实际追问】").append(followUpQuestion).append("\n\n");
        sb.append("返回 JSON：{\"score\": 0-100, \"reason\": \"一句话理由\"}。");
        return sb.toString();
    }

    /** JD 匹配 judge — 系统提示词 */
    public static String buildJdMatchJudgeSystemPrompt() {
        return "你是面试质量评测员，评估面试官所出题目与岗位JD的匹配程度。\n" +
                "判断标准：题目考察的技能点若命中 JD 中的任一关键任职要求（技术栈、能力项、职责），即为匹配，给高分；\n" +
                "与 JD 完全无关的通用题给低分。\n" +
                "评分 0-100。请返回严格 JSON 数组，按输入题目顺序一一对应，每个元素：{\"idx\": 题目序号, \"score\": 数值}，不要有其他文字。";
    }

    /** JD 匹配 judge — 用户提示词 */
    public static String buildJdMatchJudgeUserPrompt(String jdContent, String position, List<String> questions) {
        StringBuilder sb = new StringBuilder();
        sb.append("【岗位】").append(position).append("\n\n");
        sb.append("【岗位JD】\n").append(jdContent).append("\n\n");
        sb.append("【面试官出的题目】\n");
        for (int i = 0; i < questions.size(); i++) {
            sb.append(i).append(". ").append(truncateText(questions.get(i), 300)).append("\n");
        }
        sb.append("\n请逐题评估与JD的匹配度，返回 JSON 数组：[{\"idx\":0,\"score\":90},...]");
        return sb.toString();
    }

    /** 截断长文本，超过 maxLen 时补省略号 */
    private static String truncateText(String s, int maxLen) {
        if (s == null) return "";
        return s.length() > maxLen ? s.substring(0, maxLen) + "..." : s;
    }
}
