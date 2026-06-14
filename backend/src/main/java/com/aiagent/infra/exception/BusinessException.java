package com.aiagent.infra.exception;

import lombok.Getter;

/**
 * 业务异常
 *
 * 小白讲解：
 * 当业务逻辑出错时（比如"文件保存失败"、"文档不存在"），
 * 我们抛出这个异常，全局异常处理器会把它转成友好的提示返回给前端。
 *
 * 和 RuntimeException 的区别：
 * - RuntimeException 的消息可能包含敏感信息（如文件路径、SQL 语句）
 * - BusinessException 的消息是专门给用户看的，不包含内部细节
 */
@Getter
public class BusinessException extends RuntimeException {

    /** 错误码（默认 500） */
    private final Integer code;

    /**
     * 只传消息，错误码默认 500
     */
    public BusinessException(String message) {
        super(message);
        this.code = 500;
    }

    /**
     * 传错误码和消息
     */
    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }
}
