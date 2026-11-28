package com.interviewai.common;

/**
 * 统一响应状态码枚举
 */
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),
    INTERNAL_ERROR(500, "服务器内部错误"),

    // 业务错误码 1xxx
    USERNAME_EXIST(1001, "用户名已存在"),
    USER_NOT_FOUND(1002, "用户不存在"),
    PASSWORD_ERROR(1003, "密码错误"),
    TOKEN_INVALID(1004, "Token无效或已过期"),

    // 业务错误码 2xxx — 面试相关
    INTERVIEW_NOT_FOUND(2001, "面试记录不存在"),
    INTERVIEW_NOT_BELONG(2002, "无权访问该面试记录"),
    INTERVIEW_ALREADY_COMPLETED(2003, "面试已结束，无法继续作答"),
    QUESTION_NOT_FOUND(2004, "题目不存在"),
    QUESTION_ALREADY_ANSWERED(2005, "该题已作答"),
    QUESTION_ORDER_ERROR(2006, "请按顺序作答"),
    QUESTION_COUNT_ERROR(2007, "题目数量需在3-10之间"),
    JD_OR_RESUME_EMPTY(2008, "岗位JD和简历内容不能为空"),
    INTERVIEW_LIMIT_EXCEEDED(2009, "今日面试次数已达上限"),
    AGENT_LOOP_EXCEEDED(2010, "Agent循环次数超限"),
    AGENT_TOOL_ERROR(2011, "Agent工具执行异常"),
    AGENT_STATE_CONFLICT(2012, "面试状态冲突，请刷新后重试"),
    REQUEST_IN_PROGRESS(2013, "操作处理中，请勿重复提交"),

    // 业务错误码 3xxx — 公共资料相关
    EXPERIENCE_NOT_FOUND(3001, "面经不存在"),
    EXPERIENCE_UNPUBLISHED(3002, "该面经已下架"),
    KNOWLEDGE_UNPUBLISHED(3003, "该资料已下架"),
    CONTENT_VERSION_CONFLICT(3004, "内容已被他人修改，请刷新后重试"),

    // 业务错误码 4xxx — AI相关
    AI_TIMEOUT(4001, "AI服务响应超时，请稍后重试"),
    AI_ERROR(4002, "AI服务异常"),
    AI_RESPONSE_FORMAT_ERROR(4003, "AI返回格式异常"),

    // 业务错误码 5xxx — 文件相关
    FILE_TOO_LARGE(5001, "文件大小超出限制(最大5MB)"),
    FILE_TYPE_NOT_SUPPORT(5002, "不支持的文件类型(仅支持PDF/TXT)"),
    FILE_PARSE_ERROR(5003, "文件解析失败"),
    FILE_EMPTY(5004, "文件不能为空"),
    FILE_NAME_EMPTY(5005, "文件名不能为空"),
    FILE_OCR_EMPTY(5006, "简历文字过少，请确认PDF为文字型而非扫描件，或粘贴文本"),

    // 业务错误码 6xxx — 知识库相关
    KNOWLEDGE_NOT_FOUND(6001, "笔记不存在"),
    KNOWLEDGE_NOT_BELONG(6002, "无权访问该笔记"),
    KNOWLEDGE_EMBEDDING_ERROR(6003, "向量生成失败，请稍后重试"),
    KNOWLEDGE_EMBEDDING_NOT_READY(6004, "向量尚未生成，请稍后再试"),

    // 业务错误码 7xxx — 角色与岗位相关
    MAINTAINER_CODE_ERROR(7001, "维护码错误，无法注册为资料维护者"),
    POSITION_NOT_SUPPORTED(7002, "该岗位不在本次训练范围内"),
    GENERATED_JD_NOT_CONFIRMED(7003, "请先确认训练用 JD 再开始面试"),
    NO_MAINTAINER_PERMISSION(7004, "仅资料维护者可执行该操作"),
    POSITION_DISABLED(7005, "该岗位已停用");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
