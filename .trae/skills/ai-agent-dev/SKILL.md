---
name: "ai-agent-dev"
description: "AI Agent 项目专属开发规范。修 Bug、加功能时必须调用，确保代码符合5层架构、设计模式、注释风格和异常处理规范。当用户在本项目中修改任何后端代码、修复 Bug、新增功能、重构架构时必须调用。不适用于其他项目。"
---

# AI Agent 项目开发规范

> 本 Skill 定义了 AI Agent 项目的架构规则、代码风格和开发流程。
> **修 Bug、加功能时必须严格遵循**，确保代码一致性和可维护性。

---

<HARD-GATE>
在编写或修改任何代码之前，必须确认以下事项：

1. **分层归属正确**：新增代码放在正确的包和层中，严禁跨层调用
2. **使用枚举/常量替代字符串**：聊天模式用 ChatMode 枚举，消息角色用 MessageRole 常量，禁止硬编码字符串
3. **配置外部化**：模型名、模型列表、向量参数等从 application.yml 读取，禁止硬编码
4. **遵循"告诉不要问"原则**：数据和行为应该放在一起，不要从对象中取数据再在外部做判断
5. **编译验证通过**：每次修改后必须 `mvn compile -q` 编译通过
</HARD-GATE>

---

## 触发时机

**必须调用（强制）：**
- 在本项目中修改任何后端 Java 代码
- 修复 AI Agent 项目的 Bug
- 为 AI Agent 项目新增功能
- 重构 AI Agent 项目架构
- 新增 LLM 提供商、聊天模式、向量存储等扩展

**不应调用：**
- 其他项目的开发 → 用通用 Skill
- 纯前端修改（不涉及后端）→ 用 frontend-dev
- 只做代码审查不修改 → 用 code-review

---

## 能力边界

**能做：**
- 定义5层架构规则和依赖方向
- 规范代码风格（注释、命名、日志）
- 指导设计模式使用（策略、模板方法、门面、AOP）
- 规范异常处理（BusinessException、SSE 异常）
- 指导新增功能的开发流程
- 规范配置外部化

**不能做：**
- 替代具体功能实现（只给规范，不写代码）
- 替代代码审查（只给规范，不做审查）
- 前端代码规范（只覆盖后端 Java 代码）
- 部署与运维

---

## 相关技能协作

- **backend-dev**: 本项目后端开发时，必须同时遵循 ai-agent-dev 的5层架构规范和 backend-dev 的通用后端规范
- **frontend-dev**: 前端开发遵循本 Skill 的第九章前端规范，同时参考 frontend-dev 的通用前端规范
- **test-engineer**: 测试编写时，需遵循本 Skill 的分层架构进行测试
- **code-review**: 审查本项目代码时，必须对照本 Skill 的5层架构规则和代码风格规范

---

## Checklist

每次修 Bug 或加功能时，必须按以下清单逐项检查：

- [ ] 代码放在正确的层（Controller / Domain / LLM / Memory / Infra）
- [ ] 没有跨层直接调用（如 Controller 直接调 LLM 层）
- [ ] 聊天模式使用 `ChatMode` 枚举，不使用字符串 "tools"/"rag"/"plain"
- [ ] 消息角色使用 `MessageRole` 常量，不使用字符串 "user"/"assistant"
- [ ] 模型名、模型列表从 `AiProperties` 读取，不硬编码
- [ ] 向量参数（chunk-size/chunk-overlap/min-score）从 `AiProperties.Knowledge` 读取
- [ ] 新增策略实现类加了 `@Component` + `@RequiredArgsConstructor`
- [ ] 依赖注入使用构造器注入（`@RequiredArgsConstructor`），不用 `@Autowired`
- [ ] 类有三段式注释（职责 + 小白讲解 + 设计模式）
- [ ] 公共方法有 Javadoc 注释（含 `@param` / `@return`）
- [ ] 日志使用 Emoji 标记（💬🌊💡🤖✅❌⏰🔌🏁🔧🛑⚠️📤📥🔍🗑️）
- [ ] SSE 异常返回 `SseEmitter` 格式，不返回 JSON HTTP 500
- [ ] 方法不超过 40 行，超过则拆分
- [ ] `mvn compile -q` 编译通过

