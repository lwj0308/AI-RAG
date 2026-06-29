package com.aiagent.llm.embedding;

import com.aiagent.infra.config.AiProperties;
import com.aiagent.llm.LlmProvider;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 嵌入服务（LLM 层）
 *
 * 小白讲解：
 * 专门负责"把文字变成向量"这件事。
 * 以前这个活儿是在 VectorStoreStrategy（Memory 层）里做的，
 * 但 Memory 层不应该依赖 LLM 层，所以把嵌入逻辑提到 LLM 层。
 * 就像图书馆（Memory）只管存书和找书，至于书怎么印刷（Embedding）是印刷厂（LLM）的事。
 *
 * 设计模式：
 * 把"生成向量"的职责从 Memory 层剥离到 LLM 层，消除循环依赖。
 * 遵循单一职责原则——EmbeddingService 只管"文字→向量"，VectorStoreStrategy 只管"存和取"。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmbeddingService {

    /** LLM 提供商（通过它获取 Embedding 模型，不绑定具体厂商） */
    private final LlmProvider llmProvider;

    /** AI 配置属性（从 application.yml 读取切分大小等配置） */
    private final AiProperties aiProperties;

    /**
     * 切分文档为小段
     *
     * 小白讲解：
     * 一篇文档可能很长，需要切成小段才能逐段生成向量。
     * 比如一篇 5000 字的文档，按 500 字一段切，就变成 10 段。
     *
     * @param document 文档内容
     * @return 切分后的段落列表
     */
    public List<TextSegment> splitDocument(Document document) {
        AiProperties.Knowledge config = aiProperties.getKnowledge();
        DocumentSplitter splitter = DocumentSplitters.recursive(
                config.getChunkSize(), config.getChunkOverlap());
        return splitter.split(document);
    }

    /**
     * 给段落附加来源 metadata
     *
     * 小白讲解：
     * 每段文字需要标记"来自哪个文档"，这样搜索结果才能显示来源。
     * 就像书页上的页码和书名，方便你找到原文。
     *
     * @param segments 段落列表
     * @param docId    文档 ID
     * @param fileName 文件名
     */
    public void attachMetadata(List<TextSegment> segments, long docId, String fileName) {
        for (int i = 0; i < segments.size(); i++) {
            segments.get(i).metadata().put("docId", String.valueOf(docId));
            segments.get(i).metadata().put("fileName", fileName);
            segments.get(i).metadata().put("chunkIndex", String.valueOf(i));
        }
    }

    /**
     * 批量生成向量
     *
     * 小白讲解：
     * 把每段文字都转成一组数字（向量），计算机才能比较"意思相不相似"。
     * 就像把中文翻译成数学语言，让计算机能理解文字的含义。
     *
     * @param segments 段落列表
     * @return 向量列表（和段落一一对应）
     */
    public List<Embedding> embedSegments(List<TextSegment> segments) {
        if (segments == null || segments.isEmpty()) {
            return List.of();
        }
        EmbeddingModel embeddingModel = llmProvider.getEmbeddingModel();
        if (embeddingModel == null) {
            throw new IllegalStateException("Embedding 模型未初始化");
        }
        return embeddingModel.embedAll(segments).content();
    }

    /**
     * 生成查询向量（用于搜索）
     *
     * 小白讲解：
     * 用户输入一个问题，也要把问题转成向量，
     * 然后才能在向量库里找"意思最接近"的文档段落。
     *
     * @param query 查询文本
     * @return 查询向量
     */
    public Embedding embedQuery(String query) {
        EmbeddingModel embeddingModel = llmProvider.getEmbeddingModel();
        if (embeddingModel == null) {
            throw new IllegalStateException("Embedding 模型未初始化");
        }
        return embeddingModel.embed(query).content();
    }

    /**
     * 获取最低相似度阈值
     *
     * 小白讲解：
     * 搜索时只返回相似度高于这个阈值的结果，太不相关的就过滤掉了。
     * 比如阈值 0.5，那相似度只有 0.3 的段落就不会返回。
     *
     * @return 最低相似度阈值（0~1）
     */
    public double getMinScore() {
        return aiProperties.getKnowledge().getMinScore();
    }
}
