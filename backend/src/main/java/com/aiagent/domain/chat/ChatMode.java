package com.aiagent.domain.chat;

import lombok.Getter;

/**
 * 聊天模式枚举
 *
 * 小白讲解：
 * 以前用字符串 "tools"/"rag"/"plain" 来区分聊天模式，
 * 字符串容易拼错，编译器也检查不出来。
 * 改成枚举后，拼错直接编译报错，switch 也能穷举所有分支。
 *
 * 三种模式对应后端的三种 ChatModeStrategy：
 * - PLAIN：纯对话，直接和 AI 聊天
 * - RAG：知识库模式，AI 会先检索你上传的文档再回答
 * - TOOLS：工具模式，AI 可以调用计算器、查时间等工具
 */
@Getter
public enum ChatMode {

    /** 纯对话模式 */
    PLAIN("纯对话"),

    /** 知识库模式（RAG = Retrieval-Augmented Generation，检索增强生成） */
    RAG("知识库"),

    /** 工具调用模式 */
    TOOLS("工具");

    /** 模式的中文名称（用于日志显示）
     * -- GETTER --
     *  获取模式的中文名称
     *
     * @return 中文名称，如"纯对话"、"知识库"、"工具"
     */
    private final String label;

    ChatMode(String label) {
        this.label = label;
    }

    /**
     * 根据请求参数判断聊天模式
     *
     * 小白讲解：
     * 把"判断用哪种模式"的逻辑放在枚举里，
     * ChatService 就不用写 if-else 了，直接 ChatMode.fromRequest(request) 一行搞定。
     *
     * @param useTools    是否使用工具
     * @param useKnowledge 是否使用知识库
     * @return 对应的聊天模式
     */
    public static ChatMode fromRequest(Boolean useTools, Boolean useKnowledge) {
        if (Boolean.TRUE.equals(useTools)) return TOOLS;
        if (Boolean.TRUE.equals(useKnowledge)) return RAG;
        return PLAIN;
    }
}
