# AI Agent 系统架构与模块说明文档

> 📚 **文档说明**：本文档详细介绍 AI Agent 系统的整体架构、各模块职责、核心技术原理与数据流向。
> 面向对象：开发者、架构师、AI 工程师

---

## 一、整体架构概览

### 1.1 系统分层架构（5 层包结构）

> 🏗️ **小白讲解**：旧版只有 controller / service / common / config 四个包，业务代码和 AI 代码混在一起。
> 重构后拆成 **5 层**，每层职责清晰，就像一栋楼分了5层，每层住不同功能的"人"。

```
┌───────────────────────────────────────────────────────────────────────────┐
│                          前端 (Frontend - Vue 3)                            │
│  ┌──────────────────────────────────────────────────────────────────────┐  │
│  │  UI 层 (Element Plus)  │  聊天界面  │  知识库界面  │ 会话列表       │  │
│  ├──────────────────────────────────────────────────────────────────────┤  │
│  │  状态管理 (Pinia Store)  │  消息状态  │  会话状态  │ 加载状态       │  │
│  ├──────────────────────────────────────────────────────────────────────┤  │
│  │  API 层 (Axios + fetch)  │  普通 HTTP 请求  │  流式 ReadableStream │  │
│  └──────────────────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────┬────────────────────────────┘
                                               │ HTTPS / POST SSE
                                               ▼
┌───────────────────────────────────────────────────────────────────────────┐
│                        后端 (Backend - Spring Boot 3.5.6)                   │
│                                                                             │
│  ┌──────────────────────────────────────────────────────────────────────┐  │
│  │  ① Controller 层 — 接口层                                             │  │
│  │  • SessionController      /api/sessions/*      会话 CRUD             │  │
│  │  • ChatController         /api/chat/stream     聊天 (POST 流式)      │  │
│  │  • KnowledgeController    /api/knowledge/*     文档上传/查询         │  │
│  ├──────────────────────────────────────────────────────────────────────┤  │
│  │  ② Domain 层 — 业务领域层                                             │  │
│  │  • chat/ChatService         聊天调度（模式路由 + 流式推送）          │  │
│  │  • session/SessionService   会话管理（创建/删除/列表）              │  │
│  │  • message/MessageService   消息管理（保存/查询/统计）              │  │
│  │  • knowledge/KnowledgeService 文档管理（上传/解析/删除）            │  │
│  ├──────────────────────────────────────────────────────────────────────┤  │
│  │  ③ LLM 层 — 大模型调用层                                              │  │
│  │  • chat/LlmChatService          AI 对话引擎（模板方法 + 策略模式）  │  │
│  │  • chatmode/ChatModeStrategy    聊天模式策略接口                    │  │
│  │    ├─ PlainChatMode             纯对话模式                          │  │
│  │    ├─ RagChatMode               RAG 检索增强模式                   │  │
│  │    └─ ToolsChatMode             工具调用模式                       │  │
│  │  • tool/ToolService             工具服务（计算器/时间查询）         │  │
│  │  • LlmProvider                  模型厂商抽象接口                    │  │
│  │    ├─ ollama/OllamaLlmProvider  Ollama 厂商实现（默认）            │  │
│  │    └─ openai/OpenAiLlmProvider  OpenAI 厂商实现（预留）            │  │
│  ├──────────────────────────────────────────────────────────────────────┤  │
│  │  ④ Memory 层 — 记忆向量层                                             │  │
│  │  • ChatMemoryManager            对话记忆管理（每会话独立记忆）      │  │
│  │  • vectorstore/VectorStoreService   向量存储门面类                  │  │
│  │  • vectorstore/VectorStoreStrategy  向量存储策略接口                │  │
│  │    ├─ InMemoryVectorStoreStrategy   内存向量存储（默认/开发用）    │  │
│  │    └─ QdrantVectorStoreStrategy     Qdrant 向量存储（生产推荐）    │  │
│  │  • DocumentParserService        文档解析（PDF/Word/TXT/Markdown）  │  │
│  ├──────────────────────────────────────────────────────────────────────┤  │
│  │  ⑤ Infra 层 — 审计安全层                                              │  │
│  │  • aop/LlmCall + LlmCallAspect  AOP 统一管控（限流/日志/耗时/兜底）│  │
│  │  • exception/                   全局异常处理                       │  │
│  │    ├─ BusinessException         业务异常                           │  │
│  │    └─ GlobalExceptionHandler    全局异常兜底                       │  │
│  │  • config/                      配置类                             │  │
│  │    ├─ AiConfig + AiProperties   LangChain4j 模型配置               │  │
│  │    ├─ ExecutorConfig            线程池配置                         │  │
│  │    ├─ RedisConfig               Redis 配置（向量/缓存）            │  │
│  │    └─ WebConfig                 跨域/静态资源配置                  │  │
│  ├──────────────────────────────────────────────────────────────────────┤  │
│  │  Mapper 层（数据访问层 - MyBatis Plus）                                │  │
│  │  • ChatSessionMapper    会话表 CRUD                                   │  │
│  │  • ChatMessageMapper    消息表 CRUD                                   │  │
│  │  • KnowledgeDocMapper   文档表 CRUD                                  │  │
│  └──────────────────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────┬────────────────────────────┘
                                               │
                      ┌────────────────────────┼────────────────────────┐
                      ▼                        ▼                        ▼
            ┌───────────────┐          ┌───────────────┐        ┌───────────────┐
            │    MySQL 8    │          │     Redis 7   │        │  LLM Provider │
            │   数据库      │          │  向量+缓存     │        │  (可切换厂商)  │
            │   业务数据    │          │  (可选)        │        │  Ollama(默认) │
            │   (会话/消息) │          │               │        │  OpenAI(预留) │
            └───────────────┘          └───────────────┘        └───────────────┘
```

### 1.2 5 层包结构对照表

> 🎯 **小白讲解**：下面这张表帮你快速理解每一层"住在哪"和"干什么活"。

