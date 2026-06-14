package com.aiagent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 聊天响应 DTO
 * 小白讲解：后端返回给前端的单条消息数据
 * 用于 SSE 流式输出，每生成一段文字就推一条给前端
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse {

    /** 消息类型：
     * - start: 开始生成
     * - content: 内容片段
     * - end: 生成完成
     * - error: 出错了
     */
    private String type;

    /** 内容文字 */
    private String content;

    /** 关联的会话 ID */
    private Long sessionId;

    /** 关联的消息 ID */
    private Long messageId;

    /**
     * 快捷创建"内容片段"类型的响应
     */
    public static ChatResponse content(String content, Long sessionId) {
        return new ChatResponse("content", content, sessionId, null);
    }

    /**
     * 快捷创建"开始"类型的响应
     */
    public static ChatResponse start(Long sessionId) {
        return new ChatResponse("start", "", sessionId, null);
    }

    /**
     * 快捷创建"结束"类型的响应
     */
    public static ChatResponse end(Long sessionId, Long messageId) {
        return new ChatResponse("end", "", sessionId, messageId);
    }

    /**
     * 快捷创建"错误"类型的响应
     */
    public static ChatResponse error(String message) {
        return new ChatResponse("error", message, null, null);
    }
}
