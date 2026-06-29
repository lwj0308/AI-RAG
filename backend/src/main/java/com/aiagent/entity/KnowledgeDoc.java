package com.aiagent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识库文档实体类
 * 小白讲解：对应数据库表 knowledge_doc
 * 用户上传的每个文件都会有一条记录
 * status 字段记录文档的处理进度：上传中 -> 处理中 -> 就绪/失败
 */
@Data
@TableName("knowledge_doc")
public class KnowledgeDoc {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文件名（带后缀，如 产品说明书.pdf）*/
    private String fileName;

    /** 文件类型：pdf/word/txt/md */
    private String fileType;

    /** 文件在服务器上的存储路径（不暴露给前端，防止路径泄露） */
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String filePath;

    /** 文件大小（字节）*/
    private Long fileSize;

    /** 文档被切分成多少段 */
    private Integer chunkCount;

    /**
     * 状态：
     * - processing: 正在解析并向量化
     * - ready: 处理完成，可以使用
     *
     * 小白讲解：之前还有 error 状态，但上传失败时我们会直接清理数据
     * 不再保存失败记录，所以不需要 error 状态了
     */
    private String status;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
