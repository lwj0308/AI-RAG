---
name: "backend-dev"
description: "专注于构建稳健的后端服务，涵盖分层架构、API 设计、数据访问和错误处理。当用户需要实现后端 API、设计数据模型、添加业务逻辑、处理事务、配置缓存、解决后端 Bug 时调用。不负责前端实现（用 frontend-dev）和 UI 设计（用 frontend-design）。"
---

# 后端开发

## 触发时机

**应该调用：**
- 实现新的 API 端点
- 设计数据模型和数据库表
- 编写业务逻辑和服务层代码
- 配置事务、缓存、安全
- 解决后端 Bug（N+1、超时、异常等）
- 重构后端架构

**不应调用：**
- 前端页面开发 → 用 frontend-dev
- 编写测试 → 用 test-engineer
- 代码审查 → 用 code-review
- 数据分析/运营 → 用 business-ops

## 能力边界

**能做：**
- 分层架构设计与实现
- RESTful API 设计
- 数据模型与 ORM 配置
- 业务逻辑编排
- 事务与缓存管理
- 全局异常处理
- 安全配置（认证、授权、限流）

**不能做：**
- 前端 UI 实现
- 视觉设计
- 自动化测试编写
- 部署与运维配置
- 数据分析与报表

## 相关技能协作

- **frontend-dev**: 后端 API 实现后，由 frontend-dev 对接前端调用
- **test-engineer**: 后端功能实现后，由 test-engineer 编写单元测试和集成测试
- **code-review**: 代码完成后，由 code-review 进行架构和安全审查
- **ai-agent-dev**: 如果是 AI Agent 项目，必须同时遵循 ai-agent-dev 的5层架构规范

<HARD-GATE>
Three violations that MUST be caught and fixed before any backend code is considered complete:

1. **No business logic in Controller** — Controller 只做参数接收、校验和响应封装，业务逻辑必须下沉到 Service 层。如果 Controller 里有 if/for 处理业务数据，就是分层违规。
2. **All input must be validated** — 任何来自前端的参数都必须校验（类型、长度、格式、范围），未校验的输入禁止进入 Service 层。
3. **No sensitive data in response or logs** — 密码、密钥、Token、身份证号等敏感信息禁止出现在 API 响应体和日志中。密码必须哈希存储，PII 必须脱敏。
</HARD-GATE>

## 开发流程

```dot
digraph backend_dev {
    "理解需求" [shape=box];
    "设计数据模型" [shape=box];
    "自底向上实现" [shape=box];
    "添加校验与错误处理" [shape=box];
    "HARD-GATE 检查" [shape=diamond];
    "编写测试" [shape=box];
    "最终审查" [shape=doublecircle];

    "理解需求" -> "设计数据模型";
    "设计数据模型" -> "自底向上实现";
    "自底向上实现" -> "添加校验与错误处理";
    "添加校验与错误处理" -> "HARD-GATE 检查";
    "HARD-GATE 检查" -> "自底向上实现" [label="发现违规"];
    "HARD-GATE 检查" -> "编写测试" [label="全部通过"];
    "编写测试" -> "最终审查";
}
```

## 检查清单

实现任何后端功能时，按顺序逐项完成：

1. **明确需求** — 搞清业务目标、验收标准、读写模式和性能预期
2. **设计数据模型** — 定义实体、字段约束、索引、关系；每张表必须有 `created_at` / `updated_at`
3. **自底向上实现** — Repository → Service → Controller，从内到外构建
4. **添加校验与错误处理** — 入口校验参数，Service 抛业务异常，全局异常处理器统一兜底
5. **HARD-GATE 检查** — 确认无分层违规、无未校验输入、无敏感数据泄露
6. **编写测试** — Service 单元测试 + API 集成测试，覆盖正常和异常路径
7. **最终审查** — N+1 查询、缺失校验、事务边界、缓存一致性

## 核心原则

### 分层架构

严格分层，每层只做一件事：

| 层 | 职责 | 核心规则 |
|---|---|---|
| **Controller/Handler** | 接收请求、校验输入、返回响应 | 无业务逻辑，委托给 Service |
| **Service/UseCase** | 编排业务逻辑、管理事务 | 不感知 HTTP，抛领域异常 |
| **Repository/DAO** | 数据访问与持久化查询 | 无业务逻辑，返回领域实体 |

**数据流：** 请求 → Controller（校验）→ Service（逻辑）→ Repository（持久化）→ 响应

使用 DTO 接收输入、VO 返回输出 — 永远不要直接暴露实体到 API。

### API 设计

遵循 REST 规范：

| 操作 | 方法 | 路径 | 说明 |
|---|---|---|---|
| 列表 | GET | `/api/users` | 支持分页和筛选 |
| 详情 | GET | `/api/users/{id}` | 不存在返回 404 |
| 创建 | POST | `/api/users` | 返回 201 |
| 更新 | PUT | `/api/users/{id}` | 全量更新；部分更新用 PATCH |
| 删除 | DELETE | `/api/users/{id}` | 返回 204 |

