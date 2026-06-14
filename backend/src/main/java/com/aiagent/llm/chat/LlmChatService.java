package com.aiagent.llm.chat;

import com.aiagent.infra.aop.LlmCall;
import com.aiagent.infra.config.AiProperties;
import com.aiagent.llm.LlmProvider;
import com.aiagent.llm.chatmode.ChatModeStrategy;
import com.aiagent.llm.chatmode.PlainChatMode;
import com.aiagent.llm.chatmode.RagChatMode;
import com.aiagent.llm.chatmode.ToolsChatMode;
import com.aiagent.memory.ChatMemoryManager;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * LLM 聊天服务（策略模式 + 模板方法重构版）
 *
 * 小白讲解：
 * 重构前：直接依赖 Ollama 的 ChatModel，切换厂商要改很多地方。
 * 重构后：只依赖 LlmProvider 接口，不关心底层用哪个厂商。
 *         切换厂商只需改 application.yml 的 ai.provider 配置。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LlmChatService {

    private final LlmProvider llmProvider;
    private final ChatMemoryManager memoryManager;
    private final AiProperties aiProperties;

    private final PlainChatMode plainChatMode;
    private final RagChatMode ragChatMode;
    private final ToolsChatMode toolsChatMode;

    /** 日志中 AI 回答的最大显示长度 */
    private static final int LOG_ANSWER_MAX_LENGTH = 100;

    // ==================== 对外 API ====================

    public String chat(long sessionId, String userMessage) {
        log.info("💬 [会话 {}] 用户: {}", sessionId, userMessage);
        return doChat(sessionId, userMessage, plainChatMode);
    }

    public String chatWithRag(long sessionId, String userMessage) {
        log.info("💬 [会话 {}] [RAG] 用户: {}", sessionId, userMessage);
        return doChat(sessionId, userMessage, ragChatMode);
    }

    public String chatWithTools(long sessionId, String userMessage) {
        log.info("💬 [会话 {}] [Tool] 用户: {}", sessionId, userMessage);
        return doChat(sessionId, userMessage, toolsChatMode);
    }

    public String streamChat(long sessionId, String userMessage, Consumer<String> tokenConsumer) {
        log.info("💬 [会话 {}] [流式] 用户: {}", sessionId, userMessage);
        return doStreamChat(sessionId, userMessage, plainChatMode, tokenConsumer);
    }

    public String streamChatWithRag(long sessionId, String userMessage, Consumer<String> tokenConsumer) {
        log.info("💬 [会话 {}] [流式RAG] 用户: {}", sessionId, userMessage);
        return doStreamChat(sessionId, userMessage, ragChatMode, tokenConsumer);
    }

    public String streamChatWithTools(long sessionId, String userMessage, Consumer<String> tokenConsumer) {
        log.info("💬 [会话 {}] [流式Tool] 用户: {}", sessionId, userMessage);
        return doStreamChat(sessionId, userMessage, toolsChatMode, tokenConsumer);
    }

    public void clearMemory(long sessionId) {
        memoryManager.clearMemory(sessionId);
    }

    // ==================== 模板方法 ====================

    /**
     * 通用同步对话方法（模板方法）
     *
     * 小白讲解：
     * 不管是纯对话、RAG 还是工具调用，流程都一样：
     * 1. 准备消息 → 2. 调用 AI → 3. 保存记忆
     */
    @LlmCall("同步对话")
    private String doChat(long sessionId, String userMessage, ChatModeStrategy chatModeStrategy) {
        List<ChatMessage> messages = chatModeStrategy.prepareMessages(sessionId, userMessage);

        // 用 Optional 链式调用安全取值，替代三层 if-null 判断
        String answer = Optional.ofNullable(llmProvider.getChatModel().chat(messages))
                .map(ChatResponse::aiMessage)
                .map(AiMessage::text)
                .orElse("");

        memoryManager.saveToMemory(sessionId, userMessage, answer);

        log.info("💡 [会话 {}] [{}] AI: {}",
                sessionId, chatModeStrategy.getModeName(),
                truncateForLog(answer, LOG_ANSWER_MAX_LENGTH));
        return answer;
    }

    /**
     * 通用流式对话方法（模板方法）
     */
    @LlmCall("流式对话")
    private String doStreamChat(long sessionId, String userMessage, ChatModeStrategy chatModeStrategy,
                                Consumer<String> tokenConsumer) {
        List<ChatMessage> messages = chatModeStrategy.prepareMessages(sessionId, userMessage);
        String answer = executeStreamRequest(sessionId, chatModeStrategy, messages, tokenConsumer);
        memoryManager.saveToMemory(sessionId, userMessage, answer);
        return answer;
    }

    /**
     * 执行流式请求并收集完整回答
     */
    private String executeStreamRequest(long sessionId, ChatModeStrategy chatModeStrategy,
                                         List<ChatMessage> messages, Consumer<String> tokenConsumer) {
        StringBuilder fullAnswer = new StringBuilder();
        AtomicReference<Throwable> errorRef = new AtomicReference<>(null);
        CountDownLatch latch = new CountDownLatch(1);

        llmProvider.getStreamingChatModel().chat(messages, new StreamingChatResponseHandler() {
            @Override
            public void onPartialResponse(String partialResponse) {
                fullAnswer.append(partialResponse);
                tokenConsumer.accept(partialResponse);
            }

            @Override
            public void onCompleteResponse(ChatResponse response) {
                log.info("💡 [会话 {}] [{}] 流式生成完成，共 {} 字符",
                        sessionId, chatModeStrategy.getModeName(), fullAnswer.length());
                latch.countDown();
            }

            @Override
            public void onError(Throwable error) {
                log.error("❌ [会话 {}] [{}] 流式生成失败: {}",
                        sessionId, chatModeStrategy.getModeName(), error.getMessage(), error);
                errorRef.set(error);
                latch.countDown();
            }
        });

        awaitStreamCompletion(latch, errorRef);
        return fullAnswer.toString();
    }

    /**
     * 等待流式生成完成，并检查是否有错误
     */
    private void awaitStreamCompletion(CountDownLatch latch, AtomicReference<Throwable> errorRef) {
        int timeout = llmProvider.getTimeout();
        try {
            if (!latch.await(timeout, TimeUnit.SECONDS)) {
                throw new RuntimeException("AI 生成超时（" + timeout + "秒），请缩短问题或稍后重试");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("AI 生成被中断", e);
        }

        if (errorRef.get() != null) {
            Throwable error = errorRef.get();
            if (error instanceof RuntimeException re) throw re;
            throw new RuntimeException("AI 生成失败: " + error.getMessage(), error);
        }
    }

    /**
     * 日志截断工具方法
     *
     * 小白讲解：
     * AI 回答可能很长，日志里只显示前 N 个字符 + "..."，
     * 避免日志刷屏。提取成方法后，其他地方也能复用。
     */
    private String truncateForLog(String text, int maxLength) {
        return text.length() > maxLength ? text.substring(0, maxLength) + "..." : text;
    }
}