---

## Process Flow

```dot
digraph ai_agent_dev {
    "确认需求" [shape=box];
    "确定涉及哪些层" [shape=box];
    "检查硬编码/字符串" [shape=diamond];
    "替换为枚举/常量/配置" [shape=box];
    "从底层往上实现" [shape=box];
    "按层实现(Memory/LLM/Domain/Controller)" [shape=box];
    "编译验证" [shape=box];
    "编译通过？" [shape=diamond];
    "完成" [shape=doublecircle];

    "确认需求" -> "确定涉及哪些层";
    "确定涉及哪些层" -> "检查硬编码/字符串";
    "检查硬编码/字符串" -> "替换为枚举/常量/配置" [label="发现硬编码"];
    "检查硬编码/字符串" -> "从底层往上实现" [label="无硬编码"];
    "替换为枚举/常量/配置" -> "从底层往上实现";
    "从底层往上实现" -> "按层实现(Memory/LLM/Domain/Controller)";
    "按层实现(Memory/LLM/Domain/Controller)" -> "编译验证";
    "编译验证" -> "编译通过？";
    "编译通过？" -> "编译验证" [label="失败，修复"];
    "编译通过？" -> "完成" [label="成功"];
}
```

---

## 一、5 层架构规则（铁律）

### 1.1 分层结构

```
Controller 层  →  接收请求，参数校验，调用 Domain 层，返回统一响应
Domain 层      →  业务编排/调度，协调多个子服务完成业务流程
LLM 层         →  AI 模型调用、聊天模式策略、工具调用、提供商抽象
Memory 层      →  对话记忆管理、向量存储、文档解析
Infra 层       →  AOP 切面、全局异常、配置类（横切关注点，被所有层引用）
```

### 1.2 依赖规则（单向，严禁反向）

```
Controller → Domain → LLM → Memory
                         ↓
                       Infra（被所有层引用）
```

**严禁**：
- Controller 直接调用 LLM 或 Memory 层
- LLM 层调用 Domain 层
- Memory 层调用 LLM 层
- 任何层直接 new 对象（必须用 IoC 容器管理）

### 1.3 各层文件归属

| 层级 | 包路径 | 允许的类 |
|------|--------|---------|
| Controller | `com.aiagent.controller` | `*Controller.java` |
| Domain | `com.aiagent.domain.{模块}` | `*Service.java`, `ChatMode`, `MessageRole` |
| LLM | `com.aiagent.llm.{子模块}` | `LlmProvider`, `LlmChatService`, `*ChatMode`, `ToolService` |
| Memory | `com.aiagent.memory.{子模块}` | `ChatMemoryManager`, `VectorStoreService`, `DocumentParserService` |
| Infra | `com.aiagent.infra.{子模块}` | `*Aspect`, `*Exception`, `*Config`, `*Properties` |
| 辅助 | `com.aiagent.dto` / `entity` / `mapper` | DTO、实体、Mapper |

---

## 二、代码风格规范

### 2.1 注释风格（小白讲解模式）

**(1) 类级注释 — 固定三段式**

```java
/**
 * 类名称（中文职责描述）
 *
 * 小白讲解：
 * 用生活化比喻解释这个类"做什么"、"为什么这样设计"
 * 常用比喻：调度中心、门卫、插座标准、工人池、等菜上桌
 *
 * 设计模式：
 * 说明使用了什么设计模式，为什么用
 */
```

**(2) 方法级注释 — Javadoc + 小白讲解**

```java
/**
 * 方法功能简述
 *
 * 小白讲解：
 * 用通俗语言解释这个方法的工作原理
 *
 * @param xxx 参数说明
 * @return 返回值说明
 */
```

**(3) 行内注释 — 步骤标注**

```java
// ============ 步骤1：确保会话存在 ============
// ============ 步骤2：保存用户消息 ============
```

**(4) 字段注释 — 单行 Javadoc**

```java
/** LLM 提供商（不绑定具体厂商，由配置决定用 Ollama 还是 OpenAI） */
private final LlmProvider llmProvider;
```

### 2.2 命名规范

