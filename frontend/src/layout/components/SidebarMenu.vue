<template>
  <el-menu
    :default-active="activePath"
    :collapse="appStore.sidebarCollapsed"
    :collapse-transition="false"
    :unique-opened="true"
    router
    class="sidebar-menu"
    background-color="#0f1f35"
    text-color="#b9c7dc"
    active-text-color="#ffffff"
  >
    <MenuItem
      v-for="item in permissionStore.sidebarMenus"
      :key="item.fullPath || item.name"
      :item="item"
    />
  </el-menu>
</template>

<script setup>
// 左侧菜单数据来自 GET /auth/routers 生成的 sidebarMenus；
// 使用 el-menu 的 router 模式，菜单项 index 即后端下发的完整路由地址
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { usePermissionStore } from '@/stores/permission'
import MenuItem from './MenuItem.vue'

const route = useRoute()
const appStore = useAppStore()
const permissionStore = usePermissionStore()

const activePath = computed(() => route.path)
</script>

<style scoped>
.sidebar-menu {
  width: 100%;
  padding: 8px 8px 12px;
  overflow-x: hidden;
  background: transparent !important;
  border-right: none;
}

.sidebar-menu :deep(.el-menu-item),
.sidebar-menu :deep(.el-sub-menu__title) {
  height: 44px;
  margin: 2px 0;
  overflow: hidden;
  font-size: 14px;
  line-height: 44px;
  color: #b9c7dc;
  border-radius: 8px;
}

.sidebar-menu :deep(.el-menu-item:hover),
.sidebar-menu :deep(.el-sub-menu__title:hover) {
  color: #fff !important;
  background: rgba(255, 255, 255, 0.07) !important;
}

.sidebar-menu :deep(.el-menu-item.is-active) {
  font-weight: 500;
  color: #fff !important;
  background: linear-gradient(90deg, #2563eb 0%, #1d4ed8 100%) !important;
  box-shadow: 0 4px 10px rgba(29, 78, 216, 0.28);
}

.sidebar-menu :deep(.el-sub-menu .el-menu) {
  background: transparent !important;
}

.sidebar-menu :deep(.el-sub-menu .el-menu-item) {
  min-width: 0;
  height: 40px;
  padding-left: 42px !important;
  font-size: 13.5px;
  line-height: 40px;
}

.sidebar-menu :deep(.el-sub-menu.is-active > .el-sub-menu__title) {
  color: #fff;
}

.sidebar-menu :deep(.el-icon) {
  font-size: 17px;
}

/* 折叠态：只居中显示图标，子菜单弹层由 el-menu 的 background-color 属性保持深色背景 */
.sidebar-menu.el-menu--collapse {
  width: 100% !important;
  padding: 8px 6px 12px;
}

.sidebar-menu.el-menu--collapse :deep(.el-menu-item),
.sidebar-menu.el-menu--collapse :deep(.el-sub-menu__title) {
  display: flex;
  justify-content: center;
  padding: 0 !important;
}

.sidebar-menu.el-menu--collapse :deep(.el-menu-item .el-icon),
.sidebar-menu.el-menu--collapse :deep(.el-sub-menu__title .el-icon) {
  margin: 0;
}
</style>
