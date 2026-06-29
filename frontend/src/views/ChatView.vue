<!--
  ============================================================
  聊天主视图 (ChatView) - Warm Editorial 设计

  小白讲解：
  这是整个应用的核心页面，采用"温暖编辑风"设计：
  - 左侧：毛玻璃质感的会话列表
  - 中间：宽敞的聊天区 + 浮动输入框
  - 右侧：可滑出的知识库面板

  设计亮点：
  1. 琥珀色调主色，告别烂大街的蓝紫色
  2. 消息入场动画，AI 头像生成时脉冲呼吸
  3. 代码块有语言标签 + 一键复制
  4. 深色/浅色模式无缝切换
  5. 输入框聚焦时琥珀色光晕
  ============================================================
-->
<template>
  <div class="chat-layout">
    <!-- ========== 左侧：会话列表侧边栏 ========== -->
    <aside class="sidebar" :class="{ collapsed: chatStore.isSidebarCollapsed }">
      <!-- 侧边栏顶部 -->
      <div class="sidebar-header">
        <div class="logo" v-show="!chatStore.isSidebarCollapsed">
          <div class="logo-mark">A</div>
          <span class="logo-text">Agent</span>
        </div>
        <button class="icon-btn" @click="chatStore.toggleSidebar()">
          <el-icon size="16">
            <Fold v-if="!chatStore.isSidebarCollapsed" />
            <Expand v-else />
          </el-icon>
        </button>
      </div>

      <!-- 新建对话按钮 -->
      <div class="sidebar-actions" v-show="!chatStore.isSidebarCollapsed">
        <button class="new-chat-btn" @click="handleNewChat">
          <el-icon size="16"><EditPen /></el-icon>
          <span>新对话</span>
        </button>
      </div>

      <!-- 会话列表 -->
      <div class="session-list" v-show="!chatStore.isSidebarCollapsed">
        <div
          v-for="session in chatStore.sessions"
          :key="session.id"
          class="session-item"
          :class="{ active: chatStore.currentSessionId === session.id }"
          @click="handleSelectSession(session)"
        >
          <span class="session-title">{{ session.title }}</span>
          <button
            class="session-delete"
            @click.stop="handleDeleteSession(session.id)"
          >
            <el-icon size="12"><Delete /></el-icon>
          </button>
        </div>

        <div v-if="chatStore.sessions.length === 0" class="empty-sessions">
          <span>暂无会话</span>
        </div>
      </div>

      <!-- 侧边栏底部 -->
      <div class="sidebar-footer" v-show="!chatStore.isSidebarCollapsed">
        <button class="theme-toggle" @click="chatStore.toggleDarkMode()">
          <el-icon size="16">
            <Sunny v-if="chatStore.isDarkMode" />
            <Moon v-else />
          </el-icon>
          <span>{{ chatStore.isDarkMode ? '浅色模式' : '深色模式' }}</span>
        </button>
      </div>
    </aside>

    <!-- ========== 中间：聊天主区域 ========== -->
    <main class="chat-main">
      <!-- 顶部栏 -->
      <header class="chat-header">
        <div class="header-left">
          <button
            v-if="chatStore.isSidebarCollapsed"
            class="icon-btn"
            @click="chatStore.toggleSidebar()"
          >
            <el-icon size="16"><Expand /></el-icon>
          </button>
          <h2 class="chat-title">
            {{ chatStore.currentSession?.title || 'AI Agent' }}
          </h2>
        </div>
        <div class="header-right">
          <button
            class="icon-btn knowledge-toggle"
            :class="{ active: chatStore.isKnowledgePanelOpen }"
            @click="chatStore.toggleKnowledgePanel()"
          >
            <el-icon size="16"><Collection /></el-icon>
            <span>知识库</span>
          </button>
        </div>
      </header>

      <!-- 没有会话时：欢迎页 -->
      <div v-if="!chatStore.hasCurrentSession" class="welcome-page">
        <div class="welcome-content">
          <div class="welcome-badge">AI Agent</div>
          <h1 class="welcome-title">
            本地知识库<br />
            <span class="title-accent">智能助手</span>
          </h1>
          <p class="welcome-desc">
            基于 Ollama 本地运行，你的数据不离开你的电脑
          </p>

          <div class="quick-actions">
            <button class="action-card" @click="handleNewChatWithMode('plain')">
              <div class="action-icon">
                <el-icon size="20"><ChatDotRound /></el-icon>
              </div>
              <div class="action-text">
                <span class="action-name">纯对话</span>
                <span class="action-desc">直接和 AI 聊天</span>
              </div>
            </button>
            <button class="action-card" @click="handleNewChatWithMode('rag')">
              <div class="action-icon secondary">
                <el-icon size="20"><Collection /></el-icon>
              </div>
              <div class="action-text">
                <span class="action-name">知识库问答</span>
                <span class="action-desc">基于文档回答</span>
              </div>
            </button>
            <button class="action-card" @click="handleNewChatWithMode('tools')">
              <div class="action-icon tertiary">
                <el-icon size="20"><SetUp /></el-icon>
              </div>
              <div class="action-text">
                <span class="action-name">工具调用</span>
                <span class="action-desc">计算器、时间等</span>
              </div>
            </button>
          </div>
        </div>
      </div>

      <!-- 有会话时：消息区 + 输入框 -->
      <div v-else class="chat-content">
        <!-- 消息列表 -->
        <div class="message-list" ref="messageListRef">
          <div
            v-for="message in chatStore.messages"
            :key="message.id"
            class="message-row"
            :class="message.role"
          >
            <!-- AI 消息 -->
            <template v-if="message.role === 'assistant'">
              <div class="msg-avatar ai-avatar" :class="{ pulsing: !message.content && chatStore.generatingMessageId === message.id }">
                <span class="avatar-letter">A</span>
              </div>
              <div class="msg-body">
                <!-- 有内容时显示 Markdown 渲染结果 -->
                <div
                  v-if="message.content"
                  class="msg-content ai-content"
                  v-html="renderMarkdown(message.content)"
                />
                <!-- 无内容且当前消息正在生成时，显示思考动画 -->
                <div v-else-if="chatStore.generatingMessageId === message.id" class="typing-indicator">
                  <span></span><span></span><span></span>
                </div>
                <!-- 消息操作按钮 -->
                <div class="msg-actions" v-if="message.content && !chatStore.isGenerating">
                  <button class="action-btn" @click="copyMessage(message.content)" title="复制">
                    <el-icon size="13"><CopyDocument /></el-icon>
                  </button>
                </div>
              </div>
            </template>

            <!-- 用户消息 -->
            <template v-else-if="message.role === 'user'">
              <div class="msg-body">
                <div class="msg-content user-content">
                  {{ message.content }}
                </div>
              </div>
              <div class="msg-avatar user-avatar">
                <span class="avatar-letter">U</span>
              </div>
            </template>
          </div>

        </div>

        <!-- 输入区域 -->
        <div class="input-area">
          <!-- 停止生成按钮 -->
          <div v-if="chatStore.isGenerating" class="stop-area">
            <button class="stop-btn" @click="chatStore.stopGeneration()">
              <el-icon size="14"><VideoPause /></el-icon>
              停止生成
            </button>
          </div>

          <!-- 输入框容器 -->
          <div class="input-container">
            <div class="input-options">
              <div class="mode-selector">
                <button
                  v-for="option in chatModeOptions"
                  :key="option.value"
                  class="mode-btn"
                  :class="{ active: chatMode === option.value }"
                  @click="chatMode = option.value"
                  :title="option.desc"
                >
                  <el-icon size="13">
                    <ChatDotRound v-if="option.icon === 'ChatDotRound'" />
                    <Collection v-else-if="option.icon === 'Collection'" />
                    <SetUp v-else />
                  </el-icon>
                  <span>{{ option.label }}</span>
                </button>
              </div>
            </div>

            <div class="input-row">
              <el-input
                v-model="inputMessage"
                type="textarea"
                :autosize="{ minRows: 1, maxRows: 6 }"
                placeholder="输入消息..."
                :disabled="chatStore.isGenerating"
                @keydown.enter.exact.prevent="handleSendMessage"
                resize="none"
              />
              <button
                class="send-btn"
                :disabled="!inputMessage.trim() || chatStore.isGenerating"
                @click="handleSendMessage"
              >
                <el-icon size="16"><Promotion /></el-icon>
              </button>
            </div>
          </div>
        </div>
      </div>
    </main>

    <!-- ========== 右侧：知识库面板 ========== -->
    <transition name="slide">
      <aside v-if="chatStore.isKnowledgePanelOpen" class="knowledge-panel">
        <div class="panel-header">
          <span class="panel-title">知识库</span>
          <button class="icon-btn" @click="chatStore.toggleKnowledgePanel()">
            <el-icon size="16"><Close /></el-icon>
          </button>
        </div>

        <!-- 上传区域 -->
        <div class="panel-upload">
          <el-upload
            drag
            :auto-upload="false"
            :on-change="handleFileChange"
            :file-list="uploadFileList"
            accept=".pdf,.doc,.docx,.txt,.md"
            multiple
            :limit="5"
          >
            <div class="upload-area-inner">
              <el-icon class="upload-icon" size="24"><UploadFilled /></el-icon>
              <div class="upload-text">拖拽或点击上传</div>
              <div class="upload-tip">PDF / Word / TXT / MD</div>
            </div>
          </el-upload>
          <button
            class="upload-btn"
            :disabled="uploadFileList.length === 0"
            @click="handleUpload"
          >
            <span v-if="!uploading">上传并处理</span>
            <span v-else>处理中...</span>
          </button>
        </div>

        <!-- 文档列表 -->
        <div class="panel-docs">
          <div class="docs-header">
            <span>已上传文档</span>
            <button class="icon-btn small" @click="loadDocs">
              <el-icon size="13"><Refresh /></el-icon>
            </button>
          </div>

          <div class="doc-items">
            <div v-for="doc in docs" :key="doc.id" class="doc-item">
              <div class="doc-info">
                <el-icon size="14" class="doc-icon">
                  <Document v-if="doc.fileType === 'pdf'" />
                  <Document v-else-if="['doc', 'docx'].includes(doc.fileType)" />
                  <Reading v-else />
                </el-icon>
                <div class="doc-detail">
                  <span class="doc-name">{{ doc.fileName }}</span>
                  <span class="doc-meta">
                    {{ formatFileSize(doc.fileSize) }} · {{ doc.chunkCount }} 段
                  </span>
                </div>
              </div>
              <div class="doc-actions">
                <span class="doc-status" :class="doc.status">
                  {{ getStatusText(doc.status) }}
                </span>
                <button class="icon-btn small danger" @click="handleDeleteDoc(doc.id)">
                  <el-icon size="12"><Delete /></el-icon>
                </button>
              </div>
            </div>

            <div v-if="docs.length === 0" class="empty-docs">
              暂无文档
            </div>
          </div>
        </div>
      </aside>
    </transition>
  </div>
