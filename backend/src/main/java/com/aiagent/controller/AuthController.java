package com.aiagent.controller;

import com.aiagent.domain.auth.AuthService;
import com.aiagent.dto.LoginRequest;
import com.aiagent.dto.LoginResponse;
import com.aiagent.dto.RegisterRequest;
import com.aiagent.dto.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 认证接口
 *
 * 小白讲解：
 * 提供用户注册和登录接口：
 * - POST /api/auth/register → 注册新用户，返回 JWT
 * - POST /api/auth/login    → 登录，返回 JWT
 *
 * 这两个接口是公开的（不需要登录就能访问），在 SecurityConfig 中已放行。
 * 其他所有接口都需要在请求头带上 JWT 才能访问。
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * 用户注册
     *
     * @param request 注册请求（用户名、密码、昵称）
     * @return 登录响应（含 JWT）
     */
    @PostMapping("/register")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest request) {
        log.info("📝 用户注册请求: {}", request.getUsername());
        return Result.success(authService.register(request));
    }

    /**
     * 用户登录
     *
     * @param request 登录请求（用户名、密码）
     * @return 登录响应（含 JWT）
     */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        log.info("🔑 用户登录请求: {}", request.getUsername());
        return Result.success(authService.login(request));
    }
}
