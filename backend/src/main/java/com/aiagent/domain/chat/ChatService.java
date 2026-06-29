package com.aiagent.domain.chat;

import com.aiagent.domain.message.MessageRole;
import com.aiagent.domain.message.MessageService;
import com.aiagent.domain.session.SessionService;
import com.aiagent.dto.ChatRequest;
import com.aiagent.entity.ChatSession;
import com.aiagent.infra.exception.BusinessException;
import com.aiagent.llm.chat.LlmChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.function.Consumer;

/**
 * 聊天服务（业务层）
 *
 * 小白讲解：
 * 这是业务逻辑的"调度中心"
 * 它不负责具体的 AI 生成，而是协调：
 * 1. 判断用户是否是新会话 → 如果是，自动创建会话
 * 2. 判断是否需要知识库 → 调用 chat / chatWithRag
 * 3. 判断是否需要工具调用 → 调用 chatWithTools
 * 4. 流式推送 AI 生成的内容给前端（SSE）
 * 5. 保存对话记录到数据库
 *
 * 安全说明：
 * 所有方法都带 userId 参数，校验会话归属后才操作，防止越权访问别人的会话。
 *
 * 设计模式：
 * 使用模板方法模式消除了 chat() 和 streamChat() 的重复代码
 * 使用 ChatMode 枚举替代字符串，类型安全，编译器检查
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final SessionService sessionService;
    private final MessageService messageService;
    private final LlmChatService aiChatService;

    /** 新会话前几条消息时自动更新标题的阈值 */
    private static final int TITLE_UPDATE_THRESHOLD = 2;

    /**
     * 执行聊天（同步版本）
     *
     * @param userId 当前用户 ID
     * @param request 聊天请求
     * @return AI 的回答
     */
    public String chat(Long userId, ChatRequest request) {
        return executeChat(userId, request, null);
    }

    /**
     * 执行聊天（流式版本 - SSE）
     *
     * @param userId 当前用户 ID
     * @param request 聊天请求
     * @param tokenConsumer 流式推送函数
     * @return 完整的回答内容
     */
    public String streamChat(Long userId, ChatRequest request, Consumer<String> tokenConsumer) {
        return executeChat(userId, request, tokenConsumer);
    }

    /**
     * 聊天模板方法：统一处理同步和流式聊天的公共逻辑
     *
     * 小白讲解：
     * 以前 chat() 和 streamChat() 有大量重复代码，
     * 模板方法把公共流程写在一个方法里，变化的部分用参数控制。
     *
     * @param userId 当前用户 ID
     * @param request 聊天请求
     * @param tokenConsumer 流式推送函数（null 表示同步调用）
     * @return 完整的回答内容
     */
    private String executeChat(Long userId, ChatRequest request, Consumer<String> tokenConsumer) {
        boolean isStream = tokenConsumer != null;

        // ============ 步骤1：确保会话存在（校验归属）============
        ChatSession session = ensureSession(userId, request);
        long sessionId = session.getId();
        request.setSessionId(sessionId);

        // ============ 步骤2：保存用户消息 ============
        messageService.save(sessionId, MessageRole.USER, request.getMessage());

        // 如果是新会话的前几条消息，用消息内容更新标题
        Integer msgCount = messageService.countBySessionId(sessionId);
        if (request.getMessage() != null && (msgCount == null || msgCount <= TITLE_UPDATE_THRESHOLD)) {
            sessionService.updateTitle(sessionId, userId, request.getMessage());
        }

        // ============ 步骤3：调用 AI 生成回答 ============
        ChatMode mode = ChatMode.fromRequest(request.getUseTools(), request.getUseKnowledge());
        log.info("{} [会话 {}] [用户 {}] 使用{}模式", isStream ? "🌊" : "💬", sessionId, userId, mode.getLabel());

        String answer;
        try {
            answer = invokeAi(sessionId, request.getMessage(), mode, tokenConsumer, isStream);
        } catch (Exception e) {
            log.error("❌ [会话 {}] AI 生成失败，保存错误消息到数据库: {}", sessionId, e.getMessage());
            String errorMessage = e instanceof BusinessException
                    ? e.getMessage()
                    : "AI 生成失败，请稍后重试";
            messageService.save(sessionId, MessageRole.ASSISTANT, errorMessage);
            throw e;
        }

        // ============ 步骤4：保存 AI 回答 ============
        messageService.save(sessionId, MessageRole.ASSISTANT, answer);

        return answer;
    }

    /**
     * 根据模式调用 AI（同步或流式）
     *
     * 小白讲解：
     * 用 ChatMode 枚举替代了字符串 switch，编译器会检查是否覆盖所有分支。
     */
    private String invokeAi(long sessionId, String message, ChatMode mode,
                            Consumer<String> tokenConsumer, boolean isStream) {
        if (isStream) {
            return invokeStreamAi(sessionId, message, mode, tokenConsumer);
        } else {
            return invokeSyncAi(sessionId, message, mode);
        }
    }

    /**
     * 同步调用 AI
     */
    private String invokeSyncAi(long sessionId, String message, ChatMode mode) {
        return switch (mode) {
            case TOOLS -> aiChatService.chatWithTools(sessionId, message);
            case RAG -> aiChatService.chatWithRag(sessionId, message);
            case PLAIN -> aiChatService.chat(sessionId, message);
        };
    }

    /**
     * 流式调用 AI
     */
    private String invokeStreamAi(long sessionId, String message, ChatMode mode,
                                   Consumer<String> tokenConsumer) {
        return switch (mode) {
            case TOOLS -> aiChatService.streamChatWithTools(sessionId, message, tokenConsumer);
            case RAG -> aiChatService.streamChatWithRag(sessionId, message, tokenConsumer);
            case PLAIN -> aiChatService.streamChat(sessionId, message, tokenConsumer);
        };
    }

    /**
     * 确保会话存在：有 sessionId 就用，没有就自动创建一个新会话
     *
     * 小白讲解：
     * 如果请求带了 sessionId，先校验这个会话是否属于当前用户（防越权）。
     * 如果没有 sessionId 或会话不存在，就创建新会话（带 userId 归属）。
     *
     * @param userId 当前用户 ID
     * @param request 聊天请求
     * @return 会话对象
     */
    private ChatSession ensureSession(Long userId, ChatRequest request) {
        if (request.getSessionId() != null) {
            ChatSession session = sessionService.getById(request.getSessionId());
            if (session != null) {
                // 校验会话归属，防止越权访问别人的会话
                if (userId != null && session.getUserId() != null
                        && !userId.equals(session.getUserId())) {
                    log.warn("⚠️ [用户 {}] 尝试在别人的会话 {} 上聊天（归属用户 {}）",
                            userId, request.getSessionId(), session.getUserId());
                    throw new BusinessException(403, "无权访问该会话");
                }
                return session;
            }
        }

        // 创建新会话（带 userId 归属）
        return sessionService.create(
                userId,
                "新对话 " + System.currentTimeMillis(),
                request.getModelName(),
                Boolean.TRUE.equals(request.getUseKnowledge()) ? 1 : 0,
                Boolean.TRUE.equals(request.getUseTools()) ? 1 : 0
        );
    }

    /**
     * 获取会话信息（校验归属）
     *
     * @param sessionId 会话 ID
     * @param userId 当前用户 ID
     * @return 会话对象
     */
    public ChatSession getSession(Long sessionId, Long userId) {
        return sessionService.getByIdWithMessageCount(sessionId, userId);
    }

    /**
     * 清空对话记忆（用户删除会话时调用，校验归属）
     *
     * @param sessionId 会话 ID
     * @param userId 当前用户 ID
     */
    public void clearChatMemory(Long sessionId, Long userId) {
        // 校验归属后再清理
        sessionService.getByIdWithMessageCount(sessionId, userId);
        aiChatService.clearMemory(sessionId);
    }
}
