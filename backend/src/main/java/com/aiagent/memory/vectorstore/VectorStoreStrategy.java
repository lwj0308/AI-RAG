package com.aiagent.memory.vectorstore;

import com.aiagent.dto.SearchResult;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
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
 * 接口中提供了 default 方法，把"转换搜索结果"等纯数据转换逻辑上提，
 * 实现类只需实现两个最小差异方法：
 * - storeEmbeddings()：把向量存到哪里
 * - searchEmbeddings()：从哪里搜索向量
 *
 * 架构说明：
 * 切分文档、生成向量等逻辑已移到 EmbeddingService（LLM 层），
 * 本接口不再依赖 LlmProvider，消除了 Memory → LLM 的反向依赖。
 */
public interface VectorStoreStrategy {

    // ============ 实现类必须提供的最小差异方法 ============

    /**
     * 存储向量和段落（实现类提供，决定"存到哪里"）
     *
     * @param segments  段落列表（已切分、已附加 metadata）
     * @param embeddings 向量列表（已由 EmbeddingService 生成）
     */
    void storeEmbeddings(List<TextSegment> segments, List<Embedding> embeddings);

    /**
     * 搜索向量（实现类提供，决定"从哪里搜"）
     */
    EmbeddingSearchResult<TextSegment> searchEmbeddings(EmbeddingSearchRequest request);

    // ============ 业务方法 ============

    /**
     * 把预计算好的向量和段落添加到向量库
     *
     * 小白讲解：
     * 向量和段落已经由 EmbeddingService 切分和生成好了，
     * 这里只负责"存起来"。
     *
     * @param segments  段落列表
     * @param embeddings 向量列表
     * @return 存储了多少段
     */
    default int addDocument(List<TextSegment> segments, List<Embedding> embeddings) {
        storeEmbeddings(segments, embeddings);
        return segments.size();
    }

    /**
     * 搜索相关文档段落（使用预计算好的查询向量）
     *
     * 小白讲解：
     * 查询向量已经由 EmbeddingService 生成好了，
     * 这里只负责"搜出来"。
     *
     * @param queryEmbedding 查询文本的向量（已由 EmbeddingService 生成）
     * @param maxResults     最多返回几段
     * @param minScore       最低相似度阈值
     * @return 相关的文档段落
     */
    default List<SearchResult> searchRelevant(Embedding queryEmbedding, int maxResults, double minScore) {
        if (queryEmbedding == null) {
            return emptyResults();
        }

        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(maxResults)
                .minScore(minScore)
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

    // ============ 公共逻辑（default 方法，纯数据转换，不依赖 LLM）============

    /**
     * 把搜索匹配结果转换为 SearchResult 列表
     *
     * 小白讲解：
     * 向量库返回的是"原始匹配结果"，需要转成我们自己的 SearchResult 格式，
     * 方便前端展示。就像把数据库的行数据转成 JSON 返回给前端。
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
