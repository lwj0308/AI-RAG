package com.aiagent.domain.session;

import com.aiagent.entity.ChatSession;
import com.aiagent.infra.config.AiProperties;
import com.aiagent.infra.exception.BusinessException;
import com.aiagent.llm.chat.LlmChatService;
import com.aiagent.mapper.ChatSessionMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * SessionService 单元测试
 *
 * 小白讲解：
 * 重点测试水平越权防护：用户只能操作属于自己的会话。
 * 这是安全核心逻辑，必须有测试覆盖，防止以后改动时被破坏。
 *
 * 测试覆盖：
 * - getOwnedSession 会话存在且归属正确 → 返回会话
 * - getOwnedSession 会话不存在 → 抛 404
 * - getOwnedSession 会话属于别人 → 抛 403
 * - 历史数据兼容（user_id 为 NULL 的会话不拦截）
 * - delete 校验归属后才清理记忆和删除
 */
@ExtendWith(MockitoExtension.class)
class SessionServiceTest {

    @Mock
    private ChatSessionMapper sessionMapper;

    @Mock
    private com.aiagent.domain.message.MessageService messageService;

    @Mock
    private LlmChatService llmChatService;

    @Mock
    private AiProperties aiProperties;

    @InjectMocks
    private SessionService sessionService;

    private ChatSession buildSession(Long sessionId, Long userId) {
        ChatSession s = new ChatSession();
        s.setId(sessionId);
        s.setUserId(userId);
        s.setTitle("测试会话");
        return s;
    }

    @Test
    @DisplayName("delete_会话存在且归属正确_执行清理和删除")
    void delete_归属正确_执行删除() {
        Long sessionId = 1L;
        Long userId = 100L;
        when(sessionMapper.selectById(sessionId)).thenReturn(buildSession(sessionId, userId));

        sessionService.delete(sessionId, userId);

        verify(llmChatService, org.mockito.Mockito.times(1)).clearMemory(sessionId);
        verify(sessionMapper, org.mockito.Mockito.times(1)).deleteById(sessionId);
    }

    @Test
    @DisplayName("delete_会话不存在_抛404不执行删除")
    void delete_会话不存在_抛404() {
        when(sessionMapper.selectById(999L)).thenReturn(null);

        assertThatThrownBy(() -> sessionService.delete(999L, 100L))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("code", 404);

        verify(llmChatService, never()).clearMemory(anyLong());
        verify(sessionMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("delete_会话属于别人_抛403不执行删除")
    void delete_会话属于别人_抛403() {
        Long sessionId = 1L;
        // 会话属于用户 200，但当前是用户 100
        when(sessionMapper.selectById(sessionId)).thenReturn(buildSession(sessionId, 200L));

        assertThatThrownBy(() -> sessionService.delete(sessionId, 100L))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("code", 403);

        verify(llmChatService, never()).clearMemory(anyLong());
        verify(sessionMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("getByIdWithMessageCount_会话不存在_抛404")
    void getByIdWithMessageCount_会话不存在_抛404() {
        when(sessionMapper.selectById(999L)).thenReturn(null);

        assertThatThrownBy(() -> sessionService.getByIdWithMessageCount(999L, 100L))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("code", 404);
    }

    @Test
    @DisplayName("getByIdWithMessageCount_会话属于别人_抛403")
    void getByIdWithMessageCount_会话属于别人_抛403() {
        when(sessionMapper.selectById(1L)).thenReturn(buildSession(1L, 200L));

        assertThatThrownBy(() -> sessionService.getByIdWithMessageCount(1L, 100L))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("code", 403);
    }

    @Test
    @DisplayName("getByIdWithMessageCount_历史数据user_id为NULL_不拦截返回会话")
    void getByIdWithMessageCount_历史数据user_id为NULL_不拦截() {
        // 历史迁移数据 user_id 为 NULL，不应被拦截
        ChatSession session = buildSession(1L, null);
        when(sessionMapper.selectById(1L)).thenReturn(session);
        when(messageService.countBySessionId(1L)).thenReturn(5);

        ChatSession result = sessionService.getByIdWithMessageCount(1L, 100L);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getMessageCount()).isEqualTo(5);
    }

    @Test
    @DisplayName("getByIdWithMessageCount_归属正确_返回会话和消息数")
    void getByIdWithMessageCount_归属正确_返回会话() {
        Long sessionId = 1L;
        Long userId = 100L;
        when(sessionMapper.selectById(sessionId)).thenReturn(buildSession(sessionId, userId));
        when(messageService.countBySessionId(sessionId)).thenReturn(10);

        ChatSession result = sessionService.getByIdWithMessageCount(sessionId, userId);

        assertThat(result).isNotNull();
        assertThat(result.getUserId()).isEqualTo(userId);
        assertThat(result.getMessageCount()).isEqualTo(10);
    }

    @Test
    @DisplayName("getMessagesBySessionId_会话不存在_抛404不查询消息")
    void getMessagesBySessionId_会话不存在_抛404() {
        when(sessionMapper.selectById(999L)).thenReturn(null);

        assertThatThrownBy(() -> sessionService.getMessagesBySessionId(999L, 100L))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("code", 404);

        verify(messageService, never()).getBySessionId(anyLong());
    }

    @Test
    @DisplayName("getMessagesBySessionId_会话属于别人_抛403不查询消息")
    void getMessagesBySessionId_会话属于别人_抛403() {
        when(sessionMapper.selectById(1L)).thenReturn(buildSession(1L, 200L));

        assertThatThrownBy(() -> sessionService.getMessagesBySessionId(1L, 100L))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("code", 403);

        verify(messageService, never()).getBySessionId(anyLong());
    }

    @Test
    @DisplayName("update_传入null会话_记录日志并忽略不抛异常")
    void update_传入null_忽略不抛异常() {
        // 这个方法对 null 入参直接返回，不抛异常
        sessionService.update(100L, null);

        verify(sessionMapper, never()).updateById(any(ChatSession.class));
    }
}
