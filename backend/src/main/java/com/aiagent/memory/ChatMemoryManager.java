package com.aiagent.memory;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
 */
@Slf4j
@Component
public class ChatMemoryManager {

    /**
     * 对话记忆缓存：key = sessionId，value = 该会话的记忆
     * ChatMemory 会自动维护最近 N 条消息作为上下文
     *
     * 小白讲解：
     * 用 LinkedHashMap 实现 LRU（最近最少使用）淘汰策略。
     * 简单说就是：当缓存满了，自动把"最久没被访问"的会话踢出去，
     * 而不是像之前那样一股脑全清空。
     *
     * 原理：LinkedHashMap 有个 removeEldestEntry 方法，
     * 每次插入新元素时它会问"要不要把最老的元素删掉？"
     * 我们重写这个方法，当元素数量超过上限时返回 true，就自动淘汰了。
     *
     * 注意：accessOrder=true 表示按访问顺序排列（最近访问的排后面），
     * 这样最久没访问的就排在最前面，正好是我们要淘汰的目标。
     */
    private final Map<Long, ChatMemory> memoryStore = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, ChatMemory> eldest) {
            if (size() > MAX_MEMORY_STORE_SIZE) {
                log.info("🧹 LRU 淘汰会话记忆，sessionId: {}", eldest.getKey());
                return true;  // 返回 true = 删掉最老的条目
            }
            return false;  // 返回 false = 不删
        }
    };

    /**
     * 每个会话最多记住多少条消息（控制上下文长度，避免 token 溢出）
     */
    private static final int MEMORY_SIZE = 10;

    /** 定时清理间隔：1小时 */
    private static final long CLEANUP_INTERVAL_MS = 3_600_000L;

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
     *
     * @param sessionId 会话ID
     * @return 该会话的对话记忆
     */
    public ChatMemory getOrCreateMemory(long sessionId) {
        return memoryStore.computeIfAbsent(sessionId,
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
        memoryStore.remove(sessionId);
        log.info("🗑️ [会话 {}] 对话记忆已清除", sessionId);
    }

    /**
     * 定时清理对话记忆缓存
     * 小白讲解：LRU 淘汰已经在每次插入时自动执行了，
     * 这个定时任务作为兜底：每小时检查一次，打印当前缓存数量，
     * 如果因为某些原因缓存膨胀，就批量清理最久未使用的会话。
     */
    @Scheduled(fixedRate = CLEANUP_INTERVAL_MS)
    public void cleanupStaleMemory() {
        int size = memoryStore.size();
        if (size > MAX_MEMORY_STORE_SIZE) {
            // LRU 正常情况下不会走到这里，但作为安全兜底
            log.info("🧹 兜底清理对话记忆缓存，当前数量: {}，超过上限: {}", size, MAX_MEMORY_STORE_SIZE);
            // 移除最久未使用的一半会话（LinkedHashMap 按访问顺序排列，前面的就是最久没用的）
            int removeCount = size - MAX_MEMORY_STORE_SIZE / 2;
            var iterator = memoryStore.keySet().iterator();
            for (int i = 0; i < removeCount && iterator.hasNext(); i++) {
                Long key = iterator.next();
                iterator.remove();
                log.info("🧹 兜底淘汰会话记忆，sessionId: {}", key);
            }
        } else {
            log.debug("📋 对话记忆缓存正常，当前数量: {}/{}", size, MAX_MEMORY_STORE_SIZE);
        }
    }
}
