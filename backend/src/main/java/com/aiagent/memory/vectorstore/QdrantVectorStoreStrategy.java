package com.aiagent.memory.vectorstore;

import com.aiagent.dto.SearchResult;
import com.aiagent.infra.config.AiProperties;
import com.aiagent.infra.exception.BusinessException;
import com.aiagent.llm.LlmProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.qdrant.QdrantEmbeddingStore;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

/**
 * Qdrant 向量存储策略
 *
 * 小白讲解：
 * 这是"用 Qdrant 数据库存向量"的实现。
 * 优点：数据持久化，重启不丢失，推荐生产环境使用
 * 缺点：需要额外安装 Qdrant 数据库（Docker 一行命令就行）
 *
 * Qdrant 是什么？—— 一个专门存向量、搜向量的数据库，
 * 就像 MySQL 是存表格数据的数据库一样。
 *
 * @ConditionalOnProperty 的意思是：
 * 只有当 ai.vector-store.type = qdrant 时，Spring 才会创建这个 Bean。
 * 这样就不会和 InMemoryVectorStoreStrategy 冲突了。
 *
 * 设计模式：
 * 公共逻辑（切分文档、生成向量、附加 metadata、搜索流程）全部在接口的 default 方法中，
 * 本类只需实现三个最小差异方法：
 * - getLlmProvider()：提供 LLM 提供商
 * - storeEmbeddings()：存到 Qdrant
 * - searchEmbeddings()：从 Qdrant 搜索
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.vector-store.type", havingValue = "qdrant")
public class QdrantVectorStoreStrategy implements VectorStoreStrategy {

    /** LLM 提供商（通过它获取 Embedding 模型，不绑定具体厂商） */
    private final LlmProvider llmProvider;

    /** AI 配置属性（从 application.yml 读取切分大小、最低相似度等配置） */
    private final AiProperties aiProperties;

    // ============ 从 application.yml 读取 Qdrant 配置 ============

    /** Qdrant 主机地址 */
    @Value("${ai.vector-store.qdrant.host:localhost}")
    private String qdrantHost;

    /** Qdrant GRPC 端口（注意：REST 端口是 6333，GRPC 端口是 6334） */
    @Value("${ai.vector-store.qdrant.port:6334}")
    private int qdrantPort;

    /** Qdrant 集合名称（类似 MySQL 的表名） */
    @Value("${ai.vector-store.qdrant.collection-name:ai-agent-knowledge-base}")
    private String qdrantCollectionName;

    /**
     * 向量维度：必须和 Embedding 模型输出一致
     * nomic-embed-text (Ollama): 768 维
     * qwen3-embedding:0.6b (Ollama): 1024 维
     * mxbai-embed-large (Ollama): 1024 维
     * text-embedding-3-small (OpenAI): 1536 维
     */
    @Value("${ai.vector-store.qdrant.dimension:768}")
    private int qdrantDimension;

    // ============ Qdrant 模式专用字段 ============

    /** Qdrant 向量存储（LangChain4j 1.x 已修复 bug，可以正常使用了） */
    private QdrantEmbeddingStore qdrantStore;

    /** 复用的 HTTP 客户端，避免每次请求都新建 */
    private HttpClient httpClient;

    /** Jackson JSON 解析器（Spring Boot 自带，零额外依赖） */
    private static final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 初始化 Qdrant 连接
     *
     * 小白讲解：
     * LangChain4j 1.x 的 QdrantEmbeddingStore 已经修复了 0.32.0 的 bug：
     * - ✅ 搜索时正确返回向量数据
     * - ✅ 存储时自动把文本内容写入 payload
     * 所以现在可以直接用了，不需要再用 Qdrant 原生客户端 workaround
     */
    @PostConstruct
    public void init() {
        log.info("🔧 初始化向量存储，模式: Qdrant");
        log.info("🔌 正在连接 Qdrant 向量数据库...");
        log.info("   地址: {}:{}", qdrantHost, qdrantPort);
        log.info("   集合: {}", qdrantCollectionName);
        log.info("   维度: {}", qdrantDimension);

        httpClient = HttpClient.newHttpClient();

        try {
            ensureCollectionExists();

            qdrantStore = QdrantEmbeddingStore.builder()
                    .host(qdrantHost)
                    .port(qdrantPort)
                    .collectionName(qdrantCollectionName)
                    .build();

            log.info("✅ 向量存储模式：Qdrant（数据持久化，重启不丢失）");
            log.info("   控制台: http://{}:6333/dashboard", qdrantHost);
        } catch (Exception e) {
            log.error("❌ Qdrant 连接失败: {}", e.getMessage());
            log.error("   请确认 Qdrant 是否已启动。Windows Docker 启动命令：");
            log.error("   docker run -d -p 6333:6333 -p 6334:6334 -v qdrant_storage:/qdrant/storage qdrant/qdrant");
            throw new BusinessException("向量数据库连接失败，请联系管理员");
        }
    }

    // ============ 实现最小差异方法 ============

    /**
     * 提供 LLM 提供商（让接口的 default 方法能访问到）
     */
    @Override
    public LlmProvider getLlmProvider() {
        return llmProvider;
    }

    @Override
    public AiProperties.Knowledge getKnowledgeConfig() {
        return aiProperties.getKnowledge();
    }

    /**
     * 存入 Qdrant（Qdrant 模式专用）
     *
     * 小白讲解：
     * LangChain4j 1.x 的 QdrantEmbeddingStore 已经修复了 0.32.0 的 bug，
     * 现在可以放心使用 addAll() 方法，它会自动：
     * - 把向量数据存入 Qdrant
     * - 把文本内容写入 payload
     * - 把 metadata 也写入 payload
     */
    @Override
    public void storeEmbeddings(List<TextSegment> segments, List<Embedding> embeddings) {
        if (segments == null || segments.isEmpty()) {
            log.warn("⚠️ 段落列表为空，跳过存储");
            return;
        }

        if (qdrantStore == null) {
            throw new BusinessException("Qdrant 存储未初始化");
        }

        String docIdStr = segments.get(0).metadata().getString("docId");
        if (docIdStr == null) {
            log.warn("⚠️ 段落 metadata 中缺少 docId，跳过存储");
            return;
        }
        long docId = Long.parseLong(docIdStr);
        log.info("📥 [QDRANT] 文档 docId={} 写入 {} 条向量", docId, segments.size());
        qdrantStore.addAll(embeddings, segments);
        log.info("✅ [QDRANT] 文档 docId={} 已存入向量库", docId);
    }

    /**
     * 从 Qdrant 搜索向量
     */
    @Override
    public EmbeddingSearchResult<TextSegment> searchEmbeddings(EmbeddingSearchRequest request) {
        if (qdrantStore == null) {
            throw new BusinessException("Qdrant 存储未初始化");
        }
        return qdrantStore.search(request);
    }

    // ============ Qdrant 模式特有逻辑 ============

    /**
     * Qdrant 搜索带异常兜底
     *
     * 小白讲解：
     * 重写 searchRelevant() 加 try/catch 兜底，
     * Qdrant 网络异常时返回空结果而不是抛异常，避免影响用户体验。
     */
    @Override
    public List<SearchResult> searchRelevant(String query, int maxResults) {
        log.info("🔍 [QDRANT] 搜索: {}", truncateForLog(query, 50));

        try {
            List<SearchResult> results = VectorStoreStrategy.super.searchRelevant(query, maxResults);
            log.info("🔍 [QDRANT] 搜索完成，找到 {} 段相关内容", results.size());
            return results;
        } catch (Exception e) {
            log.error("❌ [Qdrant] 搜索失败: {}", e.getMessage());
            return emptyResults();
        }
    }

    /**
     * 确保 Qdrant 集合存在（不存在则创建）
     *
     * 小白讲解：
     * QdrantEmbeddingStore 1.x 不会自动创建集合，需要我们手动创建。
     * 这里通过 Qdrant 的 REST API 来创建集合，指定向量维度和余弦相似度。
     */
    private void ensureCollectionExists() {
        try {
            String collectionUrl = String.format("http://%s:6333/collections/%s", qdrantHost, qdrantCollectionName);

            HttpRequest checkRequest = HttpRequest.newBuilder()
                    .uri(URI.create(collectionUrl))
                    .GET()
                    .build();
            var checkResponse = httpClient.send(checkRequest, HttpResponse.BodyHandlers.ofString());

            if (checkResponse.statusCode() == 200) {
                log.info("ℹ️ Qdrant 集合 '{}' 已存在，跳过创建", qdrantCollectionName);
                return;
            }

            String createBody = String.format(
                    "{\"vectors\":{\"size\":%d,\"distance\":\"Cosine\"}}", qdrantDimension);
            HttpRequest createRequest = HttpRequest.newBuilder()
                    .uri(URI.create(collectionUrl))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(createBody))
                    .build();
            var createResponse = httpClient.send(createRequest, HttpResponse.BodyHandlers.ofString());

            if (createResponse.statusCode() == 200) {
                log.info("✅ Qdrant 集合 '{}' 创建成功（维度={}，距离=余弦相似度）",
                        qdrantCollectionName, qdrantDimension);
            } else {
                log.warn("⚠️ Qdrant 集合创建可能失败: HTTP {} - {}", createResponse.statusCode(), createResponse.body());
            }
        } catch (Exception e) {
            log.warn("⚠️ 检查/创建 Qdrant 集合失败: {}，尝试继续初始化", e.getMessage());
        }
    }

    /**
     * 删除某个文档的所有向量数据（Qdrant 模式）
     *
     * 小白讲解：
     * QdrantEmbeddingStore 不直接支持按 metadata 删除，
     * 所以这里通过 Qdrant 的 REST API 删除指定 docId 的数据。
     *
     * @param docId 文档 ID
     */
    @Override
    public void removeDocument(long docId) {
        try {
            String jsonBody = String.format(
                    "{\"filter\":{\"must\":[{\"key\":\"docId\",\"match\":{\"value\":\"%d\"}}]}}",
                    docId);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            String.format("http://%s:6333/collections/%s/points/delete",
                                    qdrantHost, qdrantCollectionName)))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                log.info("🗑️ [Qdrant] 文档 docId={} 的向量数据已删除", docId);
            } else {
                log.warn("⚠️ [Qdrant] 删除文档 docId={} 失败: HTTP {}", docId, response.statusCode());
            }
        } catch (Exception e) {
            log.warn("⚠️ [Qdrant] 删除文档 docId={} 失败: {}，建议在 Qdrant 控制台手动删除", docId, e.getMessage());
        }
    }

    /**
     * 获取总文档数（Qdrant 模式不支持，返回 -1）
     *
     * @return -1（Qdrant 模式暂不支持统计文档数）
     */
    @Override
    public int getDocCount() {
        return -1;
    }

    /**
     * 获取总向量数（Qdrant 模式，通过 REST API 获取）
     *
     * 小白讲解：
     * 通过 Qdrant 的 REST API 查询集合信息，从返回的 JSON 中解析出 points_count。
     *
     * @return 向量数量，获取失败返回 -1
     */
    @Override
    public int getVectorCount() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            String.format("http://%s:6333/collections/%s",
                                    qdrantHost, qdrantCollectionName)))
                    .GET()
                    .build();
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            // 用 Jackson 解析 JSON，比手动字符串解析更安全可靠
            JsonNode root = objectMapper.readTree(response.body());
            return root.path("result").path("points_count").asInt(-1);
        } catch (Exception e) {
            return -1;
        }
    }

    /**
     * 获取存储类型名称
     *
     * @return "qdrant"
     */
    @Override
    public String getStoreType() {
        return "qdrant";
    }
}