| 类型 | 规范 | 示例 |
|------|------|------|
| 类名 | 大驼峰，名词 | `ChatService`, `LlmProvider` |
| 方法名 | 小驼峰，动词开头 | `chat()`, `streamChat()`, `prepareMessages()` |
| 变量名 | 小驼峰 | `tokenConsumer`, `fullAnswer` |
| 常量 | 全大写下划线 | `MAX_RETRY_COUNT`, `MATH_PATTERN` |
| 接口 | 名词/形容词，不加 I 前缀 | `LlmProvider`, `VectorStoreStrategy` |
| 实现类 | 接口名 + 具体类型 | `OllamaLlmProvider`, `InMemoryVectorStoreStrategy` |
| DTO | 名词 + Request/Response/Result | `ChatRequest`, `ChatResponse` |
| 配置类 | 名词 + Config/Properties | `AiProperties`, `ExecutorConfig` |
| 枚举 | 大驼峰，枚举值全大写 | `ChatMode.TOOLS`, `ChatMode.RAG` |
| 常量类 | 名词 + Role/Constants | `MessageRole`, `ErrorCode` |

### 2.3 依赖注入方式

**全部使用构造器注入**，不使用 `@Autowired`：

```java
@RequiredArgsConstructor  // Lombok 自动生成构造器
public class ChatService {
    private final SessionService sessionService;   // final = 必须注入
    private final MessageService messageService;
    private final LlmChatService llmChatService;
}
```

### 2.4 日志规范

**(1) Emoji 日志标记（必须使用）**

| Emoji | 含义 | 使用场景 |
|-------|------|----------|
| 💬 | 聊天 | 收到用户消息、同步对话 |
| 🌊 | 流式 | SSE 流式请求/响应 |
| 💡 | AI 回答 | AI 生成完成 |
| 🤖 | LLM 调用 | AOP 切面记录 LLM 调用 |
| ✅ | 成功 | 操作完成 |
| ❌ | 失败 | AI 生成失败 |
| ⏰ | 超时 | 连接超时 |
| 🔌 | 断开 | 连接出错/断开 |
| 🏁 | 关闭 | 连接正常关闭 |
| 🔧 | 初始化 | Bean 初始化 |
| 🛑 | 停机 | 优雅停机 |
| ⚠️ | 警告 | 限流、超时等 |
| 📤 | 上传 | 文件上传 |
| 📥 | 下载/入库 | 文档处理 |
| 🔍 | 搜索 | 向量检索 |
| 🗑️ | 删除 | 数据清理 |

**(2) 日志格式**

```java
log.info("💬 [会话 {}] 用户: {}", sessionId, userMessage);
log.info("💡 [会话 {}] [{}] 流式生成完成，共 {} 字符", sessionId, mode.getLabel(), length);
log.error("❌ [会话 {}] [{}] 流式生成失败: {}", sessionId, mode.getLabel(), e.getMessage(), e);
```

格式：`Emoji [上下文标识] 具体消息`

**(3) 日志分级存储**

| 文件 | 内容 | 保留天数 |
|------|------|---------|
| `ai-agent.log` | 全量日志 | 30 天 |
| `ai-agent-error.log` | 仅 ERROR | 60 天 |
| `ai-agent-llm.log` | LLM 调用 | 30 天 |

---

## 三、类型安全规范（重要变更）

### 3.1 ChatMode 枚举替代字符串

**位置**：`com.aiagent.domain.chat.ChatMode`

```java
// ❌ 禁止：硬编码字符串
if ("tools".equals(mode)) { ... }
switch (mode) { case "rag": ... }

// ✅ 正确：使用枚举
if (mode == ChatMode.TOOLS) { ... }
return switch (mode) {
    case TOOLS -> aiChatService.chatWithTools(sessionId, message);
    case RAG   -> aiChatService.chatWithRag(sessionId, message);
    case PLAIN -> aiChatService.chat(sessionId, message);
};
```

**枚举定义**：

| 枚举值 | label | 对应策略 |
|--------|-------|---------|
| `PLAIN` | 纯对话 | `PlainChatMode` |
| `RAG` | 知识库 | `RagChatMode` |
| `TOOLS` | 工具 | `ToolsChatMode` |

