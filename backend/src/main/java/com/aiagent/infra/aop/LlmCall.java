package com.aiagent.infra.aop;

import java.lang.annotation.*;

/**
 * LLM 调用注解
 *
 * 小白讲解：
 * 打上这个注解的方法，AOP 切面会自动给它加上：
 * 1. 调用前：记录日志（谁调的、参数是什么）
 * 2. 调用中：限流检查（防止同时太多请求把模型压垮）
 * 3. 调用后：记录耗时和 token 数
 * 4. 出错时：统一异常兜底（不让错误直接暴露给用户）
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface LlmCall {
    /** 调用描述（用于日志）*/
    String value() default "";
}
