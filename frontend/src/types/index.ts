/**
 * TypeScript 类型定义
 * 小白讲解：类型定义就像"数据说明书"，告诉 TypeScript 每个数据长什么样
 */

/**
 * 统一响应格式（后端返回的格式）
 */
export interface ApiResponse<T = any> {
  code: number
  message: string
  data: T
}

/**
 * 会话信息
 */
export interface Session {
  id: number
  title: string
  modelName: string
  useKnowledge: number
  useTools: number
  createdAt: string
  updatedAt: string
  messageCount?: number
}

/**
 * 聊天消息
 */
export interface Message {
  id: number
  sessionId: number
  role: 'user' | 'assistant' | 'system'
  content: string
  tokenCount?: number
  createdAt: string
}

/**
 * 聊天请求
 */
export interface ChatRequest {
  sessionId?: number
  message: string
  modelName?: string
  useKnowledge?: boolean
  useTools?: boolean
}

/**
 * 聊天响应（SSE 流式数据）
 */
export interface ChatStreamResponse {
  type: 'start' | 'content' | 'end' | 'error'
  content: string
  sessionId?: number
  messageId?: number
}

/**
 * 知识库文档
 */
export interface KnowledgeDoc {
  id: number
  fileName: string
  fileType: string
  filePath: string
  fileSize: number
  chunkCount: number
  status: 'processing' | 'ready'
  createdAt: string
}

/**
 * Element Plus UploadFile 类型（简化版）
 * 小白讲解：这是 Element Plus 上传组件用到的文件类型
 */
export interface UploadFile {
  name: string
  size: number
  status?: string
  raw?: File
  uid: number
}
