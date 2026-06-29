package com.aiagent.infra.aop;

import com.aiagent.infra.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * LLM 调用 AOP 切面
 *
 * 小白讲解：
 * AOP（面向切面编程）就像一个"隐形监控器"
 * 你不需要在每个方法里写日志、限流、异常处理
 * 只要方法打了 @LlmCall 注解，切面就会自动拦截，加上这些功能
 *
 * 这样业务代码只关心业务逻辑，不关心横切关注点（日志、限流、异常）
 * 这就是 AOP 的核心思想——把横切关注点从业务代码中分离出来
 */
@Aspect
@Component
@Slf4j
public class LlmCallAspect {

    /**
     * 最大并发 LLM 调用数
     * 小白讲解：与 SSE 线程池核心数（ai.sse-executor.core-size，默认 10）保持一致，
     * 避免出现"SSE 连接已建立但 LLM 调用被限流"的体验问题。
     * 如修改了 SSE 线程池大小，这里也要同步调整。
     */
    private static final int MAX_CONCURRENT_LLM_CALLS = 10;

    /** 获取信号量超时秒数 */
    private static final int ACQUIRE_TIMEOUT_SECONDS = 30;

    /** 限流：用 Semaphore 控制同时最多几个 LLM 调用 */
    private final Semaphore semaphore = new Semaphore(MAX_CONCURRENT_LLM_CALLS);

    /**
     * 切入点：所有打了 @LlmCall 注解的方法
     */
    @Pointcut("@annotation(com.aiagent.infra.aop.LlmCall)")
    public void llmCallPointcut() {}

    /**
     * 环绕通知：在方法调用前后都加逻辑
     *
     * 小白讲解：
     * 环绕通知是 AOP 中最强大的通知类型，它可以：
     * - 在方法执行前做事情（比如限流检查、记录开始时间）
     * - 决定是否让方法执行（joinPoint.proceed()）
     * - 在方法执行后做事情（比如记录耗时）
     * - 在方法出错时做事情（比如异常兜底）
     *
     * @param joinPoint 连接点（可以拿到被拦截方法的信息）
     * @param llmCall   注解实例（可以拿到注解的属性值）
     * @return 方法的返回值
     * @throws Throwable 方法可能抛出的异常
     */
    @Around("llmCallPointcut() && @annotation(llmCall)")
    public Object aroundLlmCall(ProceedingJoinPoint joinPoint, LlmCall llmCall) throws Throwable {
        String methodName = joinPoint.getSignature().getName();
        String description = llmCall.value();

        // 1. 限流检查：尝试获取信号量，最多等 30 秒
        if (!semaphore.tryAcquire(ACQUIRE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            log.warn("⚠️ LLM 调用被限流: {} - {}", description, methodName);
            throw new BusinessException("AI 服务繁忙，请稍后重试");
        }

        try {
            // 2. 调用前：记录日志
            log.info("🤖 [LLM调用] 开始: {} - {}", description, methodName);
            long startTime = System.currentTimeMillis();

            // 3. 执行实际方法
            Object result = joinPoint.proceed();

            // 4. 调用后：记录耗时
            long duration = System.currentTimeMillis() - startTime;
            log.info("✅ [LLM调用] 完成: {} - 耗时: {}ms", description, duration);

            return result;
        } catch (BusinessException e) {
            // 业务异常直接抛出，不兜底
            throw e;
        } catch (Exception e) {
            // 5. 异常兜底：统一处理非业务异常
            log.error("❌ [LLM调用] 失败: {} - 错误: {}", description, e.getMessage());
            throw new BusinessException("AI 服务暂时不可用，请稍后重试");
        } finally {
            // 释放限流信号量，让排队的请求可以进来
            semaphore.release();
        }
    }
}