</template>

<script setup lang="ts">
/* ============================================================
 * 逻辑部分（Composition API）
 * 小白讲解：
 * - ref() 创建响应式数据，修改它页面会自动刷新
 * - Pinia Store：集中管理全局状态
 * - marked：把 Markdown 文本转成 HTML
 * - hljs：给代码做语法高亮
 * ============================================================ */

import { ref, nextTick, onMounted, onBeforeUnmount, watch, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { marked } from 'marked'
import hljs from 'highlight.js'
import DOMPurify from 'dompurify'
import 'highlight.js/styles/github.css'
import 'highlight.js/styles/github-dark.css'
import { useChatStore } from '@/store/chat'
import * as api from '@/api'
import type { Session, UploadFile, KnowledgeDoc } from '@/types'

// ============ 初始化 ============
const chatStore = useChatStore()
const inputMessage = ref('')
const messageListRef = ref<HTMLElement | null>(null)

// ============ 聊天模式 ============

/**
 * 聊天模式类型
 * 小白讲解：三种模式对应后端的三种 ChatModeStrategy
 * - plain：纯对话，直接和 AI 聊天
 * - rag：知识库模式，AI 会先检索你上传的文档再回答
 * - tools：工具模式，AI 可以调用计算器、查时间等工具
 */
type ChatMode = 'plain' | 'rag' | 'tools'

/** 当前选择的聊天模式 */
const chatMode = ref<ChatMode>('rag')

/** 聊天模式选项配置 */
const chatModeOptions = computed(() => [
  {
    value: 'plain' as ChatMode,
    label: '纯对话',
    icon: 'ChatDotRound',
    desc: '直接和 AI 聊天'
  },
  {
    value: 'rag' as ChatMode,
    label: '知识库',
    icon: 'Collection',
    desc: '基于文档回答'
  },
  {
    value: 'tools' as ChatMode,
    label: '工具',
    icon: 'SetUp',
    desc: '可调用工具'
  }
])

// ============ 知识库面板相关状态 ============
const uploadFileList = ref<UploadFile[]>([])
const docs = ref<KnowledgeDoc[]>([])
const uploading = ref(false)

// ============ Markdown 渲染 ============

/**
 * 代码内容存储 + 索引计数器
 * 小白讲解：
 * - codeStore 用来保存每个代码块的原始文本（key 是编号，value 是代码内容）
 * - codeIndex 是自增编号，每渲染一个代码块就 +1
 * 为什么要这样？因为 DOMPurify 会把 onclick 内联事件删掉，
 * 所以我们改用 data-code-index 属性标记按钮，再通过事件委托来处理点击
 */
const codeStore = new Map<number, string>()
let codeIndex = 0

/**
 * 配置 marked 渲染器
 * 小白讲解：让 AI 回复中的代码块有语法高亮、复制按钮和语言标签
 */
const renderer = new marked.Renderer()

/**
 * 自定义代码块渲染
 * 小白讲解：
 * - 用白名单过滤 language，防止恶意代码注入（XSS）
 * - 把代码内容存到 codeStore，按钮用 data-code-index 关联
 * - 不再用 onclick 内联事件（会被 DOMPurify 清掉），改用事件委托
 */
renderer.code = function (code: string, lang?: string, _escaped?: boolean) {
  // 白名单过滤 language，防止 XSS
  const allowedLangs = ['javascript', 'js', 'typescript', 'ts', 'python', 'py', 'java', 'html', 'css', 'sql', 'bash', 'sh', 'json', 'xml', 'yaml', 'markdown', 'md', 'go', 'rust', 'c', 'cpp', 'text']
  const language = (lang && allowedLangs.includes(lang.toLowerCase())) ? lang.toLowerCase() : ''

  let highlighted: string
  try {
    if (language && hljs.getLanguage(language)) {
      highlighted = hljs.highlight(code, { language }).value
    } else {
      highlighted = hljs.highlightAuto(code).value
    }
  } catch {
    highlighted = code
  }

  // 存储代码内容，用 data-code-index 关联
  const currentIndex = codeIndex++
  codeStore.set(currentIndex, code)

  return `<div class="code-block">
    <div class="code-header">
      <span class="code-lang">${language || 'text'}</span>
      <button class="code-copy-btn" data-code-index="${currentIndex}">复制</button>
    </div>
    <pre><code class="hljs language-${language || 'text'}">${highlighted}</code></pre>
  </div>`
}

marked.setOptions({
  renderer,
  breaks: true
})

/**
 * 渲染 Markdown 文本为 HTML
 * 小白讲解：DOMPurify 会过滤危险标签，但我们需要允许 data-code-index 属性
 * 否则复制按钮上的 data-code-index 会被删掉，事件委托就找不到对应代码了
 */
function renderMarkdown(content: string): string {
  if (!content) return ''
  return DOMPurify.sanitize(marked.parse(content) as string, {
    ADD_ATTR: ['data-code-index']
  })
}

// ============ 会话操作 ============

/**
 * 创建新会话
 */
async function handleNewChat() {
  try {
    const title = '新对话 ' + new Date().toLocaleString()
    await chatStore.createSession(title)
    ElMessage.success('创建新对话成功')
  } catch {
    ElMessage.error('创建对话失败')
  }
}

/**
 * 创建新会话并设置聊天模式
 *
 * 小白讲解：
 * 从欢迎页点击快捷操作时，先创建会话，再设置对应的聊天模式
 * 这样用户一进来就能直接用选好的模式聊天
 *
 * @param mode 聊天模式（plain/rag/tools）
 */
async function handleNewChatWithMode(mode: ChatMode) {
  try {
    const title = '新对话 ' + new Date().toLocaleString()
    await chatStore.createSession(title)
    chatMode.value = mode
    ElMessage.success('创建新对话成功')
  } catch {
    ElMessage.error('创建对话失败')
  }
}

/**
 * 选择某个会话
 */
async function handleSelectSession(session: Session) {
  try {
    await chatStore.selectSession(session)
    await scrollToBottom()
  } catch {
    ElMessage.error('加载对话失败')
  }
}

/**
 * 删除会话
 */
async function handleDeleteSession(sessionId: number) {
  try {
    await ElMessageBox.confirm('确定要删除这个对话吗？', '提示', { type: 'warning' })
  } catch {
    return  // User cancelled
  }
  try {
    await chatStore.deleteSession(sessionId)
    ElMessage.success('删除成功')
  } catch {
    ElMessage.error('删除失败')
  }
}

// ============ 消息操作 ============

/**
 * 发送消息
 * 小白讲解：根据当前选择的聊天模式，传递不同的参数给后端
 * - plain：useKnowledge=false, useTools=false
 * - rag：useKnowledge=true, useTools=false
 * - tools：useKnowledge=false, useTools=true
 */
async function handleSendMessage() {
  const message = inputMessage.value.trim()
  if (!message || chatStore.isGenerating) return

  inputMessage.value = ''

  const useKnowledge = chatMode.value === 'rag'
  const useTools = chatMode.value === 'tools'

  try {
    await chatStore.sendMessage(message, useKnowledge, useTools)
    await scrollToBottom()
  } catch {
    ElMessage.error('发送失败')
  }
}

/**
 * 复制消息内容
 */
async function copyMessage(content: string) {
  try {
    await navigator.clipboard.writeText(content)
    ElMessage.success('已复制到剪贴板')
  } catch {
    ElMessage.error('复制失败')
  }
}

/**
 * 平滑滚动到底部
 */
async function scrollToBottom() {
  await nextTick()
  if (messageListRef.value) {
    messageListRef.value.scrollTo({
      top: messageListRef.value.scrollHeight,
      behavior: 'smooth'
    })
  }
}

// Watch for message content changes (for streaming auto-scroll)
watch(
  () => {
    const lastMsg = chatStore.messages[chatStore.messages.length - 1]
    return lastMsg?.role === 'assistant' ? lastMsg.content.length : -1
  },
  async () => { await scrollToBottom() }
)

// ============ 知识库操作 ============

/**
 * 加载文档列表
 */
async function loadDocs() {
  try {
    const data = await api.getKnowledgeDocs()
    docs.value = data || []
  } catch {
    ElMessage.error('加载文档列表失败')
  }
}

/**
 * 处理文件选择
 */
function handleFileChange(_file: UploadFile, files: UploadFile[]) {
  uploadFileList.value = files
}

/**
 * 上传文件
 */
async function handleUpload() {
  if (uploadFileList.value.length === 0) return
  uploading.value = true

  try {
    for (const file of uploadFileList.value) {
      if (file.raw) {
        await api.uploadDoc(file.raw)
      }
    }
    ElMessage.success('上传成功，正在处理...')
    uploadFileList.value = []
    setTimeout(() => loadDocs(), 1000)
  } catch {
    ElMessage.error('上传失败')
  } finally {
    uploading.value = false
  }
}

/**
 * 删除文档
 */
async function handleDeleteDoc(docId: number) {
  try {
    await ElMessageBox.confirm('确定删除该文档？向量数据也会被清除。', '警告', { type: 'warning' })
  } catch {
    return  // User cancelled
  }
  try {
    await api.deleteDoc(docId)
    ElMessage.success('删除成功')
    loadDocs()
  } catch {
    ElMessage.error('删除失败')
  }
}

/**
 * 格式化文件大小
 */
function formatFileSize(bytes: number): string {
  if (bytes === 0) return '0 B'
  const k = 1024
  const sizes = ['B', 'KB', 'MB', 'GB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))
  return `${(bytes / Math.pow(k, i)).toFixed(1)} ${sizes[i]}`
}

/**
 * 获取状态中文
 */
function getStatusText(status: string): string {
  const map: Record<string, string> = {
    processing: '处理中', ready: '就绪'
  }
  return map[status] || status
}

// ============ 页面初始化 ============

onMounted(() => {
  chatStore.initTheme()
  chatStore.loadSessions()
  loadDocs()

  // 代码块复制按钮 - 事件委托
  // 小白讲解：不在每个按钮上写 onclick（会被 DOMPurify 删掉），
  // 而是在 document 上统一监听点击事件，判断点击的是不是复制按钮
  document.addEventListener('click', (e) => {
    const btn = (e.target as HTMLElement).closest('.code-copy-btn')
    if (!btn) return

    const index = Number(btn.getAttribute('data-code-index'))
    const code = codeStore.get(index)
    if (!code) return

    if (navigator.clipboard && window.isSecureContext) {
      navigator.clipboard.writeText(code).then(() => {
        btn.textContent = '已复制'
        setTimeout(() => { btn.textContent = '复制' }, 2000)
      }).catch(() => {
        btn.textContent = '复制失败'
        setTimeout(() => { btn.textContent = '复制' }, 2000)
      })
    } else {
      // 非安全上下文（如 HTTP）的降级方案
      const ta = document.createElement('textarea')
      ta.value = code
      ta.style.position = 'fixed'
      ta.style.opacity = '0'
      document.body.appendChild(ta)
      ta.select()
      try { document.execCommand('copy'); btn.textContent = '已复制' }
      catch { btn.textContent = '复制失败' }
      document.body.removeChild(ta)
      setTimeout(() => { btn.textContent = '复制' }, 2000)
    }
  })
})

onBeforeUnmount(() => {
  chatStore.stopGeneration()
})
</script>

<style scoped>
/* ============================================================
 * 样式部分 - Warm Editorial 设计系统
 * 小白讲解：所有样式都基于 global.css 里定义的 CSS 变量
 * 改颜色只需要改 global.css 里的变量值，这里不用动
 * ============================================================ */

/* ============ 整体布局 ============ */
.chat-layout {
  display: flex;
  height: 100vh;
  overflow: hidden;
  background: var(--chat-bg);
}

/* ============ 左侧边栏 ============ */
.sidebar {
  width: 260px;
  background: var(--sidebar-bg);
  border-right: 1px solid var(--sidebar-border);
  display: flex;
  flex-direction: column;
  transition: width var(--transition);
  flex-shrink: 0;
}

.sidebar.collapsed {
  width: 52px;
  border-right: 1px solid var(--sidebar-border);
}

.sidebar-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 14px;
  border-bottom: 1px solid var(--sidebar-border);
}

/* Logo：琥珀色方块 + 文字 */
.logo {
  display: flex;
  align-items: center;
  gap: 10px;
}

.logo-mark {
  width: 28px;
  height: 28px;
  background: var(--accent);
  color: #fff;
  border-radius: var(--radius-xs);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  font-size: 14px;
  font-family: 'Instrument Serif', serif;
}

.logo-text {
  font-family: 'Instrument Serif', serif;
  font-size: 18px;
  font-weight: 400;
  color: var(--text-primary);
  letter-spacing: -0.02em;
}

/* 通用图标按钮 */
.icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  background: transparent;
  border: none;
  color: var(--text-secondary);
  cursor: pointer;
  padding: 6px;
  border-radius: var(--radius-xs);
  transition: all var(--transition);
  font-size: 13px;
}

