package com.interviewai.service;

import com.interviewai.dto.request.LoginRequest;
import com.interviewai.dto.request.RegisterRequest;
import com.interviewai.dto.response.LoginResponse;
import com.interviewai.vo.UserVO;

/**
 * 用户服务接口
 */
public interface UserService {

    /**
     * 注册
     */
    void register(RegisterRequest request);

    /**
     * 登录
     */
    LoginResponse login(LoginRequest request);

    /**
     * 获取当前用户信息
     */
    UserVO getCurrentUser(Long userId);

    /**
     * 更新个人信息
     */
    void updateProfile(Long userId, String nickname, String email, String targetPosition);
}
