package com.aiagent.infra.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 配置属性类
 *
 * 小白讲解：
 * 把 application.yml 中 ai 开头的配置读取到这里，
 * 这样在代码中就能方便地使用配置值了。
 * 修改配置只需改 yml 文件，不需要改代码、不需要重新编译。
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai")
public class AiProperties {

    /** LLM 提供商名称（如 "ollama"、"openai"），默认 ollama */
    private String provider = "ollama";

    /** 默认模型名称（前端没传 modelName 时用这个值） */
    private String defaultModel = "gemma4";

    /** 可选模型列表（前端模型选择器展示用） */
    private List<ModelOption> models = new ArrayList<>();

    private Ollama ollama = new Ollama();

    /**
     * 启动时校验关键配置
     *
     * 小白讲解：
     * 程序启动时检查"必须的配置"是否合法。
     * 比如选了 OpenAI 提供商但没配 API Key，启动就直接失败，
     * 比运行到一半才报错好排查。
     */
    @PostConstruct
    public void validate() {
        if ("openai".equals(provider) && openai != null
                && (openai.getApiKey() == null || openai.getApiKey().isBlank())) {
            throw new IllegalStateException(
                    "使用 OpenAI 提供商时必须配置 API Key，请通过环境变量 OPENAI_API_KEY 注入"
                    + "（在 application.yml 中引用 ${OPENAI_API_KEY}）");
        }
    }

    private OpenAi openai = new OpenAi();

    private Knowledge knowledge = new Knowledge();

    private SseExecutor sseExecutor = new SseExecutor();

    /**
     * 可选模型配置
     *
     * 小白讲解：
     * 前端的模型选择器需要知道"有哪些模型可选"，
     * 以前是硬编码在代码里的，现在从配置文件读取，
     * 你加了新模型只需要改 yml 文件就行。
     */
    @Data
    public static class ModelOption {
        /** 模型名称（如 gemma4、qwen2.5） */
        private String name;
        /** 模型描述（如"Google 开源多模态模型"） */
        private String description;
    }

    /**
     * Ollama 相关配置
     */
    @Data
    public static class Ollama {
        /** Ollama 服务地址 */
        private String baseUrl = "http://localhost:11434";

        /** 聊天用的模型名 */
        private String chatModel = "gemma4";

        /** Embedding 模型名（文本转向量）*/
        private String embeddingModel = "nomic-embed-text";

        /** 请求超时时间（秒），默认 120 秒 */
        private int timeout = 120;

        /** 温度参数：越高越有创意，越低越确定，默认 0.7 */
        private double temperature = 0.7;
    }

    /**
     * OpenAI 相关配置（预留）
     */
    @Data
    public static class OpenAi {
        /** OpenAI API 密钥（从平台申请） */
        private String apiKey = "";

        /** OpenAI API 地址 */
        private String baseUrl = "https://api.openai.com/v1";

        /** 聊天用的模型名 */
        private String chatModel = "gpt-4o";

        /** Embedding 模型名 */
        private String embeddingModel = "text-embedding-3-small";

        /** 请求超时时间（秒） */
        private int timeout = 60;

        /** 温度参数 */
        private double temperature = 0.7;
    }

    /**
     * 知识库相关配置
     */
    @Data
    public static class Knowledge {
        /** 文档存储目录 */
        private String storagePath = "./data/knowledge";

        /** 每段文本的最大字符数 */
        private int chunkSize = 500;

        /** 相邻两段的重叠字符数 */
        private int chunkOverlap = 50;

        /** 检索返回的相关段落数 */
        private int maxResults = 3;

        /** 搜索最低相似度阈值（0~1，越高越严格） */
        private double minScore = 0.5;
    }

    /**
     * SSE 线程池配置
     *
     * 小白讲解：
     * SSE 是长连接，每个聊天请求都要占一个线程。
     * 线程池大小决定了能同时处理多少个聊天请求。
     * 默认 10 个线程 = 最多 10 个人同时和 AI 聊天。
     * 你可以在 application.yml 中修改，不用改代码。
     */
    @Data
    public static class SseExecutor {
        /** 核心线程数（同时处理的最大 SSE 请求数） */
        private int coreSize = 10;
    }
}
