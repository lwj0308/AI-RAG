package com.aiagent.llm.ollama;

import com.aiagent.infra.config.AiProperties;
import com.aiagent.llm.LlmProvider;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.ollama.OllamaEmbeddingModel;
import dev.langchain4j.model.ollama.OllamaStreamingChatModel;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Ollama LLM 提供商实现
 *
 * 小白讲解：
 * 这个类是 LlmProvider 接口的 Ollama 实现。
 * 当配置文件里 ai.provider = ollama（或者没配置，默认就是 ollama）时，
 * Spring 会自动创建这个 Bean，提供 Ollama 的聊天模型和 Embedding 模型。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.provider", havingValue = "ollama", matchIfMissing = true)
public class OllamaLlmProvider implements LlmProvider {

    /** 提供商名称常量（避免散落的魔法字符串） */
    public static final String PROVIDER_NAME = "ollama";

    /** AI 配置属性（从 application.yml 读取） */
    private final AiProperties aiProperties;

    /** 同步聊天模型 */
    private ChatModel chatModel;

    /** 流式聊天模型 */
    private StreamingChatModel streamingChatModel;

    /** Embedding 模型 */
    private EmbeddingModel embeddingModel;

    /**
     * 初始化 Ollama 模型
     */
    @PostConstruct
    public void init() {
        AiProperties.Ollama ollama = aiProperties.getOllama();
        if (ollama == null) {
            throw new IllegalStateException("Ollama 配置缺失，请检查 application.yml 中的 ai.ollama 配置");
        }

        log.info("🔧 初始化 Ollama LLM 提供商");
        log.info("   服务地址: {}", ollama.getBaseUrl());
        log.info("   聊天模型: {}", ollama.getChatModel());
        log.info("   Embedding 模型: {}", ollama.getEmbeddingModel());

        Duration timeout = Duration.ofSeconds(ollama.getTimeout());

        chatModel = OllamaChatModel.builder()
                .baseUrl(ollama.getBaseUrl())
                .modelName(ollama.getChatModel())
                .temperature(ollama.getTemperature())
                .timeout(timeout)
                .build();

        streamingChatModel = OllamaStreamingChatModel.builder()
                .baseUrl(ollama.getBaseUrl())
                .modelName(ollama.getChatModel())
                .temperature(ollama.getTemperature())
                .timeout(timeout)
                .build();

        embeddingModel = OllamaEmbeddingModel.builder()
                .baseUrl(ollama.getBaseUrl())
                .modelName(ollama.getEmbeddingModel())
                .timeout(timeout)
                .build();

        log.info("✅ Ollama LLM 提供商初始化完成");
    }

    @Override
    public ChatModel getChatModel() {
        return requireInitialized(chatModel, "ChatModel");
    }

    @Override
    public StreamingChatModel getStreamingChatModel() {
        return requireInitialized(streamingChatModel, "StreamingChatModel");
    }

    @Override
    public EmbeddingModel getEmbeddingModel() {
        return requireInitialized(embeddingModel, "EmbeddingModel");
    }

    @Override
    public String getProviderName() {
        return PROVIDER_NAME;
    }

    @Override
    public int getTimeout() {
        AiProperties.Ollama ollama = aiProperties.getOllama();
        return ollama != null ? ollama.getTimeout() : DEFAULT_TIMEOUT_SECONDS;
    }

    /**
     * 统一的模型初始化检查
     *
     * 小白讲解：
     * 三个 getter 都有相同的 null 检查逻辑，提取成一个方法消除重复。
     * 就像工厂质检员，不管检查哪种产品，流程都是一样的。
     */
    private <T> T requireInitialized(T model, String modelName) {
        if (model == null) {
            throw new IllegalStateException(
                    String.format("Ollama %s 未初始化，请检查 Ollama 服务是否启动", modelName));
        }
        return model;
    }
}
