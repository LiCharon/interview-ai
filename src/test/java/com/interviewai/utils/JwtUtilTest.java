package com.interviewai.utils;

import com.interviewai.common.BusinessException;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.*;

/**
 * JwtUtil 单元测试
 * <p>
 * Token 是认证体系的唯一防线。validateToken 的任何一个分支错误——
 * 过期当成格式错、签名错当成过期——都会让前端 Axios 拦截器展示误导性提示，
 * 用户无法判断是该重新登录还是网络出了问题。
 * <p>
 * 特别注意：这些测试用固定密钥 "test-secret-for-unit-tests-only"，
 * 不依赖 application-dev.yml 的真实密钥。
 */
@DisplayName("JwtUtil")
class JwtUtilTest {

    private static final String TEST_SECRET = "test-secret-for-unit-tests-only";
    private static final long ONE_HOUR_MS = 3_600_000L;

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtUtil, "expiration", ONE_HOUR_MS);
    }

    @Nested
    @DisplayName("Token 完整生命周期")
    class TokenLifecycle {

        @Test
        @DisplayName("生成→校验→解析→提取：整个链路闭合，"
                + "任何一个环节断裂都会导致已登录用户被当作未登录")
        void fullRoundtripGeneratesValidToken() {
            String token = jwtUtil.generateToken(1001L, "zhangsan");

            // 校验不抛异常 = Token 有效
            assertThatCode(() -> jwtUtil.validateToken(token))
                    .doesNotThrowAnyException();

            // 解析出的信息与生成时一致
            assertThat(jwtUtil.getUserId(token)).isEqualTo(1001L);
            assertThat(jwtUtil.getUsername(token)).isEqualTo("zhangsan");
        }

        @Test
        @DisplayName("生成的 Token 包含有效期：如果 expiration 配置被误改为秒而非毫秒，"
                + "Token 会在生成瞬间过期。此测试验证 Token 至少在未来 30 分钟内有效")
        void generatedTokenExpiresInTheFuture() {
            String token = jwtUtil.generateToken(1L, "test");

            Claims claims = jwtUtil.parseToken(token);
            long nowMs = System.currentTimeMillis();

            // 过期时间必须在未来且距离现在 >= 30 分钟
            // 如果有人把 application.yml 的 expiration 从 86400000(ms)
            // 误写成 86400(秒)，这个断言会失败
            assertThat(claims.getExpiration().getTime())
                    .isGreaterThan(nowMs + 1_800_000L); // > 30 minutes from now
        }
    }

    @Nested
    @DisplayName("validateToken 过期检测")
    class ExpiryDetection {

        @Test
        @DisplayName("过期 Token→抛 TOKEN_INVALID 且消息含'已过期'："
                + "前端响应拦截器依赖 code===1004 触发自动退出。"
                + "如果此处抛错异常类型或错误码，前端不会清 Token，"
                + "用户卡在'弹提示但不退出'的死循环")
        void throwsTokenInvalidWithExpiryMessage() {
            // 设置 0ms 有效期 → 生成即过期
            ReflectionTestUtils.setField(jwtUtil, "expiration", 0L);
            String token = jwtUtil.generateToken(1L, "test");

            assertThatThrownBy(() -> jwtUtil.validateToken(token))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(1004); // TOKEN_INVALID
            assertThatThrownBy(() -> jwtUtil.validateToken(token))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("已过期");
        }
    }

    @Nested
    @DisplayName("validateToken 防篡改")
    class TamperDetection {

        @Test
        @DisplayName("签名被篡改→抛 TOKEN_INVALID 且消息含'签名验证失败'："
                + "攻击者修改 payload（如换 userId）后重签需要密钥。"
                + "如果校验不区分签名错和格式错，排查方向完全错误")
        void throwsSignatureErrorOnTamperedToken() {
            String token = jwtUtil.generateToken(1L, "zhangsan");

            // JWT = header.payload.signature
            // 改 signature 段中间的一个字符，保证仍为合法 Base64，
            // 但签名必然不匹配 → 稳定触发 SignatureException
            int lastDot = token.lastIndexOf('.');
            // 选 signature 段靠中间位置（避免末尾可能是 padding 或刚好是合法 Base64 变种）
            int tamperIdx = lastDot + 3;
            char target = token.charAt(tamperIdx);
            // 换成另一个合法 Base64 字符（Y ↔ Z 互换，肯定还在 Base64 字母表内）
            char swapped = (target == 'Y') ? 'Z' : 'Y';
            String tampered = token.substring(0, tamperIdx) + swapped + token.substring(tamperIdx + 1);

            assertThatThrownBy(() -> jwtUtil.validateToken(tampered))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("签名验证失败");
        }

        @Test
        @DisplayName("用不同密钥生成的 Token→签名验证失败："
                + "这是密钥轮换或被另一套环境 Token 误连的典型场景")
        void throwsSignatureErrorOnDifferentSecret() {
            String token = jwtUtil.generateToken(1L, "zhangsan");

            // 换一个密钥去校验——签名必然不匹配
            JwtUtil otherJwt = new JwtUtil();
            ReflectionTestUtils.setField(otherJwt, "secret", "a-different-secret-key");
            ReflectionTestUtils.setField(otherJwt, "expiration", ONE_HOUR_MS);

            assertThatThrownBy(() -> otherJwt.validateToken(token))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("签名验证失败");
        }
    }

    @Nested
    @DisplayName("validateToken 格式校验")
    class FormatValidation {

        @Test
        @DisplayName("完全非 JWT 的字符串→抛 TOKEN_INVALID 且消息含'格式错误'："
                + "非法输入（如随机字符串、空串）必须精准报'格式错误'，"
                + "不能报'已过期'误导用户")
        void throwsFormatErrorOnNonJwtString() {
            assertThatThrownBy(() -> jwtUtil.validateToken("not-a-jwt-token"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("格式错误");
        }

        @Test
        @DisplayName("三段式但非法 Base64→格式错误而非签名错误："
                + "三段式假 Token（x.y.z）是常见 curl/脚本测试输入，"
                + "应归类为格式错误")
        void throwsFormatErrorOnMalformedThreePartToken() {
            assertThatThrownBy(() -> jwtUtil.validateToken("header.payload.signature"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("格式错误");
        }

        @Test
        @DisplayName("空字符串→格式错误：前端可能未清除请求头传空 Authorization")
        void throwsFormatErrorOnEmptyString() {
            assertThatThrownBy(() -> jwtUtil.validateToken(""))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("格式错误");
        }
    }

    @Nested
    @DisplayName("parseToken 提取信息")
    class ClaimExtraction {

        @Test
        @DisplayName("getUserId 从有效 Token 提取→值与生成时一致："
                + "Interceptor 将 userId 存入 request attribute，"
                + "Controller 强转 (Long) 取值——类型或值不对直接 ClassCastException")
        void extractsCorrectUserId() {
            String token = jwtUtil.generateToken(42L, "user42");

            assertThat(jwtUtil.getUserId(token)).isEqualTo(42L);
        }

        @Test
        @DisplayName("getUsername 对应 subject→与生成时一致："
                + "NavBar 展示用户名、日志记录操作者都依赖此值")
        void extractsCorrectUsername() {
            String token = jwtUtil.generateToken(1L, "lisi");

            assertThat(jwtUtil.getUsername(token)).isEqualTo("lisi");
        }
    }
}
