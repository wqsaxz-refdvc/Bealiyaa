<template>
  <div class="building-page">
    <div class="building-card">
      <div class="building-icon">
        <el-icon :size="40"><Tools /></el-icon>
      </div>
      <div class="building-badge">功能建设中</div>
      <h2 class="building-title">{{ pageTitle }}</h2>
      <p class="building-desc">
        该功能页面正在由业务模块开发中，菜单与路由已提前就绪。页面实现后将自动替换当前占位内容，无需调整菜单配置。
      </p>
      <div class="building-meta">
        <span>当前路由：</span>
        <span class="code-text">{{ route.path }}</span>
        <span v-if="componentPath"> · 组件路径：</span>
        <span v-if="componentPath" class="code-text">{{ componentPath }}</span>
      </div>
      <el-button type="primary" :icon="HomeFilled" @click="router.push('/dashboard')">返回首页</el-button>
    </div>
  </div>
</template>

<script setup>
// 动态路由兜底页：当后端菜单返回的 component 在 src/views 下找不到对应文件时展示此页。
// 后续业务子代理只需把页面文件放到 src/views/<component>.vue，刷新后即可自动生效。
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Tools, HomeFilled } from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()

const pageTitle = computed(() => (route.meta && route.meta.title) || '功能建设中')
const componentPath = computed(() => (route.meta && route.meta.component) || '')
</script>

<style scoped>
.building-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100%;
  padding: 32px 16px;
}

.building-card {
  width: min(600px, 100%);
  padding: 42px 36px 36px;
  text-align: center;
  background: #fff;
  border-radius: 14px;
  box-shadow: 0 6px 24px rgba(15, 31, 53, 0.08);
}

.building-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 84px;
  height: 84px;
  margin-bottom: 16px;
  color: #1f5fdb;
  background: linear-gradient(135deg, #eaf1ff, #dbe8ff);
  border-radius: 24px;
}

.building-badge {
  display: inline-block;
  padding: 3px 10px;
  margin-bottom: 12px;
  font-size: 12px;
  font-weight: 600;
  color: #b45309;
  letter-spacing: 1px;
  background: #fef3e2;
  border-radius: 10px;
}

.building-title {
  margin: 0 0 10px;
  font-size: 21px;
  font-weight: 700;
  color: #1f2d3d;
}

.building-desc {
  margin: 0 auto 18px;
  max-width: 460px;
  font-size: 13.5px;
  line-height: 1.85;
  color: #6b7a8f;
}

.building-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 4px;
  margin-bottom: 22px;
  font-size: 12.5px;
  color: #8a97a8;
}
</style>