| 层级 | 包名 | 职责 | 包含的类 |
|-----|------|------|---------|
| **① 接口层** | `controller` | 接收 HTTP 请求，参数校验，返回响应 | ChatController, SessionController, KnowledgeController |
| **② 业务领域层** | `domain` | 业务逻辑编排，不关心 AI 怎么调用 | chat/ChatService, session/SessionService, message/MessageService, knowledge/KnowledgeService |
| **③ 大模型调用层** | `llm` | 与大模型交互，策略模式选择聊天方式 | chat/LlmChatService, chatmode/*, tool/ToolService, LlmProvider 接口及其实现 |
| **④ 记忆向量层** | `memory` | 对话记忆 + 文档向量化 + 向量存储检索 | ChatMemoryManager, vectorstore/*, DocumentParserService |
| **⑤ 审计安全层** | `infra` | AOP 限流/日志、异常处理、配置管理 | aop/*, exception/*, config/* |

### 1.3 模块职责总览表

| 模块名称 | 所在目录 | 主要职责 | 技术栈 |
|---------|---------|---------|--------|
| **聊天接口** | `controller/ChatController.java` | 处理用户聊天请求，返回 POST 流式 SSE 响应 | Spring MVC + SseEmitter |
| **会话管理** | `controller/SessionController.java` + `domain/session/SessionService.java` | 会话创建/删除/查询，消息管理 | MyBatis Plus CRUD |
| **知识库管理** | `controller/KnowledgeController.java` + `domain/knowledge/KnowledgeService.java` | 文档上传、解析、删除 | MultipartFile + LangChain4j |
| **文档解析** | `memory/DocumentParserService.java` | 将 PDF/Word/TXT 解析为纯文本 | Apache PDFBox + POI |
| **向量存储** | `memory/vectorstore/VectorStoreService.java` | 向量存储门面，委托策略实现（内存/Qdrant） | LangChain4j Embedding |
| **AI 对话引擎** | `llm/chat/LlmChatService.java` | 模板方法 doChat/doStreamChat + 策略模式选择聊天模式 | LangChain4j + LlmProvider |
| **模型厂商抽象** | `llm/LlmProvider.java` | 统一模型获取接口，支持 Ollama/OpenAI 切换 | @ConditionalOnProperty |
| **聊天模式策略** | `llm/chatmode/` | PlainChat/RagChat/ToolsChat 三种模式 | 策略模式 |
| **AOP 管控** | `infra/aop/LlmCallAspect.java` | @LlmCall 限流(5并发)、日志、耗时、异常兜底 | Spring AOP + Semaphore |
| **全局异常** | `infra/exception/` | BusinessException + GlobalExceptionHandler | @RestControllerAdvice |
| **API 封装** | `frontend/src/api/index.ts` | 统一封装所有后端接口，集中管理 | Axios + fetch ReadableStream |
| **状态管理** | `frontend/src/store/chat.ts` | 管理会话、消息、加载状态等前端状态 | Pinia |
| **聊天视图** | `frontend/src/views/ChatView.vue` | 主聊天界面，消息列表、输入框、流式渲染 | Vue 3 Composition API |
| **知识库视图** | `frontend/src/views/KnowledgeView.vue` | 文档上传界面，文档列表与管理 | Element Plus 文件上传组件 |

---

## 二、核心模块详细说明

### 2.1 LLM 层 — 大模型调用层（Agent 大脑）

#### 模块 1：LlmChatService（AI 对话引擎）

**文件位置**：`backend/src/main/java/com/aiagent/llm/chat/LlmChatService.java`

**核心职责**：作为系统的"大脑"，通过模板方法模式统一对话流程，通过策略模式选择聊天方式，不再绑定任何具体大模型厂商。

> 🔄 **重构说明**：旧版叫 `OllamaChatService`，直接依赖 Ollama。重构后改名为 `LlmChatService`，通过 `LlmProvider` 接口获取模型，可以无缝切换 Ollama / OpenAI 等厂商。

**技术亮点**：

| 功能名称 | 实现方式 | 小白理解 |
|---------|---------|---------|
| **模板方法** | `doChat()` / `doStreamChat()` | 定义好"对话流程骨架"（限流→准备消息→调模型→记录），子步骤可替换 |
| **策略模式** | `ChatModeStrategy` | 3 种聊天模式像"插头"一样，插哪个就用哪个 |
| **厂商解耦** | `LlmProvider` 接口 | 不再写死 Ollama，通过配置切换大模型厂商 |
| **AOP 管控** | `@LlmCall` 注解 | 限流、日志、耗时、异常兜底，不用在每个方法里重复写 |

**模板方法模式流程**：

```
doChat() / doStreamChat()  ← 模板方法（定义流程骨架）
    │
    ├── ① @LlmCall AOP 切面拦截
    │   ├── Semaphore(5) 限流：最多 5 个并发请求
    │   ├── 记录调用开始日志
    │   └── 计时开始
    │
    ├── ② ChatModeStrategy.prepareMessages()
    │   ├── PlainChatMode: 直接用用户消息
    │   ├── RagChatMode:   先检索知识库，拼入参考文档
    │   └── ToolsChatMode: 检测工具意图，准备工具信息
    │
    ├── ③ LlmProvider.getChatModel() / getStreamingChatModel()
    │   └── 根据配置自动选择 Ollama 或 OpenAI
    │
    ├── ④ 调用模型生成回答
    │
    └── ⑤ AOP 切面收尾
        ├── 记录耗时
        ├── 记录调用结束日志
        └── 异常兜底（返回友好提示）
```

**方法拆分（doStreamChat 为例）**：

> 🔧 **重构说明**：旧版 doStreamChat 是一个"大方法"，重构后拆成3个方法，每个方法只做一件事。

```
doStreamChat(sessionId, userMessage, tokenConsumer)
    │
    ├── executeStreamRequest()   ← 发起流式请求，逐 token 回调
    │
    └── awaitStreamCompletion()  ← 等待流式完成，收集完整回答
```

---

#### 模块 2：LlmProvider 抽象接口（模型厂商切换）

**文件位置**：`backend/src/main/java/com/aiagent/llm/LlmProvider.java`

**核心职责**：定义统一的模型获取接口，让业务代码不关心底层用的是 Ollama 还是 OpenAI。

> 🔄 **重构说明**：旧版直接在 AiConfig 里硬编码创建 Ollama 模型。重构后抽象出 LlmProvider 接口，通过配置项自动切换厂商。

**接口定义**：

```java
public interface LlmProvider {
    ChatLanguageModel getChatModel();          // 获取同步聊天模型
    StreamingChatLanguageModel getStreamingChatModel();  // 获取流式聊天模型
    EmbeddingModel getEmbeddingModel();        // 获取向量模型
    String getProviderName();                  // 返回厂商名称（如 "ollama"、"openai"）
}
```

**厂商实现与自动切换**：

| 实现类 | 条件 | 说明 |
|-------|------|------|
| `OllamaLlmProvider` | `ai.provider=ollama`（默认，matchIfMissing=true） | 本地 Ollama 模型，开箱即用 |
| `OpenAiLlmProvider` | `ai.provider=openai` | OpenAI API，预留实现 |

**切换方式**（只需改一行配置）：

```yaml
ai:
  provider: ollama    # 改成 openai 即可切换
```

> 🎯 **小白理解**：就像手机充电器，不管你用的是苹果还是安卓，插头形状（接口）一样，换根线就行。`LlmProvider` 就是那个"统一的插头形状"。

---

#### 模块 3：ChatModeStrategy（聊天模式策略）

**文件位置**：`backend/src/main/java/com/aiagent/llm/chatmode/`

**核心职责**：用策略模式管理 3 种聊天模式，每种模式独立实现"准备消息"的逻辑。

> 🔄 **重构说明**：旧版在 OllamaChatService 里用 if/else 判断模式。重构后每种模式是独立的策略类，新增模式只需加一个类，不用改已有代码。

**策略接口**：

```java
public interface ChatModeStrategy {
    List<ChatMessage> prepareMessages(String sessionId, String userMessage);
    String getModeName();
}
```

**三种策略实现**：

| 策略类 | getModeName | prepareMessages 做了什么 | 小白理解 |
|-------|-------------|------------------------|---------|
| `PlainChatMode` | `plain` | 直接返回用户消息 | 最简单的聊天，AI 用通用知识回答 |
| `RagChatMode` | `rag` | 先在向量库搜索相关文档，把"文档+问题"一起返回 | **核心能力**：让 AI 基于你的文档回答 |
| `ToolsChatMode` | `tools` | 检测用户意图，匹配工具，准备工具信息 | **Agent 能力**：让 AI 能"做事"（计算/查时间等） |

**策略选择流程**：

```
ChatService 根据请求参数选择策略
    │
    ├── useTools=true    → ToolsChatMode
    ├── useKnowledge=true → RagChatMode
    └── 其他               → PlainChatMode
    │
    ▼
LlmChatService.doChat() / doStreamChat()
    └── strategy.prepareMessages(sessionId, userMessage)  ← 多态调用
```

---

#### 模块 4：ToolService（工具服务）

**文件位置**：`backend/src/main/java/com/aiagent/llm/tool/ToolService.java`

**核心职责**：提供 AI 可调用的工具能力，从 LlmChatService 中独立出来。

**当前实现的工具**：

| 工具 | 触发条件 | 返回 |
|-----|---------|------|
| 计算器 | 消息包含数字和运算符 | 计算结果 |
| 时间查询 | 消息包含"现在几点/今天日期" | 当前时间 |

---

### 2.2 Memory 层 — 记忆向量层

#### 模块 5：VectorStoreService（向量存储门面类）

**文件位置**：`backend/src/main/java/com/aiagent/memory/vectorstore/VectorStoreService.java`

**核心职责**：作为向量存储的"门面（Facade）"，对外提供统一接口，内部委托给具体的 VectorStoreStrategy 实现。

> 🔄 **重构说明**：旧版 VectorStoreService 里用 if/else 判断用内存还是 Qdrant。重构后变成纯门面类，注入 VectorStoreStrategy，所有方法直接委托，不再包含任何 if/else 判断。

**门面模式结构**：

```
VectorStoreService（门面）
    │
    │  注入 VectorStoreStrategy（策略接口）
    │
    ├── addDocument()      → strategy.addDocument()
    ├── searchRelevant()   → strategy.searchRelevant()
    ├── removeDocument()   → strategy.removeDocument()
    ├── getDocCount()      → strategy.getDocCount()
    ├── getVectorCount()   → strategy.getVectorCount()
    └── getStoreType()     → strategy.getStoreType()
```

**VectorStoreStrategy 策略接口**：

```java
public interface VectorStoreStrategy {
    int addDocument(long docId, Document document);
    List<SearchResult> searchRelevant(String query, int maxResults);
    void removeDocument(long docId);
    int getDocCount();
    int getVectorCount();
    String getStoreType();
}
```

**两种策略实现**：

| 策略类 | 条件 | 说明 |
|-------|------|------|
| `InMemoryVectorStoreStrategy` | 默认（开发/测试） | 内存向量存储，重启丢失，零配置 |
| `QdrantVectorStoreStrategy` | 配置 Qdrant 连接信息 | Qdrant 向量数据库，持久化，生产推荐 |

> 🎯 **小白理解**：VectorStoreService 就像餐厅的"服务员"，你点什么菜（调用什么方法），服务员就转告给后厨（Strategy）。后厨可以是"家常菜厨房"（InMemory）也可以是"大饭店厨房"（Qdrant），但对你来说点菜方式一样。

---

#### 模块 6：SearchResult（独立 DTO）

**文件位置**：`backend/src/main/java/com/aiagent/memory/vectorstore/SearchResult.java`

> 🔄 **重构说明**：旧版 SearchResult 是 VectorStoreService 的内部类。重构后提取为独立 DTO，方便其他模块引用。

**字段**：

| 字段 | 类型 | 说明 |
|-----|------|------|
| `text` | String | 匹配的文档段落文本 |
| `score` | double | 相似度分数（0-1） |
| `docId` | Long | 所属文档 ID |

---

#### 模块 7：ChatMemoryManager（对话记忆管理）

**文件位置**：`backend/src/main/java/com/aiagent/memory/ChatMemoryManager.java`

**核心职责**：管理每个会话的独立对话记忆，从 LlmChatService 中独立出来。

**关键设计**：
- 使用 `ConcurrentHashMap<sessionId, ChatMemory>` 管理多会话记忆
- 每个会话独立记忆，互不干扰
- ChatMemory 自动维护最近 10 条消息作为上下文
- `MEMORY_SIZE = 10`：每个会话记住最近 10 条消息

---

#### 模块 8：DocumentParserService（文档解析服务）

**文件位置**：`backend/src/main/java/com/aiagent/memory/DocumentParserService.java`

**核心职责**：把各种格式的文档文件解析成大模型能理解的纯文本。

**支持格式对照表**：

| 文件后缀 | 解析引擎 | 说明 |
|---------|---------|-----|
| `.pdf` | Apache PDFBox | 提取 PDF 中的可编辑文字（扫描件/图片 PDF 需要 OCR，当前不支持） |
| `.doc`, `.docx` | Apache POI | 提取 Word 文档中的正文文字 |
| `.txt` | 直接读取 | 纯文本文件 |
| `.md`, `.markdown` | 直接读取 | Markdown 文件，保留原始格式（大模型能理解 Markdown） |

---

### 2.3 Domain 层 — 业务领域层

#### 模块 9：ChatService（聊天调度服务）

**文件位置**：`backend/src/main/java/com/aiagent/domain/chat/ChatService.java`

**核心职责**：作为"调度器"，不负责具体的 AI 生成，只负责业务逻辑编排。

**调度逻辑**：

```
用户请求 (ChatRequest)
    │
    ├── ① 判断会话是否存在？
    │   ├── 已有 sessionId → 复用
    │   └── 无 sessionId → 调用 SessionService.create() 新建
    │
    ├── ② 保存用户消息到数据库
    │   └── MessageService.save(sessionId, "user", content)
    │
    ├── ③ 根据模式选择 ChatModeStrategy
    │   ├── useTools=true    → ToolsChatMode
    │   ├── useKnowledge=true → RagChatMode
    │   └── 其他               → PlainChatMode
    │
    └── ④ 调用 LlmChatService.doChat() / doStreamChat()
        ├── 保存 AI 回答
        └── Consumer<String> tokenConsumer 推送每段文字到前端
```

**关键设计**：
- **会话自动创建**：新用户首次发消息无需显式创建会话，后端自动处理
- **动态会话标题**：用第一条消息内容作为会话标题，直观展示
- **支持流式推送**：通过 `Consumer<String>` 将内容推送到 SSE 连接
- **策略解耦**：不再直接调用 OllamaChatService 的具体方法，而是通过 LlmChatService + ChatModeStrategy

---

#### 模块 10：KnowledgeService（知识库服务）

**文件位置**：`backend/src/main/java/com/aiagent/domain/knowledge/KnowledgeService.java`

**核心职责**：管理用户上传的文档全生命周期（上传 → 解析 → 向量化 → 删除）。

> 🔧 **重构说明**：旧版 uploadAndProcess() 是一个"大方法"。重构后拆成5个方法，每个方法只做一件事，出错时能精准清理。

**方法拆分**：

```
uploadAndProcess(file)           ← 入口方法（编排流程）
    │
    ├── saveFileToDisk()         ← 保存文件到磁盘
    │   └── 目录: ./data/knowledge/，文件名: UUID_原文件名
    │
    ├── createDocRecord()        ← 数据库写入记录（status=processing）
    │
    ├── processAndVectorize()    ← 解析文档 + 向量化
    │   ├── DocumentParserService.parse() → 纯文本
    │   └── VectorStoreService.addDocument() → 切分 + 向量化 + 存储
    │
    └── cleanupOnFailure()       ← 失败时清理：删除数据库记录 + 磁盘文件
```

---

#### 模块 11：SessionService / MessageService

**文件位置**：
- `backend/src/main/java/com/aiagent/domain/session/SessionService.java`
- `backend/src/main/java/com/aiagent/domain/message/MessageService.java`

**核心职责**：
- **SessionService**：会话创建/删除/查询
- **MessageService**：消息保存/查询/统计

---

### 2.4 Infra 层 — 审计安全层

#### 模块 12：@LlmCall + LlmCallAspect（AOP 统一管控）

**文件位置**：
- `backend/src/main/java/com/aiagent/infra/aop/LlmCall.java`（注解）
- `backend/src/main/java/com/aiagent/infra/aop/LlmCallAspect.java`（切面）

**核心职责**：通过 AOP 切面，统一管控所有大模型调用，实现限流、日志、耗时记录、异常兜底。

> 🔄 **重构说明**：旧版每个调用大模型的地方都要自己写日志和异常处理。重构后只需加一个 `@LlmCall` 注解，切面自动处理。

**@LlmCall 注解使用**：

```java
@LlmCall  // ← 加上这个注解，切面自动生效
public String doChat(String sessionId, String userMessage) {
    // 业务逻辑，不用关心限流/日志/异常
}
```

**切面能力**：

| 能力 | 实现方式 | 小白理解 |
|-----|---------|---------|
| **限流** | `Semaphore(5)` | 最多 5 个请求同时调用大模型，防止把模型打挂 |
| **调用日志** | 方法进入/退出时记录 | 知道"谁在什么时候调了什么" |
| **耗时记录** | `System.currentTimeMillis()` 差值 | 知道"这次调用花了多久" |
| **异常兜底** | `try-catch` 包裹，返回友好提示 | 大模型报错不会导致整个接口 500 |

**生效范围**：
- `LlmChatService.doChat()` / `doStreamChat()`
- `VectorStoreService.searchRelevant()`

---

#### 模块 13：BusinessException + GlobalExceptionHandler（全局异常处理）

**文件位置**：
- `backend/src/main/java/com/aiagent/infra/exception/BusinessException.java`
- `backend/src/main/java/com/aiagent/infra/exception/GlobalExceptionHandler.java`

**核心职责**：
- **BusinessException**：业务异常基类，携带错误码和错误信息
- **GlobalExceptionHandler**：`@RestControllerAdvice` 全局兜底，统一异常响应格式

---

#### 模块 14：配置类

**文件位置**：`backend/src/main/java/com/aiagent/infra/config/`

| 配置类 | 职责 | 小白理解 |
|-------|------|---------|
| `AiConfig` | LangChain4j 模型 Bean 配置 | 告诉 Spring 怎么创建模型对象 |
| `AiProperties` | 自定义配置属性绑定 | 把 yml 里的配置映射成 Java 对象 |
| `ExecutorConfig` | 线程池配置 | 控制异步任务的线程数量 |
| `RedisConfig` | Redis 配置 | 向量存储/缓存相关 |
| `WebConfig` | 跨域/静态资源配置 | 让前端能访问后端接口 |

---

### 2.5 Controller 层 — 接口层

#### 模块 15：ChatController（聊天接口）

**文件位置**：`backend/src/main/java/com/aiagent/controller/ChatController.java`

**API 列表**：

| 方法 | 路径 | 返回 | 说明 |
|-----|------|-----|------|
| POST | `/api/chat` | `Result<String>` | 普通聊天（一次性返回完整回答） |
| POST | `/api/chat/stream` | SSE 流式 | **流式聊天**（一边生成一边推送，体验更好） |
| GET | `/api/health` | `Result<String>` | 健康检查，用于前端判断后端是否在线 |

> 🔄 **重构说明**：旧版流式接口是 `GET /api/chat`，前端用 EventSource。重构后改为 `POST /api/chat/stream`，前端用 `fetch + ReadableStream`。POST 请求可以传 JSON Body，更灵活。

**方法拆分（streamChat 为例）**：

> 🔧 **重构说明**：旧版 streamChat() 是一个"大方法"。重构后拆成6个方法，每个方法只做一件事。

```
streamChat(request)               ← 入口方法
    │
    ├── registerSseCallbacks()    ← 注册 SSE 回调（完成/超时/错误）
    │
    ├── executeStreamTask()       ← 提交异步流式任务
    │
    ├── createTokenConsumer()     ← 创建 token 消费者（逐段推送）
    │
    ├── handleStreamError()       ← 处理流式错误
    │
    └── sendSseEvent()            ← 发送 SSE 事件到前端
```

**核心技术：POST + fetch ReadableStream 实现原理**：

```
浏览器                              后端 (Spring Boot)
   │                                   │
   │   1. HTTP POST /api/chat/stream   │
   │ ─────────────────────────────────>│
   │  Content-Type: application/json   │
   │  Body: {message, sessionId, ...}  │
   │                                   │
   │   2. 返回 SseEmitter              │
   │ <─────────────────────────────────│
   │  (HTTP 连接保持打开)              │
   │                                   │
   │   3. 异步线程生成 AI 回答         │
   │      (ExecutorService)            │
   │                                   │
   │   4. 推送内容片段                 │
   │ <─────────────────────────────────│
   │  data: {"content":"你好"}         │
   │                                   │
   │   5. 再推送一段...                │
   │ <─────────────────────────────────│
   │  data: {"content":"，"}           │
   │                                   │
   │   ...（重复推送直到完成）         │
   │                                   │
   │   6. 完成标志                    │
   │ <─────────────────────────────────│
   │  data: {"type":"end"}            │
   │                                   │
   │   7. 连接关闭                    │
   │ <─────────────────────────────────│
```

**为什么从 EventSource 改为 fetch + ReadableStream？**
> EventSource 只支持 GET 请求，不能传 JSON Body。
> 改用 fetch + ReadableStream 后，可以用 POST 请求，把参数放在 Body 里，更规范、更灵活。

---

#### 模块 16：SessionController（会话管理接口）

**文件位置**：`backend/src/main/java/com/aiagent/controller/SessionController.java`

**API 列表**：

| 方法 | 路径 | 说明 |
|-----|------|-----|
| GET | `/api/sessions` | 获取会话列表 |
| POST | `/api/sessions` | 创建新会话 |
| GET | `/api/sessions/{id}` | 获取单个会话详情 |
| DELETE | `/api/sessions/{id}` | 删除会话（级联删除消息） |
| GET | `/api/sessions/{id}/messages` | 获取该会话的全部消息 |
| GET | `/api/models` | 获取可用模型列表 |

> 🔄 **重构说明**：旧版 `CreateSessionRequest` 是 SessionController 的内部类。重构后提取为独立 DTO，使用 `@Data + @Valid`，方便复用和校验。

---

#### 模块 17：KnowledgeController（知识库接口）

**文件位置**：`backend/src/main/java/com/aiagent/controller/KnowledgeController.java`

**API 列表**：

| 方法 | 路径 | 说明 |
|-----|------|-----|
| POST | `/api/knowledge/upload` | 上传文档（multipart/form-data） |
| GET | `/api/knowledge/docs` | 获取文档列表 |
| GET | `/api/knowledge/docs/{id}` | 获取单个文档信息 |
| DELETE | `/api/knowledge/docs/{id}` | 删除文档（同时删磁盘文件和向量） |

---

### 2.6 前端核心模块

#### 模块 18：ChatView（聊天主界面）

**文件位置**：`frontend/src/views/ChatView.vue`

**界面结构**：
```
┌───────────────────────────────────────────────────────┐
│ 左侧（会话列表）          │      右侧（聊天区域）       │
│                          │                              │
│ [+ 新建对话]             │   ┌──────────────────┐     │
│ ┌─────────────┐          │   │  AI 欢迎消息    │     │
│ │ 第一次对话 │  ←点击   │   │ (Markdown渲染)  │     │
│ │ 关于Java   │  切换   │   └──────────────────┘     │
│ │ 模型安装   │          │   ┌──────────────────┐     │
│ └─────────────┘          │   │ 用户消息         │     │
│                          │   └──────────────────┘     │
│                          │   ┌──────────────────┐     │
│                          │   │ AI 流式回答      │ ← 打字机效果
│                          │   │ (逐字显示)        │
│                          │   └──────────────────┘     │
│                          │                              │
│                          │   ┌────────────────────┐    │
│                          │   │ [输入框] [发送按钮] │    │
│                          │   └────────────────────┘    │
└───────────────────────────────────────────────────────┘
```

**核心逻辑**：
1. 初始化时调用 `loadSessions()` 获取历史会话列表
2. 用户点击会话 → `selectSession()` → 加载该会话的历史消息
3. 用户发送消息 → `sendMessage()` → 使用 fetch + ReadableStream，实时渲染
4. AI 回答通过 Markdown 渲染（支持代码高亮：highlight.js）

---

#### 模块 19：Pinia Store（前端状态管理）

**文件位置**：`frontend/src/store/chat.ts`

**状态管理结构**：

```
useChatStore()
    ├─ State（状态）:
    │   ├─ sessions: Session[]          会话列表
    │   ├─ currentSession: Session|null 当前选中的会话
    │   ├─ messages: Message[]          当前会话的消息列表
    │   └─ isGenerating: boolean        是否"AI正在思考"
    │
    ├─ Actions（方法）:
    │   ├─ loadSessions()               从后端加载会话列表
    │   ├─ createSession(title)         新建会话
    │   ├─ selectSession(session)       切换到指定会话
    │   ├─ deleteSession(id)            删除会话
    │   └─ sendMessage(content, useKnowledge, useTools) 发送消息（fetch 流式）
    │
    └─ Getters（计算属性）:
        ├─ hasCurrentSession: boolean   是否选中了会话
        └─ currentSessionId: number     当前会话 ID
```

**fetch + ReadableStream 数据处理流程**（sendMessage 方法核心逻辑）：

```
用户输入消息
    │
    ├── 本地立刻添加一条"我的消息"到消息列表
    ├── 添加一条空的"AI 消息"（占位）
    ├── 设置 isGenerating = true（显示"AI 正在思考..."）
    │
    ├── 发起 fetch POST 请求到 /api/chat/stream
    │   ├── Body: { message, sessionId, useKnowledge, useTools }
    │   └── 获取 response.body (ReadableStream)
    │
    ├── 使用 ReadableStream 读取器逐段读取
    │   ├── reader.read() 循环读取
    │   ├── 解析 SSE 格式数据: data: {"content":"..."}
    │   └── 追加到 AI 消息的 content 字段，实现"打字"效果
    │
    └── 收到 type="end" → 设置 isGenerating = false，关闭读取器
```

---

#### 模块 20：API 请求封装

**文件位置**：`frontend/src/api/index.ts`

**设计要点**：
- **统一 baseURL**：`/api`，由 Vite 代理转发到 `http://localhost:8080`
- **分模块命名**：`getSessions`, `createSession`, `uploadDoc` 等，语义清晰
- **TypeScript 类型安全**：所有响应都有泛型类型 `ApiResponse<T>`
- **流式请求独立处理**：`sendChatMessageStream` 使用 `fetch + ReadableStream`，不同于普通的 Promise

---

## 三、数据库设计

### 3.1 表结构总览

```
┌────────────────────── chat_session ──────────────────────┐
│   id (BIGINT, PK)            会话 ID                        │
│   title (VARCHAR 200)        会话标题                       │
│   model_name (VARCHAR 50)    使用的模型名                   │
│   use_knowledge (TINYINT)    是否启用知识库（0/1）         │
│   use_tools (TINYINT)        是否启用工具调用（0/1）       │
│   created_at (DATETIME)     创建时间                       │
│   updated_at (DATETIME)     更新时间                       │
└────────────────────────────────────────────────────────────┘
                              │ 1:N
                              ▼
┌────────────────────── chat_message ──────────────────────┐
│   id (BIGINT, PK)            消息 ID                        │
│   session_id (BIGINT, FK)    所属会话 ID                   │
│   role (VARCHAR 20)          角色: user/assistant/system   │
│   content (TEXT)             消息内容（纯文本 + Markdown） │
│   token_count (INT)          估算的 token 数               │
│   created_at (DATETIME)     创建时间                       │
└────────────────────────────────────────────────────────────┘

┌────────────────────── knowledge_doc ─────────────────────┐
│   id (BIGINT, PK)            文档 ID                        │
│   file_name (VARCHAR 255)   原始文件名                     │
│   file_type (VARCHAR 20)    文件类型（pdf/word/txt）       │
│   file_path (VARCHAR 500)   服务器存储路径                 │
│   file_size (BIGINT)        文件大小（字节）                │
│   chunk_count (INT)         切分的段落数                    │
│   status (VARCHAR 20)       状态：uploading/processing/ready/error │
│   error_msg (VARCHAR 500)  错误信息                       │
│   created_at (DATETIME)     创建时间                       │
└────────────────────────────────────────────────────────────┘
```

### 3.2 实体类与 Mapper（Java 代码）

| 实体 | 实体类 | Mapper 接口 | 说明 |
|-----|--------|-------------|-----|
| 会话 | `ChatSession.java` | `ChatSessionMapper.java` | `@TableName("chat_session")`，继承 `BaseMapper<ChatSession>` |
| 消息 | `ChatMessage.java` | `ChatMessageMapper.java` | 同上，包含 role 字段标识发送方 |
| 文档 | `KnowledgeDoc.java` | `KnowledgeDocMapper.java` | 包含状态机字段，用于异步处理追踪 |

**MyBatis Plus 使用指南（小白）**：
> 你不需要写 SQL，框架帮你做
> - `mapper.selectById(id)` → 根据 ID 查询
> - `mapper.selectList(null)` → 查询全部
> - `mapper.insert(entity)` → 插入
> - `mapper.updateById(entity)` → 更新
> - `mapper.deleteById(id)` → 删除
> - 条件查询：`new QueryWrapper<Xxx>().eq("status", "ready").orderByDesc("created_at")`

---

## 四、核心技术原理详解

### 4.1 RAG（检索增强生成）完整原理

**为什么需要 RAG？**
> 大模型的知识有两个问题：
> ① **知识有时效性**：模型训练时的数据是"旧的"，它不知道训练之后的事情
> ② **不包含你的私有信息**：你的个人文档、公司资料，模型根本没见过
> RAG 就是解决这个问题：**把你的文档"塞给"模型，让它根据你的文档回答**

**RAG 完整流程图**：

```
┌─────────────┐     ┌──────────────┐      ┌───────────────┐
│   上传文档   │────▶  切分成小段   │─────▶  每段转向量    │
│  (你的文档) │     │  (chunking)  │      │ (embedding)   │
└─────────────┘     └──────────────┘      └──────┬────────┘
                                                 │
                                                 ▼
                                         ┌───────────────┐
                                         │   向量数据库   │
                                         │ (InMemory/    │
                                         │  Qdrant)      │
                                         └──────┬────────┘
                                                 │
┌────────────┐       ┌──────────────┐          │
│ 用户问题   │─────▶  问题转向量    │──────────┘
│ "如何..." │       │ (embedding)  │
└────────────┘       └──────┬───────┘
                             │ 相似度搜索
                             ▼
                     ┌───────────────────┐
                     │ 找到最相关的 3 段 │
                     │  知识库文档内容   │
                     └──────┬────────────┘
                            │
                            ▼
                ┌───────────────────────────┐
                │  RagChatMode 组装 Prompt:  │
                │  "【参考文档】             │
                │   段落1... 段落2...        │
                │  【用户问题】              │
                │   请基于参考文档回答..."    │
                └──────────┬─────────────────┘
                            │
                            ▼
                ┌───────────────────────────┐
                │  LlmProvider 生成回答     │
                │  (Ollama/OpenAI 可切换)   │
                └───────────────────────────┘
```

**关键参数调优**：

| 参数 | 默认值 | 推荐范围 | 说明 |
|------|-------|---------|-----|
| `chunk-size` | 500 字符 | 200-2000 | 每段文档的大小。太小会丢失上下文，太大会引入噪声 |
| `chunk-overlap` | 50 字符 | 50-200 | 相邻两段的重叠，保证语义不被"切断" |
| `maxResults` | 3 段 | 2-5 | 每次给模型看几段文档。太多会让模型困惑 |
| 最小相似度 | 0.7 | 0.6-0.8 | 低于这个分数的段落就不提供给模型，避免答非所问 |

---

### 4.2 流式输出（POST + fetch ReadableStream）实现机制

**为什么不一次返回？**
> 大模型生成一句话，需要把词一个一个"吐"出来（自回归方式）
> - 等 10 秒一次性返回 → 用户体验差，以为卡住了
> - 边生成边推送 → 有"打字"的感觉，体验极佳

**前端 fetch + ReadableStream 使用**：

```javascript
// 使用 fetch 发起 POST 请求，获取流式响应
const response = await fetch('/api/chat/stream', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ message: '你好', sessionId: 1 })
})

// 获取 ReadableStream 读取器
const reader = response.body.getReader()
const decoder = new TextDecoder()

// 循环读取流式数据
while (true) {
  const { done, value } = await reader.read()
  if (done) break

  // 解码二进制数据为文本
  const text = decoder.decode(value)
  // 解析 SSE 格式: data: {"content":"你好"}
  const lines = text.split('\n')
  for (const line of lines) {
    if (line.startsWith('data: ')) {
      const data = JSON.parse(line.slice(6))
      if (data.type === 'content') {
        messageDiv.textContent += data.content  // 追加显示
      }
    }
  }
}
```

**相比旧版 EventSource 的优势**：

| 维度 | 旧版（EventSource） | 新版（fetch + ReadableStream） |
|------|-------------------|-------------------------------|
| 请求方法 | 只支持 GET | 支持 POST，可传 JSON Body |
| 参数传递 | URL 查询参数（有长度限制） | JSON Body（无限制） |
| 错误处理 | 自动重连（不一定是好事） | 手动控制，更灵活 |
| 浏览器支持 | 原生支持 | 原生支持（现代浏览器） |

---

### 4.3 Tool Calling（工具调用）

**Agent 能力的核心**：让 AI 不再局限于"说话"，还能"做事"

**当前实现的工具**：

| 工具 | 触发条件 | 返回 |
|-----|---------|------|
| 计算器 | 消息包含数字和运算符 | 计算结果 |
| 时间查询 | 消息包含"现在几点/今天日期" | 当前时间 |

**实现原理（ToolsChatMode）**：

```
用户问: "现在几点？"
    │
    ▼
① ToolsChatMode.prepareMessages()
    │
    ▼
② ToolService 检测意图: 匹配到"getCurrentTime"
    │
    ▼
③ 执行工具: 调用 Java 方法 getCurrentTime()
    └─ 返回: "当前时间: 2024年06月15日 14:30:00"
    │
    ▼
④ 组装 Prompt:
   "【工具调用结果】
    当前时间: 2024年06月15日 14:30:00
    【用户问题】
    现在几点？
    请基于工具调用结果回答用户问题。"
    │
    ▼
⑤ LlmProvider 生成自然语言回答
   "现在是 2024年6月15日下午2点30分。"
```

**扩展方向**：
- ✅ 网络搜索（接入 Google/Bing/Serp API）
- ✅ 代码执行（Python/Sandbox）
- ✅ 数据库查询（自然语言 → SQL → 执行 → 解释结果）
- ✅ 文件读写（读取用户上传的 Excel/CSV 做分析）
- ✅ API 调用（调用第三方服务如天气、翻译等）

---

### 4.4 AOP 统一管控机制

**为什么需要 AOP？**
> 旧版每个调用大模型的地方都要自己写：
> - 日志记录 → 重复代码
> - 异常处理 → 容易遗漏
> - 限流控制 → 没有统一管控
> 
> AOP（面向切面编程）就像一个"保安"，站在大模型调用的大门口，统一做这些事。

**@LlmCall 切面工作流程**：

```
业务方法加 @LlmCall 注解
    │
    ▼
LlmCallAspect 拦截方法调用
    │
    ├── ① 获取 Semaphore 许可（最多5个并发）
    │   └── 超过5个 → 阻塞等待，不会把模型打挂
    │
    ├── ② 记录调用开始日志
    │   └── [LlmCall] 开始调用: LlmChatService.doChat
    │
    ├── ③ 计时开始
    │
    ├── ④ 执行业务方法（真正调用大模型）
    │
    ├── ⑤ 记录耗时 + 调用结束日志
    │   └── [LlmCall] 调用完成: LlmChatService.doChat, 耗时: 2345ms
    │
    ├── ⑥ 释放 Semaphore 许可
    │
    └── ⑦ 异常兜底（如果步骤④抛异常）
        ├── 记录错误日志
        └── 返回友好提示："AI 服务暂时不可用，请稍后重试"
```

---

### 4.5 策略模式详解

**为什么用策略模式？**
> 旧版用 if/else 判断模式，新增模式要改已有代码，违反"开闭原则"。
> 策略模式让每种模式独立成类，新增模式只需加一个类，不用改已有代码。

**项目中的两处策略模式**：

| 策略接口 | 策略实现 | 选择方式 |
|---------|---------|---------|
| `ChatModeStrategy` | PlainChatMode / RagChatMode / ToolsChatMode | ChatService 根据请求参数选择 |
| `VectorStoreStrategy` | InMemoryVectorStoreStrategy / QdrantVectorStoreStrategy | Spring 根据配置自动注入 |

**策略模式 UML（简化版）**：

```
ChatModeStrategy (接口)
    │
    ├── PlainChatMode    → 纯对话
    ├── RagChatMode      → RAG 检索增强
    └── ToolsChatMode    → 工具调用

VectorStoreStrategy (接口)
    │
    ├── InMemoryVectorStoreStrategy  → 内存存储
    └── QdrantVectorStoreStrategy    → Qdrant 存储
```

---

## 五、配置说明

### 5.1 application.yml 详解

**位置**：`backend/src/main/resources/application.yml`

```yaml
# AI 相关配置（核心！）
ai:
  provider: ollama                    # 模型厂商：ollama（默认）/ openai
  ollama:
    base-url: http://localhost:11434  # Ollama 服务地址
    chat-model: qwen2.5              # 聊天模型名称（必须先 pull）
    embedding-model: nomic-embed-text # 向量模型（必须先 pull）
  openai:
    api-key: ${OPENAI_API_KEY}       # OpenAI API Key（环境变量）
    base-url: https://api.openai.com # OpenAI API 地址
    chat-model: gpt-4o               # 聊天模型名称
    embedding-model: text-embedding-3-small  # 向量模型

  knowledge:
    storage-path: ./data/knowledge   # 文档保存目录（相对 jar 位置）
    chunk-size: 500                  # 每段字符数
    chunk-overlap: 50                # 重叠字符数
    max-results: 3                   # 检索返回段落数
```

**如何切换模型厂商？**
```yaml
# 方式1：使用 Ollama（默认，本地运行，免费）
ai:
  provider: ollama

# 方式2：使用 OpenAI（需要 API Key，付费）
ai:
  provider: openai
```

> 🎯 **小白理解**：只需要改 `ai.provider` 这一行配置，重启后端即可。LlmProvider 接口会自动选择对应的实现类，业务代码完全不用改。

---

## 六、日志归档配置

### 6.1 logback-spring.xml 日志架构

**文件位置**：`backend/src/main/resources/logback-spring.xml`

> 🔄 **重构说明**：新增了完善的日志归档配置，4 个 appender 分门别类管理日志。

**4 个 Appender**：

| Appender 名称 | 输出目标 | 内容范围 | 保留策略 |
|--------------|---------|---------|---------|
| `CONSOLE` | 控制台 | 全部日志 | 无限制（控制台不持久化） |
| `FILE_ALL` | `./logs/app.log` | 全量日志（INFO 及以上） | 30 天，按日期+大小滚动，gzip 压缩 |
| `FILE_ERROR` | `./logs/error.log` | 仅错误日志（ERROR 级别） | 60 天，按日期+大小滚动，gzip 压缩 |
| `FILE_LLM` | `./logs/llm.log` | LLM 调用日志（@LlmCall 产生） | 30 天，按日期+大小滚动，gzip 压缩 |

**日志文件结构**：

```
./logs/
    ├── app.log              ← 全量日志（今天）
    ├── app.log.2026-06-13.gz  ← 昨天的日志（自动压缩）
    ├── app.log.2026-06-12.gz
    ├── error.log            ← 错误日志（今天）
    ├── error.log.2026-06-13.gz
    ├── llm.log              ← LLM 调用日志（今天）
    └── llm.log.2026-06-13.gz
```

**滚动归档策略**：

| 配置项 | 值 | 小白理解 |
|-------|---|---------|
| 单文件最大大小 | 50MB | 一个日志文件超过 50MB 就创建新文件 |
| 滚动方式 | 按日期 + 大小 | 每天一个新文件，或者文件太大也创建新文件 |
| 压缩方式 | gzip | 旧日志自动压缩，节省磁盘空间 |
| 全量日志保留 | 30 天 | 超过 30 天的自动删除 |
| 错误日志保留 | 60 天 | 错误日志更重要，保留更久 |
| LLM 日志保留 | 30 天 | LLM 调用日志，用于分析模型性能 |

---

## 七、数据流全景图

### 7.1 一次完整的聊天请求

```
┌──────────┐     ┌─────────────┐     ┌──────────────┐     ┌───────────┐
│ 用户在浏览器 │──1─▶  Vue3 前端  │──2─▶  Spring Boot │──3─▶ LlmProvider│
│ 输入问题     │     │ (ChatView) │     │ (Controller  │     │ (Ollama/  │
│ 并发送      │     │             │     │  → Domain    │     │  OpenAI)  │
└──────────┘     └─────────────┘     │  → LLM)      │     └───────────┘
                      │                    │                    │
                    fetch◁──流式推送──────│◁──生成文本─────────│
                    ReadableStream        │                    │
                      │                    │                    │
                      │                    │                    │
                    Step 4~9             Step 3                Step 3
                      │                    │                    │
                      ▼                    ▼                    ▼

详细步骤：
1. 用户输入问题，点击发送
2. 前端调用 sendMessage()
   ├─ 添加"我的消息"到消息列表
   └─ 添加空的"AI 消息"作为占位
3. 发起 fetch POST 请求到 /api/chat/stream
   └─ Body: { message, sessionId, useKnowledge, useTools }
4. ChatController.streamChat()
   ├─ 创建 SseEmitter
   ├─ registerSseCallbacks() 注册回调
   └─ executeStreamTask() 提交异步任务
5. ChatService 调度
   ├─ 保存用户消息（DB）
   ├─ 选择 ChatModeStrategy（Plain/Rag/Tools）
   └─ 调用 LlmChatService.doStreamChat()
6. LlmChatService.doStreamChat()
   ├─ @LlmCall AOP 切面：限流 + 日志 + 计时
   ├─ strategy.prepareMessages() 准备消息
   ├─ LlmProvider.getStreamingChatModel() 获取模型
   ├─ executeStreamRequest() 发起流式请求
   └─ awaitStreamCompletion() 等待完成
7. LlmProvider（Ollama/OpenAI）返回流式回答
8. ChatService 通过 Consumer 把文字逐段推送到 SseEmitter
9. 前端 ReadableStream 读取器收到内容，追加到 AI 消息
10. 完成后关闭连接，保存 AI 回答到数据库
```

### 7.2 一次文档上传请求

```
前端选择文件（拖拽/点击上传）
    │
    ▼
POST /api/knowledge/upload (multipart/form-data)
    │
    ▼
KnowledgeController.uploadDoc()
    │
    ▼
KnowledgeService.uploadAndProcess()
    ├─ saveFileToDisk()        保存文件到磁盘 ./data/knowledge/
    ├─ createDocRecord()       创建数据库记录 status=processing
    ├─ processAndVectorize()   解析 + 向量化
    │   ├─ DocumentParserService.parse() → 纯文本
    │   └─ VectorStoreService.addDocument()
    │       └─ VectorStoreStrategy.addDocument()
    │           ├─ InMemory: 存入内存
    │           └─ Qdrant:   存入 Qdrant
    ├─ 成功 → 更新数据库 status=ready
    └─ cleanupOnFailure()      失败清理：删除数据库记录 + 磁盘文件
    │
    ▼
返回结果（包含文档ID和状态）
```

---

## 八、向量数据库选型与替换方案

### 8.1 为什么需要向量数据库？

**小白讲解**：当前项目支持 `InMemoryVectorStoreStrategy`（内存向量存储），它有两个大问题：

1. **重启后数据丢失**：重启后端服务，所有向量数据都会清空，需要重新上传文档
2. **无法支持大规模数据**：当文档数量增加到几百、几千份时，内存会不够用

**向量数据库**就是专门解决这些问题的：
- 数据持久化在磁盘上，重启不丢失
- 针对向量做了索引和查询优化（类似 MySQL 的 B-Tree，但针对高维向量）
- 支持海量向量（亿级）
- 支持按文档 ID、标签等元数据过滤

---

### 8.2 主流向量数据库对比

| 数据库 | 类型 | 部署难度 | 性能 | 可扩展性 | LangChain4j 支持 | 适用场景 |
|-------|------|---------|------|--------|-----------------|---------|
| **Qdrant** | 独立服务/集群 | ⭐⭐⭐ Docker 一键启动 | 极快 | 支持分布式集群 | ✅ 原生支持 | 中小团队/个人项目 |
| **Milvus** | 独立服务/集群 | ⭐⭐ 需要配置多个组件 | 极快 | 官方分布式架构 | ✅ 原生支持 | 企业级大规模 |
| **Weaviate** | 独立服务 | ⭐⭐ Docker 启动 | 快 | 支持集群 | ✅ 原生支持 | 知识图谱/语义搜索 |
| **Chroma** | Python库/服务 | ⭐⭐⭐ 非常简单 | 一般 | 有限 | ❌ 不支持 | Python 生态/原型 |
| **Pinecone** | SaaS 云服务 | ⭐⭐⭐⭐ 注册即用 | 快 | 完全托管 | ✅ 原生支持 | 不想运维/商业项目 |
| **Redis + RedisSearch** | 缓存扩展 | ⭐⭐⭐ 已有 Redis 可直接用 | 快 | 支持集群 | ✅ 原生支持 | 已有 Redis 架构 |
| **PostgreSQL + pgvector** | 关系型扩展 | ⭐⭐⭐ 已有 PG 可直接用 | 较快 | 支持（同 PG） | ✅ 原生支持 | 不想引入新组件 |

---

### 8.3 推荐方案（按项目阶段）

#### 🎯 第一阶段：MVP / 个人项目

**推荐：InMemoryVectorStoreStrategy（默认）**

理由：
- **零配置**：开箱即用，不需要启动任何额外服务
- **适合开发调试**：快速验证功能

#### 🎯 第二阶段：需要持久化 / 中小数据量

**推荐：QdrantVectorStoreStrategy（Docker 单机版）**

理由：
- **最简单**：一条 Docker 命令启动
- **零成本**：免费、开源
- **性能好**：Rust 编写，查询速度快
- **功能全**：支持持久化、向量索引、元数据过滤、多集合
- **生态好**：LangChain4j 原生支持

```bash
# 启动 Qdrant 单机版
docker run -p 6333:6333 \
  -v ./data/qdrant:/qdrant/storage \
  qdrant/qdrant
```

启动后访问：http://localhost:6333/dashboard （Qdrant 自带可视化控制台）

**切换方式**：只需在 application.yml 中配置 Qdrant 连接信息，Spring 自动注入 QdrantVectorStoreStrategy。

---

### 8.4 当前方案 vs Qdrant 对比

| 维度 | InMemory（默认） | Qdrant（推荐） |
|------|----------------|---------------|
| 数据持久化 | ❌ 重启丢失 | ✅ 磁盘存储 |
| 最大向量数 | ~10 万 | 亿级+ |
| 查询速度 | 快（小数据量） | 极快（任意数据量） |
| 元数据过滤 | ❌ 不支持 | ✅ 支持（按 docId、标签等过滤） |
| 多租户隔离 | ❌ 不支持 | ✅ 多 collection |
| 数据备份 | ❌ 不支持 | ✅ 快照/备份 |
| 部署难度 | 零（开箱即用） | Docker 一条命令 |
| 适合数据量 | <10 万向量 | 任意 |

---

### 8.5 选型建议汇总

| 你的情况 | 推荐方案 | 启动命令 |
|---------|---------|---------|
| 我是小白，想先跑起来 | **InMemory（默认）** | 无需任何操作 |
| 数据不多，但是不想重启丢失 | **Qdrant（Docker 单机）** | `docker run -p 6333:6333 qdrant/qdrant` |
| 公司已经在用 Redis | **Redis + RedisSearch** | `docker run -p 6379:6379 redis/redis-stack-server` |
| 公司已经在用 PostgreSQL | **pgvector** | 在数据库执行 `CREATE EXTENSION vector;` |
| 数据量非常大，想集群 | **Milvus / Qdrant 集群** | 参考官方文档 |
| 不想管运维，付费 | **Pinecone** | 注册账号获取 API key |

---

## 九、从这里到生产环境：其他可优化点

### 9.1 模型厂商扩展

- **更多 LlmProvider 实现**：Azure OpenAI、Anthropic Claude、Google Gemini
- **模型路由**：根据任务类型自动选择最合适的模型（简单问题用小模型，复杂问题用大模型）
- **Fallback 机制**：主模型不可用时自动切换到备用模型

### 9.2 文档支持增强

- 增加 OCR：处理扫描件 PDF 和图片
- 支持更多格式：Excel、PPT、邮件 eml
- 文档预览：上传后可在前端直接预览内容
- 文档片段查看：显示"这段话来自哪个文档的第几段"

### 9.3 Agent 能力增强

- **真正的 Tool Calling**：使用 LangChain4j 的 `@Tool` 注解 + `AiServices`，让模型自己决定何时调用工具
- **多 Agent 协作**：用 SupervisorAgent + 多个专家 Agent（如"代码Agent"/"文档Agent"）分工协作
- **记忆系统**：长期记忆（向量库）+ 短期记忆（ChatMemory）分层管理

### 9.4 可观测性与运维

- 请求日志：Trace ID 串联请求全链路
- 性能监控：模型响应时间、向量搜索时间（@LlmCall 已提供基础能力）
- 错误告警：集成 Prometheus + Alertmanager
- 用户反馈：支持"点赞/点踩"，收集 badcase 用于优化

---

## 十、快速索引

| 你想找什么 | 去哪个文件 |
|-----------|-----------|
| 如何接入新的模型厂商？ | `llm/LlmProvider.java` + 新建厂商实现类 + `application.yml` |
| 如何切换模型厂商？ | `application.yml` 的 `ai.provider` 配置项 |
| 如何调整 RAG 参数？ | `memory/vectorstore/VectorStoreService.java` + `AiProperties.java` |
| 如何新增聊天模式？ | `llm/chatmode/` 目录下新建策略类，实现 `ChatModeStrategy` |
| 如何新增工具？ | `llm/tool/ToolService.java` |
| 如何切换向量存储？ | `memory/vectorstore/` 目录下的 `VectorStoreStrategy` 实现类 |
| 如何调整 AOP 限流？ | `infra/aop/LlmCallAspect.java` 的 Semaphore 参数 |
| 如何调整日志归档？ | `logback-spring.xml` |
| 如何扩展前端界面？ | `ChatView.vue` + `KnowledgeView.vue` |
| 如何新增 API 接口？ | `controller/` 目录下新建 |
| 数据库 SQL 脚本 | `backend/db/init.sql` |
| 全局异常处理 | `infra/exception/GlobalExceptionHandler.java` |

> 💡 **提示**：所有核心模块的代码都有"小白讲解"注释，按照本模块顺序阅读代码即可快速上手！