**统一响应信封：**

```json
{ "code": 200, "message": "success", "data": { ... } }
```

**分页响应：**

```json
{ "code": 200, "data": { "records": [...], "total": 142, "page": 1, "size": 10 } }
```

**输入校验** — 在边界处校验：
- Spring Boot: `@Valid` + `@NotBlank` / `@Size` / `@Email`
- Express: `joi` / `zod` 中间件
- FastAPI: Pydantic 模型（内置）
- Go: struct tags + validator 库

### 数据访问

- 用 ORM 或查询构建器做标准 CRUD，避免裸 SQL
- **必须分页** — 列表查询永远不要全量加载
- **按需选列** — 大表避免 `SELECT *`
- **预加载关联** — 消除 N+1：用 JOIN 或批量查询替代循环内单条查询
- **加索引** — WHERE、JOIN、ORDER BY 涉及的列
- **连接池** — 配置合理的最小/最大池大小

### 错误处理

| 类别 | 示例 | HTTP 状态码 | 处理方式 |
|---|---|---|---|
| **业务异常** | "用户名已存在"、"余额不足" | 400, 409, 422 | 抛领域异常，全局处理器捕获 |
| **系统异常** | 数据库宕机、空指针、超时 | 500 | 记录完整堆栈，返回通用消息 |

**全局异常处理器：** 业务异常 → 结构化错误响应；校验异常 → 400 + 字段级错误；未知异常 → 500 + 通用消息（生产环境禁止暴露堆栈）。

### 事务管理

- 多步写操作必须包裹在事务中
- 事务回滚覆盖所有异常，不仅是 unchecked 异常
- 保持事务短小 — 先校验和计算，再开启事务

```
正确：先校验，再开事务
  validateInput(data)
  beginTransaction()
    createOrder(data)
    deductInventory(itemId)
  commit()

错误：事务中包含慢 I/O
  beginTransaction()
    validateInput(data)          # 浪费事务时间
    callExternalPaymentGateway() # 慢网络调用在事务中！
    saveOrder(data)
  commit()
```

### 安全

1. **输入校验** — 永远不信任客户端数据
2. **SQL 注入防护** — 参数化查询或 ORM 方法，禁止拼接用户输入
3. **认证** — JWT / Session / OAuth 验证身份
4. **授权** — Service 或 Controller 层检查权限
5. **敏感数据** — 密码用 bcrypt/argon2 哈希；PII 静态加密；禁止日志和响应中泄露
6. **限流** — 保护公开端点免受滥用

### 缓存

| 策略 | 适用场景 | 失效方式 |
|---|---|---|
| **Cache-aside** | 读多写少 | 写入时失效 |
| **Write-through** | 强一致性要求 | 每次写入同步更新缓存 |
| **TTL** | 可容忍短暂过期 | 超时自动过期 |

**规则：** 缓存在 Service 层；必须设 TTL；写入时必须失效缓存；缓存是性能优化，不是数据源。

### 日志

| 级别 | 场景 | 示例 |
|---|---|---|
| ERROR | 需要关注的意外故障 | 数据库连接丢失、未捕获异常 |
| WARN | 可恢复的问题或业务违规 | "用户不存在"、"密码错误" |
| INFO | 重要业务事件 | "订单创建"、"用户注册" |
| DEBUG | 开发诊断信息 | 查询参数、方法入口/出口 |

**规则：** 结构化日志（含请求 ID、用户 ID）；禁止记录密码/Token/PII；跨服务用关联 ID 追踪；热循环中不打日志。

## 常见反模式

| 反模式 | 问题 | 正确做法 |
|---|---|---|
| **Controller 写业务逻辑** | 分层混乱，无法复用和测试 | 业务逻辑全部在 Service 层，Controller 只做路由和校验 |
| **直接暴露 Entity 到 API** | 内部结构泄露，字段增删影响前端 | 用 DTO 接收输入、VO 返回输出 |
| **N+1 查询** | 循环内逐条查询，性能灾难 | 用 JOIN 或批量查询一次加载 |
| **事务中调外部服务** | 慢 I/O 持有事务连接，拖垮数据库 | 先完成外部调用，再开事务做本地写入 |
| **裸 SQL 拼接用户输入** | SQL 注入风险 | 参数化查询或 ORM 方法 |
| **日志记录敏感数据** | 安全合规违规 | 脱敏处理或直接不记录 |
| **无限缓存 / 无 TTL** | 数据陈旧，内存泄漏 | 必须设 TTL，写入时主动失效 |
| **全量查询不分页** | 数据量大时 OOM | 列表接口必须分页 |
| **吞掉异常不处理** | 问题被隐藏，排查困难 | 至少记录日志，业务异常向上抛出 |
| **Service 层感知 HTTP** | 层级耦合，无法复用 | Service 不依赖 HTTP 对象（Request/Response） |
