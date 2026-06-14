package com.aiagent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文档上传响应 DTO
 * 小白讲解：用户上传文件后返回的信息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocUploadResponse {

    /** 文档 ID */
    private Long docId;

    /** 文件名 */
    private String fileName;

    /** 状态：uploading / processing / ready / error */
    private String status;
}
