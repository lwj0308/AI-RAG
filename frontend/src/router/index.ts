import { createRouter, createWebHistory } from 'vue-router'

/**
 * 路由配置（重构版）
 * 小白讲解：知识库管理已集成到聊天界面的右侧面板
 * 所以只需要一个聊天路由
 */
const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      name: 'Chat',
      component: () => import('@/views/ChatView.vue'),
      meta: { title: 'AI Agent' }
    }
  ]
})

export default router
