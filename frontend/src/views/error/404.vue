<template>
  <div class="error-page">
    <div class="error-card">
      <div class="error-code">404</div>
      <div class="error-title">页面不存在</div>
      <p class="error-desc">抱歉，您访问的页面地址不存在、已被移除，或您没有访问该页面的权限。</p>
      <div class="error-actions">
        <el-button type="primary" :icon="HomeFilled" @click="router.replace('/dashboard')">返回首页</el-button>
        <el-button :icon="Back" @click="goBack">返回上一页</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
// 404 页面：既用于未知地址兜底，也用于动态路由被移除后的兜底跳转
import { useRouter } from 'vue-router'
import { HomeFilled, Back } from '@element-plus/icons-vue'

const router = useRouter()

function goBack() {
  if (window.history.length > 1) router.back()
  else router.replace('/dashboard')
}
</script>

<style scoped>
.error-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100%;
  padding: 40px 16px;
}

.error-card {
  width: min(520px, 100%);
  padding: 40px 32px;
  text-align: center;
  background: #fff;
  border-radius: 14px;
  box-shadow: 0 6px 24px rgba(15, 31, 53, 0.08);
}

.error-code {
  font-size: 76px;
  font-weight: 800;
  line-height: 1;
  color: #1f5fdb;
  letter-spacing: 4px;
  opacity: 0.9;
}

.error-title {
  margin: 10px 0 10px;
  font-size: 20px;
  font-weight: 600;
  color: #1f2d3d;
}

.error-desc {
  margin: 0 0 24px;
  font-size: 13.5px;
  line-height: 1.8;
  color: #7c8aa0;
}

.error-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
}
</style>
