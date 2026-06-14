package com.aiagent.llm.chatmode;

import com.aiagent.llm.tool.ToolService;
import com.aiagent.memory.ChatMemoryManager;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.memory.ChatMemory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 工具调用对话模式
 *
 * 小白讲解：
 * 这种模式让 AI 不只能"说话"，还能"做事"。
 * 比如用户问"现在几点了？"，AI 可以调用时间工具获取真实时间；
 * 比如用户问"234 * 567 等于多少？"，AI 可以调用计算器工具算出结果。
 *
 * 这是 Agent 的核心能力：AI 不再只能"说话"，还能"做事"。
 *
 * 工作流程：
 * 1. 分析用户消息，判断是否需要调用工具
 * 2. 如果需要，调用工具并把结果拼到消息里
 * 3. 把增强后的消息发给 AI，让 AI 基于工具结果回答
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolsChatMode implements ChatModeStrategy {

    /** 对话记忆管理器（负责获取记忆、组装消息） */
    private final ChatMemoryManager memoryManager;

    /** 工具服务（负责执行具体的工具调用） */
    private final ToolService toolService;

    /**
     * 准备工具调用模式的消息列表
     *
     * 小白讲解：
     * 工具模式比纯对话多了一步——先尝试调用工具：
     * 1. 把用户消息传给 ToolService，看有没有适用的工具
     * 2. 如果有工具结果，把结果拼到用户消息前面（增强消息）
     * 3. 如果没有适用的工具，就原样传递用户消息
     * 4. 最后把消息交给 memoryManager 组装
     *
     * @param sessionId 会话ID
     * @param userMessage 用户原始消息
     * @return 组装好的消息列表（可能包含工具调用结果）
     */
    @Override
    public List<ChatMessage> prepareMessages(long sessionId, String userMessage) {
        // 尝试调用工具
        String toolResult = toolService.tryUseTools(userMessage);
        String finalMessage;

        if (toolResult != null) {
            // 使用了工具，把工具结果附加到消息中
            finalMessage =
                    "【工具调用结果】\n" + toolResult + "\n\n" +
                    "【用户问题】\n" + userMessage + "\n\n" +
                    "请基于工具调用结果回答用户问题。";
            log.info("🔧 [会话 {}] 工具结果: {}", sessionId, toolResult);
        } else {
            // 没有适用的工具，原样传递
            finalMessage = userMessage;
        }

        // 组装消息列表
        ChatMemory memory = memoryManager.getOrCreateMemory(sessionId);
        return memoryManager.buildMessages(memory, finalMessage, null);
    }

    /**
     * 获取模式名称
     *
     * @return "工具"
     */
    @Override
    public String getModeName() {
        return "工具";
    }
}