.icon-btn:hover {
  background: var(--sidebar-hover);
  color: var(--text-primary);
}

.icon-btn.small {
  padding: 4px;
}

.icon-btn.danger:hover {
  color: #e74c3c;
}

/* 新建对话按钮 */
.sidebar-actions {
  padding: 12px 14px 8px;
}

.new-chat-btn {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 9px 0;
  background: transparent;
  border: 1px dashed var(--sidebar-border);
  border-radius: var(--radius-sm);
  color: var(--text-secondary);
  font-size: 13px;
  font-family: inherit;
  cursor: pointer;
  transition: all var(--transition);
}

.new-chat-btn:hover {
  border-color: var(--accent);
  color: var(--accent);
  background: var(--sidebar-hover);
}

/* 会话列表 */
.session-list {
  flex: 1;
  overflow-y: auto;
  padding: 4px 10px;
}

.session-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 10px;
  border-radius: var(--radius-sm);
  cursor: pointer;
  transition: all var(--transition);
  color: var(--text-secondary);
  margin-bottom: 1px;
  position: relative;
}

.session-item:hover {
  background: var(--sidebar-hover);
  color: var(--text-primary);
}

.session-item.active {
  background: var(--sidebar-active);
  color: var(--sidebar-active-border);
}

.session-item.active::before {
  content: '';
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: 16px;
  background: var(--accent);
  border-radius: 0 2px 2px 0;
}