**模式判断**：使用 `ChatMode.fromRequest(useTools, useKnowledge)` 一行搞定，不写 if-else。

### 3.2 MessageRole 常量替代字符串

**位置**：`com.aiagent.domain.message.MessageRole`

```java
// ❌ 禁止：硬编码角色字符串
messageService.save(sessionId, "user", content);
messageService.save(sessionId, "assistant", content);

// ✅ 正确：使用常量
messageService.save(sessionId, MessageRole.USER, content);
messageService.save(sessionId, MessageRole.ASSISTANT, content);
```

**常量定义**：

| 常量 | 值 | 用途 |
|------|----|------|
| `MessageRole.USER` | "user" | 用户消息 |
| `MessageRole.ASSISTANT` | "assistant" | AI 回复 |
| `MessageRole.SYSTEM` | "system" | 系统消息 |

### 3.3 配置外部化（禁止硬编码）

**原则**：所有可变参数从 `application.yml` 读取，通过 `AiProperties` 注入使用。

| 配置项 | yml 路径 | AiProperties 字段 | 旧方式（禁止） |
|--------|----------|-------------------|---------------|
| 默认模型 | `ai.default-model` | `aiProperties.getDefaultModel()` | 硬编码 `"qwen2.5"` |
| 模型列表 | `ai.models` | `aiProperties.getModels()` | 硬编码 `List.of("qwen2.5", "llama3")` |
| 切分大小 | `ai.knowledge.chunk-size` | `config.getChunkSize()` | 硬编码 `500` |
| 切分重叠 | `ai.knowledge.chunk-overlap` | `config.getChunkOverlap()` | 硬编码 `50` |
| 最低相似度 | `ai.knowledge.min-score` | `config.getMinScore()` | 硬编码 `0.5` |

**配置读取方式**：

```java
// VectorStoreStrategy 的 default 方法通过 getKnowledgeConfig() 读取
AiProperties.Knowledge config = getKnowledgeConfig();
List<TextSegment> segments = splitDocument(document, config.getChunkSize(), config.getChunkOverlap());
```

---

## 四、设计模式使用规范

### 4.1 策略模式（Strategy Pattern）

**使用场景**：同一接口有多种实现，运行时根据配置或参数选择

| 策略接口 | 实现类 | 切换方式 |
|----------|--------|----------|
| `LlmProvider` | `OllamaLlmProvider`, `OpenAiLlmProvider` | `ai.provider` 配置 |
| `VectorStoreStrategy` | `InMemoryVectorStoreStrategy`, `QdrantVectorStoreStrategy` | `ai.vector-store.type` 配置 |
| `ChatModeStrategy` | `PlainChatMode`, `RagChatMode`, `ToolsChatMode` | `ChatMode` 枚举 |

**新增策略的步骤**：

1. 在对应包下新建实现类，实现策略接口
2. 加 `@Component` + `@RequiredArgsConstructor`
3. 如果是配置切换型，加 `@ConditionalOnProperty`
4. 业务代码只依赖接口，不依赖实现类

### 4.2 模板方法模式（Template Method Pattern）

**使用场景**：多个方法有相同的流程骨架，只有个别步骤不同

**实现要点**：
- 公共流程写在模板方法中，变化的部分用参数控制
- 不用继承，用参数化方式实现（更灵活）
- `VectorStoreStrategy` 的 default 方法就是模板方法的体现

### 4.3 门面模式（Facade Pattern）

**使用场景**：简化复杂子系统的调用接口

**实现要点**：
- 门面类不包含业务逻辑，只做转发
- 对外 API 保持稳定，内部实现可以自由重构
- `VectorStoreService` 就是门面，转发给 `VectorStoreStrategy`

### 4.4 "告诉不要问"原则（Tell, Don't Ask）

**使用场景**：数据和行为应该放在一起，不要从对象中取数据再在外部做判断

**典型应用**：

