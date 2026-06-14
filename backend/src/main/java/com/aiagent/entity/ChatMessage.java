package com.aiagent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息实体类
 * 小白讲解：对应数据库表 chat_message
 * 每条消息要么是用户发的（role=user），要么是 AI 回复的（role=assistant）
 */
@Data
@TableName("chat_message")
public class ChatMessage {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属会话的 ID */
    private Long sessionId;

    /** 角色：user=用户发的，assistant=AI 回复的，system=系统消息 */
    private String role;

    /** 消息内容 */
    private String content;

    /** 消耗的 token 数量（统计用）*/
    private Integer tokenCount;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
