package com.interviewai.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.common.UserRole;
import com.interviewai.dto.request.LoginRequest;
import com.interviewai.dto.request.RegisterRequest;
import com.interviewai.dto.response.LoginResponse;
import com.interviewai.entity.User;
import com.interviewai.mapper.UserMapper;
import com.interviewai.service.UserService;
import com.interviewai.utils.JwtUtil;
import com.interviewai.vo.UserVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;

/**
 * 用户服务实现
 */
@Slf4j
@Service
public class UserServiceImpl implements UserService {

    @Resource
    private UserMapper userMapper;

    @Resource
    private JwtUtil jwtUtil;

    /**
     * 资料维护者维护码。未配置时视为关闭维护者注册，
     * 任何带维护码的请求都会被拒绝，避免默认弱口令。
     */
    @Value("${app.maintainer.code:}")
    private String maintainerCode;

    @Override
    public void register(RegisterRequest request) {
        // 检查用户名是否已存在
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername()));
        if (count > 0) {
            throw new BusinessException(ResultCode.USERNAME_EXIST);
        }

        String role = resolveRole(request.getMaintainerCode());

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(BCrypt.hashpw(request.getPassword())); // BCrypt 加密
        user.setNickname(StrUtil.isNotBlank(request.getNickname()) ? request.getNickname() : request.getUsername());
        user.setEmail(request.getEmail());
        user.setTargetPosition(request.getTargetPosition());
        user.setRole(role);

        int rows = userMapper.insert(user);
        if (rows <= 0) {
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "注册失败，请稍后重试");
        }

        log.info("用户注册成功: username={}, role={}", request.getUsername(), role);
    }

    /**
     * 由维护码决定注册角色。
     * 不填维护码 → 学生；填了但服务端未配置或比对不上 → 直接拒绝，不静默降级。
     */
    private String resolveRole(String inputCode) {
        if (StrUtil.isBlank(inputCode)) {
            return UserRole.STUDENT;
        }
        if (StrUtil.isBlank(maintainerCode)) {
            log.warn("收到维护者注册请求，但 app.maintainer.code 未配置，已拒绝");
            throw new BusinessException(ResultCode.MAINTAINER_CODE_ERROR);
        }
        if (!maintainerCode.equals(inputCode)) {
            throw new BusinessException(ResultCode.MAINTAINER_CODE_ERROR);
        }
        return UserRole.MAINTAINER;
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        // 查用户
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername()));
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // 校验密码 (BCrypt)
        if (!BCrypt.checkpw(request.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.PASSWORD_ERROR);
        }

        // 生成 JWT Token（携带角色，供 @RequireRole 使用）
        String role = UserRole.orStudent(user.getRole());
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), role);

        log.info("用户登录成功: username={}, role={}", request.getUsername(), role);
        return new LoginResponse(token, user.getId(), user.getUsername(), user.getNickname(), role);
    }

    @Override
    public UserVO getCurrentUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        return toVO(user);
    }

    @Override
    public void updateProfile(Long userId, String nickname, String email, String targetPosition) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        if (StrUtil.isNotBlank(nickname)) {
            user.setNickname(nickname);
        }
        if (StrUtil.isNotBlank(email)) {
            user.setEmail(email);
        }
        if (StrUtil.isNotBlank(targetPosition)) {
            user.setTargetPosition(targetPosition);
        }

        userMapper.updateById(user);
        log.info("用户信息更新成功: userId={}", userId);
    }

    /**
     * Entity → VO 转换
     */
    private UserVO toVO(User user) {
        return UserVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .email(user.getEmail())
                .avatarUrl(user.getAvatarUrl())
                .targetPosition(user.getTargetPosition())
                .role(UserRole.orStudent(user.getRole()))
                .build();
    }
}