.session-title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
}

.session-delete {
  opacity: 0;
  background: none;
  border: none;
  color: var(--text-muted);
  cursor: pointer;
  padding: 2px;
  border-radius: var(--radius-xs);
  transition: all var(--transition);
  display: flex;
  align-items: center;
}

.session-item:hover .session-delete {
  opacity: 1;
}

.session-delete:hover {
  color: #e74c3c;
}

.empty-sessions {
  text-align: center;
  padding: 40px 0;
  color: var(--text-muted);
  font-size: 13px;
}

/* 侧边栏底部 */
.sidebar-footer {
  padding: 10px 14px;
  border-top: 1px solid var(--sidebar-border);
}

.theme-toggle {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 10px;
  border-radius: var(--radius-sm);
  cursor: pointer;
  color: var(--text-secondary);
  font-size: 13px;
  font-family: inherit;
  background: none;
  border: none;
  width: 100%;
  transition: all var(--transition);
}

.theme-toggle:hover {
  background: var(--sidebar-hover);
  color: var(--text-primary);
}

/* ============ 中间聊天区 ============ */
.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  min-width: 0;
}

/* 顶部栏 - 毛玻璃效果 */
.chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 24px;
  border-bottom: 1px solid var(--sidebar-border);
  background: var(--header-bg);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  flex-shrink: 0;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.chat-title {
  font-family: 'DM Sans', sans-serif;
  font-size: 14px;
  font-weight: 500;
  color: var(--text-primary);
  letter-spacing: -0.01em;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 4px;
}

