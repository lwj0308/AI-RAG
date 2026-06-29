package com.aiagent.memory;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.RemovalCause;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 对话记忆管理器
 *
 * 小白讲解：
 * 这个类专门负责"记住对话历史"这件事。
 * 之前这些逻辑都挤在 OllamaChatService 里，现在单独拎出来，
 * 好处是：OllamaChatService 和各种 ChatMode 都能用它，不用互相依赖。
 *
 * 核心能力：
 * 1. 为每个会话维护一份记忆（最近 N 条消息）
 * 2. 组装发给 AI 的消息列表（系统消息 + 历史消息 + 当前用户消息）
 * 3. 把问答记录保存到记忆中
 * 4. 清空/清理过期记忆
 *
 * 线程安全说明（重要修复）：
 * 重构前用 LinkedHashMap 存储记忆，被 SSE 线程池并发访问时存在线程安全问题
 * （computeIfAbsent 在非并发 Map 上可能死循环，迭代器并发修改会抛异常）。
 * 重构后改用 Caffeine 缓存：线程安全、自带 LRU 淘汰、并发性能高。
 *
 * 设计模式：
 * Caffeine 缓存替代了"手写 LinkedHashMap + LRU 淘汰 + @Scheduled 定时清理"，
 * 把"缓存管理"这件复杂的事交给成熟的库，业务代码更简洁可靠。
 */
@Slf4j
@Service
public class ChatMemoryManager {

    /**
     * 对话记忆缓存：key = sessionId，value = 该会话的记忆
     * ChatMemory 会自动维护最近 N 条消息作为上下文
     *
     * 小白讲解：
     * 用 Caffeine 缓存替代了之前的 LinkedHashMap。
     * Caffeine 是 Java 最强的高性能本地缓存库，自带：
     * - 线程安全（多个 SSE 线程并发访问不会出问题）
     * - LRU 淘汰（超过 maximumSize 自动移除最久未使用的会话）
     * - 细粒度并发控制（性能比 synchronized 高很多）
     *
     * 就像一个智能书架：书多了自动腾位置，多人同时取书也不乱。
     */
    private final Cache<Long, ChatMemory> memoryStore = Caffeine.newBuilder()
            .maximumSize(MAX_MEMORY_STORE_SIZE)
            .removalListener((Long key, ChatMemory value, RemovalCause cause) -> {
                log.info("🧹 LRU 淘汰会话记忆，sessionId: {}，原因: {}", key, cause);
            })
            .build();

    /**
     * 每个会话最多记住多少条消息（控制上下文长度，避免 token 溢出）
     */
    private static final int MEMORY_SIZE = 10;

    /** 最大缓存会话数（超过此数触发 LRU 淘汰，移除最久未使用的会话） */
    private static final int MAX_MEMORY_STORE_SIZE = 100;

    /**
     * 系统提示词（System Prompt）
     * 小白讲解：这是给 AI 的"人设设定"，告诉它应该怎么回答问题
     */
    private static final String SYSTEM_PROMPT =
            "你是一个乐于助人的 AI 助手，名叫 AI Agent。" +
            "请用简洁、友好的中文回答用户的问题。" +
            "如果使用了知识库中的信息，请标注引用来源。" +
            "如果你不确定答案，就直接说不知道，不要编造答案。";

    /**
     * 获取或创建会话记忆
     *
     * 小白讲解：
     * 每个会话（sessionId）有自己的记忆空间。
     * 如果是第一次对话，就创建一个新的记忆；如果已经有了，直接返回。
     * Caffeine 的 get(key, mappingFunction) 是原子操作，并发安全。
     *
     * @param sessionId 会话ID
     * @return 该会话的对话记忆
     */
    public ChatMemory getOrCreateMemory(long sessionId) {
        return memoryStore.get(sessionId,
                id -> MessageWindowChatMemory.withMaxMessages(MEMORY_SIZE));
    }

    /**
     * 组装发给模型的消息列表
     *
     * 小白讲解：
     * 每次调用 AI 时，需要把三类消息按顺序拼起来：
     * 1. 系统消息 —— 告诉 AI 它是谁、该怎么回答
     * 2. 历史消息 —— 之前的对话记录（让 AI 有上下文）
     * 3. 当前用户消息 —— 用户这次说的话
     *
     * @param memory 对话记忆（包含历史消息）
     * @param userMessage 当前用户消息
     * @param systemPrompt 自定义系统提示词（为 null 时使用默认的）
     * @return 拼好的消息列表，可以直接发给 AI
     */
    public List<ChatMessage> buildMessages(ChatMemory memory, String userMessage, String systemPrompt) {
        List<ChatMessage> messages = new ArrayList<>();

        // 系统消息（设定 AI 人设）
        messages.add(SystemMessage.from(systemPrompt != null ? systemPrompt : SYSTEM_PROMPT));

        // 历史消息（从 ChatMemory 中获取）
        messages.addAll(memory.messages());

        // 当前用户消息
        messages.add(UserMessage.from(userMessage));

        return messages;
    }

    /**
     * 把一轮问答记录保存到记忆中
     *
     * 小白讲解：
     * AI 回答完之后，要把"用户问了什么"和"AI 回答了什么"都记下来，
     * 这样下次对话时 AI 才知道之前聊了什么。
     *
     * @param sessionId 会话ID
     * @param userMessage 用户的原始消息
     * @param aiAnswer AI 的回答
     */
    public void saveToMemory(long sessionId, String userMessage, String aiAnswer) {
        ChatMemory memory = getOrCreateMemory(sessionId);
        if (userMessage != null) {
            memory.add(UserMessage.from(userMessage));
        }
        if (aiAnswer != null) {
            memory.add(AiMessage.from(aiAnswer));
        }
    }

    /**
     * 清空某个会话的记忆（用户删除会话时调用）
     *
     * @param sessionId 会话ID
     */
    public void clearMemory(long sessionId) {
        memoryStore.invalidate(sessionId);
        log.info("🗑️ [会话 {}] 对话记忆已清除", sessionId);
    }
}
