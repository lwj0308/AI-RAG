package com.aiagent.llm.chatmode;

import dev.langchain4j.data.message.ChatMessage;
import java.util.List;

/**
 * 聊天模式策略接口
 *
 * 小白讲解：
 * 不同聊天模式（纯对话/RAG/工具）的消息准备逻辑不同，
 * 但调用 AI 的方式是一样的，所以把"准备消息"这个变化点抽象成接口。
 * 这就是策略模式——把变化的部分封装起来，不变的部分复用。
 *
 * 举个例子：
 * - 纯对话模式：直接把用户消息组装好
 * - RAG 模式：先检索知识库，把相关文档加到消息里
 * - 工具模式：先调用工具，把工具结果加到消息里
 *
 * 三种模式"准备消息"的方式不同，但"调用 AI"的方式完全一样。
 */
public interface ChatModeStrategy {

    /**
     * 准备发给 AI 的消息列表
     *
     * 小白讲解：
     * 每种模式在调用 AI 之前，需要准备不同的消息内容：
     * - 纯对话：用户消息原样传递
     * - RAG：用户消息 + 知识库检索结果
     * - 工具：用户消息 + 工具调用结果
     *
     * @param sessionId 会话ID（用于获取对话记忆）
     * @param userMessage 用户原始消息
     * @return 准备好的消息列表（包含系统消息、历史消息、增强后的用户消息）
     */
    List<ChatMessage> prepareMessages(long sessionId, String userMessage);

    /**
     * 获取模式名称（用于日志打印，方便区分是哪种模式在运行）
     *
     * @return 模式名称，如 "纯对话"、"RAG"、"工具"
     */
    String getModeName();
}
