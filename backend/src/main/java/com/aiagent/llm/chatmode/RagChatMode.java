package com.aiagent.llm.chatmode;

import com.aiagent.dto.SearchResult;
import com.aiagent.memory.ChatMemoryManager;
import com.aiagent.memory.vectorstore.VectorStoreService;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.memory.ChatMemory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * RAG 对话模式（检索增强生成）
 *
 * 小白讲解：
 * RAG = Retrieval-Augmented Generation（检索增强生成）
 * 简单来说就是：
 * 1. 先从知识库中检索和用户问题相关的文档片段
 * 2. 把"相关文档 + 用户问题"一起发给 AI
 * 3. AI 根据文档内容回答，而不是瞎编
 *
 * 举个例子：
 * 用户："合同里规定的交付日期是什么时候？"
 * → 系统从知识库找到《合同.pdf》的相关段落
 * → 把段落和问题一起发给 AI
 * → AI 回答："根据《合同.pdf》，交付日期为 2024 年 3 月 1 日"
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RagChatMode implements ChatModeStrategy {

    /** 对话记忆管理器（负责获取记忆、组装消息） */
    private final ChatMemoryManager memoryManager;

    /** 向量存储服务（用于检索知识库） */
    private final VectorStoreService vectorStore;

    /**
     * 准备 RAG 模式的消息列表
     *
     * 小白讲解：
     * RAG 模式比纯对话多了一步——先检索知识库：
     * 1. 用用户问题去知识库搜索相关文档
     * 2. 如果找到文档，把文档内容拼到用户消息前面（增强消息）
     * 3. 如果没找到，告诉 AI 知识库为空，让它用通用知识回答
     * 4. 最后把增强后的消息交给 memoryManager 组装
     *
     * @param sessionId 会话ID
     * @param userMessage 用户原始消息
     * @return 组装好的消息列表（包含知识库上下文）
     */
    @Override
    public List<ChatMessage> prepareMessages(long sessionId, String userMessage) {
        // 步骤1：检索知识库
        List<SearchResult> relevantDocs = vectorStore.searchRelevant(userMessage, 3);

        // 步骤2：构建增强消息
        String augmentedMessage = buildAugmentedMessage(userMessage, relevantDocs);

        // 步骤3：组装消息列表（系统消息 + 历史消息 + 增强后的用户消息）
        ChatMemory memory = memoryManager.getOrCreateMemory(sessionId);
        return memoryManager.buildMessages(memory, augmentedMessage, null);
    }

    /**
     * 获取模式名称
     *
     * @return "RAG"
     */
    @Override
    public String getModeName() {
        return "RAG";
    }

    /**
     * 构建增强消息（把知识库检索结果拼到用户消息前面）
     *
     * 小白讲解：
     * 如果知识库里有相关文档，就把文档内容作为"参考资料"加进去，
     * 告诉 AI："请根据这些资料回答用户问题，并标注引用来源"。
     * 如果知识库为空，就告诉 AI 没有可用文档，用通用知识回答。
     *
     * @param userMessage 用户原始消息
     * @param relevantDocs 检索到的相关文档列表
     * @return 增强后的消息文本
     */
    private String buildAugmentedMessage(String userMessage, List<SearchResult> relevantDocs) {
        if (relevantDocs.isEmpty()) {
            // 知识库为空，直接回答（同时告诉 AI 没有可用文档）
            return userMessage + "\n\n[系统提示：当前知识库为空，请根据通用知识回答]";
        }

        // 有知识库内容，使用检索增强
        String context = buildContext(relevantDocs);
        return "【参考文档】\n" + context + "\n\n" +
                "【用户问题】\n" + userMessage + "\n\n" +
                "请基于上面的参考文档回答用户问题。如果参考文档没有相关信息，请说明。\n" +
                "重要：回答时请标注引用来源，格式如\"根据《文档名》...\"，让用户知道信息来自哪个文档。";
    }

    /**
     * 把检索到的文档片段组装成上下文字符串
     *
     * 小白讲解：
     * 把每段文档内容加上来源标注，格式变成：
     * 【文档 1】来源：《合同.pdf》
     * 内容：xxx
     * 这样 AI 就知道每段内容来自哪个文档，回答时可以引用
     *
     * @param docs 检索到的文档列表
     * @return 拼好的上下文字符串
     */
    private String buildContext(List<SearchResult> docs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < docs.size(); i++) {
            SearchResult doc = docs.get(i);
            sb.append("【文档 ").append(i + 1).append("】来源：《").append(doc.getFileName()).append("》\n");
            sb.append(doc.getText()).append("\n\n");
        }
        return sb.toString();
    }
}
