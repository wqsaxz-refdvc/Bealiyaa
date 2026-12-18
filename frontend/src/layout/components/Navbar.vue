<template>
  <div class="navbar-inner">
    <div class="navbar-left">
      <el-tooltip :content="appStore.sidebarCollapsed ? '展开菜单' : '收起菜单'" placement="bottom">
        <button class="nav-icon-btn" type="button" aria-label="切换侧边栏" @click="appStore.toggleSidebar()">
          <el-icon :size="18"><component :is="appStore.sidebarCollapsed ? Expand : Fold" /></el-icon>
        </button>
      </el-tooltip>

      <el-breadcrumb separator="/" class="navbar-breadcrumb">
        <el-breadcrumb-item v-for="(crumb, index) in breadcrumbs" :key="crumb.title + index" :to="crumb.to">
          {{ crumb.title }}
        </el-breadcrumb-item>
      </el-breadcrumb>
    </div>

    <div class="navbar-right">
      <div v-if="userStore.deptName" class="dept-chip" :title="userStore.deptName">
        <el-icon><OfficeBuilding /></el-icon>
        <span>{{ userStore.deptName }}</span>
      </div>

      <el-dropdown trigger="click" @command="handleCommand">
        <div class="user-trigger">
          <div class="user-avatar">{{ avatarText }}</div>
          <div class="user-meta">
            <span class="user-name">{{ userStore.displayName }}</span>
            <span class="user-role">{{ roleText }}</span>
          </div>
          <el-icon class="user-caret"><ArrowDown /></el-icon>
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="profile">
              <el-icon><User /></el-icon>个人信息
            </el-dropdown-item>
            <el-dropdown-item command="logout" divided>
              <el-icon><SwitchButton /></el-icon>退出登录
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>

    <el-dialog v-model="profileVisible" title="个人信息" width="620px" append-to-body>
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="登录账号">{{ userStore.user.username || '-' }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ userStore.user.nickName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="所属部门">{{ userStore.user.deptName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="角色">
          <div style="display: flex; flex-wrap: wrap; gap: 6px">
            <el-tag v-for="role in userStore.roles" :key="role" size="small" effect="plain">{{ roleLabel(role) }}</el-tag>
            <span v-if="!userStore.roles.length" class="text-muted">-</span>
          </div>
        </el-descriptions-item>
      </el-descriptions>

      <div class="profile-section-title">修改密码</div>
      <el-form ref="passwordFormRef" :model="pwdForm" :rules="pwdRules" label-width="92px" @submit.prevent="submitPassword">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password autocomplete="current-password" placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password autocomplete="new-password" placeholder="6-32 位新密码" />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password autocomplete="new-password" placeholder="请再次输入新密码" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="profileVisible = false">关闭</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitPassword">修改密码</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 顶部导航：侧边栏折叠、面包屑（首页 / 目录 / 当前页）、个人信息与修改密码、退出登录
import { computed, nextTick, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Fold, Expand, OfficeBuilding, ArrowDown, User, SwitchButton } from '@element-plus/icons-vue'
import { useAppStore } from '@/stores/app'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import { findMenuTrail } from '@/router/dynamic'
import { updatePassword } from '@/api/auth'

const ROLE_LABELS = {
  super_admin: '超级管理员',
  pcs_director: '派出所所长',
  officer: '办案民警',
  dispatcher: '值班接警员',
  auditor: '数据共享审批员',
  analyst: '情报分析员'
}

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()
const userStore = useUserStore()
const permissionStore = usePermissionStore()

function roleLabel(code) {
  return ROLE_LABELS[code] || code
}

const breadcrumbs = computed(() => {
  if (route.path === '/dashboard') return [{ title: '首页' }]
  const crumbs = [{ title: '首页', to: { path: '/dashboard' } }]
  const trail = findMenuTrail(permissionStore.sidebarMenus, route.path)
  if (trail.length > 0) {
    trail.forEach((node) => crumbs.push({ title: node.meta.title }))
  } else if (route.meta && route.meta.title) {
    crumbs.push({ title: route.meta.title })
  }
  return crumbs
})

const avatarText = computed(() => {
  const name = userStore.displayName || '警'
  return name.slice(0, 1).toUpperCase()
})

const roleText = computed(() => {
  const names = userStore.roles.map(roleLabel)
  return names.length ? names.join(' / ') : '公安民警'
})

// ---------- 个人信息 / 修改密码 ----------
const profileVisible = ref(false)
const passwordFormRef = ref(null)
const pwdSaving = ref(false)
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 32, message: '新密码长度需在 6-32 位之间', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.newPassword) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

function openProfile() {
  pwdForm.oldPassword = ''
  pwdForm.newPassword = ''
  pwdForm.confirmPassword = ''
  profileVisible.value = true
  nextTick(() => {
    if (passwordFormRef.value) passwordFormRef.value.clearValidate()
  })
}

async function submitPassword() {
  if (!passwordFormRef.value) return
  try {
    await passwordFormRef.value.validate()
  } catch (error) {
    return
  }
  pwdSaving.value = true
  try {
    // 后端 PUT /auth/password 字段：oldPassword、newPassword
    await updatePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
    ElMessage.success('密码修改成功')
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
    pwdForm.confirmPassword = ''
    passwordFormRef.value.clearValidate()
  } catch (error) {
    // 错误提示已由请求拦截器统一弹出
  } finally {
    pwdSaving.value = false
  }
}

// ---------- 下拉命令 / 退出登录 ----------
function handleCommand(command) {
  if (command === 'profile') openProfile()
  else if (command === 'logout') handleLogout()
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定要退出当前账号吗？', '退出登录', {
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
      type: 'warning',
      closeOnClickModal: false
    })
  } catch (error) {
    return
  }
  await userStore.logout()
  permissionStore.resetRoutes()
  ElMessage.success('已安全退出')
  router.replace('/login')
}
</script>

