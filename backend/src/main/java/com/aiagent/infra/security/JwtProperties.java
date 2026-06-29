package com.aiagent.infra.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置属性
 *
 * 小白讲解：
 * 从 application.yml 的 jwt 配置块读取：
 * - jwt.secret：签名密钥（生产环境必须通过环境变量 JWT_SECRET 注入）
 * - jwt.expiration：token 过期时间（毫秒）
 *
 * 设计模式：
 * 用 @ConfigurationProperties 把配置文件和代码解耦，
 * 修改配置不用改代码、不用重新编译。
 */
@Data
@Component
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

    /**
     * JWT 签名密钥
     * 小白讲解：这是用来给 JWT"盖章"的印章，知道这个密钥才能验证 JWT 真伪。
     * 生产环境必须通过环境变量 JWT_SECRET 注入，禁止使用默认值。
     * 长度要求：HS256 算法至少需要 32 字节（256 位）。
     */
    private String secret = "please-change-this-secret-key-in-production-environment-at-least-256-bits-long";

    /** JWT 过期时间（毫秒），默认 24 小时 */
    private long expiration = 86_400_000L;
}