.knowledge-toggle {
  font-size: 12px;
  gap: 5px;
}

.knowledge-toggle.active {
  color: var(--accent);
  background: var(--sidebar-active);
}

/* ============ 欢迎页 ============ */
.welcome-page {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.welcome-content {
  text-align: center;
  max-width: 460px;
  animation: welcomeFadeUp 0.6s ease-out;
}

.welcome-badge {
  display: inline-block;
  padding: 4px 14px;
  border: 1px solid var(--sidebar-border);
  border-radius: var(--radius-xl);
  font-size: 11px;
  font-weight: 500;
  color: var(--text-secondary);
  letter-spacing: 0.08em;
  text-transform: uppercase;
  margin-bottom: 24px;
}

.welcome-title {
  font-family: 'Instrument Serif', serif;
  font-size: 42px;
  font-weight: 400;
  line-height: 1.2;
  color: var(--text-primary);
  margin-bottom: 16px;
  letter-spacing: -0.02em;
}

.title-accent {
  color: var(--accent);
  font-style: italic;
}

.welcome-desc {
  color: var(--text-secondary);
  font-size: 14px;
  line-height: 1.6;
  margin-bottom: 40px;
}

.quick-actions {
  display: flex;
  gap: 12px;
  justify-content: center;
}

.action-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px 20px;
  border: 1px solid var(--sidebar-border);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: all var(--transition);
  background: transparent;
  text-align: left;
  font-family: inherit;
  min-width: 180px;
}