```java
// ❌ 禁止：在外部判断提供商来获取超时时间
if ("ollama".equals(provider.getProviderName())) {
    timeout = ollamaConfig.getTimeout();
} else if ("openai".equals(provider.getProviderName())) {
    timeout = openaiConfig.getTimeout();
}

// ✅ 正确：让 Provider 自己提供超时时间
int timeout = llmProvider.getTimeout();
```

**LlmProvider 接口新增 `getTimeout()`**：每个提供商最清楚自己的超时配置。

### 4.5 AOP 面向切面编程

**使用场景**：横切关注点（日志、限流、异常兜底）

**新增 AOP 注解的步骤**：
1. 在 `infra.aop` 包下新建注解（如 `@XxxCall`）
2. 新建切面类（如 `XxxCallAspect`），加 `@Aspect` + `@Component`
3. 在需要拦截的方法上加注解

**现有 AOP**：
- `@LlmCall` — LLM 调用拦截（限流5并发、日志、异常兜底）
- 在 `LlmChatService.doChat()/doStreamChat()` 和 `VectorStoreService.searchRelevant()` 上使用

---

## 五、代码质量规范

### 5.1 方法长度规范

**单个方法不超过 40 行**。超过时必须拆分，拆分原则：

1. **按职责拆分**：一个方法只做一件事
2. **按步骤拆分**：长方法中的每个"步骤"提取为独立方法
3. **提取辅助方法**：重复代码提取为私有方法
4. **方法命名**：动词开头，清楚表达做什么

**已拆分的方法示例**：

- `ChatController.streamChat()` → 6个方法
- `KnowledgeService.uploadAndProcess()` → 5个方法
- `LlmChatService.doStreamChat()` → 3个方法

### 5.2 统一 null 检查

**使用 `requireInitialized()` 统一 null 检查**，消除重复的 if-null 判断：

```java
// ❌ 禁止：每个 getter 重复 null 检查
@Override
public ChatModel getChatModel() {
    if (chatModel == null) {
        throw new IllegalStateException("Ollama ChatModel 未初始化");
    }
    return chatModel;
}

// ✅ 正确：提取统一检查方法
@Override
public ChatModel getChatModel() {
    return requireInitialized(chatModel, "ChatModel");
}

private <T> T requireInitialized(T model, String modelName) {
    if (model == null) {
        throw new IllegalStateException(
            String.format("Ollama %s 未初始化，请检查 Ollama 服务是否启动", modelName));
    }
    return model;
}
```

### 5.3 正则预编译

**正则表达式必须预编译为 `static final Pattern`**，避免每次调用都重新编译：

```java
// ❌ 禁止：每次调用都编译正则
if (message.matches("(\\d+)\\s*([+\\-*/])\\s*(\\d+)")) { ... }

// ✅ 正确：预编译为 static final
private static final Pattern MATH_PATTERN = Pattern.compile(
    "(\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(\\d+(?:\\.\\d+)?)"
);
if (MATH_PATTERN.matcher(message).find()) { ... }
```

### 5.4 switch 表达式替代 if-else 链

**使用 Java 17+ switch 表达式**，更紧凑、编译器可穷举检查：

```java
// ❌ 禁止：if-else 链
if ("pdf".equals(ext)) {
    parser = new ApachePdfBoxDocumentParser();
} else if ("docx".equals(ext)) {
    parser = new ApachePoiDocumentParser();
} else {
    parser = new TextDocumentParser();
}

// ✅ 正确：switch 表达式
DocumentParser parser = switch (extension) {
    case "pdf"  -> new ApachePdfBoxDocumentParser();
    case "docx" -> new ApachePoiDocumentParser();
    case "txt", "md", "markdown" -> new TextDocumentParser();
    default -> {
        log.warn("⚠️ 未知文件类型，按纯文本处理: {}", extension);
        yield new TextDocumentParser();
    }
};
```

### 5.5 JSON 解析用 Jackson

**使用 Jackson ObjectMapper 解析 JSON**，禁止手动字符串 indexOf/substring：

```java
// ❌ 禁止：手动字符串解析 JSON
int idx = json.indexOf("\"points_count\":");
String count = json.substring(idx + 15, json.indexOf(",", idx));

// ✅ 正确：Jackson 解析
private static final ObjectMapper objectMapper = new ObjectMapper();
JsonNode root = objectMapper.readTree(response.body());
return root.path("result").path("points_count").asInt(-1);
```

