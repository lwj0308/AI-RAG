package com.aiagent.infra.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具类
 *
 * 小白讲解：
 * JWT (JSON Web Token) 就像一张"电子通行证"。
 * 用户登录成功后，服务器发一个 JWT 给前端，前端每次请求都带上它。
 * 服务器通过验证 JWT 就知道是哪个用户，不用每次都查数据库。
 *
 * JWT 由三部分组成：Header.Payload.Signature，用 . 分隔
 * - Header：算法类型（如 HS256）
 * - Payload：用户 ID、用户名、过期时间
 * - Signature：签名，防止被篡改
 *
 * 设计模式：
 * 把 JWT 的生成、解析、校验封装在一个工具类中，
 * 业务代码只调用 generateToken / extractUserId，不关心底层细节。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtUtil {

    private final JwtProperties jwtProperties;

    /**
     * 生成 JWT
     *
     * 小白讲解：
     * 把用户 ID 和用户名写进 JWT，设置过期时间，用密钥签名。
     * 签名后任何篡改都会导致验证失败。
     *
     * @param userId 用户 ID
     * @param username 用户名
     * @return JWT 字符串
     */
    public String generateToken(Long userId, String username) {
        Date now = new Date();
        Date expirationDate = new Date(now.getTime() + jwtProperties.getExpiration());

        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .issuedAt(now)
                .expiration(expirationDate)
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * 解析并验证 JWT
     *
     * @param token JWT 字符串
     * @return Claims（包含用户 ID、用户名等信息）
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 从 token 中提取用户 ID
     *
     * @param token JWT 字符串
     * @return 用户 ID
     */
    public Long extractUserId(String token) {
        Claims claims = parseToken(token);
        return Long.parseLong(claims.getSubject());
    }

    /**
     * 判断 token 是否过期
     *
     * @param token JWT 字符串
     * @return true 表示已过期或无效，false 表示有效
     */
    public boolean isTokenExpired(String token) {
        try {
            return parseToken(token).getExpiration().before(new Date());
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * 获取签名密钥
     *
     * 小白讲解：
     * 把字符串密钥转成 SecretKey 对象，用于签名和验证。
     * Keys.hmacShaKeyFor 要求密钥至少 32 字节（HS256 算法要求）。
     */
    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
    }
}
