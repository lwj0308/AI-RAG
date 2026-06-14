package com.aiagent.dto;

import lombok.Data;

/**
 * 统一响应结果类
 * 小白讲解：所有接口的返回值都用这个类包装
 * 前端收到的都是固定格式的 JSON，方便解析
 *
 * 返回格式示例：
 * {
 *   "code": 200,
 *   "message": "success",
 *   "data": {...}
 * }
 */
@Data
public class Result<T> {

    /** 状态码：200=成功，500=错误，其他=业务错误 */
    private Integer code;

    /** 提示信息 */
    private String message;

    /** 实际返回的数据 */
    private T data;

    /**
     * 成功返回（不带数据）
     */
    public static <T> Result<T> success() {
        Result<T> result = new Result<>();
        result.setCode(200);
        result.setMessage("success");
        return result;
    }

    /**
     * 成功返回（带数据）
     * @param data 要返回给前端的数据
     */
    public static <T> Result<T> success(T data) {
        Result<T> result = new Result<>();
        result.setCode(200);
        result.setMessage("success");
        result.setData(data);
        return result;
    }

    /**
     * 错误返回
     * @param message 错误提示信息
     */
    public static <T> Result<T> error(String message) {
        Result<T> result = new Result<>();
        result.setCode(500);
        result.setMessage(message);
        return result;
    }

    /**
     * 自定义状态码的错误返回
     */
    public static <T> Result<T> error(Integer code, String message) {
        Result<T> result = new Result<>();
        result.setCode(code);
        result.setMessage(message);
        return result;
    }
}