### 5.6 anyContains() 替代多个 ||

**关键词匹配用 `anyContains()` 方法**，更简洁：

```java
// ❌ 禁止：多个 || 连接
if (msg.contains("几点") || msg.contains("时间") || msg.contains("日期")) { ... }

// ✅ 正确：anyContains
if (anyContains(msg, "几点", "时间", "日期")) { ... }

private boolean anyContains(String text, String... keywords) {
    return Arrays.stream(keywords).anyMatch(text::contains);
}
```

### 5.7 Optional 链式调用替代多层 if-null

**使用 Optional 链式调用**，避免多层嵌套的 if-null 判断：

```java
// ❌ 禁止：多层 if-null 嵌套
if (match.embedded() != null) {
    String text = match.embedded().text();
    if (text != null) { ... }
}

// ✅ 正确：Optional 链式调用
return matches.stream()
    .filter(match -> match.embedded() != null)
    .map(match -> new SearchResult(
        Optional.ofNullable(match.embedded().text()).orElse(""),
        Optional.ofNullable(match.embedded().metadata().getString("fileName"))
               .orElse("未知文档"),
        match.score()))
    .collect(Collectors.toList());
```

### 5.8 Map.of()/List.of() 替代 new HashMap/new ArrayList

**不可变集合用 `Map.of()` / `List.of()`**，更简洁安全：

```java
// ❌ 禁止：手动创建再填充
Map<String, String> map = new HashMap<>();
map.put("name", "gemma4");
map.put("description", "推荐模型");

// ✅ 正确：Map.of() 一行搞定
Map<String, String> map = Map.of("name", "gemma4", "description", "推荐模型");
```

**注意**：`Map.of()` / `List.of()` 创建的是不可变集合，需要修改时才用 `new HashMap<>()` / `new ArrayList<>()`。

---

## 六、异常处理规范

### 6.1 统一异常体系

- **BusinessException**：业务异常，消息安全可返回给前端
- **RuntimeException**：系统异常，由 GlobalExceptionHandler 兜底

### 6.2 SSE 请求异常特殊处理（关键！）

SSE 请求的异常**必须**返回 `SseEmitter` 格式（发送 error + end 事件），**不能**返回 JSON 格式的 HTTP 500。

判断方式：检查 `Accept` 请求头是否包含 `text/event-stream`。

```java
// 正确：SSE 请求返回 SseEmitter 格式
if (isSseRequest(request)) {
    sendSseError(emitter, "AI 生成失败，请稍后重试");
    sendSseEnd(emitter);
    return;
}
```

### 6.3 业务层异常处理

```java
try {
    answer = invokeAi(sessionId, request, mode, tokenConsumer, isStream);
} catch (Exception e) {
    String errorMessage = e instanceof BusinessException
            ? e.getMessage()
            : "AI 生成失败，请稍后重试";
    messageService.save(sessionId, MessageRole.ASSISTANT, errorMessage);
    throw e;
}
```

**原则**：BusinessException 直接透传，非业务异常统一替换为安全提示。

---

## 七、Bug 修复流程

### 7.1 日志排查优先

1. **查看错误日志**：先看 `logs/ai-agent-error.log`
2. **查看 LLM 日志**：看 `logs/ai-agent-llm.log`，确认 AI 调用是否正常
3. **查看全量日志**：看 `logs/ai-agent.log`，搜索关键词

### 7.2 按层排查

```
前端报错 → 浏览器控制台 + Network 面板
         → 确认请求/响应格式
         ↓
Controller → 参数校验、SSE 回调注册
           → 是否走了 GlobalExceptionHandler
           ↓
Domain → 业务编排逻辑
       → 会话创建、消息保存是否正常
       ↓
LLM → @LlmCall AOP 切面日志
    → 模型调用是否超时/限流
    → 策略选择是否正确
    ↓
Memory → 记忆管理、向量存储
       → 数据是否正确保存/检索
```

### 7.3 SSE 相关 Bug 排查清单

