package com.aiagent.controller;

import com.aiagent.dto.Result;
import com.aiagent.dto.CreateSessionRequest;
import com.aiagent.entity.ChatSession;
import com.aiagent.entity.ChatMessage;
import com.aiagent.domain.session.SessionService;
import com.aiagent.domain.message.MessageService;
import com.aiagent.infra.config.AiProperties;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 会话管理接口
 *
 * 小白讲解：
 * RESTful API 约定：
 * - GET  /sessions       → 获取会话列表
 * - POST /sessions       → 创建新会话
 * - GET  /sessions/{id}  → 获取单个会话
 * - DELETE /sessions/{id} → 删除会话
 * - GET  /sessions/{id}/messages → 获取会话的消息
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;
    private final MessageService messageService;

    /** AI 配置属性（从 application.yml 读取模型列表等配置） */
    private final AiProperties aiProperties;

    /**
     * 获取会话列表
     */
    @GetMapping("/sessions")
    public Result<List<ChatSession>> getSessions() {
        log.info("📋 获取会话列表");
        List<ChatSession> sessions = sessionService.getAll();

        // 为每个会话填充消息数量（前端显示用）
        for (ChatSession session : sessions) {
            session.setMessageCount(messageService.countBySessionId(session.getId()));
        }

        return Result.success(sessions);
    }

    /**
     * 创建新会话
     */
    @PostMapping("/sessions")
    public Result<ChatSession> createSession(@Valid @RequestBody CreateSessionRequest request) {
        ChatSession session = sessionService.create(
                request.getTitle(), request.getModelName(),
                request.getUseKnowledge(), request.getUseTools());
        return Result.success(session);
    }

    /**
     * 获取单个会话详情
     */
    @GetMapping("/sessions/{id}")
    public Result<ChatSession> getSession(@PathVariable Long id) {
        ChatSession session = sessionService.getById(id);
        if (session == null) {
            return Result.error("会话不存在");
        }
        session.setMessageCount(messageService.countBySessionId(id));
        return Result.success(session);
    }

    /**
     * 删除会话
     */
    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@PathVariable Long id) {
        log.info("🗑️ 删除会话: {}", id);
        sessionService.delete(id);
        return Result.success();
    }

    /**
     * 获取会话的消息列表
     */
    @GetMapping("/sessions/{id}/messages")
    public Result<List<ChatMessage>> getMessages(@PathVariable Long id) {
        log.info("📨 获取会话 {} 的消息列表", id);
        List<ChatMessage> messages = messageService.getBySessionId(id);
        return Result.success(messages);
    }

    /**
     * 获取模型列表（从配置文件读取，不再硬编码）
     *
     * 小白讲解：
     * 以前模型列表是写死在代码里的（qwen2.5、llama3、mistral），
     * 现在从 application.yml 的 ai.models 配置读取。
     * 你安装了哪些模型就写哪些，前端会自动展示。
     */
    @GetMapping("/models")
    public Result<List<Map<String, String>>> getModels() {
        List<Map<String, String>> models = aiProperties.getModels().stream()
                .map(m -> Map.of("name", m.getName() != null ? m.getName() : "",
                                 "description", m.getDescription() != null ? m.getDescription() : ""))
                .collect(Collectors.toList());
        return Result.success(models);
    }
}