.action-card:hover {
  border-color: var(--accent);
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}

.action-icon {
  width: 36px;
  height: 36px;
  border-radius: var(--radius-sm);
  background: var(--accent);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.action-icon.secondary {
  background: var(--sidebar-hover);
  color: var(--accent);
}

.action-icon.tertiary {
  background: var(--sidebar-hover);
  color: var(--text-secondary);
}

.action-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.action-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.action-desc {
  font-size: 11px;
  color: var(--text-muted);
}

/* ============ 消息列表 ============ */
.chat-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 24px 0;
}

/* 单条消息行 */
.message-row {
  display: flex;
  gap: 12px;
  padding: 16px 32px;
  animation: msgSlideIn 0.3s ease-out;
}

/* 用户消息靠右对齐 */
.message-row.user {
  justify-content: flex-end;
}

/* 头像 */
.msg-avatar {
  width: 30px;
  height: 30px;
  border-radius: var(--radius-xs);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-top: 2px;
}

.avatar-letter {
  font-family: 'Instrument Serif', serif;
  font-size: 14px;
  font-weight: 400;
}

.ai-avatar {
  background: var(--accent);
  color: #fff;
}

/* AI 生成中的脉冲动画 */
.ai-avatar.pulsing {
  animation: avatarPulse 2s ease-in-out infinite;
}