- [ ] 是否注册了 `onTimeout`/`onError`/`onCompletion` 回调
- [ ] 异常是否走了 SSE 格式返回（而不是 JSON HTTP 500）
- [ ] `sseStopped` 标志是否正确控制了生成停止
- [ ] 前端是否正确处理了 `content`/`end`/`error` 三种事件类型
- [ ] SSE 超时时间是否合理（当前从 `llmProvider.getTimeout()` 读取）

### 7.4 Bug 修复原则

1. **先定位，再修复**：通过日志和排查流程找到根因
2. **最小改动**：只修改导致 Bug 的代码，不做额外重构
3. **保持风格一致**：修复代码必须遵循本 Skill 的所有规范
4. **验证修复**：修复后必须 `mvn compile -q` 编译通过

---

## 八、新增功能开发流程

### 8.1 通用流程

```
1. 明确需求 → 确定涉及哪些层
2. 定义 DTO → com.aiagent.dto（如需要新请求/响应类）
3. 从底层往上实现 → Memory → LLM → Domain → Controller
4. 更新前端 → api → store → view
5. 编译验证 → mvn compile -q
6. 更新文档 → ARCHITECTURE.md / 开发手册.md（如需要）
```

### 8.2 新增聊天模式（示例）

```
1. llm/chatmode/ 下新建 XxxChatMode implements ChatModeStrategy
2. 加 @Component + @RequiredArgsConstructor
3. 实现 prepareMessages() 和 getModeName()
4. ChatMode 枚举新增对应值
5. ChatService.invokeAi() 的 switch 表达式新增分支
6. ChatController 新增接口（如需要）
7. 前端 api/store/view 同步更新
```

### 8.3 新增 LLM 提供商（示例）

```
1. llm/{厂商名}/ 下新建 XxxLlmProvider implements LlmProvider
2. 加 @ConditionalOnProperty(havingValue="xxx")
3. 实现 getChatModel()/getStreamingChatModel()/getEmbeddingModel()/getProviderName()/getTimeout()
4. 用 requireInitialized() 统一 null 检查
5. pom.xml 添加对应依赖（如 langchain4j-openai）
6. application.yml 添加厂商配置
7. AiProperties 添加对应配置类
```

### 8.4 新增向量存储（示例）

```
1. memory/vectorstore/ 下新建 XxxVectorStoreStrategy implements VectorStoreStrategy
2. 加 @ConditionalOnProperty(havingValue="xxx")
3. 实现最小差异方法：getLlmProvider()/getKnowledgeConfig()/storeEmbeddings()/searchEmbeddings()
4. 其他业务方法（addDocument/searchRelevant）由接口 default 方法提供
5. application.yml 添加配置
6. AiProperties 添加对应配置类
```

### 8.5 新增 AOP 注解（示例）

```
1. infra/aop/ 下新建 @XxxCall 注解
2. infra/aop/ 下新建 XxxCallAspect 切面
3. 在需要拦截的方法上加 @XxxCall
```

---

## 九、前端代码规范

### 9.1 技术栈

- Vue 3 + Composition API（`<script setup lang="ts">`）
- Pinia 状态管理（`defineStore` + setup 语法）
- TypeScript 类型安全
- Element Plus UI 组件库
- axios HTTP 请求 + fetch SSE 流式

### 9.2 Store 风格

```typescript
export const useChatStore = defineStore('chat', () => {
  // ============ 状态定义 ============
  const sessions = ref<Session[]>([])

  // ============ 计算属性 ============
  const hasCurrentSession = computed(() => ...)

  // ============ 方法 ============
  async function loadSessions() { ... }

  return { sessions, hasCurrentSession, loadSessions, ... }
})
```

### 9.3 代码分段

后端和前端统一使用 `// ============ 区域名 ============` 分段注释。

### 9.4 SSE 请求方式

**必须使用 `fetch + ReadableStream`**，不用 `EventSource`（避免自动重连导致消息重复）。

### 9.5 设计规范

- **Warm Editorial 设计系统**：琥珀色调主色，非蓝紫色
- **CSS 变量驱动**：所有颜色通过 CSS 变量定义
- **scoped 样式**：所有组件样式使用 `<style scoped>`

---

## 十、配置规范

### 10.1 配置项命名

