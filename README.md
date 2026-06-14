# AI Agent - 本地知识库智能问答系统

> 🤖 一个从零开始搭建的 AI Agent 项目，使用 Java + Vue3 技术栈
> 基于本地大模型（Ollama），支持知识库问答和工具调用

---

## 🎯 项目特色

| 功能 | 描述 |
|------|------|
| 💬 **智能对话** | 与本地大模型聊天，支持多会话管理 |
| 📚 **知识库问答 (RAG)** | 上传 PDF/Word/TXT，基于文档内容智能回答，并标注来源文档 |
| 🔧 **工具调用** | 自动调用计算器、查时间等工具 |
| 🚀 **流式输出 (SSE)** | 像 ChatGPT 一样实时显示回答 |
| 🔒 **完全本地** | 数据不上传云端，隐私可控 |

---

## 📁 项目结构

```
newApp/
├── backend/                     # Java 后端
│   ├── pom.xml                 # Maven 依赖配置
│   ├── db/
│   │   └── init.sql            # 数据库初始化脚本
│   └── src/main/
│       ├── java/com/aiagent/
│       │   ├── AiAgentApplication.java    # 启动类
│       │   ├── controller/                # 接口层 (API 接口)
│       │   │   ├── ChatController.java    # 聊天接口 (含 SSE)
│       │   │   ├── SessionController.java # 会话管理
│       │   │   └── KnowledgeController.java # 知识库管理
│       │   ├── domain/                    # 业务领域层
│       │   │   ├── chat/ChatService.java  # 聊天业务调度
│       │   │   ├── session/SessionService.java # 会话业务
│       │   │   ├── message/MessageService.java # 消息业务
│       │   │   └── knowledge/KnowledgeService.java # 文档上传与处理
│       │   ├── llm/                       # 大模型调用层
│       │   │   ├── LlmProvider.java       # LLM 厂商抽象接口
│       │   │   ├── ollama/OllamaLlmProvider.java # Ollama 实现
│       │   │   ├── openai/OpenAiLlmProvider.java # OpenAI 实现
│       │   │   ├── chat/LlmChatService.java # 对话服务 (含 RAG + 工具)
│       │   │   ├── chatmode/              # 聊天模式策略
│       │   │   │   ├── ChatModeStrategy.java   # 策略接口
│       │   │   │   ├── PlainChatMode.java      # 普通聊天
│       │   │   │   ├── RagChatMode.java        # RAG 知识库聊天
│       │   │   │   └── ToolsChatMode.java      # 工具调用聊天
│       │   │   └── tool/ToolService.java  # 工具调用服务
│       │   ├── memory/                    # 记忆向量层
│       │   │   ├── ChatMemoryManager.java # 对话记忆管理
│       │   │   ├── DocumentParserService.java # 文档解析
│       │   │   └── vectorstore/           # 向量存储
│       │   │       ├── VectorStoreService.java      # 向量存储服务
│       │   │       ├── VectorStoreStrategy.java     # 存储策略接口
│       │   │       ├── InMemoryVectorStoreStrategy.java # 内存存储
│       │   │       └── QdrantVectorStoreStrategy.java  # Qdrant 存储
│       │   ├── infra/                     # 审计安全层
│       │   │   ├── aop/                   # AOP 切面
│       │   │   │   ├── LlmCall.java       # LLM 调用注解
│       │   │   │   └── LlmCallAspect.java # LLM 调用切面
│       │   │   ├── exception/             # 异常处理
│       │   │   │   ├── BusinessException.java    # 业务异常
│       │   │   │   └── GlobalExceptionHandler.java # 全局异常处理
│       │   │   └── config/                # 配置
│       │   │       ├── AiConfig.java      # AI 模型配置
│       │   │       ├── AiProperties.java  # 配置属性
│       │   │       ├── ExecutorConfig.java # 线程池配置
│       │   │       ├── RedisConfig.java   # Redis 配置
│       │   │       └── WebConfig.java     # 跨域配置
│       │   ├── dto/                       # 请求/响应对象
│       │   │   ├── ChatRequest.java
│       │   │   ├── ChatResponse.java
│       │   │   ├── CreateSessionRequest.java
│       │   │   ├── DocUploadResponse.java
│       │   │   └── SearchResult.java
│       │   ├── entity/                    # 数据库实体
│       │   │   ├── ChatSession.java
│       │   │   ├── ChatMessage.java
│       │   │   └── KnowledgeDoc.java
│       │   └── mapper/                    # MyBatis Plus Mapper
│       └── resources/
│           ├── application.yml            # 应用配置
│           └── logback-spring.xml         # 日志归档配置
│
├── frontend/                    # Vue3 前端
│   ├── package.json
│   ├── vite.config.ts
│   ├── index.html
│   └── src/
│       ├── main.ts              # 入口
│       ├── App.vue              # 根组件
│       ├── api/index.ts         # API 调用封装
│       ├── store/chat.ts        # Pinia 状态管理
│       ├── router/index.ts      # 路由配置
│       ├── types/index.ts       # TypeScript 类型
│       └── views/
│           ├── ChatView.vue     # 聊天界面 (SSE 流式)
│           └── KnowledgeView.vue # 知识库界面
│
└── start.ps1                    # 一键启动脚本 (Windows)
```

