package com.aiagent.domain.message;

import com.aiagent.entity.ChatMessage;
import com.aiagent.mapper.ChatMessageMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 消息服务
 *
 * 小白讲解：
 * 负责管理每条聊天消息的存储和查询
 * 每条消息都属于一个会话（session），并且有 role 属性：
 * - user: 用户发的消息
 * - assistant: AI 回复的消息
 * - system: 系统消息（比如提示词）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MessageService {

    private final ChatMessageMapper messageMapper;

    /**
     * 保存一条消息
     *
     * @param sessionId 所属会话ID
     * @param role 角色（user/assistant/system）
     * @param content 消息内容
     * @return 消息对象
     */
    public ChatMessage save(Long sessionId, String role, String content) {
        ChatMessage message = new ChatMessage();
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setTokenCount(countTokens(content));
        message.setCreatedAt(LocalDateTime.now());

        messageMapper.insert(message);
        return message;
    }

    /**
     * 获取某个会话的所有消息（按时间正序）
     */
    public List<ChatMessage> getBySessionId(Long sessionId) {
        QueryWrapper<ChatMessage> wrapper = new QueryWrapper<>();
        wrapper.eq("session_id", sessionId).orderByAsc("created_at");
        return messageMapper.selectList(wrapper);
    }

    /**
     * 统计某个会话的消息数
     */
    public Integer countBySessionId(Long sessionId) {
        QueryWrapper<ChatMessage> wrapper = new QueryWrapper<>();
        wrapper.eq("session_id", sessionId);
        return Math.toIntExact(messageMapper.selectCount(wrapper));
    }

    /**
     * 批量统计多个会话的消息数量（修复 N+1 查询问题）
     *
     * 小白讲解：
     * 以前 SessionService.getAllWithMessageCount 会在循环里逐个调用 countBySessionId，
     * 假设用户有 10 个会话，就要执行 1 + 10 = 11 次 SQL 查询（这就是 N+1 问题）。
     *
     * 现在改用一条 SQL：SELECT session_id, COUNT(*) FROM chat_message
     *                  WHERE session_id IN (?, ?, ...) GROUP BY session_id
     * 一次查询就能拿到所有会话的消息数，性能更好。
     *
     * @param sessionIds 会话 ID 列表
     * @return Map<sessionId, 消息数量>，未在结果中出现的会话视为 0 条
     */
    public Map<Long, Integer> countBySessionIds(List<Long> sessionIds) {
        if (sessionIds == null || sessionIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 用 QueryWrapper 构建 GROUP BY 查询
        QueryWrapper<ChatMessage> wrapper = new QueryWrapper<>();
        wrapper.select("session_id AS sessionId, COUNT(*) AS cnt")
                .in("session_id", sessionIds)
                .groupBy("session_id");
        List<Map<String, Object>> rows = messageMapper.selectMaps(wrapper);
        // 把 List<Map> 转成 Map<sessionId, count>，方便后续按 sessionId 取值
        return rows.stream().collect(Collectors.toMap(
                row -> ((Number) row.get("sessionId")).longValue(),
                row -> ((Number) row.get("cnt")).intValue()
        ));
    }

    /**
     * 简单的 token 估算
     * 小白讲解：
     * 中文通常 1 个字 ≈ 1.5 tokens
     * 英文通常 4 个字符 ≈ 3 tokens
     * 这里做一个粗略估算，够用即可
     * 如果需要精确计算，应该使用模型专用的 tokenizer
     */
    private int countTokens(String content) {
        if (content == null || content.isEmpty()) return 0;

        int chineseCount = 0;
        int otherCount = 0;

        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            // 判断是否是中文字符（大致范围）
            if (c >= '\u4e00' && c <= '\u9fff') {
                chineseCount++;
            } else {
                otherCount++;
            }
        }

        // 中文: 约 1.5 字 = 1 token
        // 英文: 约 4 字符 = 3 token
        return (int)(chineseCount / 1.5 + otherCount / 4.0 * 3);
    }
}
