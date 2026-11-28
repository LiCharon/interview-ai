package com.interviewai.service;

import cn.hutool.crypto.digest.BCrypt;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.dto.request.LoginRequest;
import com.interviewai.dto.request.RegisterRequest;
import com.interviewai.dto.response.LoginResponse;
import com.interviewai.entity.User;
import com.interviewai.mapper.UserMapper;
import com.interviewai.service.impl.UserServiceImpl;
import com.interviewai.utils.JwtUtil;
import com.interviewai.vo.UserVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * UserService 单元测试 — 用户身份安全核心不变量
 * <p>
 * 密码存储、登录验证、注册去重——这三个环节任一出错都会导致
 * 账户被盗、密码泄露或所有用户共享同一个账号。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UserService")
class UserServiceTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private UserServiceImpl userService;

    // ==================== 注册 ====================

    @Nested
    @DisplayName("register — 注册安全守卫")
    class Register {

        @Test
        @DisplayName("重复用户名拒绝→防止账户覆盖：用户 A 注册 'admin' 后用户 B 再用同一用户名，"
                + "允许会覆盖原账户或导致数据库唯一约束异常变成 500")
        void rejectsDuplicateUsername() {
            when(userMapper.selectCount(any())).thenReturn(1L);

            RegisterRequest req = new RegisterRequest();
            req.setUsername("admin");
            req.setPassword("123456");

            assertThatThrownBy(() -> userService.register(req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining(ResultCode.USERNAME_EXIST.getMessage());
        }

        @Test
        @DisplayName("密码不存明文→BCrypt 加密：如果密码以明文存储，数据库泄露 = 所有账户被盗。"
                + "验证密码字段不包含原始明文")
        void storesBcryptHashNotPlaintext() {
            when(userMapper.selectCount(any())).thenReturn(0L);
            when(userMapper.insert(any())).thenReturn(1);

            RegisterRequest req = new RegisterRequest();
            req.setUsername("newuser");
            req.setPassword("mySecret123");

            userService.register(req);

            ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
            verify(userMapper).insert(captor.capture());
            User saved = captor.getValue();
            assertThat(saved.getPassword())
                    .isNotEqualTo("mySecret123")           // 不是明文
                    .startsWith("$2a$");                   // BCrypt hash 前缀
        }

        @Test
        @DisplayName("昵称为空时默认使用用户名：无昵称时填入 username 避免 null 在前端显示为空")
        void defaultsNicknameToUsernameWhenBlank() {
            when(userMapper.selectCount(any())).thenReturn(0L);
            when(userMapper.insert(any())).thenReturn(1);

            RegisterRequest req = new RegisterRequest();
            req.setUsername("coder");
            req.setPassword("123456");
            // nickname 为空

            userService.register(req);

            ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
            verify(userMapper).insert(captor.capture());
            assertThat(captor.getValue().getNickname()).isEqualTo("coder");
        }
    }

    // ==================== 登录 ====================

    @Nested
    @DisplayName("login — 登录验证")
    class Login {

        @Test
        @DisplayName("不存在的用户拒绝→防止暴力探测：返回明确错误码而非泛化 500，"
                + "便于前端区分'用户不存在'和'密码错误'")
        void rejectsNonExistentUser() {
            when(userMapper.selectOne(any())).thenReturn(null);

            LoginRequest req = new LoginRequest();
            req.setUsername("ghost");
            req.setPassword("whatever");

            assertThatThrownBy(() -> userService.login(req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining(ResultCode.USER_NOT_FOUND.getMessage());
        }

        @Test
        @DisplayName("错误密码拒绝→BCrypt 验证失败时拒绝登录：不验证密码直接返回 token "
                + "等于任何人知道用户名就能登录")
        void rejectsWrongPassword() {
            User user = new User();
            user.setId(1L);
            user.setUsername("admin");
            user.setPassword("$2a$10$hashed_correct_password_hash");

            when(userMapper.selectOne(any())).thenReturn(user);

            LoginRequest req = new LoginRequest();
            req.setUsername("admin");
            req.setPassword("wrongPassword");

            assertThatThrownBy(() -> userService.login(req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining(ResultCode.PASSWORD_ERROR.getMessage());
        }

        @Test
        @DisplayName("正确密码返回 Token→JWT 包含 userId 和 username："
                + "后续所有请求依赖此 token 识别用户身份，"
                + "claims 缺失会导致鉴权失败")
        void returnsTokenWithCorrectClaims() {
            User user = new User();
            user.setId(1L);
            user.setUsername("admin");
            // BCrypt hash of "correctPass"
            user.setPassword(BCrypt.hashpw("correctPass"));
            user.setNickname("管理员");

            when(userMapper.selectOne(any())).thenReturn(user);
            when(jwtUtil.generateToken(1L, "admin", "STUDENT")).thenReturn("jwt.token.here");

            LoginRequest req = new LoginRequest();
            req.setUsername("admin");
            req.setPassword("correctPass");

            LoginResponse resp = userService.login(req);

            verify(jwtUtil).generateToken(1L, "admin", "STUDENT");
            assertThat(resp.getToken()).isEqualTo("jwt.token.here");
            assertThat(resp.getUsername()).isEqualTo("admin");
        }
    }

    // ==================== 个人信息 ====================

    @Nested
    @DisplayName("getCurrentUser / updateProfile")
    class Profile {

        @Test
        @DisplayName("不存在用户查信息→拒绝：token 中 userId 对应的记录已被删除时，"
                + "返回 null 会导致前端 NPE 闪退")
        void getCurrentUserThrowsOnNotFound() {
            when(userMapper.selectById(999L)).thenReturn(null);

            assertThatThrownBy(() -> userService.getCurrentUser(999L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining(ResultCode.USER_NOT_FOUND.getMessage());
        }

        @Test
        @DisplayName("更新不存在用户→拒绝：防止并发删除后覆盖")
        void updateProfileThrowsOnNotFound() {
            when(userMapper.selectById(999L)).thenReturn(null);

            assertThatThrownBy(() ->
                    userService.updateProfile(999L, "新昵称", null, null))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining(ResultCode.USER_NOT_FOUND.getMessage());
        }

        @Test
        @DisplayName("只更新提交的字段→空值字段不覆盖数据库：前端只发 nickname，"
                + "email 和 targetPosition 为空时不应被清空")
        void onlyUpdatesNonNullFields() {
            User existing = new User();
            existing.setId(1L);
            existing.setNickname("旧昵称");
            existing.setEmail("old@example.com");
            existing.setTargetPosition("Java");

            when(userMapper.selectById(1L)).thenReturn(existing);

            userService.updateProfile(1L, "新昵称", null, null);

            ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
            verify(userMapper).updateById(captor.capture());
            assertThat(captor.getValue().getNickname()).isEqualTo("新昵称");
            assertThat(captor.getValue().getEmail()).isEqualTo("old@example.com");
            assertThat(captor.getValue().getTargetPosition()).isEqualTo("Java");
        }
    }
}
