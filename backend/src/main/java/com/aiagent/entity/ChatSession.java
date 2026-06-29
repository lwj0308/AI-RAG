package com.aiagent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话实体类
 * 小白讲解：对应数据库表 chat_session
 * 每个用户可以有多个聊天会话，就像微信的多个聊天窗口
 */
@Data
@TableName("chat_session")
public class ChatSession {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 会话标题，通常用第一条消息的前几个字 */
    private String title;

    /** 使用的模型名称，如 qwen2.5, llama3 */
    private String modelName;

    /** 是否使用知识库回答（0=否，1=是） */
    private Integer useKnowledge;

    /** 是否使用工具调用（0=否，1=是） */
    private Integer useTools;

    /** 所属用户 ID（水平越权防护：用户只能访问自己的会话） */
    private Long userId;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    // ============ 下面是和数据库无关的字段 ============

    /** 消息条数（查询列表时填充）*/
    @TableField(exist = false)
    private Integer messageCount;
}
