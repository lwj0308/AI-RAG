package com.aiagent.infra.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

/**
 * JWT 认证过滤器
 *
 * 小白讲解：
 * 每次请求过来时，这个过滤器会检查请求头里有没有 JWT。
 * 有就解析出用户信息，告诉 Spring Security"这是谁"。
 * 没有就放行，让后续的 Security 配置决定是否拦截。
 *
 * 工作流程：
 * 1. 从请求头 Authorization 字段提取 Bearer token
 * 2. 解析 token 拿到用户 ID 和用户名
 * 3. 把用户信息塞进 Spring Security 上下文
 * 4. 后续 Controller 通过 SecurityUtils.getCurrentUserId() 就能拿到当前用户
 *
 * 设计模式：
 * 继承 OncePerRequestFilter，保证每个请求只过滤一次（不会重复执行）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;

    /** 请求头中的 Authorization 字段前缀 */
    private static final String BEARER_PREFIX = "Bearer ";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                     HttpServletResponse response,
                                     FilterChain filterChain) throws ServletException, IOException {
        String token = extractToken(request);

        // 有 token 且未过期时，解析并设置认证信息
        if (StringUtils.hasText(token) && !jwtUtil.isTokenExpired(token)) {
            try {
                Claims claims = jwtUtil.parseToken(token);
                Long userId = Long.parseLong(claims.getSubject());
                String username = claims.get("username", String.class);

                // 把用户信息放入 Spring Security 上下文
                // principal = 用户 ID，后续通过 SecurityUtils 获取
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        userId, null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (Exception e) {
                log.warn("⚠️ JWT 解析失败: {}", e.getMessage());
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }

    /**
     * 从请求头提取 JWT
     *
     * 小白讲解：
     * 前端发请求时会在 Header 里带：Authorization: Bearer xxxxx.yyyyy.zzzzz
     * 这里把 "Bearer " 前缀去掉，只留下 token 部分。
     */
    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length());
        }
        return null;
    }
}
