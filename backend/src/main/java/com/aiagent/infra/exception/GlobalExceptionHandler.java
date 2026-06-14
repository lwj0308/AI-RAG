package com.aiagent.infra.exception;

import com.aiagent.dto.ChatResponse;
import com.aiagent.dto.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import org.springframework.validation.FieldError;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

import java.io.IOException;
import java.util.List;

/**
 * 全局异常处理器
 *
 * 小白讲解：
 * 当后端代码抛出异常时，Spring 默认会把完整的错误信息（包括堆栈、SQL、文件路径等）
 * 直接返回给前端，这很不安全——攻击者可以利用这些信息找到系统漏洞。
 *
 * 这个类就像一个"门卫"，拦截所有异常：
 * - 业务异常（我们主动抛的）：返回用户友好的提示
 * - 参数校验异常：返回具体的字段错误
 * - SSE 请求异常：返回 SSE 格式的错误事件（重要！否则前端会报"连接失败"）
 * - 其他所有异常：只返回"服务器内部错误"，详细信息只记日志
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理业务异常
     * 小白讲解：这是我们自己主动抛出的异常，消息是安全的，可以返回给前端
     */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        log.warn("业务异常: {}", e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    /**
     * 处理参数校验异常（@Valid 触发的）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidationException(MethodArgumentNotValidException e) {
        String message = extractFieldErrors(e.getBindingResult().getFieldErrors(), "参数校验失败");
        log.warn("参数校验失败: {}", message);
        return Result.error(400, message);
    }

    /**
     * 处理绑定异常
     */
    @ExceptionHandler(BindException.class)
    public Result<Void> handleBindException(BindException e) {
        String message = extractFieldErrors(e.getFieldErrors(), "参数绑定失败");
        log.warn("参数绑定失败: {}", message);
        return Result.error(400, message);
    }

    /**
     * 处理请求体解析失败（如 JSON 格式错误）
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Object handleNotReadableException(HttpMessageNotReadableException e, HttpServletRequest request) {
        log.warn("请求体解析失败: {}", e.getMessage());
        // SSE 请求需要返回 SseEmitter 格式的错误，否则前端会报"连接失败"
        if (isSseRequest(request)) {
            return createSseError("请求数据格式错误");
        }
        return Result.error(400, "请求数据格式错误");
    }

    /**
     * 处理缺少请求参数
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParamException(MissingServletRequestParameterException e) {
        log.warn("缺少请求参数: {}", e.getParameterName());
        return Result.error(400, "缺少必要参数: " + e.getParameterName());
    }

    /**
     * 处理约束违反异常
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolation(ConstraintViolationException e) {
        log.warn("约束违反: {}", e.getMessage());
        return Result.error(400, "参数校验失败");
    }

    /**
     * 兜底：处理所有未捕获的异常
     *
     * 小白讲解：
     * 这是最重要的一条规则——任何我们没预料到的异常，
     * 都只返回"服务器内部错误"给前端，绝不暴露内部细节。
     * 详细的错误信息只写在后端日志里，方便开发人员排查。
     *
     * 重要修复：SSE 请求的异常必须返回 SseEmitter 格式，
     * 否则前端收到 JSON 格式的 HTTP 500，会报"连接失败"而不是显示错误消息
     */
    @ExceptionHandler(Exception.class)
    public Object handleAllExceptions(Exception e, HttpServletRequest request) {
        log.error("未处理异常: ", e);
        // SSE 请求：返回 SseEmitter 格式的错误事件
        if (isSseRequest(request)) {
            return createSseError("服务器内部错误，请稍后重试");
        }
        // 普通请求：返回 JSON 格式
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.error(500, "服务器内部错误，请稍后重试"));
    }

    /**
     * 提取字段错误信息（消除重复代码）
     *
     * 小白讲解：
     * 参数校验异常和绑定异常都有相同的"提取字段错误"逻辑，
     * 提取成一个方法后，修改格式只需改一处。
     */
    private String extractFieldErrors(List<FieldError> errors, String defaultMessage) {
        return errors.stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse(defaultMessage);
    }

    /**
     * 判断是否为 SSE 请求
     * 小白讲解：通过请求头 Accept 判断，如果客户端期望接收 text/event-stream 格式的响应，就是 SSE 请求
     * 比通过 URL 路径判断更通用、更可靠
     */
    private boolean isSseRequest(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        return accept != null && accept.contains("text/event-stream");
    }

    /**
     * 创建 SSE 格式的错误响应
     * 小白讲解：
     * 当 SSE 请求出错时，不能返回 JSON，必须返回一个 SseEmitter，
     * 通过它发送 error + end 事件，这样前端才能正确显示错误消息
     * 而不是报"连接失败"
     */
    private SseEmitter createSseError(String errorMessage) {
        SseEmitter emitter = new SseEmitter(10000L); // 10 秒超时
        try {
            ChatResponse errorResp = ChatResponse.error(errorMessage);
            emitter.send(SseEmitter.event()
                    .name("message")
                    .data(errorResp, MediaType.APPLICATION_JSON));
            ChatResponse endMsg = ChatResponse.end(-1L, null);
            emitter.send(SseEmitter.event()
                    .name("message")
                    .data(endMsg, MediaType.APPLICATION_JSON));
        } catch (IOException ignored) {}
        emitter.complete();
        return emitter;
    }
}
