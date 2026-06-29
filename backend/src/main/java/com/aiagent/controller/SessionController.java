package com.aiagent.controller;

import com.aiagent.domain.session.SessionService;
import com.aiagent.dto.CreateSessionRequest;
import com.aiagent.dto.Result;
import com.aiagent.entity.ChatMessage;
import com.aiagent.entity.ChatSession;
import com.aiagent.infra.config.AiProperties;
import com.aiagent.infra.security.SecurityUtils;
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
 * - GET  /sessions       → 获取当前用户的会话列表
 * - POST /sessions       → 创建新会话
 * - GET  /sessions/{id}  → 获取单个会话（校验归属）
 * - DELETE /sessions/{id} → 删除会话（校验归属）
 * - GET  /sessions/{id}/messages → 获取会话的消息（校验归属）
 *
 * 安全说明：
 * 所有接口都从 SecurityUtils 获取当前登录用户 ID，
 * 然后传给 SessionService 做归属校验，防止越权访问别人的会话。
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    /** AI 配置属性（从 application.yml 读取模型列表等配置） */
    private final AiProperties aiProperties;

    /**
     * 获取当前用户的会话列表
     */
    @GetMapping("/sessions")
    public Result<List<ChatSession>> getSessions() {
        Long userId = SecurityUtils.getCurrentUserId();
        log.info("📋 [用户 {}] 获取会话列表", userId);
        List<ChatSession> sessions = sessionService.getAllWithMessageCount(userId);
        return Result.success(sessions);
    }

    /**
     * 创建新会话
     */
    @PostMapping("/sessions")
    public Result<ChatSession> createSession(@Valid @RequestBody CreateSessionRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        ChatSession session = sessionService.create(
                userId,
                request.getTitle(), request.getModelName(),
                request.getUseKnowledge(), request.getUseTools());
        return Result.success(session);
    }

    /**
     * 获取单个会话详情（校验归属，不属于当前用户会抛 403）
     */
    @GetMapping("/sessions/{id}")
    public Result<ChatSession> getSession(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        ChatSession session = sessionService.getByIdWithMessageCount(id, userId);
        return Result.success(session);
    }

    /**
     * 删除会话（校验归属）
     */
    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        log.info("🗑️ [用户 {}] 删除会话: {}", userId, id);
        sessionService.delete(id, userId);
        return Result.success();
    }

    /**
     * 获取会话的消息列表（校验归属）
     */
    @GetMapping("/sessions/{id}/messages")
    public Result<List<ChatMessage>> getMessages(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        log.info("📨 [用户 {}] 获取会话 {} 的消息列表", userId, id);
        List<ChatMessage> messages = sessionService.getMessagesBySessionId(id, userId);
        return Result.success(messages);
    }

    /**
     * 获取模型列表（从配置文件读取，公开接口）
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
