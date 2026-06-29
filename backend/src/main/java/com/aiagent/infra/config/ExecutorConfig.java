package com.aiagent.infra.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import jakarta.annotation.PreDestroy;

/**
 * 线程池配置
 *
 * 小白讲解：
 * 线程池就像一个"工人池"——有 N 个工人，来一个任务就分配给空闲的工人
 * 如果所有工人都忙，新任务就排队等
 *
 * 为什么要托管给 Spring？
 * - Spring 会在应用关闭时自动调用 @PreDestroy 方法，优雅停机
 * - 不托管的话，应用关闭时线程池直接被杀，正在处理的请求会中断
 * - 托管后还能通过 Spring 监控线程池状态
 */
@Slf4j
@Configuration
public class ExecutorConfig {

    private final AiProperties aiProperties;

    /**
     * 构造函数：注入 AI 配置属性
     *
     * 小白讲解：
     * 通过构造函数注入 AiProperties，从中读取线程池大小配置。
     * 这样线程池大小就可以在 application.yml 中修改，不用改代码。
     *
     * @param aiProperties AI 配置属性（包含 sseExecutor.coreSize）
     */
    public ExecutorConfig(AiProperties aiProperties) {
        this.aiProperties = aiProperties;
    }

    /**
     * SSE 流式推送专用线程池
     *
     * 小白讲解：
     * SSE 是长连接，每个聊天请求都要占一个线程
     * 所以线程池大小决定了能同时处理多少个聊天请求
     * 线程数从 application.yml 的 ai.sse-executor.core-size 读取
     * 默认 10 个线程 = 最多 10 个人同时和 AI 聊天
     */
    private ExecutorService sseExecutor;

    @Bean(name = "sseExecutor")
    public ExecutorService sseExecutor() {
        int coreSize = aiProperties.getSseExecutor().getCoreSize();
        sseExecutor = Executors.newFixedThreadPool(
                coreSize,
                r -> {
                    Thread t = new Thread(r);
                    t.setName("sse-worker-" + t.getId());
                    t.setDaemon(true);  // 守护线程，不阻止 JVM 退出
                    return t;
                }
        );
        log.info("🔧 SSE 线程池初始化完成，核心线程数: {}", coreSize);
        return sseExecutor;
    }

    /**
     * 优雅停机：应用关闭时等待正在处理的请求完成
     *
     * 小白讲解：
     * 应用关闭时，不能直接杀掉线程，否则用户可能收到一半的回答
     * 优雅停机 = 先不接受新请求，等正在处理的请求完成，再关闭
     * 最多等 30 秒，超时后强制关闭
     */
    @PreDestroy
    public void shutdown() {
        if (sseExecutor != null && !sseExecutor.isShutdown()) {
            log.info("🛑 SSE 线程池开始优雅停机...");
            sseExecutor.shutdown();
            try {
                if (!sseExecutor.awaitTermination(30, TimeUnit.SECONDS)) {
                    log.warn("⚠️ SSE 线程池 30 秒内未完成，强制关闭");
                    sseExecutor.shutdownNow();
                } else {
                    log.info("✅ SSE 线程池优雅停机完成");
                }
            } catch (InterruptedException e) {
                sseExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
