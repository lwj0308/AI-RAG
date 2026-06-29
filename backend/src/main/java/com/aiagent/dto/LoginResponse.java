package com.aiagent.dto;

import lombok.Data;

/**
 * 登录响应 DTO
 *
 * 小白讲解：登录成功后返回 JWT 通行证和用户基本信息
 * 前端拿到 token 后保存，每次请求在 Header 里带上：Authorization: Bearer <token>
 */
@Data
public class LoginResponse {

    /** JWT 通行证（前端保存，每次请求带上） */
    private String token;

    /** 用户 ID */
    private Long userId;

    /** 用户名 */
    private String username;

    /** 昵称 */
    private String nickname;

    /** token 类型（固定 Bearer） */
    private String tokenType = "Bearer";
}