---

## 🚀 快速开始

### 前置准备（按顺序安装）

| 软件 | 说明 | 下载地址 |
|------|------|---------|
| **JDK 21** | Java 开发环境 | https://adoptium.net/ |
| **Maven** | Java 包管理 | https://maven.apache.org/ |
| **MySQL 8** | 关系数据库 | Docker 或官方下载 |
| **Node.js 20+** | 前端运行环境 | https://nodejs.org/ |
| **Ollama** | 本地大模型服务 | https://ollama.com/ |

---

### 步骤 1：启动 MySQL

**方式 A（推荐，使用 Docker）**：
```bash
docker run -d --name ai-agent-mysql \
  -p 3306:3306 \
  -e MYSQL_ROOT_PASSWORD=root \
  -e MYSQL_DATABASE=ai_agent_db \
  mysql:8.0
```

**方式 B（已安装本地 MySQL）**：
```bash
# 连接 MySQL 并执行初始化脚本
mysql -uroot -proot < backend/db/init.sql
```

---

### 步骤 2：安装并启动 Ollama

1. **下载安装**：访问 https://ollama.com/ 下载安装

2. **下载中文模型**（在终端执行）：
   ```bash
   # 下载 qwen2.5（推荐，中文效果好）
   ollama pull qwen2.5

   # 下载 embedding 模型（用于向量化）
   ollama pull nomic-embed-text
   ```

3. **测试模型**：
   ```bash
   ollama run qwen2.5
   # 输入: 你好，回复正常说明模型可用
   ```

---

### 步骤 3：启动后端

```bash
cd backend

# 编译并启动
mvn spring-boot:run

# 或者先打包，再运行
mvn clean package -DskipTests
java -jar target/ai-agent-backend-1.0.0.jar
```

**验证启动成功**：
- 浏览器访问：http://localhost:8080/api/health
- 应该返回：`{"code":200,"message":"success","data":"OK - AI Agent 后端运行正常"}`

---

### 步骤 4：启动前端

```bash
cd frontend

# 安装依赖（第一次运行需要）
npm install

# 启动开发服务器
npm run dev
```

**访问应用**：
- 浏览器打开：http://localhost:5173

---

## 📚 核心 API 列表

### 会话管理

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/sessions` | 获取会话列表 |
| POST | `/api/sessions` | 创建新会话 |
| GET | `/api/sessions/{id}` | 获取会话详情 |
| DELETE | `/api/sessions/{id}` | 删除会话 |
| GET | `/api/sessions/{id}/messages` | 获取会话消息 |

### 聊天

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/chat` | 普通聊天（一次性返回） |
| POST | `/api/chat/stream` | 流式聊天（SSE，实时显示） |

