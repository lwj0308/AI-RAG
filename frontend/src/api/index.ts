import axios from 'axios'
import { ElMessage } from 'element-plus'
import type { Session, Message, KnowledgeDoc } from '@/types'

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

// ============ 会话相关接口 ============

/**
 * 获取会话列表
 * 返回值：Session[] 数组（拦截器已自动解包）
 */
export function getSessions(): Promise<Session[]> {
  return request.get('/sessions') as any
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
  return request.post('/sessions', data) as any
}

/**
 * 删除会话
 */
export function deleteSession(id: number): Promise<void> {
  return request.delete(`/sessions/${id}`) as any
}

/**
 * 获取会话消息列表
 * 返回值：Message[] 数组（拦截器已自动解包）
 */
export function getSessionMessages(sessionId: number): Promise<Message[]> {
  return request.get(`/sessions/${sessionId}/messages`) as any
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
  onMessage: (data: any) => void,
  onError: (error: any) => void,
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
  return request.get('/knowledge/docs') as any
}

/**
 * 上传文档
 */
export function uploadDoc(file: File): Promise<any> {
  const formData = new FormData()
  formData.append('file', file)

  return request.post('/knowledge/upload', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}

/**
 * 删除文档
 */
export function deleteDoc(id: number): Promise<void> {
  return request.delete(`/knowledge/docs/${id}`) as any
}

// ============ 系统相关接口 ============

/**
 * 获取可用模型列表
 */
export function getModels(): Promise<string[]> {
  return request.get('/models') as any
}

/**
 * 健康检查
 */
export function healthCheck(): Promise<any> {
  return request.get('/health')
}
