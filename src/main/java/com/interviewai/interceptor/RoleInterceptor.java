package com.interviewai.interceptor;

import com.interviewai.annotation.RequireRole;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.common.UserRole;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 角色拦截器 — 只处理标注了 {@link RequireRole} 的方法/控制器。
 * <p>
 * 角色在 JwtInterceptor 中从 Token 解析并写入 request，因此本拦截器不查库；
 * 旧 Token 没有 role claim 时按学生处理。归属校验（这条记录是不是你的）仍然在 Service 层，
 * 不要混到这里。
 */
@Component
public class RoleInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }

        HandlerMethod handlerMethod = (HandlerMethod) handler;
        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        }
        if (requireRole == null) {
            return true;
        }

        Object roleAttr = request.getAttribute("role");
        String currentRole = UserRole.orStudent(roleAttr == null ? null : roleAttr.toString());

        for (String allowed : requireRole.value()) {
            if (allowed.equalsIgnoreCase(currentRole)) {
                return true;
            }
        }

        throw new BusinessException(ResultCode.NO_MAINTAINER_PERMISSION);
    }
}