.user-avatar {
  background: var(--sidebar-hover);
  color: var(--text-secondary);
  border: 1px solid var(--sidebar-border);
}

/* 消息体 */
.msg-body {
  max-width: 72%;
  min-width: 0;
  position: relative;
}

.msg-content {
  line-height: 1.75;
  font-size: 14px;
  word-wrap: break-word;
}

.ai-content {
  color: var(--msg-ai-text);
}

.user-content {
  background: var(--msg-user-bg);
  color: var(--msg-user-text);
  padding: 10px 16px;
  border-radius: var(--radius-md) var(--radius-md) var(--radius-xs) var(--radius-md);
  display: inline-block;
  font-weight: 450;
}

/* 消息操作按钮 */
.msg-actions {
  display: flex;
  gap: 2px;
  margin-top: 6px;
  opacity: 0;
  transition: opacity var(--transition);
}

.message-row:hover .msg-actions {
  opacity: 1;
}

.action-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: transparent;
  border: none;
  color: var(--text-muted);
  cursor: pointer;
  padding: 4px 6px;
  border-radius: var(--radius-xs);
  transition: all var(--transition);
}

.action-btn:hover {
  background: var(--sidebar-hover);
  color: var(--accent);
}

/* ============ 代码块样式 ============ */
.msg-content :deep(.code-block) {
  border-radius: var(--radius-sm);
  overflow: hidden;
  margin: 14px 0;
  border: 1px solid var(--sidebar-border);
}

.msg-content :deep(.code-header) {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 6px 14px;
  background: var(--code-header-bg);
  font-size: 11px;
}

.msg-content :deep(.code-lang) {
  color: var(--accent);
  text-transform: uppercase;
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.06em;
}

.msg-content :deep(.code-copy-btn) {
  background: transparent;
  border: none;
  color: var(--text-muted);
  cursor: pointer;
  font-size: 11px;
  padding: 2px 8px;
  border-radius: var(--radius-xs);
  font-family: inherit;
  transition: all var(--transition);
}

.msg-content :deep(.code-copy-btn:hover) {
  background: rgba(255, 255, 255, 0.08);
  color: var(--accent-light);
}

.msg-content :deep(pre) {
  margin: 0;
  padding: 16px;
  background: var(--code-bg);
  overflow-x: auto;
}

.msg-content :deep(code) {
  font-family: 'JetBrains Mono', 'Fira Code', 'Courier New', monospace;
  font-size: 13px;
  line-height: 1.6;
}

.msg-content :deep(p) {
  margin: 8px 0;
}

.msg-content :deep(ul), .msg-content :deep(ol) {
  padding-left: 20px;
  margin: 8px 0;
}

.msg-content :deep(blockquote) {
  border-left: 3px solid var(--accent);
  padding-left: 14px;
  margin: 10px 0;
  color: var(--text-secondary);
  font-style: italic;
}

.msg-content :deep(table) {
  border-collapse: collapse;
  width: 100%;
  margin: 14px 0;
}

.msg-content :deep(th), .msg-content :deep(td) {
  border: 1px solid var(--sidebar-border);
  padding: 8px 14px;
  text-align: left;
  font-size: 13px;
}

.msg-content :deep(th) {
  background: var(--sidebar-hover);
  font-weight: 600;
  color: var(--text-primary);
}

/* 思考动画 */
.typing-indicator {
  display: flex;
  gap: 5px;
  padding: 6px 0;
}

.typing-indicator span {
  width: 5px;
  height: 5px;
  background: var(--accent);
  border-radius: 50%;
  animation: typingBounce 1.4s infinite;
}

.typing-indicator span:nth-child(2) { animation-delay: 0.2s; }
.typing-indicator span:nth-child(3) { animation-delay: 0.4s; }

/* ============ 输入区域 ============ */
.input-area {
  padding: 8px 32px 24px;
  flex-shrink: 0;
}

.stop-area {
  display: flex;
  justify-content: center;
  margin-bottom: 10px;
}

.stop-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 16px;
  background: var(--sidebar-hover);
  border: 1px solid var(--sidebar-border);
  border-radius: var(--radius-xl);
  color: var(--text-secondary);
  font-size: 12px;
  font-family: inherit;
  cursor: pointer;
  transition: all var(--transition);
}

.stop-btn:hover {
  border-color: #e74c3c;
  color: #e74c3c;
}

