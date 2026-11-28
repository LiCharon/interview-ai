package com.interviewai.interceptor;

import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.utils.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * JWT 认证拦截器 — 从请求头获取 Token 并验证
 */
@Slf4j
@Component
public class JwtInterceptor implements HandlerInterceptor {

    @Resource
    private JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 放行 OPTIONS 预检请求
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String token = request.getHeader("Authorization");

        if (token == null || token.isEmpty()) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }

        // 去掉 "Bearer " 前缀
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // validateToken 无效时会直接抛出 BusinessException，区分过期/格式/签名错误
        jwtUtil.validateToken(token);

        // 将用户信息存入 request 属性，方便 Controller 获取
        request.setAttribute("userId", jwtUtil.getUserId(token));
        request.setAttribute("username", jwtUtil.getUsername(token));
        // 角色随 Token 下发；旧 Token 无 role claim 时按学生处理
        request.setAttribute("role", jwtUtil.getRole(token));

        return true;
    }
}
