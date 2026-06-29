# AI Agent - 本地知识库智能问答系统

> 一个面向学习与生产的本地知识库 AI Agent 系统，使用 Java + Vue3 全栈技术栈搭建，基于本地大模型（Ollama）实现智能对话、知识库问答（RAG）、工具调用和真流式输出（SSE）。
> 最近完成一轮系统性代码审查与修复，新增完整的 Spring Security + JWT 鉴权体系和多项性能优化。

**Last Updated: 2026-06-29**

---

## 目录

- [一、项目特色](#一项目特色)
- [二、技术栈](#二技术栈)
- [三、项目结构](#三项目结构)
- [四、5 层架构详解](#四5-层架构详解)
- [五、架构理念（小白讲解）](#五架构理念小白讲解)
- [六、项目亮点](#六项目亮点)
- [七、核心 API 列表](#七核心-api-列表)
- [八、快速开始](#八快速开始)
- [九、如何切换到生产环境](#九如何切换到生产环境)
- [十、AI 核心技术学习](#十ai-核心技术学习)
- [十一、后续可扩展方向](#十一后续可扩展方向)
- [十二、常见问题 FAQ](#十二常见问题-faq)
- [十三、学习路径总结](#十三学习路径总结)
- [十四、参考资料](#十四参考资料)

---

## 一、项目特色

| 功能 | 描述 |
|------|------|
| 智能对话 | 与本地大模型聊天，支持多会话管理、用户登录隔离 |
| 知识库问答 (RAG) | 上传 PDF/Word/TXT，AI 基于文档内容回答并标注来源文档名 |
| 工具调用 | 自动调用计算器、查时间等工具 |
| 真流式输出 (SSE) | 基于 StreamingChatModel 逐 token 推送，体验接近 ChatGPT |
| Spring Security + JWT 鉴权 | BCrypt 密码加密、无状态登录、水平越权防护 |
| 完全本地 | 数据不上传云端，隐私可控 |

---

## 二、技术栈

### 后端

| 分类 | 技术 | 版本 | 用途 |
|------|------|------|------|
| 运行环境 | Java | 21 (LTS) | 编程语言运行时 |
| 框架 | Spring Boot | 3.5.6 | 应用框架 |
| 鉴权 | Spring Security | 6 | 用户认证授权 |
| 鉴权 | JJWT | 0.12.6 | JWT token 生成与校验 |
| ORM | MyBatis-Plus | 3.5.15 | 数据库访问 |
| AI 框架 | LangChain4j | 1.16.2 | AI 模型调用、RAG、工具调用 |
| 本地缓存 | Caffeine | - | 对话记忆 LRU 淘汰 |
| 关系数据库 | MySQL | 8 | 业务数据存储 |
| 缓存 | Redis | - | 通用缓存 |
| 向量数据库 | Qdrant | - | 文档向量存储 |
| 大模型运行时 | Ollama | - | 本地大模型推理 |
| 构建工具 | Maven | - | 依赖管理与打包 |

### 前端

| 分类 | 技术 | 版本 | 用途 |
|------|------|------|------|
| 框架 | Vue | 3.4 | 渐进式前端框架 |
| 语言 | TypeScript | 5.4 | 类型安全 |
| UI 组件 | Element Plus | 2.6 | 组件库 |
| 状态管理 | Pinia | - | 全局状态 |
| 路由 | Vue Router | 4 | SPA 路由 |
| HTTP | Axios + fetch/ReadableStream | - | 接口请求 + SSE 流读取 |
| 构建 | Vite | 5 | 开发与构建工具 |
| Markdown | marked + highlight.js | - | Markdown 渲染 + 代码高亮 |
| 安全 | dompurify | - | XSS 防护 |

### 大模型

| 类型 | 模型 | 说明 |
|------|------|------|
| 聊天模型 | gemma4（默认） | Google Gemma 4，多模态，推荐 |
| 聊天模型 | qwen2.5 | 通义千问，中文效果好 |
| 聊天模型 | llama3 | Meta Llama 3，英文效果好 |
| 聊天模型 | mistral | Mistral，速度快 |
| 嵌入模型 | qwen3-embedding:0.6b | 输出维度 1024，用于文档向量化 |

---

## 三、项目结构

```
newApp/
├── backend/                            # Java 后端
│   ├── pom.xml                         # Maven 依赖配置
│   ├── db/
│   │   └── init.sql                    # 数据库初始化脚本（含 user 表）
│   └── src/main/
│       ├── java/com/aiagent/
│       │   ├── AiAgentApplication.java          # 启动类
│       │   │
│       │   ├── controller/                       # Controller 层：接收请求
│       │   │   ├── AuthController.java           # 注册/登录接口
│       │   │   ├── ChatController.java           # 聊天接口（含 SSE）
│       │   │   ├── SessionController.java        # 会话管理
│       │   │   └── KnowledgeController.java     # 知识库管理
│       │   │
│       │   ├── domain/                           # Domain 层：业务编排
│       │   │   ├── auth/AuthService.java         # 注册/登录业务
│       │   │   ├── chat/
│       │   │   │   ├── ChatService.java          # 聊天业务调度
│       │   │   │   └── ChatMode.java             # 聊天模式枚举（类型安全）
│       │   │   ├── session/SessionService.java   # 会话业务（含 N+1 优化）
│       │   │   ├── message/
│       │   │   │   ├── MessageService.java       # 消息业务
│       │   │   │   └── MessageRole.java          # 消息角色常量
│       │   │   └── knowledge/KnowledgeService.java # 文档上传与处理
│       │   │
│       │   ├── llm/                              # LLM 层：模型调用
│       │   │   ├── LlmProvider.java             # LLM 厂商抽象接口
│       │   │   ├── ollama/OllamaLlmProvider.java # Ollama 实现
│       │   │   ├── openai/OpenAiLlmProvider.java # OpenAI 实现
│       │   │   ├── chat/LlmChatService.java     # 对话服务（含 RAG + 工具）
│       │   │   ├── embedding/EmbeddingService.java # 文本向量化
│       │   │   ├── chatmode/                     # 聊天模式策略
│       │   │   │   ├── ChatModeStrategy.java     # 策略接口
│       │   │   │   ├── PlainChatMode.java        # 普通聊天
│       │   │   │   ├── RagChatMode.java          # RAG 知识库聊天
│       │   │   │   └── ToolsChatMode.java        # 工具调用聊天
│       │   │   └── tool/ToolService.java         # 工具调用服务
│       │   │
│       │   ├── memory/                           # Memory 层：记忆与向量
│       │   │   ├── ChatMemoryManager.java       # Caffeine 对话记忆管理
│       │   │   ├── DocumentParserService.java   # 文档解析
│       │   │   └── vectorstore/                  # 向量存储
│       │   │       ├── VectorStoreService.java   # 存储服务
│       │   │       ├── VectorStoreStrategy.java  # 存储策略接口
│       │   │       ├── InMemoryVectorStoreStrategy.java # 内存存储
│       │   │       └── QdrantVectorStoreStrategy.java   # Qdrant 存储
│       │   │
│       │   ├── infra/                            # Infra 层：横切关注点
│       │   │   ├── aop/                          # AOP 切面
│       │   │   │   ├── LlmCall.java              # LLM 调用注解
│       │   │   │   └── LlmCallAspect.java        # 切面（限流/日志/异常）
│       │   │   ├── exception/                    # 异常处理
│       │   │   │   ├── BusinessException.java    # 业务异常
│       │   │   │   └── GlobalExceptionHandler.java # 全局异常兜底
│       │   │   ├── security/                     # 安全鉴权（新增）
│       │   │   │   ├── SecurityConfig.java       # Security 配置
│       │   │   │   ├── JwtUtil.java               # JWT 工具
│       │   │   │   ├── JwtAuthenticationFilter.java # JWT 过滤器
│       │   │   │   ├── JwtProperties.java        # JWT 配置属性
│       │   │   │   └── SecurityUtils.java        # 获取当前用户工具
│       │   │   └── config/                       # 配置类
│       │   │       ├── AiConfig.java             # AI 模型 Bean 配置
│       │   │       ├── AiProperties.java         # 配置属性绑定
│       │   │       ├── ExecutorConfig.java       # SSE 线程池
│       │   │       ├── RedisConfig.java          # Redis 配置
│       │   │       └── WebConfig.java            # 跨域配置
│       │   │
│       │   ├── dto/                              # 请求/响应对象
│       │   │   ├── ChatRequest.java
│       │   │   ├── ChatResponse.java
│       │   │   ├── CreateSessionRequest.java
│       │   │   ├── DocUploadResponse.java
│       │   │   ├── LoginRequest.java
│       │   │   ├── LoginResponse.java
│       │   │   ├── RegisterRequest.java
│       │   │   ├── Result.java                   # 统一响应体
│       │   │   └── SearchResult.java
│       │   ├── entity/                           # 数据库实体
│       │   │   ├── ChatSession.java
│       │   │   ├── ChatMessage.java
│       │   │   ├── KnowledgeDoc.java
│       │   │   └── User.java                    # 用户实体（新增）
│       │   └── mapper/                           # MyBatis-Plus Mapper
│       │       ├── ChatSessionMapper.java
│       │       ├── ChatMessageMapper.java
│       │       ├── KnowledgeDocMapper.java
│       │       └── UserMapper.java               # 用户 Mapper（新增）
│       └── resources/
│           ├── application.yml                   # 基础配置（公共）
│           ├── application-dev.yml               # 开发环境配置
│           ├── application-prod.yml               # 生产环境配置
│           └── logback-spring.xml                # 日志归档配置
│
├── frontend/                           # Vue3 前端
│   ├── package.json
│   ├── vite.config.ts
│   ├── tsconfig.json
│   ├── index.html
│   └── src/
│       ├── main.ts                     # 入口
│       ├── App.vue                     # 根组件
│       ├── env.d.ts
│       ├── api/index.ts                # API 调用封装（含 SSE）
│       ├── store/chat.ts               # Pinia 状态管理
│       ├── router/index.ts             # 路由配置
│       ├── types/index.ts              # TypeScript 类型
│       ├── styles/global.css          # 全局样式
│       └── views/
│           └── ChatView.vue            # 聊天界面（SSE 流式）
│
├── docs/                               # 项目文档
│   ├── ARCHITECTURE.md                # 架构详解
│   ├── 开发手册.md
│   ├── 学习手册.md
│   └── sample-knowledge.md
│
├── start.ps1                           # 一键启动脚本（Windows PowerShell）
├── start.bat                           # 一键启动脚本（Windows CMD）
└── README.md                           # 当前文档
```

---

## 四、5 层架构详解

本项目采用严格的 5 层分层架构，每层职责单一、依赖单向。

### 架构图

```
┌─────────────────────────────────────────────────────────────────┐
│  Controller 层  →  接收 HTTP 请求，参数校验，调用 Domain 层      │
│                   返回统一响应体 Result<T>                        │
├─────────────────────────────────────────────────────────────────┤
│  Domain 层      →  业务编排/调度，协调多个子服务完成业务流程      │
│                   例如 ChatService 调度 LlmChatService + Memory  │
├─────────────────────────────────────────────────────────────────┤
│  LLM 层         →  AI 模型调用、聊天模式策略、工具调用、厂商抽象   │
│                   不关心 HTTP，也不关心数据库                      │
├─────────────────────────────────────────────────────────────────┤
│  Memory 层      →  对话记忆管理、向量存储、文档解析                │
│                   处理 Caffeine 缓存和 Qdrant 持久化              │
├─────────────────────────────────────────────────────────────────┤
│  Infra 层       →  AOP 切面、全局异常、配置类、安全（横切关注点）  │
│                   被所有层引用，但不引用任何业务层                │
└─────────────────────────────────────────────────────────────────┘
```

### 依赖方向（严格单向）

```
Controller → Domain → LLM → Memory
                              ↑
                              │（被引用）
                              │
                             Infra（被所有层引用，本身不引用任何业务层）
```

**铁律**：严禁反向依赖。例如：
- Controller 不能直接调用 LLM 层或 Memory 层
- LLM 层不能调用 Controller 层
- Infra 层不能依赖任何业务层

### 各层职责对照表

| 层级 | 包路径 | 职责 | 关键类示例 |
|------|--------|------|-----------|
| Controller | `controller` | 接收请求、参数校验、统一响应 | `ChatController`、`AuthController` |
| Domain | `domain` | 业务编排、跨服务协调 | `ChatService`、`AuthService` |
| LLM | `llm` | 模型调用、模式策略、厂商抽象 | `LlmChatService`、`LlmProvider` |
| Memory | `memory` | 对话记忆、向量存储、文档解析 | `ChatMemoryManager`、`VectorStoreService` |
| Infra | `infra` | AOP、异常、配置、安全 | `LlmCallAspect`、`SecurityConfig` |

### 为什么这样分层？（小白比喻）

想象一家餐厅：
- **Controller** = 前台服务员，接订单、记桌号，把需求往后传，最后把菜端给客人
- **Domain** = 餐厅经理，根据订单协调后厨、配菜、传菜等多个环节
- **LLM** = 主厨，专门负责做菜（调用 AI 模型），不管订单从哪来
- **Memory** = 仓库管理员，记着每个熟客的口味偏好，也保管食材（文档向量）
- **Infra** = 保安、保洁、水电，所有部门都要用，但它们不参与做菜

这样分层的好处：换一个主厨（换 LLM 厂商）不影响前台流程；改仓库（换向量库）不影响做菜。每层独立变化。

---

## 五、架构理念（小白讲解）

### 1. 分层解耦

5 层架构，每层职责单一。Controller 不能直接调 LLM 层，必须经过 Domain 层调度。

**比喻**：餐厅前台不能直接冲进后厨点菜，必须通过经理。这样后厨做菜流程不被前台打乱，前台也不用关心后厨的细节。

**代码位置**：[ChatController.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/controller/ChatController.java) 只调用 [ChatService.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/domain/chat/ChatService.java)，从不直接调用 LLM 层。

### 2. 策略模式

聊天模式（`PlainChatMode` / `RagChatMode` / `ToolsChatMode`）和向量存储（`InMemory` / `Qdrant`）都用策略模式。新增模式只需加一个类，不改老代码。

**比喻**：就像插座和插头，插座是统一的接口（`ChatModeStrategy`），插什么电器（具体策略）由你决定。新买一个电器，只要插头符合标准就能用，不用改插座。

**代码位置**：[ChatModeStrategy.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/chatmode/ChatModeStrategy.java) 是接口，三个实现类各自独立。

### 3. 厂商抽象（LlmProvider）

通过 `LlmProvider` 接口屏蔽底层差异，业务代码不绑定任何 AI 厂商。配置 `ai.provider` 即可在 Ollama / OpenAI 间切换，业务代码零改动。

**比喻**：就像手机充电器的转接头，不管你插的是国标、美标还是欧标插座，手机充电接口都一样。`LlmProvider` 就是这个转接头。

**代码位置**：[LlmProvider.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/LlmProvider.java) 是接口，[OllamaLlmProvider.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/ollama/OllamaLlmProvider.java) 和 [OpenAiLlmProvider.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/openai/OpenAiLlmProvider.java) 是两个实现。

### 4. AOP 统一管控

`@LlmCall` 注解 + `LlmCallAspect` 切面统一处理 LLM 调用的限流（10 并发）、日志、异常兜底。

**比喻**：就像公司的前台保安，所有访客（LLM 调用）都要经过保安检查：登记（日志）、限制同时进入人数（限流）、出问题统一报警（异常兜底）。被检查的人不用自己管这些。

**代码位置**：[LlmCall.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/infra/aop/LlmCall.java) + [LlmCallAspect.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/infra/aop/LlmCallAspect.java)。

### 5. 配置外部化

所有可变参数（模型名、chunk 大小、相似度阈值、超时时间等）都从 `application.yml` 读取，禁止硬编码。修改配置后重启即可生效，不需要重新编译代码。

**比喻**：就像家电的遥控器，调音量、换频道不用拆开电视改电路，按遥控器就行。

### 6. 类型安全

用 `ChatMode` 枚举替代字符串（`"plain"`、`"rag"`），用 `MessageRole` 常量替代 `"user"` / `"assistant"` 字符串。编译期就能发现拼写错误，不用等运行时报错。

**比喻**：填表时用下拉框选省份，比手打汉字不容易写错别字。

**代码位置**：[ChatMode.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/domain/chat/ChatMode.java) 和 [MessageRole.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/domain/message/MessageRole.java)。

### 7. 构造器注入

全部使用 `@RequiredArgsConstructor`（Lombok）做构造器注入，不用 `@Autowired` 字段注入。

**好处**：
- 依赖关系一目了然（看构造器参数就知道这个类需要什么）
- 字段可以声明为 `final`，不可变更安全
- 循环依赖启动时会报错，强制你重新设计

### 8. SSE 真流式

基于 `StreamingChatModel` 逐 token 推送给前端，体验像 ChatGPT 打字效果。注册 `onTimeout` / `onError` / `onCompletion` 回调，异常时返回 SSE 格式错误而非 JSON 500。

**比喻**：水管放水（真流式）vs 拿桶接满再倒（一次性返回）。前者用户体验好得多。

**代码位置**：[ChatController.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/controller/ChatController.java) 的 `streamChat` 方法。

---

## 六、项目亮点

### 1. Spring Security + JWT 完整鉴权

- **BCrypt 密码加密**：用户密码不可逆加密存储，即使数据库泄露也拿不到明文密码
- **JWT 无状态登录**：登录后发 token，服务端不存 session，水平扩展友好
- **SecurityUtils 获取当前用户**：Controller 一行代码拿到当前登录用户 ID
- **水平越权防护**：会话归属校验，用户只能操作自己的会话，无法查看/删除别人的数据

**代码位置**：[SecurityConfig.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/infra/security/SecurityConfig.java)、[SecurityUtils.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/infra/security/SecurityUtils.java)、[AuthService.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/domain/auth/AuthService.java)。

### 2. RAG 检索增强

上传 PDF/Word/TXT 文档后，AI 会基于文档内容回答，并在回答中标注来源文档名（如"根据《合同.pdf》"），提高可信度。

**流程**：用户问题 → 文本转向量 → 在向量库中搜相关段落 → 把"相关段落 + 问题"发给模型 → 生成回答。

**代码位置**：[VectorStoreService.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/memory/vectorstore/VectorStoreService.java) + [RagChatMode.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/chatmode/RagChatMode.java)。

### 3. 真流式输出（SSE）

基于 `StreamingChatModel` 逐字推送，注册 `onTimeout` / `onError` / `onCompletion` 回调。异常时返回 SSE 格式错误事件，而不是 JSON 500，前端能正确识别并展示错误。

### 4. Caffeine 线程安全缓存

对话记忆用 Caffeine LRU 缓存（`maximumSize=100`，`removalListener` 监听淘汰），替代线程不安全的 `LinkedHashMap`，并发场景下不会数据错乱。

**代码位置**：[ChatMemoryManager.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/memory/ChatMemoryManager.java)。

### 5. N+1 查询优化

会话列表改用 `GROUP BY` 批量统计消息数，从 N+1 次 SQL 降为 2 次。会话越多性能提升越明显。

**代码位置**：[SessionService.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/domain/session/SessionService.java) + [ChatSessionMapper.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/mapper/ChatSessionMapper.java)。

### 6. 多环境配置分离

- `application.yml`：基础公共配置
- `application-dev.yml`：开发环境（SQL 日志 ON、debug 级别）
- `application-prod.yml`：生产环境（SQL 日志 OFF、info 级别）

默认激活 `dev`，生产环境用 `-Dspring.profiles.active=prod` 切换。

### 7. 敏感配置外部化

DB 密码、JWT 密钥、OpenAI API Key 全部通过 `${ENV_VAR}` 注入，禁止硬编码。启动时校验 OpenAI Key 是否配置（如果选了 openai 提供商）。

### 8. 单元测试覆盖

37 个测试用例覆盖关键模块，分布在 5 个测试类中：

| 测试类 | 测试数 | 覆盖范围 |
|--------|--------|----------|
| `JwtUtilTest` | 8 | JWT 生成、解析、过期校验 |
| `AuthServiceTest` | 6 | 注册、登录、密码校验 |
| `ChatMemoryManagerTest` | 8 | Caffeine 记忆管理、LRU 淘汰 |
| `MessageServiceTest` | 5 | 消息保存与查询 |
| `SessionServiceTest` | 10 | 会话 CRUD、归属校验、N+1 优化 |

**代码位置**：[backend/src/test/java/com/aiagent/](file:///d:/workspace/business/newApp/backend/src/test/java/com/aiagent/)。

### 9. 统一异常处理

`BusinessException` 表示业务异常，`GlobalExceptionHandler` 全局兜底。SSE 请求异常返回 `SseEmitter` 格式而非 JSON 500，前端能正确识别。

**代码位置**：[BusinessException.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/infra/exception/BusinessException.java) + [GlobalExceptionHandler.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/infra/exception/GlobalExceptionHandler.java)。

### 10. 文档可溯源

每段向量带 `docId` / `fileName` / `chunkIndex` 三个 metadata，AI 回答时能标注"根据《xxx.pdf》第 N 段"，让用户知道信息出处。

---

## 七、核心 API 列表

所有接口统一返回 `Result<T>` 格式：`{"code": 200, "message": "success", "data": ...}`。

### 鉴权（无需 token）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/register` | 用户注册（用户名 + 密码） |
| POST | `/api/auth/login` | 用户登录，返回 JWT token |

### 会话管理（需 token）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/sessions` | 获取当前用户的会话列表（含消息数统计） |
| POST | `/api/sessions` | 创建新会话 |
| GET | `/api/sessions/{id}` | 获取会话详情（校验归属） |
| DELETE | `/api/sessions/{id}` | 删除会话（校验归属） |
| GET | `/api/sessions/{id}/messages` | 获取会话消息列表 |

### 聊天（需 token）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/chat` | 普通聊天（一次性返回完整响应） |
| POST | `/api/chat/stream` | 流式聊天（SSE，逐 token 推送） |

### 知识库（需 token）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/knowledge/upload` | 上传文档（PDF/Word/TXT） |
| GET | `/api/knowledge/docs` | 获取文档列表 |
| GET | `/api/knowledge/docs/{id}` | 获取文档详情 |
| DELETE | `/api/knowledge/docs/{id}` | 删除文档（同步清理向量） |

### 健康检查（无需 token）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/health` | 健康检查，返回服务状态 |

---

## 八、快速开始

### 前置准备（按顺序安装）

| 软件 | 说明 | 下载地址 |
|------|------|---------|
| JDK 21 | Java 开发环境 | https://adoptium.net/ |
| Maven | Java 包管理 | https://maven.apache.org/ |
| MySQL 8 | 关系数据库 | Docker 或官方下载 |
| Node.js 20+ | 前端运行环境 | https://nodejs.org/ |
| Ollama | 本地大模型服务 | https://ollama.com/ |
| Qdrant（可选） | 向量数据库，默认配置已启用 | https://qdrant.tech/ |

---

### 步骤 1：启动 MySQL

**方式 A（推荐，使用 Docker）**：
```bash
docker run -d --name ai-agent-mysql `
  -p 3306:3306 `
  -e MYSQL_ROOT_PASSWORD=root `
  -e MYSQL_DATABASE=ai_agent_db `
  mysql:8.0
```

**方式 B（已安装本地 MySQL）**：
```bash
# 连接 MySQL 并执行初始化脚本
mysql -uroot -proot < backend/db/init.sql
```

> 初始化脚本会创建 `user`、`chat_session`、`chat_message`、`knowledge_doc` 四张表。

---

### 步骤 2：启动 Qdrant（向量数据库）

```bash
docker run -d --name ai-agent-qdrant `
  -p 6333:6333 -p 6334:6334 `
  -v ${PWD}/data/qdrant:/qdrant/storage `
  qdrant/qdrant
```

> 如果只想先体验，可以在 `application.yml` 中把 `ai.vector-store.type` 改为 `memory`，跳过此步。

---

### 步骤 3：安装并启动 Ollama

1. **下载安装**：访问 https://ollama.com/ 下载安装

2. **下载模型**（在终端执行）：
   ```bash
   # 下载默认聊天模型 gemma4
   ollama pull gemma4

   # 也可以下载其他模型
   ollama pull qwen2.5
   ollama pull llama3

   # 下载 embedding 模型（用于文档向量化，1024 维）
   ollama pull qwen3-embedding:0.6b
   ```

3. **测试模型**：
   ```bash
   ollama run gemma4
   # 输入: 你好，回复正常说明模型可用
   ```

---

### 步骤 4：启动后端

```bash
cd backend

# 方式 A：开发模式直接运行（默认激活 dev 配置）
mvn spring-boot:run

# 方式 B：打包后运行
mvn clean package -DskipTests
java -jar target/ai-agent-backend-1.0.0.jar
```

**本地开发环境变量配置**（可选，不设使用默认值）：
```powershell
# Windows PowerShell
$env:DB_PASSWORD = "root"
$env:JWT_SECRET = "your-dev-secret-key-at-least-32-bytes-long-string"
```

**验证启动成功**：
- 浏览器访问：http://localhost:8080/api/health
- 应返回：`{"code":200,"message":"success","data":"OK - AI Agent 后端运行正常"}`

---

### 步骤 5：启动前端

```bash
cd frontend

# 安装依赖（第一次运行需要）
npm install

# 启动开发服务器
npm run dev
```

**访问应用**：
- 浏览器打开：http://localhost:5173
- 首次使用先注册账号，登录后开始对话

---

### 一键启动（Windows）

项目根目录提供 `start.ps1`（PowerShell）和 `start.bat`（CMD）一键启动脚本，可自动启动 MySQL 检查、后端、前端。

```powershell
.\start.ps1
```

---

## 九、如何切换到生产环境

生产环境部署需要注意**安全**和**性能**两点。

### 1. 切换 Profile

启动时加 JVM 参数激活 `prod` 配置：

```bash
java -jar -Dspring.profiles.active=prod ai-agent-backend-1.0.0.jar
```

或者设置环境变量：

```powershell
# Windows PowerShell
$env:SPRING_PROFILES_ACTIVE = "prod"

# Linux / macOS
export SPRING_PROFILES_ACTIVE=prod
```

`prod` 与 `dev` 的差异：

| 配置项 | dev | prod |
|--------|-----|------|
| MyBatis SQL 日志 | 打印到控制台 | 关闭（`NoLoggingImpl`） |
| `com.aiagent` 日志级别 | debug | info |
| `dev.langchain4j` 日志级别 | info | warn |

### 2. 必需的环境变量

生产环境**必须**设置以下环境变量，否则启动会失败或使用不安全的默认值：

| 环境变量 | 用途 | 示例值 |
|----------|------|--------|
| `DB_PASSWORD` | MySQL 密码 | `your-strong-db-password` |
| `JWT_SECRET` | JWT 签名密钥（至少 32 字节） | `随机生成的长字符串...` |
| `OPENAI_API_KEY` | OpenAI API Key（仅 `ai.provider=openai` 时必需） | `sk-xxxxxxxx` |

可选环境变量：

| 环境变量 | 用途 | 默认值 |
|----------|------|--------|
| `DB_HOST` | MySQL 主机 | `localhost` |
| `DB_PORT` | MySQL 端口 | `3306` |
| `DB_NAME` | 数据库名 | `ai_agent_db` |
| `DB_USERNAME` | MySQL 用户名 | `root` |
| `OPENAI_BASE_URL` | OpenAI 基础 URL | `https://api.openai.com/v1` |

### 3. 生产环境启动示例

**Linux 服务器**：
```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_PASSWORD="your-strong-db-password"
export JWT_SECRET="your-jwt-secret-at-least-256-bits-long-random-string"
export OPENAI_API_KEY="sk-xxxxxxxx"   # 仅 ai.provider=openai 时需要

java -jar ai-agent-backend-1.0.0.jar
```

**Windows 服务器（PowerShell）**：
```powershell
$env:SPRING_PROFILES_ACTIVE = "prod"
$env:DB_PASSWORD = "your-strong-db-password"
$env:JWT_SECRET = "your-jwt-secret-at-least-256-bits-long-random-string"
$env:OPENAI_API_KEY = "sk-xxxxxxxx"

java -jar ai-agent-backend-1.0.0.jar
```

### 4. 生产环境检查清单

部署前请逐项确认：

- [ ] `SPRING_PROFILES_ACTIVE` 已设为 `prod`
- [ ] `DB_PASSWORD` 已通过环境变量注入（非默认空值）
- [ ] `JWT_SECRET` 已设置且长度 >= 32 字节
- [ ] 如果使用 OpenAI，`OPENAI_API_KEY` 已设置
- [ ] MySQL、Redis、Qdrant 服务已启动且网络可达
- [ ] 前端 `npm run build` 产物已部署到静态服务器（Nginx 等）
- [ ] HTTPS 已配置（生产环境强烈推荐）
- [ ] CORS 配置已收紧（`WebConfig.java` 中允许的域名）

---

## 十、AI 核心技术学习

### 1. RAG (Retrieval-Augmented Generation) — 检索增强生成

**原理**：
```
用户问题 → 文本转向量 → 在向量库中搜相关文档 → 把"相关文档 + 问题"发给模型 → 生成回答（标注来源文档）
```

**代码位置**：[VectorStoreService.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/memory/vectorstore/VectorStoreService.java) 的 `searchRelevant()` + [RagChatMode.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/chatmode/RagChatMode.java)。

### 2. Embedding — 文本向量化

把一段文字转换成一串数字（向量）。意思相近的句子向量也相近：
- "我喜欢猫" 和 "我爱小猫" → 向量距离很近
- "我喜欢猫" 和 "今天下雨了" → 向量距离很远

本项目使用 `qwen3-embedding:0.6b` 模型，输出 1024 维向量。

### 3. Tool Calling — 工具调用

让 AI 不仅能"说话"，还能"做事"。当前支持：
- 查时间
- 数学计算
- 可扩展：网络搜索、翻译等

**代码位置**：[ToolService.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/tool/ToolService.java) + [ToolsChatMode.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/chatmode/ToolsChatMode.java)。

### 4. SSE (Server-Sent Events) — 流式推送

模型生成回答需要几秒到几十秒，SSE 让用户"实时看到打字效果"，体验更好。比 WebSocket 更轻量，不需要双向通信。

异常处理是关键：SSE 请求中如果模型出错，必须返回 SSE 格式的事件（而非 JSON 500），否则前端无法识别。

### 5. LlmProvider 抽象接口

通过 `LlmProvider` 接口屏蔽底层差异，支持一键切换 Ollama / OpenAI 等不同厂商，业务代码零改动。

**代码位置**：[LlmProvider.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/LlmProvider.java) 接口，[OllamaLlmProvider.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/ollama/OllamaLlmProvider.java) 和 [OpenAiLlmProvider.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/llm/openai/OpenAiLlmProvider.java) 实现。

### 6. 策略模式 (ChatModeStrategy)

三种聊天模式灵活切换：
- `PlainChatMode` — 普通聊天，直接对话
- `RagChatMode` — 知识库聊天，先检索再回答
- `ToolsChatMode` — 工具调用聊天，让 AI 调用工具

新增模式只需实现 `ChatModeStrategy` 接口，不用改老代码。

### 7. AOP 统一管控

通过 `@LlmCall` 注解标记方法，`LlmCallAspect` 切面自动拦截，统一处理限流（10 并发）、日志、异常兜底。

**代码位置**：[LlmCall.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/infra/aop/LlmCall.java) + [LlmCallAspect.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/infra/aop/LlmCallAspect.java)。

### 8. JWT 鉴权流程

```
1. 用户注册 → BCrypt 加密密码 → 存入 user 表
2. 用户登录 → 校验密码 → 生成 JWT token 返回前端
3. 前端请求 → 带 Authorization: Bearer <token>
4. JwtAuthenticationFilter 解析 token → 取出 userId
5. 放入 SecurityContext → Controller 用 SecurityUtils.getCurrentUserId() 取出
6. 业务层校验资源归属（会话 userId 是否匹配当前用户）
```

**代码位置**：[JwtAuthenticationFilter.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/infra/security/JwtAuthenticationFilter.java) + [SecurityUtils.java](file:///d:/workspace/business/newApp/backend/src/main/java/com/aiagent/infra/security/SecurityUtils.java)。

---

## 十一、后续可扩展方向

### 入门级（1-2 天）

- 增加更多工具：天气查询、翻译、网络搜索
- 支持更多文档格式：Excel、PPT
- 修改系统提示词改变 AI 风格（如让 AI 用文言文回答）

### 进阶级（1-2 周）

- 新增 LLM 提供商：智谱、通义千问、Anthropic（实现 `LlmProvider` 接口即可）
- 异步文档处理：大文件上传改异步 + 前端轮询处理状态
- OCR 支持：扫描版 PDF 用 Tesseract 转文本
- 用户自定义模型参数：温度（temperature）、maxTokens 等

### 高级（1-2 月）

- 多 Agent 协作：多个 AI 分工完成复杂任务（如一个查资料、一个写总结）
- 语音输入 + TTS 语音输出：接入 Whisper / Edge TTS
- 文档在线预览和标注
- 多租户隔离：SaaS 化，每个租户独立知识库
- 监控告警：Prometheus + Grafana 监控 QPS、响应时间、错误率

---

## 十二、常见问题 FAQ

### Q1: 启动后端报错 "Communications link failure"

**原因**：MySQL 没启动或连接参数不对。

**解决**：
1. 确认 MySQL 服务运行中
2. 检查 `application.yml` 中 `DB_HOST` / `DB_PORT` / `DB_NAME` 是否正确
3. 通过环境变量设置 `DB_USERNAME` 和 `DB_PASSWORD`：
   ```powershell
   $env:DB_PASSWORD = "你的MySQL密码"
   ```

---

### Q2: 聊天时模型返回 "no such model"

**原因**：Ollama 中没有下载指定模型。

**解决**：
```bash
ollama pull gemma4    # 或你在配置中指定的模型名
ollama list           # 确认模型已下载
```

---

### Q3: Ollama 连接失败

**原因**：Ollama 服务未启动。

**解决**：
```bash
# Windows: 打开 Ollama 应用
# 验证服务运行：
ollama list
```

---

### Q4: 上传文档后 AI 回答还是不准确

**原因**：向量检索的阈值或返回数量设置需要调整。

**解决**：修改 `application.yml` 中 `ai.knowledge` 配置：
- `min-score`：调低（如 0.3），让更多结果通过过滤
- `max-results`：调大（如 5），返回更多相关段落
- `chunk-size`：调小（如 300），让检索更精细

---

### Q5: 前端页面打不开

**原因**：前端开发服务器没启动，或端口被占用。

**解决**：
```bash
cd frontend
npm install   # 如果还没装依赖
npm run dev
```

如果端口 5173 被占用，Vite 会自动切换到下一个可用端口，看终端输出确认。

---

### Q6: 如何切换 LLM 厂商？

**解决**：修改 `application.yml` 中的 `ai.provider` 配置项：
- `ollama`：使用本地 Ollama（默认，零成本）
- `openai`：使用 OpenAI API（需要 `OPENAI_API_KEY` 环境变量）

切换后重启后端即可，业务代码无需任何改动。

---

### Q7: 登录后 token 多久过期？

**说明**：默认 24 小时（86400000 毫秒），在 `application.yml` 的 `jwt.expiration` 配置。生产环境可根据需要调整。

---

### Q8: 启动报 "JWT secret 太短" 错误

**原因**：`JWT_SECRET` 环境变量未设置或长度不足 32 字节。

**解决**：
```powershell
# 生成一个足够长的随机密钥
$env:JWT_SECRET = "your-jwt-secret-at-least-256-bits-long-random-string-please-change-me"
```

---

### Q9: Qdrant 连接失败

**原因**：Qdrant 服务未启动，或端口/集合配置不对。

**解决**：
1. 确认 Qdrant 已启动：浏览器访问 http://localhost:6333/dashboard
2. 检查 `application.yml` 中 `ai.vector-store.qdrant` 配置
3. 如果不想用 Qdrant，可临时改为内存存储：`ai.vector-store.type: memory`

---

### Q10: 如何运行单元测试？

**解决**：
```bash
cd backend
mvn test
```

测试报告会在 `backend/target/surefire-reports/` 目录生成。

---

## 十三、学习路径总结

| 步骤 | 知识点 | 对应代码位置 |
|------|--------|-------------|
| 1 | Vue3 + TypeScript + Element Plus | `frontend/src/views/` |
| 2 | Pinia 状态管理 + Vue Router | `frontend/src/store/`、`frontend/src/router/` |
| 3 | SSE 流式读取（fetch + ReadableStream） | `frontend/src/api/index.ts` |
| 4 | Spring Boot 3.5 + MyBatis-Plus 3.5 | `controller/`、`mapper/` |
| 5 | RESTful API 设计 + 统一响应体 | `controller/`、`dto/Result.java` |
| 6 | Spring Security + JWT 鉴权 | `infra/security/`、`domain/auth/` |
| 7 | SSE 流式输出（后端） | `controller/ChatController.streamChat()` |
| 8 | LangChain4j 1.x AI 框架 | `llm/` 目录 |
| 9 | LlmProvider 厂商抽象 | `llm/LlmProvider.java` |
| 10 | 策略模式（聊天模式 / 向量存储） | `llm/chatmode/`、`memory/vectorstore/` |
| 11 | RAG 检索增强生成 | `memory/vectorstore/` + `llm/chatmode/RagChatMode.java` |
| 12 | Embedding 向量存储 | `memory/vectorstore/VectorStoreService.java` |
| 13 | Tool Calling 工具调用 | `llm/tool/` + `llm/chatmode/ToolsChatMode.java` |
| 14 | AOP 统一管控（限流/日志/异常） | `infra/aop/` |
| 15 | Caffeine 缓存 + LRU 淘汰 | `memory/ChatMemoryManager.java` |
| 16 | 多环境配置分离 | `application.yml` + `application-dev.yml` + `application-prod.yml` |

---

## 十四、参考资料

- **Ollama 官网**：https://ollama.com/
- **Ollama 模型库**：https://ollama.com/library
- **LangChain4j 文档**：https://docs.langchain4j.dev/
- **Qdrant 文档**：https://qdrant.tech/documentation/
- **Spring Security 文档**：https://docs.spring.io/spring-security/reference/
- **MyBatis-Plus 文档**：https://baomidou.com/
- **Vue 3 文档**：https://vuejs.org/
- **Element Plus 文档**：https://element-plus.org/
- **Vite 文档**：https://vitejs.dev/

---

## 问题反馈

如果遇到问题，请按以下顺序排查：

1. 检查 MySQL 是否启动
2. 检查 Ollama 服务是否启动，模型是否已下载（`ollama list`）
3. 检查 Qdrant 是否启动（如果用 Qdrant 模式）
4. 查看后端控制台日志（dev 模式下 SQL 也会打印）
5. 浏览器按 F12 查看 Network 是否有 API 请求失败
6. 检查环境变量是否正确设置（`DB_PASSWORD`、`JWT_SECRET` 等）

---

**祝使用愉快！** 这不仅是一个可用的应用，更是学习 AI 全栈开发的最佳实践项目。理解每个模块"做什么"、"为什么这么做"，然后自己动手修改和扩展。
