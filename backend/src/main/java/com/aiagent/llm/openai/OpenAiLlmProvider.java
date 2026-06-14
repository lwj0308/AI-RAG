package com.aiagent.llm.openai;

import com.aiagent.infra.config.AiProperties;
import com.aiagent.llm.LlmProvider;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * OpenAI LLM 提供商实现（预留）
 *
 * 小白讲解：
 * 这个类是 LlmProvider 接口的 OpenAI 实现。
 * 当配置文件里 ai.provider = openai 时，Spring 会自动创建这个 Bean。
 *
 * 目前只是预留，因为 pom.xml 还没加 langchain4j-openai 依赖。
 * 等需要切换到 OpenAI 时，只需要：
 * 1. 在 pom.xml 加上 langchain4j-openai 依赖
 * 2. 在 application.yml 配置 OpenAI 的 apiKey、baseUrl 等
 * 3. 把下面 TODO 的地方替换成真正的 OpenAI 模型创建代码
 * 4. 把 ai.provider 改成 openai
 *
 * 其他业务代码（OllamaChatService、VectorStore 等）完全不用改！
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.provider", havingValue = "openai")
public class OpenAiLlmProvider implements LlmProvider {

    /** AI 配置属性（从 application.yml 读取） */
    private final AiProperties aiProperties;

    /** 同步聊天模型 */
    private ChatModel chatModel;

    /** 流式聊天模型 */
    private StreamingChatModel streamingChatModel;

    /** Embedding 模型 */
    private EmbeddingModel embeddingModel;

    /**
     * 初始化 OpenAI 模型
     *
     * 小白讲解：
     * TODO: 等加上 langchain4j-openai 依赖后，在这里创建 OpenAI 的模型。
     * 示例代码（需要依赖才能编译）：
     *
     * AiProperties.OpenAi openai = aiProperties.getOpenai();
     *
     * chatModel = OpenAiChatModel.builder()
     *         .apiKey(openai.getApiKey())
     *         .baseUrl(openai.getBaseUrl())
     *         .modelName(openai.getChatModel())
     *         .temperature(openai.getTemperature())
     *         .timeout(Duration.ofSeconds(openai.getTimeout()))
     *         .build();
     *
     * streamingChatModel = OpenAiStreamingChatModel.builder()
     *         .apiKey(openai.getApiKey())
     *         .baseUrl(openai.getBaseUrl())
     *         .modelName(openai.getChatModel())
     *         .temperature(openai.getTemperature())
     *         .timeout(Duration.ofSeconds(openai.getTimeout()))
     *         .build();
     *
     * embeddingModel = OpenAiEmbeddingModel.builder()
     *         .apiKey(openai.getApiKey())
     *         .baseUrl(openai.getBaseUrl())
     *         .modelName(openai.getEmbeddingModel())
     *         .timeout(Duration.ofSeconds(openai.getTimeout()))
     *         .build();
     */
    @PostConstruct
    public void init() {
        log.warn("⚠️ OpenAI 提供商尚未实现，请在 pom.xml 添加 langchain4j-openai 依赖后完成初始化逻辑");
        throw new UnsupportedOperationException(
                "OpenAI 提供商尚未实现。请添加 langchain4j-openai 依赖并完成 OpenAiLlmProvider.init() 方法");
    }

    /**
     * 获取同步聊天模型
     *
     * @return OpenAI 同步聊天模型
     */
    @Override
    public ChatModel getChatModel() {
        return chatModel;
    }

    /**
     * 获取流式聊天模型
     *
     * @return OpenAI 流式聊天模型
     */
    @Override
    public StreamingChatModel getStreamingChatModel() {
        return streamingChatModel;
    }

    /**
     * 获取 Embedding 模型
     *
     * @return OpenAI Embedding 模型
     */
    @Override
    public EmbeddingModel getEmbeddingModel() {
        return embeddingModel;
    }

    /**
     * 获取提供商名称
     *
     * @return "openai"
     */
    @Override
    public String getProviderName() {
        return "openai";
    }

    @Override
    public int getTimeout() {
        AiProperties.OpenAi openai = aiProperties.getOpenai();
        return openai != null ? openai.getTimeout() : DEFAULT_TIMEOUT_SECONDS;
    }
}
