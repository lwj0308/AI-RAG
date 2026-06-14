package com.aiagent.domain.message;

/**
 * 消息角色常量
 *
 * 小白讲解：
 * 以前 "user"、"assistant" 这些字符串散落在各个类里，
 * 容易拼错，改起来也麻烦。提取成常量后：
 * 1. 写 MessageRole.USER 不会拼错（IDE 自动补全）
 * 2. 改值只需改一处
 * 3. 代码意图更清晰
 */
public final class MessageRole {

    /** 用户消息 */
    public static final String USER = "user";

    /** AI 助手消息 */
    public static final String ASSISTANT = "assistant";

    /** 系统消息 */
    public static final String SYSTEM = "system";

    private MessageRole() {
        // 工具类不允许实例化
    }
}
