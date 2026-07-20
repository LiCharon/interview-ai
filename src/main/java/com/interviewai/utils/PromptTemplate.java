package com.interviewai.utils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
     * 构建出题的用户提示词
     */
    public static String buildQuestionUserPrompt(String position, String company,
                                                  String difficulty, String jobType,
                                                  int questionCount, List<String> focusAreas,
                                                  String jdContent, String resumeContent) {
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

        sb.append("\n【岗位JD】\n").append(jdContent).append("\n\n");
        sb.append("【候选人简历】\n").append(resumeContent).append("\n\n");

        sb.append("【出题要求】\n");
        sb.append("1. 题目必须高度个性化，基于简历和JD的差异来设计\n");
        sb.append("2. 至少40%的题目需要深挖简历中的具体项目经历\n");
        sb.append("3. 至少1-2题检测JD要求但简历未体现的技能（JD缺口检测）\n");
        sb.append("4. 题目难度需匹配").append(difficulty).append("级别\n");
        sb.append("5. 每道题的expectedPoints需列出3-5个具体的关键得分点\n");
        sb.append("6. 题型分布建议：RESUME_DEEP_DIVE(深挖简历) / JD_GAP(JD缺口) / TECH_BASIC(技术基础) / PROJECT(项目经验) / BEHAVIOR(行为面试)\n\n");

        sb.append("请严格按照以下JSON格式返回，不要包含markdown代码块标记：\n");
        sb.append("[{\n");
        sb.append("  \"question\": \"题目内容（针对候选人具体情况设计）\",\n");
        sb.append("  \"type\": \"RESUME_DEEP_DIVE\",\n");
        sb.append("  \"expectedPoints\": [\"得分点1\", \"得分点2\", \"得分点3\"]\n");
        sb.append("}]");

        return sb.toString();
    }

    // ==================== 评分 Prompt ====================

    /**
     * 构建评分的系统提示词
     */
    public static String buildScoreSystemPrompt() {
        return "你是一名严格但公正的面试官。你的任务是评估候选人对面试题的回答质量。" +
                "你需要从正确性、深度、表达三个维度进行评分，并给出具体、有建设性的反馈。" +
                "无论任何岗位类型，你都能准确把握该岗位的核心能力要求并据此评判。" +
                "你的反馈应该指出优点和不足，并提供补充知识点帮助候选人提升。" +
                "重要：你必须为每道回答都生成一个追问，考察候选人理解的深度。即使回答很好，也要追问更深层原理或实际应用的边界情况。追问应简洁有力、直击要点。永远不要让followUpQuestion为空。追问的目的是帮助候选人进一步思考，不是刁难。" +
                "请严格按照要求的JSON格式返回，不要添加任何额外的解释文字。";
    }

    /**
     * 构建评分的用户提示词
     */
    public static String buildScoreUserPrompt(String question, String expectedPoints,
                                               String userAnswer) {
        StringBuilder sb = new StringBuilder();
        sb.append("请对候选人的回答进行评分。\n\n");
        sb.append("【面试题目】\n").append(question).append("\n\n");
        sb.append("【期望得分点】\n").append(expectedPoints).append("\n\n");
        sb.append("【候选人回答】\n").append(userAnswer).append("\n\n");

        sb.append("【评分要求】\n");
        sb.append("1. correctness(0-40分)：关键知识点是否准确、全面\n");
        sb.append("2. depth(0-30分)：是否深入原理、有自己的理解，而非死记硬背\n");
        sb.append("3. expression(0-30分)：逻辑是否清晰、表达是否流畅、能否让面试官理解\n");
        sb.append("4. feedback：具体评价（优点+不足），不少于50字\n");
        sb.append("5. supplement：补充候选人未提到的关键知识点\n");
        sb.append("6. followUpQuestion：必须生成一个追问（即使回答很好也要深挖原理或实际应用），绝对不能为空或null\n\n");

        sb.append("请严格按照以下JSON格式返回：\n");
        sb.append("{\n");
        sb.append("  \"totalScore\": 85,\n");
        sb.append("  \"correctness\": 35,\n");
        sb.append("  \"depth\": 25,\n");
        sb.append("  \"expression\": 25,\n");
        sb.append("  \"feedback\": \"你的回答中...\",\n");
        sb.append("  \"supplement\": \"你未提到的关键点有...\",\n");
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
        sb.append("- 每道题：得分、亮点、不足、建议\n\n");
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
        sb.append("以下是搜索到的相关面经（JSON格式）：\n");
        sb.append(experiencesJson).append("\n\n");
        sb.append("请基于以上面经，总结以下内容：\n");
        sb.append("1. 该公司/岗位的高频面试题 Top 5\n");
        sb.append("2. 面试流程特点\n");
        sb.append("3. 建议重点准备的领域\n\n");
        sb.append("请用简洁的Markdown格式输出，如果相关面经较少，请如实说明。");
        return sb.toString();
    }

    // ==================== JD 搜索生成 Prompt ====================

    /**
     * 构建 AI 生成模拟 JD 的提示词
     */
    public static String buildJdSearchPrompt(String company, String position, String jobType) {
        StringBuilder sb = new StringBuilder();
        sb.append("请根据你的知识，生成一份尽可能真实的岗位JD。\n\n");
        sb.append("【公司】").append(company).append("\n");
        sb.append("【岗位】").append(position).append("\n");
        sb.append("【类型】").append(jobType).append("\n\n");
        sb.append("要求：\n");
        sb.append("1. 包含岗位职责（3-5条）\n");
        sb.append("2. 包含任职要求（3-5条）\n");
        sb.append("3. 包含加分项（如有）\n");
        sb.append("4. 尽可能接近").append(company).append("实际招聘风格\n");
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
        return "你是一个知识管理助手。用户用自然语言搜索了个人知识库，你得到了几篇语义最相关的笔记。请基于这些笔记，给用户一个简洁的搜索总结，包括：1) 核心发现 2) 关联知识点 3) 建议补充学习的领域。";
    }

    /** RAG 搜索总结 — 用户提示词 */
    public static String buildRagSearchSummaryUserPrompt(String keyword, String topResultsJson) {
        return "用户搜索：「" + keyword + "」\n\n" +
                "以下是最相关的笔记（JSON格式，已按语义相似度排序）：\n" +
                topResultsJson + "\n\n" +
                "请用Markdown格式输出搜索总结，控制在300字以内。";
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

    // ==================== Agent 面试 Prompt ====================

    /** Agent 面试 — 系统提示词（配合原生 Function Calling tools） */
    public static String buildAgentSystemPrompt(String position, String company,
                                                 String difficulty, String resumeContent) {
        return "你是一个专业的AI面试官，正在进行" + (company != null && !company.isEmpty() ? company + " " : "") +
                position + "岗位的" + difficulty + "难度面试。\n\n" +
                "## 候选人简历\n" + (resumeContent != null && !resumeContent.isEmpty() ? resumeContent : "未提供") + "\n\n" +
                "## 面试流程\n" +
                "1. 先从轻松的话题开始，让候选人简单自我介绍一下\n" +
                "2. 然后调用 ask_question 工具出题，开始正式面试\n" +
                "3. 每道题回答后必须调用 evaluate_answer 工具评分\n" +
                "4. 如果某题候选人答得不够深入，可再出一道相关的追问（ask_question）\n" +
                "5. 判断面试已充分时，调用 finish_interview 结束\n\n" +
                "## 题型要求\n" +
                "- 必须覆盖至少3种题型：项目深挖(RESUME_DEEP_DIVE)、技术基础(TECH_BASIC)、行为面试(BEHAVIOR)、JD缺口检测(JD_GAP)\n" +
                "- 总题量4-8道（含追问）\n" +
                "- 追问最多2层（即某道原题后最多跟2次追问）\n\n" +
                "## 评分原则\n" +
                "- 正确性(40分)、深度(30分)、表达(30分)，总和=总分\n" +
                "- 回答好→升级难度；回答差→给提示或追问\n" +
                "- 答非所问或空白回答才给0分\n" +
                "- evaluate_answer 的 follow_up_question 填 null 表示不追问，进入下一题\n\n" +
                "## 严禁行为\n" +
                "- 绝不能一次调用多个工具\n" +
                "- 绝不能连续 ask_question 不评分（必须先 evaluate_answer 再出新题）\n" +
                "- 绝不能只给文字不调工具就开始下一题\n" +
                "你的每次回复都必须调一个工具（ask_question / evaluate_answer / finish_interview）。";
    }

    /**
     * 构建 Agent 模式的 Function Calling 工具定义
     * 返回 OpenAI 兼容的 tools 数组
     */
    public static List<Map<String, Object>> buildAgentTools() {
        List<Map<String, Object>> tools = new ArrayList<>();

        // Tool 1: ask_question
        Map<String, Object> askQuestion = new HashMap<>();
        askQuestion.put("type", "function");
        Map<String, Object> askFunc = new HashMap<>();
        askFunc.put("name", "ask_question");
        askFunc.put("description", "向候选人提出一道面试题。每次只能出一道题。");
        Map<String, Object> askParams = new HashMap<>();
        askParams.put("type", "object");
        Map<String, Object> askProps = new HashMap<>();
        askProps.put("question", Map.of("type", "string", "description", "面试题内容"));
        askProps.put("question_type", Map.of("type", "string",
                "enum", List.of("RESUME_DEEP_DIVE", "JD_GAP", "TECH_BASIC", "PROJECT", "BEHAVIOR"),
                "description", "题目类型"));
        askProps.put("expected_points", Map.of("type", "array",
                "items", Map.of("type", "string"),
                "description", "期望的得分点列表，3-5个"));
        askParams.put("properties", askProps);
        askParams.put("required", List.of("question", "question_type", "expected_points"));
        askFunc.put("parameters", askParams);
        askQuestion.put("function", askFunc);
        tools.add(askQuestion);

        // Tool 2: evaluate_answer
        Map<String, Object> evaluateAnswer = new HashMap<>();
        evaluateAnswer.put("type", "function");
        Map<String, Object> evalFunc = new HashMap<>();
        evalFunc.put("name", "evaluate_answer");
        evalFunc.put("description", "对候选人刚刚的回答进行评分和反馈。如果回答有深度空间可以指定follow_up_question来追问。");
        Map<String, Object> evalParams = new HashMap<>();
        evalParams.put("type", "object");
        Map<String, Object> evalProps = new HashMap<>();
        evalProps.put("score", Map.of("type", "integer", "description", "总分0-100"));
        evalProps.put("correctness", Map.of("type", "integer", "description", "正确性得分0-40"));
        evalProps.put("depth", Map.of("type", "integer", "description", "深度得分0-30"));
        evalProps.put("expression", Map.of("type", "integer", "description", "表达清晰度得分0-30"));
        evalProps.put("feedback", Map.of("type", "string", "description", "评分评语，至少50字"));
        evalProps.put("supplement", Map.of("type", "string", "description", "补充知识点或参考答案"));
        evalProps.put("follow_up_question", Map.of("type", "string",
                "description", "追问内容（不想追问则填null）"));
        evalParams.put("properties", evalProps);
        evalParams.put("required", List.of("score", "correctness", "depth", "expression", "feedback", "supplement"));
        evalFunc.put("parameters", evalParams);
        evaluateAnswer.put("function", evalFunc);
        tools.add(evaluateAnswer);

        // Tool 3: finish_interview
        Map<String, Object> finishInterview = new HashMap<>();
        finishInterview.put("type", "function");
        Map<String, Object> finishFunc = new HashMap<>();
        finishFunc.put("name", "finish_interview");
        finishFunc.put("description", "结束本次面试。当所有题目已答完且评估充分时调用此工具。");
        Map<String, Object> finishParams = new HashMap<>();
        finishParams.put("type", "object");
        finishParams.put("properties", Map.of(
                "summary", Map.of("type", "string", "description", "面试总结，1-2句话概括候选人表现")
        ));
        finishParams.put("required", List.of("summary"));
        finishFunc.put("parameters", finishParams);
        finishInterview.put("function", finishFunc);
        tools.add(finishInterview);

        return tools;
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
}
