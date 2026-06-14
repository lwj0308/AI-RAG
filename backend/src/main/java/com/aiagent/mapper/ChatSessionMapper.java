package com.aiagent.mapper;

import com.aiagent.entity.ChatSession;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 会话 Mapper
 * 小白讲解：MyBatis Plus 的 BaseMapper 已经提供了基础的 CRUD 方法
 * 例如：insert, deleteById, selectById, selectList, updateById 等
 * 不需要写 SQL，框架会自动生成
 */
@Mapper
public interface ChatSessionMapper extends BaseMapper<ChatSession> {
}
