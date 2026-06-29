-- ============================================================
-- AI Agent 数据库初始化脚本
-- 使用方法：
-- 1. 启动 MySQL (通过 Docker 或本地安装)
-- 2. 执行：mysql -uroot -p < init.sql
-- 3. 或者在 MySQL Workbench 中打开并执行
-- ============================================================

-- 创建数据库（如果不存在）
CREATE DATABASE IF NOT EXISTS ai_agent_db
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE ai_agent_db;

-- ============================================================
-- 表1：user（用户表）
-- 存储注册用户信息，用于登录鉴权
-- ============================================================
DROP TABLE IF EXISTS user;
CREATE TABLE user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    username VARCHAR(50) NOT NULL UNIQUE COMMENT '用户名（登录用，唯一）',
    password VARCHAR(100) NOT NULL COMMENT '密码（BCrypt 加密存储，不可逆）',
    nickname VARCHAR(50) COMMENT '昵称（展示用，不传默认为用户名）',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- ============================================================
-- 表2：chat_session（会话表）
-- 存储用户的多个聊天会话
-- ============================================================
DROP TABLE IF EXISTS chat_session;
CREATE TABLE chat_session (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    title VARCHAR(200) NOT NULL COMMENT '会话标题',
    model_name VARCHAR(50) DEFAULT 'gemma4' COMMENT '使用的模型名称',
    use_knowledge TINYINT DEFAULT 1 COMMENT '是否使用知识库 (0=否, 1=是)',
    use_tools TINYINT DEFAULT 0 COMMENT '是否使用工具调用 (0=否, 1=是)',
    user_id BIGINT DEFAULT NULL COMMENT '所属用户ID（水平越权防护，NULL表示迁移数据无归属）',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_user_id (user_id),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天会话表';

-- ============================================================
-- 表2：chat_message（消息表）
-- 存储会话中的每条消息
-- ============================================================
DROP TABLE IF EXISTS chat_message;
CREATE TABLE chat_message (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    session_id BIGINT NOT NULL COMMENT '所属会话ID',
    role VARCHAR(20) NOT NULL COMMENT '角色 (user=用户, assistant=AI, system=系统)',
    content TEXT NOT NULL COMMENT '消息内容',
    token_count INT DEFAULT 0 COMMENT '消耗的token数量(估算)',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_session_id (session_id),
    INDEX idx_created_at (created_at),
    FOREIGN KEY (session_id) REFERENCES chat_session(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天消息表';

-- ============================================================
-- 表3：knowledge_doc（知识库文档表）
-- 存储用户上传的文档信息
-- ============================================================
DROP TABLE IF EXISTS knowledge_doc;
CREATE TABLE knowledge_doc (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    file_name VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_type VARCHAR(20) NOT NULL COMMENT '文件类型 (pdf/word/txt/md)',
    file_path VARCHAR(500) NOT NULL COMMENT '服务器存储路径',
    file_size BIGINT DEFAULT 0 COMMENT '文件大小 (字节)',
    chunk_count INT DEFAULT 0 COMMENT '切分的段落数',
    status VARCHAR(20) DEFAULT 'processing' COMMENT '状态 (processing/ready)',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库文档表';

-- ============================================================
-- 测试数据：插入一条示例会话
-- ============================================================
INSERT INTO chat_session (title, model_name, use_knowledge, use_tools)
VALUES ('欢迎使用 AI Agent', 'gemma4', 1, 0);

INSERT INTO chat_message (session_id, role, content) VALUES
(1, 'system', '你是一个乐于助人的助手'),
(1, 'assistant', '欢迎使用 AI Agent！我是你的智能助手，你可以：\n\n1. 直接和我聊天\n2. 上传文档到知识库，我会基于文档回答\n3. 开启工具模式，我能帮你计算和查时间\n\n有什么可以帮你的吗？');

-- ============================================================
-- 执行完成提示
-- ============================================================
SELECT '✅ 数据库初始化完成！' AS message;
SELECT '共创建 4 张表: user, chat_session, chat_message, knowledge_doc' AS info;
