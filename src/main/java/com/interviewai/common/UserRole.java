package com.interviewai.common;

/**
 * 业务角色常量 — 与 user.role 列取值保持一致
 * <p>
 * 只有两类业务角色：学生、资料维护者。AI 面试官、评价等属于系统内部功能，不是登录角色。
 */
public final class UserRole {

    /** 学生：只能访问自己的面试记录与个人知识库，可读公共资料 */
    public static final String STUDENT = "STUDENT";

    /** 资料维护者：可维护公共题目与资料，不因身份获得查看学生私人内容的权限 */
    public static final String MAINTAINER = "MAINTAINER";

    private UserRole() {
    }

    /** 空值兜底为学生，供旧数据与旧 Token 使用 */
    public static String orStudent(String role) {
        return (role == null || role.isEmpty()) ? STUDENT : role;
    }
}
