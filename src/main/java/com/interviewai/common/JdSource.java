package com.interviewai.common;

/**
 * JD 来源常量 — 生成 JD 必须带可识别标识，避免被当成企业真实招聘要求。
 */
public final class JdSource {

    /** 生成 JD 的固定前缀标识，前端展示与后端判定共用 */
    public static final String MARK = "【训练用JD·AI生成】";

    /** 来源：AI 生成的训练用 JD */
    public static final String GENERATED = "GENERATED";

    /** 来源：学生提供的真实 JD */
    public static final String REAL = "REAL";

    /** 来源：课设改造前的历史数据，无法判断真实性 */
    public static final String LEGACY = "LEGACY";

    private JdSource() {
    }
}
