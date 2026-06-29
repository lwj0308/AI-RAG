package com.aiagent.domain.session;

import com.aiagent.domain.message.MessageService;
import com.aiagent.entity.ChatMessage;
import com.aiagent.entity.ChatSession;
import com.aiagent.infra.config.AiProperties;
import com.aiagent.infra.exception.BusinessException;
import com.aiagent.llm.chat.LlmChatService;
import com.aiagent.mapper.ChatSessionMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 会话服务
 *
 * 小白讲解：
 * 会话（Session）就是一次"聊天窗口"
 * 比如你和 AI 聊"Java入门"，这是一个会话；聊"菜谱推荐"，又是另一个会话
 * 每个会话有自己的独立记忆，不会互相干扰
 *
 * 这个类负责会话的增删改查，并校验会话归属（防止越权访问别人的会话）。
 *
 * 安全说明（重要）：
 * 所有查询/修改/删除操作都带 userId 参数，校验会话是否属于当前用户。
 * 这样即使有人猜到了别人的 sessionId，也无法访问或删除。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {

    private final ChatSessionMapper sessionMapper;

    /** 消息服务（用于统计会话消息数量） */
    private final MessageService messageService;

    /** AI 对话服务（删除会话时清理对话记忆） */
    private final LlmChatService llmChatService;

    /** AI 配置属性（从 application.yml 读取默认模型名等配置） */
    private final AiProperties aiProperties;

    /** 标题最大长度 */
    private static final int MAX_TITLE_LENGTH = 30;

    /**
     * 创建新会话
     *
     * @param userId 当前用户 ID（会话归属）
     * @param title 会话标题（通常是用户第一条消息的摘要）
     * @param modelName 使用的模型名（如 qwen2.5, llama3）
     * @param useKnowledge 是否使用知识库
     * @param useTools 是否使用工具
     * @return 创建好的会话对象
     */
    public ChatSession create(Long userId, String title, String modelName,
                              Integer useKnowledge, Integer useTools) {
        log.info("➕ [用户 {}] 创建新会话: {}", userId, title);

        ChatSession session = new ChatSession();
        session.setUserId(userId);
        session.setTitle(title);
        session.setModelName(modelName != null ? modelName : aiProperties.getDefaultModel());
        session.setUseKnowledge(useKnowledge != null ? useKnowledge : 1);
        session.setUseTools(useTools != null ? useTools : 0);
        session.setCreatedAt(LocalDateTime.now());
        session.setUpdatedAt(LocalDateTime.now());

        sessionMapper.insert(session);
        log.info("✅ 会话创建成功，ID: {}", session.getId());
        return session;
    }

    /**
     * 获取当前用户的所有会话列表（按创建时间倒序）
     *
     * 小白讲解：只返回属于当前用户的会话，不会看到别人的。
     *
     * @param userId 当前用户 ID
     * @return 该用户的会话列表
     */
    public List<ChatSession> getAll(Long userId) {
        QueryWrapper<ChatSession> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId).orderByDesc("created_at");
        return sessionMapper.selectList(wrapper);
    }

    /**
     * 获取当前用户的会话列表，并填充每个会话的消息数量
     *
     * 小白讲解：
     * 前端展示会话列表时需要显示每个会话有多少条消息。
     *
     * 性能优化（修复 N+1 查询问题）：
     * 以前用 for 循环逐个调用 countBySessionId，N 个会话就执行 N+1 次 SQL。
     * 现在先用一条 SQL 把所有会话的消息数批量查出来，再一次性填进去，
     * 不管用户有多少个会话，总共只执行 2 次 SQL（1 次会话列表 + 1 次消息数统计）。
     *
     * @param userId 当前用户 ID
     * @return 带消息数量的会话列表
     */
    public List<ChatSession> getAllWithMessageCount(Long userId) {
        List<ChatSession> sessions = getAll(userId);
        if (sessions.isEmpty()) {
            return sessions;
        }
        // 收集所有 sessionId，一次性批量查询消息数量
        List<Long> sessionIds = sessions.stream().map(ChatSession::getId).collect(Collectors.toList());
        Map<Long, Integer> countMap = messageService.countBySessionIds(sessionIds);
        // 填充每个会话的消息数（未在 countMap 中的视为 0 条）
        for (ChatSession session : sessions) {
            session.setMessageCount(countMap.getOrDefault(session.getId(), 0));
        }
        return sessions;
    }

    /**
     * 根据 ID 获取会话（内部使用，不做归属校验）
     *
     * 小白讲解：这个方法只在 Service 内部用，外部应该用 getByIdWithMessageCount 等带校验的方法。
     *
     * @param id 会话 ID
     * @return 会话对象，不存在返回 null
     */
    public ChatSession getById(Long id) {
        return sessionMapper.selectById(id);
    }

    /**
     * 获取会话并校验归属（私有方法，内部复用）
     *
     * 小白讲解：
     * 这是"门卫"方法，所有需要操作特定会话的方法都先调用它。
     * 它检查：会话存在 + 属于当前用户，否则抛异常。
     * 这样集中校验，避免每个方法都写一遍 if 判断。
     *
     * @param sessionId 会话 ID
     * @param userId 当前用户 ID
     * @return 校验通过的会话对象
     * @throws BusinessException 会话不存在或无权访问
     */
    private ChatSession getOwnedSession(Long sessionId, Long userId) {
        ChatSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(404, "会话不存在");
        }
        // 校验归属：会话的 userId 必须等于当前用户 ID
        // 兼容历史数据（user_id 为 NULL）：不拦截，但新数据必须有归属
        if (userId != null && session.getUserId() != null && !userId.equals(session.getUserId())) {
            log.warn("⚠️ [用户 {}] 尝试访问不属于自己的会话 {}（归属用户 {}）",
                    userId, sessionId, session.getUserId());
            throw new BusinessException(403, "无权访问该会话");
        }
        return session;
    }

    /**
     * 根据 ID 获取会话，并校验归属
     *
     * @param id 会话 ID
     * @param userId 当前用户 ID
     * @return 带消息数量的会话对象
     * @throws BusinessException 会话不存在或无权访问
     */
    public ChatSession getByIdWithMessageCount(Long id, Long userId) {
        ChatSession session = getOwnedSession(id, userId);
        session.setMessageCount(messageService.countBySessionId(id));
        return session;
    }

    /**
     * 获取某个会话的消息列表（校验归属）
     *
     * 小白讲解：
     * Controller 通过 SessionService 获取消息，职责清晰。
     * 校验会话归属后，才返回消息列表。
     *
     * @param sessionId 会话 ID
     * @param userId 当前用户 ID
     * @return 该会话的所有消息（按时间正序）
     */
    public List<ChatMessage> getMessagesBySessionId(Long sessionId, Long userId) {
        // 先校验会话归属，再返回消息
        getOwnedSession(sessionId, userId);
        return messageService.getBySessionId(sessionId);
    }

    /**
     * 更新会话（校验归属）
     *
     * 小白讲解：传入 null 时记录日志，不再静默忽略，方便排查问题。
     *
     * @param userId 当前用户 ID
     * @param session 要更新的会话对象
     */
    public void update(Long userId, ChatSession session) {
        if (session == null) {
            log.warn("⚠️ update 接收到 null session，已忽略");
            return;
        }
        getOwnedSession(session.getId(), userId);
        session.setUpdatedAt(LocalDateTime.now());
        sessionMapper.updateById(session);
    }

    /**
     * 删除会话（校验归属）
     * 注意：由于数据库设置了 ON DELETE CASCADE，关联的消息也会自动删除
     *
     * @param id 会话 ID
     * @param userId 当前用户 ID
     * @throws BusinessException 会话不存在或无权访问
     */
    public void delete(Long id, Long userId) {
        getOwnedSession(id, userId);
        log.info("🗑️ [用户 {}] 删除会话: {}", userId, id);
        llmChatService.clearMemory(id);
        sessionMapper.deleteById(id);
    }

    /**
     * 更新会话标题（校验归属）
     * 当用户发送第一条消息时，用消息内容作为标题
     *
     * @param sessionId 会话 ID
     * @param userId 当前用户 ID
     * @param newTitle 新标题
     */
    public void updateTitle(Long sessionId, Long userId, String newTitle) {
        if (newTitle == null || newTitle.isBlank()) {
            return;
        }
        getOwnedSession(sessionId, userId);

        // 如果标题太长，截断
        String title = newTitle.length() > MAX_TITLE_LENGTH
                ? newTitle.substring(0, MAX_TITLE_LENGTH) + "..." : newTitle;

        UpdateWrapper<ChatSession> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", sessionId).set("title", title).set("updated_at", LocalDateTime.now());
        sessionMapper.update(null, wrapper);

        log.info("📝 会话 {} 标题更新为: {}", sessionId, title);
    }
}
