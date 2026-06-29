package com.aiagent.infra.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JwtUtil 单元测试
 *
 * 小白讲解：
 * 测试 JWT 工具类的生成、解析、过期判断等核心逻辑。
 * 这些测试不依赖 Spring 容器，直接 new 对象 + 真实密钥，保证 JWT 链路正确。
 *
 * 测试覆盖：
 * - 正常生成/解析 token
 * - 从 token 提取用户 ID
 * - 过期 token 识别
 * - 非法 token（篡改/格式错误）识别
 */
class JwtUtilTest {

    private JwtUtil jwtUtil;
    private JwtProperties jwtProperties;

    /**
     * 测试前准备：构造真实的 JwtProperties 和 JwtUtil
     * 小白讲解：用一个固定的密钥，方便测试断言
     */
    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties();
        // 测试用密钥：至少 32 字节（HS256 要求）
        jwtProperties.setSecret("test-secret-key-for-unit-test-at-least-256-bits-long-aaa");
        jwtProperties.setExpiration(1000L); // 1 秒过期，方便测过期场景
        jwtUtil = new JwtUtil(jwtProperties);
    }

    @Test
    @DisplayName("generateToken_正常生成_可解析出 userId 和 username")
    void generateToken_正常生成_可解析出userId和Username() {
        String token = jwtUtil.generateToken(123L, "alice");

        assertThat(token).isNotNull().isNotEmpty();
        Claims claims = jwtUtil.parseToken(token);
        assertThat(claims.getSubject()).isEqualTo("123");
        assertThat(claims.get("username")).isEqualTo("alice");
    }

    @Test
    @DisplayName("extractUserId_合法token_返回正确userId")
    void extractUserId_合法token_返回正确UserId() {
        String token = jwtUtil.generateToken(9527L, "zhangsan");

        Long userId = jwtUtil.extractUserId(token);

        assertThat(userId).isEqualTo(9527L);
    }

    @Test
    @DisplayName("isTokenExpired_未过期_返回false")
    void isTokenExpired_未过期_返回False() {
        // 重新构造一个长过期时间的工具，确保未过期
        jwtProperties.setExpiration(3_600_000L); // 1 小时
        jwtUtil = new JwtUtil(jwtProperties);

        String token = jwtUtil.generateToken(1L, "u");

        assertThat(jwtUtil.isTokenExpired(token)).isFalse();
    }

    @Test
    @DisplayName("isTokenExpired_已过期_返回true")
    void isTokenExpired_已过期_返回True() throws InterruptedException {
        // expiration = 1 秒
        String token = jwtUtil.generateToken(1L, "u");
        // 等待超过 1 秒，让 token 过期
        Thread.sleep(1100);

        assertThat(jwtUtil.isTokenExpired(token)).isTrue();
    }

    @Test
    @DisplayName("isTokenExpired_篡改token_返回true")
    void isTokenExpired_篡改token_返回True() {
        String token = jwtUtil.generateToken(1L, "u");
        // 篡改：把尾部字符替换掉
        String tampered = token.substring(0, token.length() - 2) + "XX";

        assertThat(jwtUtil.isTokenExpired(tampered)).isTrue();
    }

    @Test
    @DisplayName("isTokenExpired_非法格式token_返回true")
    void isTokenExpired_非法格式token_返回True() {
        assertThat(jwtUtil.isTokenExpired("not.a.valid.jwt")).isTrue();
        assertThat(jwtUtil.isTokenExpired("")).isTrue();
        assertThat(jwtUtil.isTokenExpired(null)).isTrue();
    }

    @Test
    @DisplayName("parseToken_篡改token_抛异常")
    void parseToken_篡改token_抛异常() {
        String token = jwtUtil.generateToken(1L, "u");
        String tampered = token.substring(0, token.length() - 2) + "XX";

        assertThatThrownBy(() -> jwtUtil.parseToken(tampered))
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("parseToken_不同密钥签发的token_验证失败")
    void parseToken_不同密钥_验证失败() {
        // 用 A 密钥签发
        jwtProperties.setSecret("key-A-aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        jwtUtil = new JwtUtil(jwtProperties);
        String token = jwtUtil.generateToken(1L, "u");

        // 用 B 密钥解析
        jwtProperties.setSecret("key-B-bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb");
        jwtUtil = new JwtUtil(jwtProperties);

        assertThatThrownBy(() -> jwtUtil.parseToken(token))
                .isInstanceOf(Exception.class);
    }
}
