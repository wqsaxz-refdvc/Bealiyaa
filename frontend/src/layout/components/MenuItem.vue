<template>
  <el-sub-menu v-if="hasChildren" :index="item.fullPath || item.name" popper-class="sidebar-submenu-popper">
    <template #title>
      <el-icon v-if="hasIcon"><component :is="iconComponent" /></el-icon>
      <span>{{ title }}</span>
    </template>
    <MenuItem
      v-for="child in item.children"
      :key="child.fullPath || child.name"
      :item="child"
    />
  </el-sub-menu>

  <el-menu-item v-else :index="item.fullPath">
    <el-icon v-if="hasIcon"><component :is="iconComponent" /></el-icon>
    <template #title>
      <span>{{ title }}</span>
    </template>
  </el-menu-item>
</template>

<script setup>
// 递归菜单项：目录（有子节点）渲染 el-sub-menu，页面渲染 el-menu-item
import { computed } from 'vue'
import { resolveIcon } from '@/utils/icons'

defineOptions({ name: 'MenuItem' })

const props = defineProps({
  item: { type: Object, required: true }
})

const hasChildren = computed(() => Array.isArray(props.item.children) && props.item.children.length > 0)
const hasIcon = computed(() => !!(props.item.meta && props.item.meta.icon))
const iconComponent = computed(() => resolveIcon(props.item.meta && props.item.meta.icon))
const title = computed(() => (props.item.meta && props.item.meta.title) || '')
</script>
