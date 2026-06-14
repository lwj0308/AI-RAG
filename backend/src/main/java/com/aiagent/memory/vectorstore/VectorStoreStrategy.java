package com.aiagent.memory.vectorstore;

import com.aiagent.dto.SearchResult;
import com.aiagent.infra.config.AiProperties;
import com.aiagent.llm.LlmProvider;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 向量存储策略接口
 *
 * 小白讲解：
 * 这是策略模式的核心——定义"能做什么"，不关心"怎么做"。
 * 不管是内存存储还是 Qdrant，都实现这个接口。
 * 新增存储类型（比如 Milvus）只需要新增一个实现类，不用改任何已有代码。
 *
 * 设计模式：
 * 接口中提供了 default 方法，把"切分文档""生成向量""转换搜索结果"等
 * 公共逻辑上提，实现类只需实现两个最小差异方法：
 * - storeEmbeddings()：把向量存到哪里
 * - searchEmbeddings()：从哪里搜索向量
 *
 * 配置化：
 * 切分大小、重叠大小、最低相似度等参数从 application.yml 读取，
 * 不再硬编码在代码里。修改配置只需改 yml 文件，不需要重新编译。
 */
public interface VectorStoreStrategy {

    // ============ 实现类必须提供的最小差异方法 ============

    /**
     * 获取 LLM 提供商（实现类提供，用于生成向量）
     */
    LlmProvider getLlmProvider();

    /**
     * 获取知识库配置（实现类提供，从 application.yml 读取）
     *
     * 小白讲解：
     * 切分大小、重叠大小、最低相似度这些参数不应该写死在代码里，
     * 每个实现类注入 AiProperties 后通过这个方法提供给 default 方法使用。
     */
    AiProperties.Knowledge getKnowledgeConfig();

    /**
     * 存储向量和段落（实现类提供，决定"存到哪里"）
     */
    void storeEmbeddings(List<TextSegment> segments, List<Embedding> embeddings);

    /**
     * 搜索向量（实现类提供，决定"从哪里搜"）
     */
    EmbeddingSearchResult<TextSegment> searchEmbeddings(EmbeddingSearchRequest request);

    // ============ 业务方法（default 实现，包含完整流程）============

    /**
     * 把文档添加到向量库（完整流程）
     */
    default int addDocument(long docId, String fileName, Document document) {
        AiProperties.Knowledge config = getKnowledgeConfig();
        List<TextSegment> segments = splitDocument(document, config.getChunkSize(), config.getChunkOverlap());
        List<Embedding> embeddings = embedSegments(segments, getLlmProvider());
        attachMetadata(segments, docId, fileName);
        storeEmbeddings(segments, embeddings);
        return segments.size();
    }

    /**
     * 搜索相关文档段落（完整流程）
     */
    default List<SearchResult> searchRelevant(String query, int maxResults) {
        if (query == null || query.isBlank()) {
            return emptyResults();
        }

        EmbeddingModel embeddingModel = getLlmProvider().getEmbeddingModel();
        if (embeddingModel == null) {
            return emptyResults();
        }

        Embedding queryEmbedding = embeddingModel.embed(query).content();

        AiProperties.Knowledge config = getKnowledgeConfig();
        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(maxResults)
                .minScore(config.getMinScore())
                .build();

        EmbeddingSearchResult<TextSegment> result = searchEmbeddings(request);
        return toSearchResults(result.matches());
    }

    /**
     * 删除某个文档的所有向量数据
     */
    void removeDocument(long docId);

    /**
     * 获取文档数量
     */
    int getDocCount();

    /**
     * 获取向量数量
     */
    int getVectorCount();

    /**
     * 获取存储类型名称
     */
    String getStoreType();

    // ============ 公共逻辑（default 方法）============

    /**
     * 切分文档为小段
     */
    default List<TextSegment> splitDocument(Document document, int chunkSize, int chunkOverlap) {
        DocumentSplitter splitter = DocumentSplitters.recursive(chunkSize, chunkOverlap);
        return splitter.split(document);
    }

    /**
     * 批量生成向量
     */
    default List<Embedding> embedSegments(List<TextSegment> segments, LlmProvider llmProvider) {
        return llmProvider.getEmbeddingModel().embedAll(segments).content();
    }

    /**
     * 给段落附加来源 metadata
     */
    default void attachMetadata(List<TextSegment> segments, long docId, String fileName) {
        for (int i = 0; i < segments.size(); i++) {
            segments.get(i).metadata().put("docId", String.valueOf(docId));
            segments.get(i).metadata().put("fileName", fileName);
            segments.get(i).metadata().put("chunkIndex", String.valueOf(i));
        }
    }

    /**
     * 把搜索匹配结果转换为 SearchResult 列表
     */
    default List<SearchResult> toSearchResults(List<EmbeddingMatch<TextSegment>> matches) {
        return matches.stream()
                .filter(match -> match.embedded() != null)
                .map(match -> new SearchResult(
                        match.embedded().text() != null ? match.embedded().text() : "",
                        match.embedded().metadata().getString("fileName") != null
                                ? match.embedded().metadata().getString("fileName") : "未知文档",
                        match.score()))
                .collect(Collectors.toList());
    }

    /**
     * 空搜索结果
     */
    default List<SearchResult> emptyResults() {
        return List.of();
    }

    /**
     * 日志截断工具方法
     */
    default String truncateForLog(String text, int maxLength) {
        return text.length() > maxLength ? text.substring(0, maxLength) + "..." : text;
    }
}