<style scoped>
.navbar-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: var(--sp-header-height);
  padding: 0 16px;
  background: #fff;
}

.navbar-left {
  display: flex;
  align-items: center;
  min-width: 0;
  gap: 10px;
}

.nav-icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  color: #4b5b70;
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 8px;
  transition: background 0.15s ease, color 0.15s ease;
}

.nav-icon-btn:hover {
  color: var(--el-color-primary);
  background: #f1f5fb;
}

.navbar-breadcrumb {
  white-space: nowrap;
}

.navbar-breadcrumb :deep(.el-breadcrumb__inner) {
  font-weight: 400;
  color: #7c8aa0;
}

.navbar-breadcrumb :deep(.el-breadcrumb__item:last-child .el-breadcrumb__inner) {
  font-weight: 500;
  color: #1f2d3d;
}

.navbar-right {
  display: flex;
  align-items: center;
  flex-shrink: 0;
  gap: 14px;
}

.dept-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 10px;
  overflow: hidden;
  font-size: 12.5px;
  color: #4a5c75;
  white-space: nowrap;
  text-overflow: ellipsis;
  background: #f2f6fc;
  border-radius: 15px;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 6px;
  cursor: pointer;
  border-radius: 8px;
  outline: none;
  transition: background 0.15s ease;
}

.user-trigger:hover {
  background: #f5f7fb;
}

.user-avatar {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  font-size: 14px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(135deg, #3b82f6, #1d4ed8);
  border-radius: 50%;
}

.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.user-name {
  max-width: 110px;
  overflow: hidden;
  font-size: 13.5px;
  font-weight: 600;
  color: #1f2d3d;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-role {
  max-width: 150px;
  overflow: hidden;
  font-size: 11.5px;
  color: #8a97a8;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-caret {
  font-size: 12px;
  color: #8a97a8;
}

.profile-section-title {
  margin: 18px 0 12px;
  padding-left: 8px;
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
  border-left: 3px solid var(--el-color-primary);
}

@media (max-width: 1200px) {
  .dept-chip {
    display: none;
  }

  .user-role {
    display: none;
  }
}
</style>
