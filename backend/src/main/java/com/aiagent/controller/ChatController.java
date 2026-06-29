package com.aiagent.controller;

import com.aiagent.infra.exception.BusinessException;
import com.aiagent.infra.security.SecurityUtils;
import com.aiagent.dto.Result;
import com.aiagent.dto.ChatRequest;
import com.aiagent.dto.ChatResponse;
import com.aiagent.entity.ChatSession;
import com.aiagent.domain.chat.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * 聊天接口（核心接口！）
 *
 * 小白讲解：
 * 这个 Controller 提供两种聊天方式：
 *
 * 1. POST /chat - 普通接口（一次性返回完整回答）
 *    优点：简单，前端好处理
 *    缺点：用户要等很久才能看到回答
 *
 * 2. GET  /chat-stream - SSE 流式接口（一边生成一边推送）
 *    优点：体验好，像 ChatGPT 一样实时显示
 *    缺点：实现稍复杂，前端要用 EventSource
 *
 * SSE (Server-Sent Events) 是一种轻量级的服务器推送技术
 * 就是：浏览器建立一个连接，服务器通过这个连接持续发送消息
 * 服务器不关闭连接，有新内容就"推"过来
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    /** SSE 连接超时时间：5 分钟 */
    private static final long SSE_TIMEOUT_MS = 5 * 60 * 1000L;

    /**
     * SSE 流式推送专用线程池（由 Spring 托管，支持优雅停机）
     * 小白讲解：不再直接 new，而是从 Spring 容器中获取
     * 这样应用关闭时，Spring 会自动调用 @PreDestroy 优雅停机
     */
    @Qualifier("sseExecutor")
    private final ExecutorService sseExecutor;

    /**
     * 普通聊天接口（非流式）
     * 传入用户消息，返回完整的 AI 回答
     *
     * 小白讲解：
     * 从 SecurityContext 拿到当前登录用户 ID，传给 ChatService 校验会话归属。
     * 这样即便前端伪造别人的 sessionId，后端也能识别并拒绝（防越权）。
     */
    @PostMapping("/chat")
    public Result<String> chat(@Valid @RequestBody ChatRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        log.info("💬 收到聊天请求，userId={}, sessionId={}", userId, request.getSessionId());

        String answer = chatService.chat(userId, request);
        return Result.success(answer);
    }

    /**
     * 流式聊天接口（SSE - Server Sent Events）
     *
     * 小白讲解：
     * SseEmitter 是 Spring MVC 提供的流式输出工具
     * 它会建立一个 HTTP 连接，然后不断往里面写内容
     * 每写一段，前端就能立刻收到一段，实现"打字"效果
     *
     * 重要修复：
     * 1. 注册 onTimeout/onError 回调，防止 Spring MVC 走 GlobalExceptionHandler
     *    否则后端返回 JSON 格式的 HTTP 500，前端收到非 SSE 格式就报"连接失败"
     * 2. 用 sseStopped 标志统一控制：超时/出错/客户端断开 都会停止生成
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public SseEmitter streamChat(@Valid @RequestBody ChatRequest request) {

        Long userId = SecurityUtils.getCurrentUserId();
        log.info("🌊 [SSE] 收到流式请求，userId={}, sessionId={}, message={}",
                userId, request.getSessionId(), request.getMessage());

        // 创建 SSE 连接（超时 5 分钟，给模型足够的生成时间）
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);

        // SSE 连接状态标志：true 表示连接已断开，应该停止生成
        AtomicBoolean sseStopped = new AtomicBoolean(false);

        // 注册 SSE 生命周期回调
        registerSseCallbacks(emitter, sseStopped);

        // 使用线程池处理 AI 生成（携带 userId 用于会话归属校验）
        sseExecutor.submit(() -> executeStreamTask(emitter, sseStopped, request, userId));

        return emitter;
    }

    /**
     * 注册 SSE 生命周期回调（超时/出错/完成）
     *
     * 小白讲解：
     * 如果不注册这些回调，当 SSE 连接超时或出错时，
     * Spring MVC 会走默认的错误处理管道，返回 JSON 格式的 HTTP 500，
     * 前端收到后就会报"连接失败"。注册回调后就不会走 GlobalExceptionHandler 了。
     *
     * @param emitter SSE 发射器
     * @param sseStopped 连接停止标志
     */
    private void registerSseCallbacks(SseEmitter emitter, AtomicBoolean sseStopped) {
        // 超时回调
        emitter.onTimeout(() -> {
            sseStopped.set(true);
            log.warn("⏰ [SSE] 连接超时，停止生成");
            sendSseEvent(emitter, ChatResponse.error("生成超时，请缩短问题或稍后重试"));
            sendSseEvent(emitter, ChatResponse.end(-1L, null));
            emitter.complete();
        });

        // 错误回调（如客户端断开）
        emitter.onError((ex) -> {
            sseStopped.set(true);
            log.warn("🔌 [SSE] 连接出错: {}", ex.getMessage());
            emitter.complete();
        });

        // 完成回调：连接正常关闭后清理
        emitter.onCompletion(() -> {
            sseStopped.set(true);
            log.debug("🏁 [SSE] 连接已关闭");
        });
    }

    /**
     * 执行流式生成任务（在线程池中运行）
     *
     * 小白讲解：
     * 这个方法在独立线程中执行，负责：
     * 1. 发送开始标记
     * 2. 调用 AI 流式生成，每收到一个 token 就推给前端
     * 3. 发送结束标记
     * 4. 出错时发送错误标记
     *
     * @param emitter SSE 发射器
     * @param sseStopped 连接停止标志
     * @param request 聊天请求
     * @param userId 当前登录用户 ID（用于校验会话归属，防越权）
     */
    private void executeStreamTask(SseEmitter emitter, AtomicBoolean sseStopped, ChatRequest request, Long userId) {
        try {
            // 推送开始标记
            sendSseEvent(emitter, ChatResponse.start(null));

            AtomicReference<Long> finalSessionId = new AtomicReference<>(null);

            // 创建 token 消费者：每收到一个 token 就推给前端
            Consumer<String> tokenConsumer = createTokenConsumer(emitter, sseStopped, finalSessionId);

            // 调用流式生成（真流式：模型每生成一个 token 就推给前端）
            // 传入 userId 用于在 ensureSession 中校验会话归属
            String answer = chatService.streamChat(userId, request, tokenConsumer);

            // 如果 SSE 连接已断开，直接完成
            if (sseStopped.get()) {
                emitter.complete();
                return;
            }

            // 推送结束标记
            long finalSid = Optional.ofNullable(request.getSessionId()).orElse(-1L);
            sendSseEvent(emitter, ChatResponse.end(finalSid, null));
            emitter.complete();
            log.info("✅ [SSE] 流式生成完成，共 {} 字符", answer != null ? answer.length() : 0);

        } catch (Exception e) {
            handleStreamError(emitter, sseStopped, e);
        }
    }

    /**
     * 创建 token 消费者：每收到一个 token 就通过 SSE 推给前端
     *
     * 小白讲解：
     * 这个 Consumer 就是"怎么把 AI 吐出来的字推给前端"的逻辑。
     * 如果 SSE 连接已断开，就不再推送了。
     *
     * @param emitter SSE 发射器
     * @param sseStopped 连接停止标志
     * @param finalSessionId 最终的会话 ID（流式生成过程中会更新）
     * @return token 消费者函数
     */
    private Consumer<String> createTokenConsumer(SseEmitter emitter, AtomicBoolean sseStopped,
                                                  AtomicReference<Long> finalSessionId) {
        return (token) -> {
            if (sseStopped.get()) return;
            try {
                ChatResponse resp = ChatResponse.content(token, finalSessionId.get());
                emitter.send(SseEmitter.event()
                        .name("message")
                        .data(resp, MediaType.APPLICATION_JSON));
            } catch (IOException e) {
                sseStopped.set(true);
                log.warn("SSE 连接已断开，停止生成");
            }
        };
    }

    /**
     * 处理流式生成过程中的错误
     *
     * 小白讲解：
     * 生成过程中如果出错了，要告诉前端"出错了"，而不是让前端一直等。
     * 发送 error 事件 + end 事件，前端收到后就会显示错误消息并停止加载动画。
     *
     * @param emitter SSE 发射器
     * @param sseStopped 连接停止标志
     * @param e 异常
     */
    private void handleStreamError(SseEmitter emitter, AtomicBoolean sseStopped, Exception e) {
        log.error("❌ [SSE] 生成失败: {}", e.getMessage(), e);
        if (!sseStopped.get()) {
            String userMessage = e instanceof BusinessException ? e.getMessage() : "AI 生成失败，请稍后重试";
            sendSseEvent(emitter, ChatResponse.error(userMessage));
            sendSseEvent(emitter, ChatResponse.end(-1L, null));
        }
        emitter.complete();
    }

    /**
     * 发送 SSE 事件的辅助方法
     *
     * 小白讲解：
     * 把重复的 emitter.send() 代码提取出来，避免到处写 try-catch。
     * 发送失败时静默忽略（连接可能已断开）。
     *
     * @param emitter SSE 发射器
     * @param response 要发送的响应对象
     */
    private void sendSseEvent(SseEmitter emitter, ChatResponse response) {
        try {
            emitter.send(SseEmitter.event()
                    .name("message")
                    .data(response, MediaType.APPLICATION_JSON));
        } catch (IOException ignored) {}
    }

    /**
     * 健康检查接口
     * 用于前端判断后端是否正常运行
     */
    @GetMapping("/health")
    public Result<String> health() {
        return Result.success("OK - AI Agent 后端运行正常");
    }
}
