package com.aiagent.llm;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;

/**
 * LLM 提供商接口
 *
 * 小白讲解：
 * 这个接口定义了"大模型能做什么"，不关心"哪个厂商提供"。
 * 不管是 Ollama、OpenAI、Claude 还是通义千问，都实现这个接口。
 * 切换厂商只需要改配置文件，不用改任何业务代码。
 *
 * 这就是"依赖倒置原则"——高层模块不依赖低层模块，两者都依赖抽象。
 * 就像电源插座：不管你用什么牌子的电器，只要插头符合标准就能用。
 * LlmProvider 就是那个"插座标准"，Ollama/OpenAI 就是不同牌子的"插头"。
 */
public interface LlmProvider {

    /** 默认超时时间（秒） */
    int DEFAULT_TIMEOUT_SECONDS = 120;

    /**
     * 获取同步聊天模型
     * 小白讲解：同步模型就是"等 AI 全部说完才返回"，用户要等一会儿。
     *
     * @return 同步聊天模型
     */
    ChatModel getChatModel();

    /**
     * 获取流式聊天模型
     * 小白讲解：流式模型就是"AI 说一个字就返回一个字"，像打字机一样实时显示。
     *
     * @return 流式聊天模型
     */
    StreamingChatModel getStreamingChatModel();

    /**
     * 获取 Embedding 模型
     * 小白讲解：Embedding 模型把文字变成数字向量，让计算机能理解文字的"意思"。
     *
     * @return Embedding 模型
     */
    EmbeddingModel getEmbeddingModel();

    /**
     * 获取提供商名称
     * 小白讲解：就是告诉别人"我是谁"，比如 "ollama"、"openai"、"claude"。
     *
     * @return 提供商名称
     */
    String getProviderName();

    /**
     * 获取超时时间（秒）
     *
     * 小白讲解：
     * 每个提供商最清楚自己的超时配置。
     * 以前是 LlmChatService 用 if-else 判断提供商名称来获取超时时间，
     * 现在让每个 Provider 自己提供，遵循"告诉，不要问"原则。
     *
     * @return 超时时间（秒）
     */
    int getTimeout();
}
