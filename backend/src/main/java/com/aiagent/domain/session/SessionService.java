package com.aiagent.domain.session;

import com.aiagent.entity.ChatSession;
import com.aiagent.entity.ChatMessage;
import com.aiagent.domain.message.MessageService;
import com.aiagent.infra.config.AiProperties;
import com.aiagent.mapper.ChatSessionMapper;
import com.aiagent.llm.chat.LlmChatService;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会话服务
 *
 * 小白讲解：
 * 会话（Session）就是一次"聊天窗口"
 * 比如你和 AI 聊"Java入门"，这是一个会话；聊"菜谱推荐"，又是另一个会话
 * 每个会话有自己的独立记忆，不会互相干扰
 *
 * 这个类负责会话的增删改查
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
     * @param title 会话标题（通常是用户第一条消息的摘要）
     * @param modelName 使用的模型名（如 qwen2.5, llama3）
     * @param useKnowledge 是否使用知识库
     * @param useTools 是否使用工具
     * @return 创建好的会话对象
     */
    public ChatSession create(String title, String modelName,
                              Integer useKnowledge, Integer useTools) {
        log.info("➕ 创建新会话: {}", title);

        ChatSession session = new ChatSession();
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
     * 获取所有会话列表（按创建时间倒序）
     */
    public List<ChatSession> getAll() {
        QueryWrapper<ChatSession> wrapper = new QueryWrapper<>();
        wrapper.orderByDesc("created_at");
        return sessionMapper.selectList(wrapper);
    }

    /**
     * 获取所有会话列表，并填充每个会话的消息数量
     *
     * 小白讲解：
     * 前端展示会话列表时需要显示每个会话有多少条消息，
     * 这个方法在获取会话列表的同时，把消息数量也查出来填上，
     * 避免 Controller 层直接操作 MessageService，保持职责清晰
     */
    public List<ChatSession> getAllWithMessageCount() {
        List<ChatSession> sessions = getAll();
        for (ChatSession session : sessions) {
            session.setMessageCount(messageService.countBySessionId(session.getId()));
        }
        return sessions;
    }

    /**
     * 根据 ID 获取会话
     */
    public ChatSession getById(Long id) {
        return sessionMapper.selectById(id);
    }

    /**
     * 根据 ID 获取会话，并填充消息数量
     *
     * 小白讲解：
     * 前端查看会话详情时需要知道这个会话有多少条消息，
     * 这个方法在获取会话的同时把消息数量也查出来填上
     *
     * @param id 会话 ID
     * @return 带消息数量的会话对象，不存在则返回 null
     */
    public ChatSession getByIdWithMessageCount(Long id) {
        ChatSession session = sessionMapper.selectById(id);
        if (session != null) {
            session.setMessageCount(messageService.countBySessionId(id));
        }
        return session;
    }

    /**
     * 获取某个会话的消息列表
     *
     * 小白讲解：
     * Controller 不再直接依赖 MessageService，而是通过 SessionService 来获取消息，
     * 这样 Controller 只需要关心 SessionService，职责更清晰
     *
     * @param sessionId 会话 ID
     * @return 该会话的所有消息（按时间正序）
     */
    public List<ChatMessage> getMessagesBySessionId(Long sessionId) {
        return messageService.getBySessionId(sessionId);
    }

    /**
     * 更新会话（比如修改标题、切换模型）
     */
    public void update(ChatSession session) {
        if (session == null) return;
        session.setUpdatedAt(LocalDateTime.now());
        sessionMapper.updateById(session);
    }

    /**
     * 删除会话
     * 注意：由于数据库设置了 ON DELETE CASCADE，关联的消息也会自动删除
     */
    public void delete(Long id) {
        log.info("🗑️ 删除会话: {}", id);
        llmChatService.clearMemory(id);
        sessionMapper.deleteById(id);
    }

    /**
     * 更新会话标题（当用户发送第一条消息时用消息内容作为标题）
     */
    public void updateTitle(Long sessionId, String newTitle) {
        if (newTitle == null || newTitle.isBlank()) {
            return;
        }
        // 如果标题太长，截断
        String title = newTitle.length() > MAX_TITLE_LENGTH
                ? newTitle.substring(0, MAX_TITLE_LENGTH) + "..." : newTitle;

        UpdateWrapper<ChatSession> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", sessionId).set("title", title).set("updated_at", LocalDateTime.now());
        sessionMapper.update(null, wrapper);

        log.info("📝 会话 {} 标题更新为: {}", sessionId, title);
    }
}
