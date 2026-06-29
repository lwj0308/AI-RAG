import axios from 'axios'
import { ElMessage } from 'element-plus'
import type { Session, Message, KnowledgeDoc, ChatStreamResponse } from '@/types'

/**
 * API 请求封装
 * 小白讲解：把所有后端接口集中在这里管理
 * 方便维护，也方便后续扩展（比如加登录验证等）
 *
 * 重要：后端所有接口返回格式统一为 { code, message, data }
 * 响应拦截器会自动解包，API 方法直接返回 data 部分
 */

const request = axios.create({
  baseURL: '/api',
  timeout: 60000
})

/**
 * 响应拦截器 - 自动解包后端的统一响应格式
 * 小白讲解：
 * 后端返回 { code: 200, message: "success", data: {...} }
 * 拦截器把 data 部分提取出来，这样调用方直接拿到业务数据
 * 比如 api.getSessions() 直接返回 Session[] 数组，而不是包了一层的 ApiResponse
 */
request.interceptors.response.use(
  (response) => {
    const res = response.data

    // 如果后端返回的不是标准 ApiResponse 格式，直接返回
    if (res.code === undefined) {
      return res
    }

    // code=200 表示成功，返回 data 部分
    if (res.code === 200) {
      return res.data
    }

    // 其他 code 表示业务错误，弹出提示并拒绝 Promise
    const errorMsg = res.message || '请求失败'
    ElMessage.error(errorMsg)
    return Promise.reject(new Error(errorMsg))
  },
  (error) => {
    // HTTP 级别的错误（网络断开、404、500 等）
    const msg = error.response?.data?.message || error.message || '网络错误'
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

// ============ 泛型辅助函数 ============

/**
 * 类型安全的 GET 请求
 * 小白讲解：用泛型 <T> 告诉 TypeScript 返回值是什么类型
 * 这样调用方就能获得完整的类型提示，不再需要 as any
 */
function apiGet<T>(url: string): Promise<T> {
  return request.get(url) as unknown as Promise<T>
}

/**
 * 类型安全的 POST 请求
 */
function apiPost<T>(url: string, data?: any): Promise<T> {
  return request.post(url, data) as unknown as Promise<T>
}

/**
 * 类型安全的 DELETE 请求
 */
function apiDelete<T>(url: string): Promise<T> {
  return request.delete(url) as unknown as Promise<T>
}

// ============ 会话相关接口 ============

/**
 * 获取会话列表
 * 返回值：Session[] 数组（拦截器已自动解包）
 */
export function getSessions(): Promise<Session[]> {
  return apiGet<Session[]>('/sessions')
}

/**
 * 创建新会话
 * 返回值：Session 对象（拦截器已自动解包）
 */
export function createSession(data: {
  title: string
  modelName?: string
  useKnowledge?: number
  useTools?: number
}): Promise<Session> {
  return apiPost<Session>('/sessions', data)
}

/**
 * 删除会话
 */
export function deleteSession(id: number): Promise<void> {
  return apiDelete<void>(`/sessions/${id}`)
}

/**
 * 获取会话消息列表
 * 返回值：Message[] 数组（拦截器已自动解包）
 */
export function getSessionMessages(sessionId: number): Promise<Message[]> {
  return apiGet<Message[]>(`/sessions/${sessionId}/messages`)
}

// ============ 聊天相关接口 ============

/**
 * 发送聊天消息（SSE 流式）
 * 小白讲解：
 * SSE 是一种"服务器推送"技术，服务器一边生成内容一边发送给你
 *
 * 重要：使用 fetch + ReadableStream 读取 SSE，而不是 EventSource
 * 因为 EventSource 在连接关闭后会自动重连，导致消息重复发送
 * fetch 不会自动重连，更适合"一次性请求-流式响应"的场景
 *
 * 返回值：一个 AbortController，调用 .abort() 可以中断连接（停止生成）
 *
 * @param timeoutMs 超时时间（毫秒），默认 120 秒。
 *                  如果超过这个时间没有任何数据收到，就自动中断请求。
 *                  这样可以防止网络断开或后端卡死时，前端永远卡在"生成中"状态。
 */
export function sendChatMessage(
  req: { sessionId?: number; message: string; modelName?: string; useKnowledge?: boolean; useTools?: boolean },
  onMessage: (data: ChatStreamResponse) => void,
  onError: (error: Error) => void,
  onComplete: () => void,
  timeoutMs: number = 300000
): AbortController {
  const controller = new AbortController()

  /**
   * 超时控制：用标志位区分"超时中断"和"用户主动停止"
   * 小白讲解：
   * - 用户点击"停止生成"按钮 → 调用 controller.abort() → 这是用户主动的，不需要报错
   * - 超时自动中断 → 也调用 controller.abort() → 这需要告诉用户"超时了"
   * 所以用 abortedByTimeout 标志位来区分这两种情况
   */
  let abortedByTimeout = false
  let timeoutId = setTimeout(() => {
    abortedByTimeout = true
    controller.abort()
  }, timeoutMs)

  // 使用 fetch 读取 SSE 流，不会自动重连
  fetch('/api/chat/stream', {
    method: 'POST',
    signal: controller.signal,
    headers: {
      'Content-Type': 'application/json',
      'Accept': 'text/event-stream'
    },
    body: JSON.stringify({
      sessionId: req.sessionId,
      message: req.message,
      modelName: req.modelName,
      useKnowledge: req.useKnowledge ?? true,
      useTools: req.useTools ?? false
    })
  })
    .then(async (response) => {
      if (!response.ok) {
        clearTimeout(timeoutId)
        onError(new Error(`HTTP ${response.status}`))
        return
      }

      const reader = response.body?.getReader()
      if (!reader) {
        clearTimeout(timeoutId)
        onError(new Error('无法读取响应流'))
        return
      }

      const decoder = new TextDecoder()
      let buffer = ''

      while (true) {
        const { done, value } = await reader.read()
        if (done) break

        // 收到数据后重置超时计时器
        // 小白讲解：只要服务器还在发数据，就说明没超时，重新开始计时
        clearTimeout(timeoutId)
        timeoutId = setTimeout(() => {
          abortedByTimeout = true
          controller.abort()
        }, timeoutMs)

        // 解码数据块
        buffer += decoder.decode(value, { stream: true })

        // SSE 数据格式：以 \n\n 分隔事件，每事件包含 data: 行
        const events = buffer.split('\n\n')
        // 最后一段可能不完整，保留在 buffer 中
        buffer = events.pop() || ''

        for (const event of events) {
          // 解析事件中的 data 行
          const dataLines = event
            .split('\n')
            .filter(line => line.startsWith('data:'))
            .map(line => line.substring(5).trim())

          for (const dataStr of dataLines) {
            if (dataStr) {
              try {
                const parsed = JSON.parse(dataStr)
                onMessage(parsed)
              } catch {
                // 非 JSON 数据，忽略
              }
            }
          }
        }
      }

      // Process any remaining data in buffer
      if (buffer.trim()) {
        const dataLines = buffer.split('\n')
          .filter(line => line.startsWith('data:'))
          .map(line => line.substring(5).trim())
        for (const dataStr of dataLines) {
          if (dataStr) {
            try {
              onMessage(JSON.parse(dataStr))
            } catch { /* ignore non-JSON */ }
          }
        }
      }

      // 流结束，清除超时计时器
      clearTimeout(timeoutId)
      onComplete()
    })
    .catch((err) => {
      clearTimeout(timeoutId)
      if (err.name === 'AbortError') {
        if (abortedByTimeout) {
          // 超时中断：告诉用户超时了
          onError(new Error('请求超时，请重试'))
        }
        // 用户主动中断：静默忽略，不做任何处理
      } else {
        onError(err)
      }
    })

  return controller
}

// ============ 知识库相关接口 ============

/**
 * 获取文档列表
 * 返回值：KnowledgeDoc[] 数组（拦截器已自动解包）
 */
export function getKnowledgeDocs(): Promise<KnowledgeDoc[]> {
  return apiGet<KnowledgeDoc[]>('/knowledge/docs')
}

/**
 * 上传文档
 * 小白讲解：上传后返回文档的基本信息，包括文档 ID、文件名、状态和分块数量
 */
export function uploadDoc(file: File): Promise<{docId: number; fileName: string; status: string; chunkCount: number}> {
  const formData = new FormData()
  formData.append('file', file)

  return request.post('/knowledge/upload', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  }) as unknown as Promise<{docId: number; fileName: string; status: string; chunkCount: number}>
}

/**
 * 删除文档
 */
export function deleteDoc(id: number): Promise<void> {
  return apiDelete<void>(`/knowledge/docs/${id}`)
}

// ============ 系统相关接口 ============

/**
 * 获取可用模型列表
 * 小白讲解：返回模型信息数组，每个模型有名称和描述
 */
export function getModels(): Promise<Array<{name: string; description: string}>> {
  return apiGet<Array<{name: string; description: string}>>('/models')
}

/**
 * 健康检查
 */
export function healthCheck(): Promise<{status: string}> {
  return apiGet<{status: string}>('/health')
}
