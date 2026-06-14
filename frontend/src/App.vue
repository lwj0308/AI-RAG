<template>
  <!--
    App.vue - 应用根组件（重构版）
    小白讲解：
    去掉了外层的"功能菜单"侧边栏，改为直接展示聊天界面。
    参考 ChatGPT / Lobe Chat 的布局：整个页面就是聊天，
    知识库管理通过聊天界面内的面板访问。
  -->
  <router-view />
</template>

<style>
/* App.vue 不再需要额外样式，全局样式在 global.css 中管理 */
</style>
