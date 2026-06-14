import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { Session, Message, ChatStreamResponse } from '@/types'
import * as api from '@/api'

/**
 * Pinia Store - 聊天状态管理（重构版）
 * 小白讲解：Store 就像一个"数据仓库"，集中管理页面需要的状态
 * 新增功能：停止生成、深色模式切换
 */
export const useChatStore = defineStore('chat', () => {
  // ============ 状态定义 ============

  /** 会话列表 */
  const sessions = ref<Session[]>([])

  /** 当前选中的会话 */
  const currentSession = ref<Session | null>(null)

  /** 当前会话的消息列表 */
  const messages = ref<Message[]>([])

  /** 是否正在生成回复（加载中）*/
  const isGenerating = ref(false)

  /** 当前正在生成的消息 ID（用于精确控制哪条消息显示"生成中"动画） */
  const generatingMessageId = ref<number | null>(null)

  /** 当前 fetch AbortController（用于停止生成） */
  let currentAbortController: AbortController | null = null

  /** 是否为深色模式 */
  const isDarkMode = ref(false)

  /** 知识库面板是否打开 */
  const isKnowledgePanelOpen = ref(false)

  /** 侧边栏是否折叠 */
  const isSidebarCollapsed = ref(false)

  // ============ 计算属性 ============

  /** 是否有选中的会话 */
  const hasCurrentSession = computed(() => currentSession.value !== null)

  /** 获取当前会话的 ID */
  const currentSessionId = computed(() => currentSession.value?.id ?? null)

  // ============ 深色模式 ============

  /**
   * 切换深色/浅色模式
   * 小白讲解：通过给 html 标签添加/移除 dark 类名来切换
   * Element Plus 会自动识别 dark 类名并切换组件样式
   */
  function toggleDarkMode() {
    isDarkMode.value = !isDarkMode.value
    document.documentElement.classList.toggle('dark', isDarkMode.value)
    localStorage.setItem('dark-mode', String(isDarkMode.value))
  }

  /**
   * 初始化主题（读取本地存储的偏好）
   */
  function initTheme() {
    const saved = localStorage.getItem('dark-mode')
    if (saved !== null) {
      isDarkMode.value = saved === 'true'
    } else {
      // 跟随系统偏好
      isDarkMode.value = window.matchMedia('(prefers-color-scheme: dark)').matches
    }
    document.documentElement.classList.toggle('dark', isDarkMode.value)
  }

  // ============ 会话管理 ============

  /**
   * 加载会话列表
   * 小白讲解：拦截器已自动解包，res 直接就是 Session[] 数组
   */
  async function loadSessions() {
    try {
      const data = await api.getSessions()
      sessions.value = data || []
    } catch (error) {
      console.error('加载会话列表失败:', error)
    }
  }

  /**
   * 创建新会话
   * 小白讲解：拦截器已自动解包，res 直接就是 Session 对象
   */
  async function createSession(title: string, modelName?: string) {
    try {
      const newSession = await api.createSession({
        title,
        modelName: modelName || 'gemma4',
        useKnowledge: 1,
        useTools: 0
      })

      sessions.value.unshift(newSession)
      currentSession.value = newSession
      messages.value = []

      return newSession
    } catch (error) {
      console.error('创建会话失败:', error)
      throw error
    }
  }

  /**
   * 选择会话
   * 小白讲解：切换会话时，如果当前正在生成，先停止生成再切换
   * 否则切换后 isGenerating 还是 true，会导致新会话的输入框也被禁用
   */
  async function selectSession(session: Session) {
    // 切换会话前，先停止当前正在进行的生成
    if (isGenerating.value) {
      stopGeneration()
    }

    currentSession.value = session

    try {
      const data = await api.getSessionMessages(session.id)
      messages.value = data || []
    } catch (error) {
      console.error('加载消息失败:', error)
      messages.value = []
    }
  }

  /**
   * 删除会话
   */
  async function deleteSession(sessionId: number) {
    try {
      await api.deleteSession(sessionId)
      sessions.value = sessions.value.filter(s => s.id !== sessionId)

      if (currentSession.value?.id === sessionId) {
        currentSession.value = null
        messages.value = []
      }
    } catch (error) {
      console.error('删除会话失败:', error)
      throw error
    }
  }

  // ============ 消息发送 ============

  /**
   * 发送消息（SSE 流式）
   * 小白讲解：这个方法使用 fetch + ReadableStream 接收服务器的流式响应
   * 每收到一段内容就更新 messages，实现打字机效果
   *
   * 使用 fetch 而不是 EventSource，因为 EventSource 会自动重连导致重复发送
   */
  function sendMessage(content: string, useKnowledge: boolean = true, useTools: boolean = false): Promise<void> {
    return new Promise((resolve, reject) => {
      if (!currentSession.value) {
        reject(new Error('请先选择一个会话'))
        return
      }

      // 添加用户消息
      const userMessage: Message = {
        id: Date.now(),
        sessionId: currentSession.value.id,
        role: 'user',
        content,
        createdAt: new Date().toISOString()
      }
      messages.value.push(userMessage)

      // 添加一个占位的 AI 消息
      const aiMessageId = Date.now() + 1
      const aiMessage: Message = {
        id: aiMessageId,
        sessionId: currentSession.value.id,
        role: 'assistant',
        content: '',
        createdAt: new Date().toISOString()
      }
      messages.value.push(aiMessage)

      isGenerating.value = true
      generatingMessageId.value = aiMessageId

      // 使用 fetch + ReadableStream 建立 SSE 连接
      currentAbortController = api.sendChatMessage(
        {
          sessionId: currentSession.value.id,
          message: content,
          useKnowledge,
          useTools
        },
        // onMessage: 收到服务端推送的消息
        (data: ChatStreamResponse) => {
          switch (data.type) {
            case 'content':
              // 更新 AI 消息内容（逐字追加）
              const msg = messages.value.find(m => m.id === aiMessageId)
              if (msg) {
                msg.content += data.content
              }
              break

            case 'end':
              // 生成完成
              isGenerating.value = false
              generatingMessageId.value = null
              currentAbortController = null
              resolve()
              break

            case 'error':
              // 出错了
              isGenerating.value = false
              generatingMessageId.value = null
              currentAbortController = null
              const errorMsg = messages.value.find(m => m.id === aiMessageId)
              if (errorMsg) {
                errorMsg.content = `出错了: ${data.content}`
              }
              resolve()
              break
          }
        },
        // onError: 连接错误
        (error) => {
          console.error('SSE 连接错误:', error)
          isGenerating.value = false
          generatingMessageId.value = null
          currentAbortController = null

          const msg = messages.value.find(m => m.id === aiMessageId)
          if (msg && !msg.content) {
            // 使用实际的错误消息，而不是固定的"连接失败"
            // 小白讲解：error.message 可能是"请求超时"、"HTTP 500"等
            // 这样用户能看到具体是什么问题，而不是笼统的"连接失败"
            msg.content = `连接失败: ${error.message || '请检查后端服务是否启动'}`
          }

          reject(new Error('SSE 连接错误'))
        },
        // onComplete: 流正常结束
        () => {
          // 如果还没收到 end 事件但流已关闭，说明后端异常断开
          if (isGenerating.value) {
            isGenerating.value = false
            generatingMessageId.value = null
            currentAbortController = null

            // 如果 AI 消息为空，显示错误提示
            const msg = messages.value.find(m => m.id === aiMessageId)
            if (msg && !msg.content) {
              msg.content = 'AI 响应中断，请重试'
            }

            resolve()
          }
        }
      )
    })
  }

  /**
   * 停止生成
   * 小白讲解：用户点击"停止"按钮时，中断 fetch 请求
   * AI 已经生成的内容会保留，只是不再继续生成
   *
   * 重要：停止后必须给 AI 消息设置内容（如果还是空的），
   * 否则下次发送消息时，这条空消息也会显示"生成中"动画（Bug2 的根因）
   */
  function stopGeneration() {
    if (currentAbortController) {
      currentAbortController.abort()
      currentAbortController = null
    }
    isGenerating.value = false

    // 如果正在生成的消息内容为空，设置提示文字，防止留下空消息
    if (generatingMessageId.value !== null) {
      const msg = messages.value.find(m => m.id === generatingMessageId.value)
      if (msg && !msg.content) {
        msg.content = '已停止生成'
      }
      generatingMessageId.value = null
    }
  }

  /**
   * 切换知识库面板
   */
  function toggleKnowledgePanel() {
    isKnowledgePanelOpen.value = !isKnowledgePanelOpen.value
  }

  /**
   * 切换侧边栏折叠
   */
  function toggleSidebar() {
    isSidebarCollapsed.value = !isSidebarCollapsed.value
  }

  return {
    // 状态
    sessions,
    currentSession,
    messages,
    isGenerating,
    generatingMessageId,
    isDarkMode,
    isKnowledgePanelOpen,
    isSidebarCollapsed,

    // 计算属性
    hasCurrentSession,
    currentSessionId,

    // 方法
    loadSessions,
    createSession,
    selectSession,
    deleteSession,
    sendMessage,
    stopGeneration,
    toggleDarkMode,
    initTheme,
    toggleKnowledgePanel,
    toggleSidebar
  }
})
