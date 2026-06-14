package com.aiagent.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 聊天请求 DTO
 * 小白讲解：前端发送聊天消息时传给后端的数据结构
 */
@Data
public class ChatRequest {

    /** 会话 ID（新会话时可以为空，后端会自动创建）*/
    private Long sessionId;

    /** 用户发送的问题/消息 */
    @NotBlank(message = "消息内容不能为空")
    private String message;

    /** 使用的模型名称（为空则用默认模型）*/
    private String modelName;

    /** 是否使用知识库回答（默认 true）*/
    private Boolean useKnowledge = true;

    /** 是否使用工具调用（默认 false）*/
    private Boolean useTools = false;
}
