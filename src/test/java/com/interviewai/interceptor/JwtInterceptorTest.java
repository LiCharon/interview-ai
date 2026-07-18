package com.interviewai.interceptor;

import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.utils.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * JwtInterceptor 单元测试 — 鉴权第一道防线
 * <p>
 * 这个拦截器决定了"谁可以进来"。拦截器放行不该来的请求 = 越权访问；
 * 拦截器拒绝合法的请求 = 用户被踢出系统。
 * 每个测试编码一种"放错"或"拒错"的业务后果。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("JwtInterceptor")
class JwtInterceptorTest {

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @InjectMocks
    private JwtInterceptor interceptor;

    // ==================== 放行 ====================

    @Nested
    @DisplayName("放行场景")
    class PassThrough {

        @Test
        @DisplayName("OPTIONS 预检请求直接放行：浏览器在跨域 POST/PUT/DELETE 之前"
                + "会先发一个 OPTIONS 请求确认服务器允许，这个请求不带 token。"
                + "拦截 = CORS 预检失败 = 整个前端请求被浏览器拦截")
        void passesThroughOptionsPreflight() {
            when(request.getMethod()).thenReturn("OPTIONS");

            assertThat(interceptor.preHandle(request, response, "any"))
                    .isTrue();

            // OPTIONS 请求绝不能碰 Authorization 头和 JwtUtil
            verify(request, never()).getHeader("Authorization");
            verifyNoInteractions(jwtUtil);
        }
    }

    // ==================== 拒绝 ====================

    @Nested
    @DisplayName("拒绝场景 — 身份验证失败")
    class Reject {

        @Test
        @DisplayName("无 Authorization 头→拒绝：任何人知道 API 地址就能调用，"
                + "未登录用户可查他人面试记录、提交答案、获取 AI 报告")
        void rejectsMissingAuthorizationHeader() {
            when(request.getMethod()).thenReturn("GET");
            when(request.getHeader("Authorization")).thenReturn(null);

            assertThatThrownBy(() -> interceptor.preHandle(request, response, "handler"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("请先登录");
        }

        @Test
        @DisplayName("Authorization 为空字符串→拒绝：与 null 等价的安全漏洞，"
                + "空字符串绕过检查会进入 token 解析流程，要么抛不可预期的异常，"
                + "要么客户端误以为已认证")
        void rejectsEmptyAuthorizationHeader() {
            when(request.getMethod()).thenReturn("GET");
            when(request.getHeader("Authorization")).thenReturn("");

            assertThatThrownBy(() -> interceptor.preHandle(request, response, "handler"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("请先登录");
        }

        @Test
        @DisplayName("Token 验证失败→拒绝：过期/格式/签名错误统一拒绝，"
                + "放行任何一个 = 假 Token 也能访问系统")
        void rejectsInvalidToken() {
            when(request.getMethod()).thenReturn("GET");
            when(request.getHeader("Authorization")).thenReturn("Bearer fake.token.here");
            doThrow(new BusinessException(ResultCode.TOKEN_INVALID, "Token格式错误"))
                    .when(jwtUtil).validateToken("fake.token.here");

            assertThatThrownBy(() -> interceptor.preHandle(request, response, "handler"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Token格式错误");
        }
    }

    // ==================== 通过 ====================

    @Nested
    @DisplayName("通过场景 — 合法请求")
    class Accept {

        @Test
        @DisplayName("Bearer 前缀正确剥离→验证 + 设置 userId/username："
                + "HTTP 标准规定 token 格式为 'Bearer <token>'，"
                + "前缀没剥掉会导致 'Bearer xxx' 被当成 token 去解析→签名验证失败")
        void stripsBearerPrefixAndSetsAttributes() {
            when(request.getMethod()).thenReturn("GET");
            when(request.getHeader("Authorization"))
                    .thenReturn("Bearer valid.token.payload");
            when(jwtUtil.getUserId("valid.token.payload")).thenReturn(1L);
            when(jwtUtil.getUsername("valid.token.payload")).thenReturn("admin");

            assertThat(interceptor.preHandle(request, response, "handler"))
                    .isTrue();

            // JwtUtil 用剥离后的纯 token 验证
            verify(jwtUtil).validateToken("valid.token.payload");
            // userId/username 正确设置到 request 属性
            verify(request).setAttribute("userId", 1L);
            verify(request).setAttribute("username", "admin");
        }

        @Test
        @DisplayName("无 Bearer 前缀的纯 token 也能用：虽不符合 HTTP 规范，"
                + "但不应拒绝——部分客户端直接传 token 值")
        void acceptsTokenWithoutBearerPrefix() {
            when(request.getMethod()).thenReturn("GET");
            when(request.getHeader("Authorization"))
                    .thenReturn("pure.token.without.bearer");

            assertThat(interceptor.preHandle(request, response, "handler"))
                    .isTrue();

            verify(jwtUtil).validateToken("pure.token.without.bearer");
        }
    }
}
