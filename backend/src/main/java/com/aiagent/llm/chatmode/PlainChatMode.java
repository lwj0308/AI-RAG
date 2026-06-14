package com.aiagent.llm.chatmode;

import com.aiagent.memory.ChatMemoryManager;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.memory.ChatMemory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 纯对话模式
 *
 * 小白讲解：
 * 这是最简单的聊天模式——用户说什么，就原样发给 AI。
 * 不检索知识库，不调用工具，纯粹的"你问我答"。
 *
 * 举个例子：
 * 用户："今天心情不好" → AI："怎么了？有什么可以帮你的吗？"
 * 用户："讲个笑话" → AI："好的，从前有座山..."
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlainChatMode implements ChatModeStrategy {

    /** 对话记忆管理器（负责获取记忆、组装消息） */
    private final ChatMemoryManager memoryManager;

    /**
     * 准备纯对话的消息列表
     *
     * 小白讲解：
     * 纯对话模式最简单，直接把用户消息传给 memoryManager 组装就行：
     * 系统消息 + 历史消息 + 用户消息，完事！
     *
     * @param sessionId 会话ID
     * @param userMessage 用户原始消息
     * @return 组装好的消息列表
     */
    @Override
    public List<ChatMessage> prepareMessages(long sessionId, String userMessage) {
        ChatMemory memory = memoryManager.getOrCreateMemory(sessionId);
        return memoryManager.buildMessages(memory, userMessage, null);
    }

    /**
     * 获取模式名称
     *
     * @return "纯对话"
     */
    @Override
    public String getModeName() {
        return "纯对话";
    }
}