```yaml
ai:
  provider: ollama                    # LLM 厂商切换
  default-model: gemma4               # 默认模型名（前端未传 modelName 时使用）
  models:                             # 可选模型列表（前端选择器展示用）
    - name: gemma4
      description: Google Gemma 4，多模态模型，推荐
    - name: qwen2.5
      description: 通义千问，中文效果好
  ollama:
    base-url: http://localhost:11434
    chat-model: gemma4
    embedding-model: nomic-embed-text
    timeout: 300                      # 超时秒数
    temperature: 0.7                  # 生成温度
  openai:
    api-key: ${OPENAI_API_KEY}        # 环境变量引用
    model: gpt-4
    timeout: 60                       # 超时秒数
  knowledge:
    storage-path: ./data/knowledge
    chunk-size: 500                   # 文档切分：每段最大字符数
    chunk-overlap: 50                 # 文档切分：相邻段重叠字符数
    max-results: 3                    # 检索返回的相关段落数
    min-score: 0.5                    # 搜索最低相似度阈值（0~1）
  vector-store:
    type: qdrant                      # memory 或 qdrant
    qdrant:
      host: localhost
      port: 6334                      # GRPC 端口
      collection-name: ai-agent-knowledge-base
      dimension: 1024                 # 向量维度（必须和 embedding-model 一致）
```

### 10.2 配置项与代码对应关系

| yml 配置 | AiProperties 字段 | 使用位置 |
|----------|-------------------|---------|
| `ai.default-model` | `defaultModel` | `SessionController` 创建会话时 |
| `ai.models` | `models` | `SessionController.getModels()` |
| `ai.knowledge.chunk-size` | `knowledge.chunkSize` | `VectorStoreStrategy.splitDocument()` |
| `ai.knowledge.chunk-overlap` | `knowledge.chunkOverlap` | `VectorStoreStrategy.splitDocument()` |
| `ai.knowledge.min-score` | `knowledge.minScore` | `VectorStoreStrategy.searchRelevant()` |
| `ai.ollama.timeout` | `ollama.timeout` | `OllamaLlmProvider.getTimeout()` |
| `ai.openai.timeout` | `openai.timeout` | `OpenAiLlmProvider.getTimeout()` |

### 10.3 敏感信息管理

- **禁止**在代码或配置文件中硬编码密码、API Key
- 使用 `${ENV_VAR}` 引用环境变量
- `.env` 文件加入 `.gitignore`

---

## 十一、编译验证

每次修改后必须执行：

```bash
cd backend && mvn compile -q
```

编译通过才能认为修改完成。

---

## 十二、快速索引

| 你想做什么 | 去哪里改 | 参考哪个类 |
|-----------|---------|-----------|
| 新增 API 接口 | `controller/` | `ChatController` |
| 新增业务逻辑 | `domain/{模块}/` | `ChatService` |
| 新增聊天模式 | `llm/chatmode/` + `domain/chat/ChatMode` | `RagChatMode` |
| 切换 LLM 厂商 | `llm/{厂商}/` + 配置 | `OllamaLlmProvider` |
| 新增工具 | `llm/tool/` | `ToolService` |
| 新增向量存储 | `memory/vectorstore/` | `QdrantVectorStoreStrategy` |
| 新增 AOP 拦截 | `infra/aop/` | `LlmCallAspect` |
| 修改异常处理 | `infra/exception/` | `GlobalExceptionHandler` |
| 修改配置 | `infra/config/` + `application.yml` | `AiProperties` |
| 修改聊天模式判断 | `domain/chat/ChatMode` | `ChatMode.fromRequest()` |
| 修改消息角色 | `domain/message/MessageRole` | `MessageRole.USER/ASSISTANT` |
| 修改向量参数 | `application.yml` → `ai.knowledge.*` | `AiProperties.Knowledge` |
| 修改模型列表 | `application.yml` → `ai.models` | `AiProperties.ModelOption` |
| 修改前端 API | `frontend/src/api/index.ts` | - |
| 修改前端状态 | `frontend/src/store/chat.ts` | - |
| 修改前端页面 | `frontend/src/views/` | `ChatView.vue` |
