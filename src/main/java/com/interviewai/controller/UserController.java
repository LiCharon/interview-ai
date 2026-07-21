package com.interviewai.controller;

import com.interviewai.annotation.RateLimit;
import com.interviewai.common.Result;
import com.interviewai.dto.request.LoginRequest;
import com.interviewai.dto.request.RegisterRequest;
import com.interviewai.dto.request.UpdateUserRequest;
import com.interviewai.dto.response.LoginResponse;
import com.interviewai.service.UserService;
import com.interviewai.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.concurrent.TimeUnit;

/**
 * 用户控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/user")
@Tag(name = "用户模块", description = "注册、登录、个人信息管理")
public class UserController {

    @Resource
    private UserService userService;

    @PostMapping("/register")
    @Operation(summary = "用户注册")
    @RateLimit(key = "register", count = 3, time = 1, timeUnit = TimeUnit.HOURS,
               message = "注册过于频繁，请1小时后再试")
    public Result<Void> register(@Validated @RequestBody RegisterRequest request) {
        userService.register(request);
        return Result.success("注册成功", null);
    }

    @PostMapping("/login")
    @Operation(summary = "用户登录")
    @RateLimit(key = "login", count = 5, time = 1, timeUnit = TimeUnit.MINUTES,
               message = "登录尝试过于频繁，请1分钟后再试")
    public Result<LoginResponse> login(@Validated @RequestBody LoginRequest request) {
        LoginResponse response = userService.login(request);
        return Result.success(response);
    }

    @GetMapping("/info")
    @Operation(summary = "获取当前用户信息")
    public Result<UserVO> getInfo(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        UserVO userVO = userService.getCurrentUser(userId);
        return Result.success(userVO);
    }

    @PutMapping("/info")
    @Operation(summary = "修改个人信息")
    public Result<Void> updateInfo(HttpServletRequest request,
                                    @Validated @RequestBody UpdateUserRequest req) {
        Long userId = (Long) request.getAttribute("userId");
        userService.updateProfile(userId, req.getNickname(), req.getEmail(), req.getTargetPosition());
        return Result.success("更新成功", null);
    }
}
