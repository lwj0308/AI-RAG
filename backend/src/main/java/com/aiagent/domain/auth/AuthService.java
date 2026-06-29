package com.aiagent.domain.auth;

import com.aiagent.dto.LoginRequest;
import com.aiagent.dto.LoginResponse;
import com.aiagent.dto.RegisterRequest;
import com.aiagent.entity.User;
import com.aiagent.infra.exception.BusinessException;
import com.aiagent.infra.security.JwtUtil;
import com.aiagent.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 认证服务
 *
 * 小白讲解：
 * 负责用户的注册、登录、身份验证。
 * 注册时把密码加密存数据库，登录时校验密码并签发 JWT 通行证。
 *
 * 核心流程：
 * - 注册：校验用户名唯一 → 密码 BCrypt 加密 → 入库 → 签发 JWT
 * - 登录：查用户 → BCrypt 校验密码 → 签发 JWT
 *
 * 设计模式：
 * 密码加密委托给 PasswordEncoder（BCrypt），不自己实现加密逻辑。
 * 异常用 BusinessException，由 GlobalExceptionHandler 统一处理。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /**
     * 注册新用户
     *
     * 小白讲解：
     * 1. 检查用户名是否已存在
     * 2. 密码用 BCrypt 加密
     * 3. 保存到数据库
     * 4. 注册成功直接登录，返回 JWT
     *
     * @param request 注册请求（用户名、密码、昵称）
     * @return 登录响应（含 JWT）
     */
    public LoginResponse register(RegisterRequest request) {
        // 检查用户名是否已存在
        if (userMapper.findByUsername(request.getUsername()) != null) {
            throw new BusinessException(400, "用户名已存在");
        }

        // 构建用户实体，密码用 BCrypt 加密
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        // 昵称为空时默认用用户名
        user.setNickname(request.getNickname() != null ? request.getNickname() : request.getUsername());

        userMapper.insert(user);
        log.info("➕ 新用户注册: {}", user.getUsername());

        // 注册成功直接登录，返回 token
        return buildLoginResponse(user);
    }

    /**
     * 用户登录
     *
     * 小白讲解：
     * 1. 根据用户名查用户
     * 2. 用 BCrypt 校验密码（注意：不是解密，是比对密文）
     * 3. 校验通过签发 JWT
     *
     * @param request 登录请求（用户名、密码）
     * @return 登录响应（含 JWT）
     */
    public LoginResponse login(LoginRequest request) {
        User user = userMapper.findByUsername(request.getUsername());
        if (user == null) {
            throw new BusinessException(401, "用户名或密码错误");
        }

        // BCrypt 校验：把明文密码和密文比对
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }

        log.info("🔑 用户登录: {}", user.getUsername());
        return buildLoginResponse(user);
    }

    /**
     * 构建登录响应（签发 JWT）
     *
     * 小白讲解：
     * 把用户 ID 和用户名写进 JWT，设置过期时间，用密钥签名。
     * 前端拿到后保存，每次请求带上即可。
     */
    private LoginResponse buildLoginResponse(User user) {
        String token = jwtUtil.generateToken(user.getId(), user.getUsername());

        LoginResponse response = new LoginResponse();
        response.setToken(token);
        response.setUserId(user.getId());
        response.setUsername(user.getUsername());
        response.setNickname(user.getNickname());
        return response;
    }
}