### 知识库

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/knowledge/upload` | 上传文档（失败自动清理，不留错误记录） |
| GET | `/api/knowledge/docs` | 获取文档列表 |
| GET | `/api/knowledge/docs/{id}` | 获取文档详情 |
| DELETE | `/api/knowledge/docs/{id}` | 删除文档 |

---

## 🧠 AI 核心技术（你学到的知识）

### 1. RAG (Retrieval-Augmented Generation)
> 检索增强生成

**原理**：
```
用户问题 → 文本转向量 → 在向量库中搜相关文档 → 把"相关文档+问题"发给模型 → 生成回答（标注来源文档）
```

**代码位置**：`memory/vectorstore/VectorStoreService.searchRelevant()` + `llm/chatmode/RagChatMode`

> 💡 回答会标注来源文档名称，让用户知道 AI 的回答出自哪份文档，提高可信度。

### 2. Embedding (文本向量化)
> 把一段文字转换成一串数字（向量）

**核心思想**：意思相近的句子 → 向量也相近
- "我喜欢猫" 和 "我爱小猫" → 向量距离很近
- "我喜欢猫" 和 "今天下雨了" → 向量距离很远

### 3. Tool Calling (工具调用)
> 让 AI 不仅能"说话"，还能"做事"

**支持的工具**：
- ⏰ 查时间
- 🔢 数学计算
- （可扩展）网络搜索、代码执行等

**代码位置**：`llm/tool/ToolService` + `llm/chatmode/ToolsChatMode`

### 4. SSE (Server-Sent Events)
> 一边生成一边推送

**为什么要用？**
- 模型生成回答需要几秒到几十秒
- 让用户"实时看到打字效果"，体验更好
- 比 WebSocket 更轻量，不需要双向通信

### 5. LlmProvider 抽象接口
> 统一不同 LLM 厂商的调用方式

**设计思路**：通过 `LlmProvider` 接口屏蔽底层差异，支持一键切换 Ollama / OpenAI 等不同厂商。

**代码位置**：`llm/LlmProvider.java` → `llm/ollama/OllamaLlmProvider.java` / `llm/openai/OpenAiLlmProvider.java`

### 6. 策略模式 (ChatModeStrategy)
> 不同聊天模式灵活切换

**三种模式**：
- `PlainChatMode` — 普通聊天，直接对话
- `RagChatMode` — 知识库聊天，先检索再回答
- `ToolsChatMode` — 工具调用聊天，让 AI 调用工具

**代码位置**：`llm/chatmode/ChatModeStrategy.java` 及其实现类

### 7. AOP 统一管控
> 用切面统一处理 LLM 调用的日志、计时、异常

**核心机制**：通过 `@LlmCall` 注解标记方法，`LlmCallAspect` 切面自动拦截，记录调用耗时和结果。

**代码位置**：`infra/aop/LlmCall.java` + `infra/aop/LlmCallAspect.java`

### 8. ChatModel (LangChain4j 1.x)
> AI 对话的核心接口

**关键变化**（LangChain4j 1.x 相比 0.x）：
- `ChatLanguageModel` → `ChatModel`（接口重命名）
- `generate()` → `chat()`（方法重命名）
- QdrantEmbeddingStore 已修复 0.32.0 的 Bug，可直接使用

---

## 🔧 配置文件说明

### `backend/src/main/resources/application.yml`

```yaml
server:
  port: 8080                  # 后端端口

spring:
  datasource:                 # MySQL 连接
    url: jdbc:mysql://localhost:3306/ai_agent_db?...
    username: root
    password: root

ai:
  provider: ollama            # LLM 厂商切换：ollama / openai
  ollama:                     # Ollama 模型配置
    base-url: http://localhost:11434
    chat-model: qwen2.5       # 可以改成 llama3 等
    embedding-model: nomic-embed-text

  knowledge:                  # 知识库相关配置
    storage-path: ./data/knowledge
    chunk-size: 500           # 每段文字的最大字符数
    chunk-overlap: 50         # 相邻两段的重叠字符
