package com.aiagent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体类
 *
 * 小白讲解：
 * 对应数据库表 user，存储注册用户的信息。
 * 用户登录后系统会签发一个 JWT 通行证，
 * 之后每次请求带上 JWT 就能证明身份，不用每次都查数据库。
 *
 * 密码字段存储的是 BCrypt 加密后的密文，即使数据库泄露也无法还原明文密码。
 */
@Data
@TableName("user")
public class User {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户名（登录用，唯一） */
    private String username;

    /** 密码（BCrypt 加密存储，不可逆） */
    private String password;

    /** 昵称（展示用，不传则默认为用户名） */
    private String nickname;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
