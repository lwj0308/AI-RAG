package com.aiagent.infra.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

/**
 * AI 配置类（LangChain4j 集成）
 *
 * 小白讲解：
 * 重构前：这个类负责创建 ChatModel、StreamingChatModel、EmbeddingModel 三个 Bean。
 * 重构后：这些 Bean 的创建工作移到了 LlmProvider 实现类中（如 OllamaLlmProvider）。
 *         这样切换厂商只需要改配置，不用改这个类了。
 *
 * 现在这个类保留了 @Configuration 注解，以后如果有其他 AI 相关的通用配置，
 * 还可以放在这里。目前它本身不创建任何 Bean。
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class AiConfig {
    // Bean 的创建已移到 LlmProvider 实现类中
    // Ollama → OllamaLlmProvider（ai.provider=ollama 时生效）
    // OpenAI → OpenAiLlmProvider（ai.provider=openai 时生效）
    // 切换厂商只需改 application.yml 的 ai.provider 配置
}
