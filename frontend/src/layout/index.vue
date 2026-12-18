<template>
  <div class="app-wrapper">
    <aside class="sidebar" :class="{ 'is-collapsed': appStore.sidebarCollapsed }">
      <div class="sidebar-logo" @click="router.push('/dashboard')">
        <div class="logo-mark">警</div>
        <span v-show="!appStore.sidebarCollapsed" class="logo-title">智慧公安综合管理系统</span>
      </div>
      <el-scrollbar class="sidebar-scroll">
        <SidebarMenu />
      </el-scrollbar>
      <div v-show="!appStore.sidebarCollapsed" class="sidebar-footer">
        <span class="footer-dot"></span>公安信息化综合平台
      </div>
    </aside>

    <div class="main-container">
      <header class="navbar">
        <Navbar />
      </header>
      <main class="app-main">
        <router-view v-slot="{ Component, route: currentRoute }">
          <transition name="fade-transform" mode="out-in">
            <component :is="Component" :key="currentRoute.path" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>
</template>

<script setup>
// 整体框架：深色可折叠侧边栏 + 浅色顶部导航 + 独立滚动的内容区
import { useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import SidebarMenu from './components/SidebarMenu.vue'
import Navbar from './components/Navbar.vue'

const router = useRouter()
const appStore = useAppStore()
</script>

<style scoped>
.app-wrapper {
  display: flex;
  width: 100%;
  height: 100vh;
  overflow: hidden;
}

.sidebar {
  position: relative;
  z-index: 10;
  display: flex;
  flex-direction: column;
  flex: 0 0 var(--sp-sidebar-width);
  width: var(--sp-sidebar-width);
  height: 100vh;
  overflow: hidden;
  color: #c7d3e6;
  background: linear-gradient(180deg, #11243d 0%, #0d1b30 55%, #091424 100%);
  box-shadow: 2px 0 10px rgba(8, 20, 40, 0.18);
  transition: width 0.22s ease, flex-basis 0.22s ease;
}

.sidebar.is-collapsed {
  flex-basis: var(--sp-sidebar-collapsed-width);
  width: var(--sp-sidebar-collapsed-width);
}

.sidebar-logo {
  display: flex;
  flex: 0 0 var(--sp-header-height);
  align-items: center;
  gap: 10px;
  height: var(--sp-header-height);
  padding: 0 14px;
  overflow: hidden;
  white-space: nowrap;
  cursor: pointer;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
}

.sidebar.is-collapsed .sidebar-logo {
  justify-content: center;
  padding: 0;
}

.logo-mark {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  font-size: 17px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #3b82f6, #1d4ed8);
  border-radius: 9px;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.25), 0 2px 6px rgba(0, 0, 0, 0.2);
}

.logo-title {
  overflow: hidden;
  font-size: 15px;
  font-weight: 600;
  color: #f2f6ff;
  text-overflow: ellipsis;
}

.sidebar-scroll {
  flex: 1;
  min-height: 0;
}

.sidebar-footer {
  display: flex;
  flex-shrink: 0;
  gap: 6px;
  align-items: center;
  padding: 10px 16px;
  overflow: hidden;
  font-size: 12px;
  color: rgba(199, 211, 230, 0.45);
  white-space: nowrap;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
}

.footer-dot {
  width: 6px;
  height: 6px;
  background: #34d399;
  border-radius: 50%;
  box-shadow: 0 0 6px rgba(52, 211, 153, 0.7);
}

.main-container {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  height: 100vh;
  background: var(--sp-page-bg);
}

.navbar {
  position: relative;
  z-index: 9;
  flex: 0 0 var(--sp-header-height);
  height: var(--sp-header-height);
  background: #fff;
  border-bottom: 1px solid var(--sp-border-color);
  box-shadow: 0 1px 3px rgba(15, 31, 53, 0.04);
}

.app-main {
  flex: 1;
  min-height: 0;
  padding: 16px;
  overflow-y: auto;
  background: var(--sp-page-bg);
}

@media (max-width: 1366px) {
  .app-main {
    padding: 14px;
  }
}
</style>
