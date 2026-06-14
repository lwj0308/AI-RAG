package com.aiagent.mapper;

import com.aiagent.entity.ChatMessage;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 消息 Mapper
 * 小白讲解：继承 BaseMapper 就自动获得了 CRUD 能力
 */
@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessage> {
}
