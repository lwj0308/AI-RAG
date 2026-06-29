package com.aiagent.domain.message;

import com.aiagent.entity.ChatMessage;
import com.aiagent.mapper.ChatMessageMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * MessageService 单元测试
 *
 * 小白讲解：
 * 重点测试新增的 countBySessionIds 批量查询方法（N+1 修复核心）。
 * 同时覆盖空列表、正常批量、部分会话无消息等场景。
 */
@ExtendWith(MockitoExtension.class)
class MessageServiceTest {

    @Mock
    private ChatMessageMapper messageMapper;

    @InjectMocks
    private MessageService messageService;

    @Test
    @DisplayName("countBySessionIds_空列表_返回空Map不查DB")
    void countBySessionIds_空列表_返回空Map() {
        Map<Long, Integer> result = messageService.countBySessionIds(List.of());

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("countBySessionIds_null入参_返回空Map不查DB")
    void countBySessionIds_null入参_返回空Map() {
        Map<Long, Integer> result = messageService.countBySessionIds(null);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("countBySessionIds_正常批量_返回sessionId到count映射")
    void countBySessionIds_正常批量_返回映射() {
        // 模拟 mapper 返回的 GROUP BY 结果
        // 用 HashMap 而不是 Map.of()，因为值是 Object（Number）
        Map<String, Object> row1 = new HashMap<>();
        row1.put("sessionId", 1L);
        row1.put("cnt", 5L);
        Map<String, Object> row2 = new HashMap<>();
        row2.put("sessionId", 2L);
        row2.put("cnt", 3L);
        when(messageMapper.selectMaps(any(QueryWrapper.class)))
                .thenReturn(List.of(row1, row2));

        Map<Long, Integer> result = messageService.countBySessionIds(List.of(1L, 2L, 3L));

        assertThat(result).hasSize(2);
        assertThat(result.get(1L)).isEqualTo(5);
        assertThat(result.get(2L)).isEqualTo(3);
        // 会话 3 没消息，不应该出现在 Map 里
        assertThat(result).doesNotContainKey(3L);
    }

    @Test
    @DisplayName("countBySessionIds_所有会话都无消息_返回空Map")
    void countBySessionIds_所有会话都无消息_返回空Map() {
        when(messageMapper.selectMaps(any(QueryWrapper.class)))
                .thenReturn(List.of());

        Map<Long, Integer> result = messageService.countBySessionIds(List.of(1L, 2L));

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("countBySessionIds_单个会话_也能正常返回")
    void countBySessionIds_单个会话_正常返回() {
        Map<String, Object> row = new HashMap<>();
        row.put("sessionId", 99L);
        row.put("cnt", 10L);
        when(messageMapper.selectMaps(any(QueryWrapper.class)))
                .thenReturn(List.of(row));

        Map<Long, Integer> result = messageService.countBySessionIds(List.of(99L));

        assertThat(result).containsEntry(99L, 10);
    }
}
