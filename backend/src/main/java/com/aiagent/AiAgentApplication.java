package com.aiagent;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 应用启动类
 * 小白讲解：这是整个后端程序的入口，就像大门一样
 * 运行这个类的 main 方法就能启动整个服务
 */
@SpringBootApplication
@MapperScan("com.aiagent.mapper") // 扫描 MyBatis Mapper 接口
@EnableScheduling // 启用定时任务（用于定期清理对话记忆缓存等）
public class AiAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiAgentApplication.class, args);
        System.out.println("""
            ============================================================
             🎉 AI Agent 后端启动成功！
             📍 服务地址: http://localhost:8080
             📖 API 文档: http://localhost:8080/api/health
            ============================================================
            """);
    }
}