```

### `backend/src/main/resources/logback-spring.xml`

日志归档配置，支持按日期和大小自动滚动归档日志文件。

---

## 💡 扩展建议（从简单到复杂）

### 入门级（1-2 天）
1. 换一个模型试试：把 `qwen2.5` 改成 `llama3`
2. 切换 LLM 厂商：把 `ai.provider` 从 `ollama` 改成 `openai`
3. 增加更多工具：比如天气查询、翻译
4. 修改聊天提示词，让 AI 用不同的语气回答

### 进阶级（1-2 周）
1. 接入 Qdrant 向量数据库（替换当前的内存存储，支持持久化和大规模数据）
2. 支持用户自定义模型参数（温度、最大 token 等）
3. 增加更多文档格式支持（Excel、PPT 等）
4. 自定义 ChatModeStrategy 实现新的聊天模式

### 高级（1-2 月）
1. 实现多 Agent 协作（多个 AI 分工完成复杂任务）
2. 支持语音输入和 TTS 语音输出
3. 增加用户登录、权限管理
4. 支持文档的在线预览

---

## 🐛 常见问题

### Q1: 启动后端报错 "Communications link failure"
**原因**：MySQL 没启动或连接参数不对
**解决**：检查 MySQL 是否运行，修改 `application.yml` 中的用户名/密码

### Q2: 聊天时模型返回 "no such model"
**原因**：Ollama 中没有下载指定模型
**解决**：执行 `ollama pull qwen2.5`

### Q3: Ollama 连接失败
**原因**：Ollama 服务未启动
**解决**：
```bash
# Windows: 打开 Ollama 应用
# 或确认服务运行
ollama list  # 应该能看到已下载的模型
```

### Q4: 上传文档后回答还是不准确
**原因**：向量检索的阈值设置可能需要调整
**解决**：修改 `memory/vectorstore/VectorStoreService.searchRelevant()` 中的 `minScore`，或者增加 `maxResults`（返回更多段文档）

### Q5: 前端页面打不开
**原因**：前端开发服务器没启动，或端口被占用
**解决**：
```bash
cd frontend
npm install   # 如果还没装依赖
npm run dev
```

### Q6: 如何切换 LLM 厂商？
**解决**：修改 `application.yml` 中的 `ai.provider` 配置项，支持 `ollama` 和 `openai`，同时确保对应厂商的配置（如 `base-url`、`api-key`）正确填写。

---

## 🎓 学习路径总结

| 步骤 | 知识 | 对应代码位置 |
|------|------|-------------|
| 1 | Vue3 + Element Plus 前端开发 | `frontend/src/views/` |
| 2 | Spring Boot 3.5 + MyBatis Plus 3.5 | `controller`, `domain` |
| 3 | RESTful API 设计 | `controller/` 层 |
| 4 | SSE 流式输出 | `controller/ChatController.streamChat()` |
| 5 | LangChain4j 1.x AI 框架 | `llm/` 目录 |
| 6 | LlmProvider 厂商抽象 | `llm/LlmProvider.java` |
| 7 | 策略模式 (聊天模式切换) | `llm/chatmode/` 目录 |
| 8 | RAG 检索增强生成 | `memory/vectorstore/VectorStoreService` + `llm/chatmode/RagChatMode` |
| 9 | Embedding 向量存储 | `memory/vectorstore/VectorStoreService` |
| 10 | Tool Calling 工具调用 | `llm/tool/ToolService` + `llm/chatmode/ToolsChatMode` |
| 11 | AOP 统一管控 | `infra/aop/LlmCall` + `infra/aop/LlmCallAspect` |

---

## 📖 参考资料

- **Ollama 官网**: https://ollama.com/
- **LangChain4j 文档**: https://docs.langchain4j.dev/
- **模型库**: https://ollama.com/library (浏览可用模型)
- **Spring AI 官方**: https://spring.io/projects/spring-ai (官方 AI 框架，可选替代)

---

## 🤝 问题反馈

如果遇到问题，请按以下顺序排查：
1. ✅ 检查数据库是否启动
2. ✅ 检查 Ollama 服务是否启动
3. ✅ 检查模型是否已下载 `ollama list`
4. ✅ 查看后端控制台是否有报错信息
5. ✅ 浏览器按 F12 查看 Network 是否有 API 请求失败

---

**🎉 祝你玩得开心！**
这不仅是一个可用的应用，更是你学习 AI 开发的最佳实践项目。

记得不要死记硬背代码，而是理解每个模块"做什么"、"为什么这么做"，然后自己动手修改和扩展～
