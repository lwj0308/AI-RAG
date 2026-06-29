package com.aiagent.memory.vectorstore;

import com.aiagent.dto.SearchResult;
import com.aiagent.infra.aop.LlmCall;
import com.aiagent.llm.embedding.EmbeddingService;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 向量存储服务（门面类）
 *
 * 小白讲解：
 * 重构前：这个类里有 6 处 if/else 判断存储类型，新增存储类型要改很多地方。
 * 重构后：这个类变成了"门面"（Facade），它不关心具体怎么存向量，
 *         只是把请求转发给策略实现（VectorStoreStrategy）。
 *
 * 举个例子：
 * - 配置了 memory → vectorStoreStrategy 就是 InMemoryVectorStoreStrategy
 * - 配置了 qdrant → vectorStoreStrategy 就是 QdrantVectorStoreStrategy
 * - 以后加 Milvus → vectorStoreStrategy 就是 MilvusVectorStoreStrategy
 *
 * 这个类本身完全不用改！这就是策略模式的好处。
 *
 * 架构说明：
 * 嵌入逻辑（切分文档、生成向量）由 EmbeddingService（LLM 层）负责，
 * 存储逻辑由 VectorStoreStrategy（Memory 层）负责，
 * 本类作为门面协调两者，消除了 Memory → LLM 的反向依赖。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VectorStoreService {

    /** 向量存储策略（由 VectorStoreConfig 根据配置自动注入） */
    private final VectorStoreStrategy vectorStoreStrategy;

    /** 嵌入服务（LLM 层，负责切分文档和生成向量） */
    private final EmbeddingService embeddingService;

    /**
     * 把文档添加到向量库
     *
     * 小白讲解：
     * 步骤：
     * 1. 把大文档切成小段（比如每 500 字一段）
     * 2. 给每段附加来源信息（文档 ID、文件名）
     * 3. 每段文字调用 Embedding 模型转成向量
     * 4. 把向量存起来（具体存到内存还是 Qdrant，由策略决定）
     *
     * @param docId    文档 ID（用于标识来源）
     * @param fileName 文档文件名（用于显示引用来源）
     * @param document 文档内容（LangChain4j 的 Document 对象）
     * @return 切分成了多少段
     */
    public int addDocument(long docId, String fileName, Document document) {
        // 1. 切分文档
        List<TextSegment> segments = embeddingService.splitDocument(document);
        // 2. 附加来源 metadata
        embeddingService.attachMetadata(segments, docId, fileName);
        // 3. 生成向量
        List<Embedding> embeddings = embeddingService.embedSegments(segments);
        // 4. 存储向量和段落
        return vectorStoreStrategy.addDocument(segments, embeddings);
    }

    /**
     * 搜索相关文档段落（RAG 的核心步骤）
     *
     * 小白讲解：
     * 当用户问一个问题时：
     * 1. 把问题也转成向量
     * 2. 在向量库里找"最接近"的几段文档（意思最相关的）
     * 3. 把找到的段落返回，供 AI 参考回答
     *
     * @param query 用户的问题
     * @param maxResults 最多返回几段
     * @return 相关的文档段落（带来源信息）
     */
    @LlmCall("向量搜索")
    public List<SearchResult> searchRelevant(String query, int maxResults) {
        // 1. 生成查询向量
        Embedding queryEmbedding = embeddingService.embedQuery(query);
        // 2. 获取最低相似度阈值
        double minScore = embeddingService.getMinScore();
        // 3. 搜索
        return vectorStoreStrategy.searchRelevant(queryEmbedding, maxResults, minScore);
    }

    /**
     * 删除某个文档的所有向量数据
     *
     * @param docId 文档 ID
     */
    public void removeDocument(long docId) {
        vectorStoreStrategy.removeDocument(docId);
    }

    /**
     * 获取总文档数（统计用）
     *
     * @return 文档数量，不支持时返回 -1
     */
    public int getDocCount() {
        return vectorStoreStrategy.getDocCount();
    }

    /**
     * 获取总向量数（统计用）
     *
     * @return 向量数量，不支持时返回 -1
     */
    public int getVectorCount() {
        return vectorStoreStrategy.getVectorCount();
    }

    /**
     * 获取当前存储模式（供日志和前端展示用）
     *
     * @return 存储类型名称（如 "memory"、"qdrant"）
     */
    public String getStoreType() {
        return vectorStoreStrategy.getStoreType();
    }
}
