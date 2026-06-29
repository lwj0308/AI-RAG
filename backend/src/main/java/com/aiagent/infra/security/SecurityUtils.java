package com.aiagent.infra.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 安全上下文工具类
 *
 * 小白讲解：
 * 方便从 Spring Security 上下文中获取当前登录用户 ID。
 * Controller 层调用 SecurityUtils.getCurrentUserId() 就能拿到当前用户，
 * 不用每个地方都写一遍 SecurityContextHolder 的获取逻辑。
 *
 * 设计模式：
 * 工具类 final + 私有构造器，禁止实例化和继承，纯静态方法提供。
 */
public final class SecurityUtils {

    private SecurityUtils() {}

    /**
     * 获取当前登录用户 ID
     *
     * 小白讲解：
     * JWT 过滤器解析 token 后会把用户 ID 放进 Spring Security 上下文，
     * 这里取出来返回。如果没登录或 token 无效，返回 null。
     *
     * @return 当前用户 ID，未登录返回 null
     */
    public static Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof Long userId) {
            return userId;
        }
        return null;
    }
}