.input-container {
  max-width: 760px;
  margin: 0 auto;
  background: var(--chat-input-bg);
  border: 1px solid var(--chat-input-border);
  border-radius: var(--radius-lg);
  padding: 10px 14px;
  box-shadow: var(--shadow-sm);
  transition: border-color var(--transition), box-shadow var(--transition);
}

.input-container:focus-within {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px var(--accent-glow);
}

.input-options {
  display: flex;
  gap: 12px;
  padding: 2px 4px 8px;
}

/* ============ 聊天模式选择器 ============ */
.mode-selector {
  display: flex;
  gap: 4px;
  background: var(--sidebar-hover);
  border-radius: var(--radius-sm);
  padding: 2px;
}

.mode-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 10px;
  border: none;
  border-radius: var(--radius-xs);
  background: transparent;
  color: var(--text-muted);
  font-size: 12px;
  font-family: inherit;
  cursor: pointer;
  transition: all var(--transition);
  white-space: nowrap;
}

.mode-btn:hover {
  color: var(--text-secondary);
  background: var(--sidebar-active);
}

.mode-btn.active {
  color: var(--accent);
  background: var(--sidebar-active);
  font-weight: 500;
}

.input-row {
  display: flex;
  align-items: flex-end;
  gap: 8px;
}

.input-row :deep(.el-textarea__inner) {
  border: none;
  box-shadow: none;
  background: transparent;
  padding: 2px 0;
  font-size: 14px;
  color: var(--text-primary);
  font-family: 'DM Sans', sans-serif;
}

.input-row :deep(.el-textarea__inner):focus {
  box-shadow: none;
}

.input-row :deep(.el-textarea__inner)::placeholder {
  color: var(--text-muted);
}

/* 发送按钮 */
.send-btn {
  flex-shrink: 0;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  border: none;
  background: var(--accent);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all var(--transition);
}

.send-btn:hover:not(:disabled) {
  background: var(--accent-dark);
  transform: scale(1.05);
}

.send-btn:disabled {
  opacity: 0.35;
  cursor: not-allowed;
}

/* ============ 右侧知识库面板 ============ */
.knowledge-panel {
  width: 300px;
  background: var(--sidebar-bg);
  border-left: 1px solid var(--sidebar-border);
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  overflow: hidden;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  border-bottom: 1px solid var(--sidebar-border);
}

.panel-title {
  font-family: 'Instrument Serif', serif;
  font-size: 16px;
  color: var(--text-primary);
}

.panel-upload {
  padding: 16px;
  border-bottom: 1px solid var(--sidebar-border);
}

.panel-upload :deep(.el-upload) {
  width: 100%;
}

.panel-upload :deep(.el-upload-dragger) {
  padding: 20px;
  border-radius: var(--radius-sm);
  background: var(--sidebar-hover);
  border-color: var(--sidebar-border);
  transition: border-color var(--transition);
}

.panel-upload :deep(.el-upload-dragger:hover) {
  border-color: var(--accent);
}

.upload-area-inner {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}

.upload-icon {
  color: var(--accent);
}

.upload-text {
  font-size: 13px;
  color: var(--text-secondary);
}

.upload-tip {
  font-size: 11px;
  color: var(--text-muted);
}

.upload-btn {
  width: 100%;
  margin-top: 10px;
  padding: 8px 0;
  background: var(--accent);
  color: #fff;
  border: none;
  border-radius: var(--radius-sm);
  font-size: 13px;
  font-family: inherit;
  cursor: pointer;
  transition: all var(--transition);
}

.upload-btn:hover:not(:disabled) {
  background: var(--accent-dark);
}

.upload-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.panel-docs {
  flex: 1;
  overflow-y: auto;
  padding: 14px 16px;
}

.docs-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
  font-size: 12px;
  color: var(--text-secondary);
  font-weight: 500;
  text-transform: uppercase;
  letter-spacing: 0.05em;
}

.doc-items {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.doc-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 10px;
  border-radius: var(--radius-sm);
  transition: background var(--transition);
}

.doc-item:hover {
  background: var(--sidebar-hover);
}

.doc-info {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}

.doc-icon {
  color: var(--accent);
  flex-shrink: 0;
}

.doc-detail {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.doc-name {
  font-size: 12px;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.doc-meta {
  font-size: 10px;
  color: var(--text-muted);
}

.doc-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.doc-status {
  font-size: 10px;
  font-weight: 500;
  padding: 2px 6px;
  border-radius: var(--radius-xs);
  text-transform: uppercase;
  letter-spacing: 0.04em;
}

.doc-status.ready {
  color: #27ae60;
  background: rgba(39, 174, 96, 0.1);
}

.doc-status.processing {
  color: var(--accent);
  background: var(--accent-glow);
}

.empty-docs {
  text-align: center;
  padding: 32px 0;
  color: var(--text-muted);
  font-size: 12px;
}
</style>
