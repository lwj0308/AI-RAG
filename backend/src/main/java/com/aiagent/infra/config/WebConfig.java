package com.aiagent.infra.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 配置类
 * 小白讲解：配置跨域访问（让前端能调用后端 API）
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /**
     * 配置跨域
     * 允许前端 http://localhost:5173 访问后端 API
     * 否则会因为浏览器的同源策略被拒绝
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                // 允许的来源（前端地址）
                .allowedOriginPatterns("http://localhost:*")
                // 允许的方法
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                // 允许携带凭证
                .allowCredentials(true)
                // 允许的头
                .allowedHeaders("*");
    }
}
