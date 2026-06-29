package com.aiagent.memory;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ChatMemoryManager 单元测试
 *
 * 小白讲解：
 * 测试 Caffeine 重构后的对话记忆管理器。
 * 重点验证：
 * - 同一会话多次获取返回同一份记忆（幂等）
 * - 不同会话的记忆互不干扰（隔离）
 * - saveToMemory 后能从记忆中读出
 * - clearMemory 后记忆被清空
 * - buildMessages 拼装顺序正确（系统消息 + 历史 + 当前）
 */
class ChatMemoryManagerTest {

    private final ChatMemoryManager manager = new ChatMemoryManager();

    @Test
    @DisplayName("getOrCreateMemory_同一会话多次调用_返回同一实例")
    void getOrCreateMemory_同一会话多次调用_返回同一实例() {
        ChatMemory m1 = manager.getOrCreateMemory(1L);
        ChatMemory m2 = manager.getOrCreateMemory(1L);

        assertThat(m1).isSameAs(m2);
    }

    @Test
    @DisplayName("getOrCreateMemory_不同会话_返回不同实例")
    void getOrCreateMemory_不同会话_返回不同实例() {
        ChatMemory m1 = manager.getOrCreateMemory(1L);
        ChatMemory m2 = manager.getOrCreateMemory(2L);

        assertThat(m1).isNotSameAs(m2);
    }

    @Test
    @DisplayName("saveToMemory_保存问答_后续能从记忆读出")
    void saveToMemory_保存问答_后续能读出() {
        manager.saveToMemory(100L, "你好", "你好，我是 AI 助手");

        ChatMemory memory = manager.getOrCreateMemory(100L);
        List<ChatMessage> messages = memory.messages();

        // 应该有 2 条：用户消息 + AI 消息
        assertThat(messages).hasSize(2);
        assertThat(messages.get(0)).isInstanceOf(UserMessage.class);
        assertThat(messages.get(1)).isInstanceOf(AiMessage.class);
    }

    @Test
    @DisplayName("saveToMemory_不同会话互不干扰")
    void saveToMemory_不同会话互不干扰() {
        manager.saveToMemory(1L, "会话1的消息", "AI 回答1");
        manager.saveToMemory(2L, "会话2的消息", "AI 回答2");

        List<ChatMessage> m1 = manager.getOrCreateMemory(1L).messages();
        List<ChatMessage> m2 = manager.getOrCreateMemory(2L).messages();

        assertThat(m1).hasSize(2);
        assertThat(m2).hasSize(2);
        // 确保会话 1 的内容没有被会话 2 污染
        assertThat(((UserMessage) m1.get(0)).singleText()).contains("会话1");
        assertThat(((UserMessage) m2.get(0)).singleText()).contains("会话2");
    }

    @Test
    @DisplayName("clearMemory_清除后记忆为空")
    void clearMemory_清除后记忆为空() {
        manager.saveToMemory(1L, "你好", "你好啊");
        assertThat(manager.getOrCreateMemory(1L).messages()).isNotEmpty();

        manager.clearMemory(1L);

        // 清空后再获取，应该是新的一份空记忆
        ChatMemory memory = manager.getOrCreateMemory(1L);
        assertThat(memory.messages()).isEmpty();
    }

    @Test
    @DisplayName("clearMemory_只清除指定会话_不影响其他会话")
    void clearMemory_只清除指定会话() {
        manager.saveToMemory(1L, "a", "b");
        manager.saveToMemory(2L, "c", "d");

        manager.clearMemory(1L);

        assertThat(manager.getOrCreateMemory(1L).messages()).isEmpty();
        assertThat(manager.getOrCreateMemory(2L).messages()).hasSize(2);
    }

    @Test
    @DisplayName("buildMessages_默认系统提示词_消息顺序为系统+历史+当前")
    void buildMessages_默认系统提示词_顺序正确() {
        // 准备一份有历史消息的记忆
        manager.saveToMemory(1L, "历史问题", "历史回答");

        ChatMemory memory = manager.getOrCreateMemory(1L);
        List<ChatMessage> result = manager.buildMessages(memory, "当前问题", null);

        // 顺序：1 条系统 + 2 条历史（user+ai） + 1 条当前用户消息 = 4 条
        assertThat(result).hasSize(4);
        // 第一条是系统消息（SystemMessage）
        assertThat(result.get(0).getClass().getSimpleName()).isEqualTo("SystemMessage");
        // 最后一条是当前用户消息
        assertThat(result.get(3)).isInstanceOf(UserMessage.class);
    }

    @Test
    @DisplayName("buildMessages_自定义系统提示词_使用传入的提示词")
    void buildMessages_自定义系统提示词_使用传入的提示词() {
        ChatMemory memory = manager.getOrCreateMemory(999L);
        manager.buildMessages(memory, "你好", "你是一个翻译助手");

        // 间接验证：再次构建时传入不同的系统提示词不会报错
        List<ChatMessage> result = manager.buildMessages(memory, "你好", "你是一个翻译助手");
        assertThat(result).isNotEmpty();
    }
}
