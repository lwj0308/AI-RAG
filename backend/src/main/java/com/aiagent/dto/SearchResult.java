package com.aiagent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 向量搜索结果 DTO
 *
 * 小白讲解：
 * 当用户提问时，系统会从知识库中搜索最相关的文档段落
 * 每个搜索结果包含三部分信息：
 * 1. text - 文档段落的文本内容
 * 2. fileName - 这段内容来自哪个文档（方便 AI 引用来源）
 * 3. score - 相似度分数（0~1，越高越相关）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchResult {

    /** 文档段落文本 */
    private String text;

    /** 来源文档文件名 */
    private String fileName;

    /** 相似度分数（0~1，越高越相关） */
    private double score;
}
