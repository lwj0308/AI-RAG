package com.aiagent.infra.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security 配置
 *
 * 小白讲解：
 * 这是"安全门卫"的总配置，定义了：
 * 1. 哪些接口需要登录（受保护），哪些公开访问（如登录、注册接口）
 * 2. 用 JWT 而不是 session 管理登录状态（无状态）
 * 3. 密码用 BCrypt 加密
 * 4. CORS 跨域放行
 *
 * 设计模式：
 * 用配置类集中管理安全策略，符合"开闭原则"——修改安全规则只改这里。
 * Spring Security 的过滤器链就是责任链模式的典型应用。
 */
@Slf4j
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    /**
     * 安全过滤链配置
     *
     * 小白讲解：
     * 定义了请求的"安检流程"：
     * - 关闭 CSRF（JWT 无状态，不需要 CSRF 防护）
     * - 开启 CORS（让前端能跨域访问）
     * - 无状态会话（不用 session，每个请求独立验证 JWT）
     * - 公开接口放行，其他接口必须登录
     * - 在标准账号密码过滤器之前插入 JWT 过滤器
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // 关闭 CSRF（JWT 无状态，不需要 CSRF 防护）
            .csrf(csrf -> csrf.disable())
            // CORS 配置（沿用 WebConfig 的配置）
            .cors(cors -> {})
            // 无状态会话（不用 session，每个请求独立验证 JWT）
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // 接口权限配置
            .authorizeHttpRequests(auth -> auth
                // 登录、注册接口：公开访问
                .requestMatchers("/api/auth/**").permitAll()
                // 健康检查接口：公开访问
                .requestMatchers("/api/health").permitAll()
                // OPTIONS 预检请求：放行（CORS 需要）
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // 其他所有接口：必须登录
                .anyRequest().authenticated()
            )
            // 在标准账号密码过滤器之前插入 JWT 过滤器
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * 密码编码器（BCrypt 加密）
     *
     * 小白讲解：
     * BCrypt 是单向加密，不可逆，即使数据库泄露也无法还原明文密码。
     * 每次加密会生成不同的盐（salt），所以同样的密码加密后结果也不同。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 认证管理器（供 AuthService 登录时使用）
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
