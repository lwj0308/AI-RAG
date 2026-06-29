package com.aiagent.memory.vectorstore;

import com.aiagent.dto.SearchResult;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存向量存储策略
 *
 * 小白讲解：
 * 这是"用内存存向量"的实现。零配置，直接 new 一个内存对象就行。
 * 优点：简单，不需要安装任何数据库
 * 缺点：重启后端后数据会丢失，建议生产环境用 Qdrant 模式
 *
 * @ConditionalOnProperty 的意思是：
 * 只有当 ai.vector-store.type = memory（或没配置）时，Spring 才会创建这个 Bean。
 * 这样就不会和 QdrantVectorStoreStrategy 冲突了。
 *
 * 设计模式：
 * 切分文档、生成向量等公共逻辑已移到 EmbeddingService（LLM 层），
 * 本类只负责"存"和"搜"，不再依赖 LlmProvider，消除了 Memory → LLM 的反向依赖。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "ai.vector-store.type", havingValue = "memory", matchIfMissing = true)
public class InMemoryVectorStoreStrategy implements VectorStoreStrategy {

    // ============ 内存模式专用字段 ============

    /** 按文档 ID 分组的向量存储 */
    private final Map<Long, EmbeddingStore<TextSegment>> memoryStores = new ConcurrentHashMap<>();

    /** 全局向量存储（跨文档检索用） */
    private EmbeddingStore<TextSegment> memoryGlobalStore;

    /** 记录每个向量属于哪个文档 */
    private final Map<String, Long> vectorToDocMap = new ConcurrentHashMap<>();

    /**
     * 初始化内存存储
     *
     * 小白讲解：零配置，直接 new 一个内存对象就行
     */
    @PostConstruct
    public void init() {
        memoryGlobalStore = new InMemoryEmbeddingStore<>();
        log.info("✅ 向量存储模式：内存（InMemory）");
        log.info("   ⚠️ 注意：重启后端后向量数据会丢失，建议切换到 Qdrant 模式");
    }

    // ============ 实现最小差异方法 ============

    /**
     * 存入内存（InMemory 模式专用）
     *
     * 小白讲解：
     * 每个文档有自己的 EmbeddingStore，同时也会存一份到全局存储里，
     * 这样既能按文档删除，也能跨文档搜索。
     *
     * @param segments  段落列表（已切分、已附加 metadata）
     * @param embeddings 向量列表（已由 EmbeddingService 生成）
     */
    @Override
    public void storeEmbeddings(List<TextSegment> segments, List<Embedding> embeddings) {
        if (segments == null || segments.isEmpty()) {
            log.warn("⚠️ 段落列表为空，跳过存储");
            return;
        }

        // 从第一个 segment 的 metadata 中获取 docId
        String docIdStr = segments.get(0).metadata().getString("docId");
        if (docIdStr == null) {
            log.warn("⚠️ 段落 metadata 中缺少 docId，跳过存储");
            return;
        }
        long docId = Long.parseLong(docIdStr);

        EmbeddingStore<TextSegment> docStore = memoryStores.computeIfAbsent(docId,
                k -> new InMemoryEmbeddingStore<>());

        for (int i = 0; i < segments.size(); i++) {
            docStore.add(embeddings.get(i), segments.get(i));
            String vectorId = memoryGlobalStore.add(embeddings.get(i), segments.get(i));
            vectorToDocMap.put(vectorId, docId);
        }

        log.info("📥 [MEMORY] 文档 docId={} 已存入向量库，共 {} 段", docId, segments.size());
    }

    /**
     * 从内存搜索向量
     *
     * 小白讲解：
     * 如果向量库是空的，直接返回空结果，避免无意义的搜索。
     */
    @Override
    public EmbeddingSearchResult<TextSegment> searchEmbeddings(EmbeddingSearchRequest request) {
        return memoryGlobalStore.search(request);
    }

    // ============ 内存模式特有逻辑 ============

    /**
     * 搜索前检查向量库是否为空（内存模式特有优化）
     *
     * 小白讲解：
     * 重写 searchRelevant() 加一个空库检查，避免空搜索浪费资源。
     * Qdrant 不需要这个检查，因为数据库自己会处理。
     *
     * @param queryEmbedding 查询向量（已由 EmbeddingService 生成）
     * @param maxResults     最多返回几段
     * @param minScore       最低相似度阈值
     * @return 相关的文档段落
     */
    @Override
    public List<SearchResult> searchRelevant(Embedding queryEmbedding, int maxResults, double minScore) {
        if (vectorToDocMap.isEmpty()) {
            log.info("⚠️ 向量库为空，请先上传文档");
            return emptyResults();
        }

        log.info("🔍 [MEMORY] 搜索中...");
        List<SearchResult> results = VectorStoreStrategy.super.searchRelevant(queryEmbedding, maxResults, minScore);
        log.info("🔍 [MEMORY] 搜索完成，找到 {} 段相关内容", results.size());
        return results;
    }

    /**
     * 删除某个文档的所有向量数据（内存模式）
     *
     * 小白讲解：
     * 内存模式下删除文档只是移除映射关系，全局存储中的向量无法单独删除。
     * 这是内存模式的已知限制，建议生产环境使用 Qdrant 模式。
     *
     * @param docId 文档 ID
     */
    @Override
    public void removeDocument(long docId) {
        memoryStores.remove(docId);
        vectorToDocMap.entrySet().removeIf(entry -> entry.getValue() == docId);
        log.warn("⚠️ [Memory] 内存模式无法彻底清除全局存储中的向量，建议使用 Qdrant 模式");
    }

    /**
     * 获取总文档数（内存模式）
     *
     * @return 文档数量
     */
    @Override
    public int getDocCount() {
        return memoryStores.size();
    }

    /**
     * 获取总向量数（内存模式）
     *
     * @return 向量数量
     */
    @Override
    public int getVectorCount() {
        return vectorToDocMap.size();
    }

    /**
     * 获取存储类型名称
     *
     * @return "memory"
     */
    @Override
    public String getStoreType() {
        return "memory";
    }
}
