package com.aiagent.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建会话请求 DTO
 * 小白讲解：前端创建新会话时传给后端的数据结构
 * 用专门的类接收请求参数，避免 Map<String, Object> 的类型转换异常
 */
@Data
public class CreateSessionRequest {

    /** 会话标题，默认"新对话" */
    @Size(max = 100, message = "标题最多100个字符")
    private String title = "新对话";

    /** 使用的模型名称（为空则由后端从配置读取默认模型） */
    @Size(max = 50, message = "模型名称不能超过50个字符")
    private String modelName;

    /** 是否使用知识库（1=使用，0=不使用），默认使用 */
    private Integer useKnowledge = 1;

    /** 是否使用工具调用（1=使用，0=不使用），默认不使用 */
    private Integer useTools = 0;
}
