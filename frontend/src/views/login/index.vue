<template>
  <div class="login-page">
    <div class="login-decor decor-one"></div>
    <div class="login-decor decor-two"></div>
    <div class="login-grid"></div>

    <div class="login-shell">
      <section class="brand-panel">
        <div class="brand-top">
          <div class="brand-badge">警</div>
          <span class="brand-en">SMART POLICE SYSTEM</span>
        </div>

        <h1 class="brand-title">智慧公安<br />综合管理系统</h1>
        <p class="brand-desc">以数据驱动警务，以智能赋能实战</p>

        <ul class="brand-features">
          <li>
            <span class="feature-icon"><el-icon><Bell /></el-icon></span>
            <div>
              <strong>警情全流程闭环</strong>
              <span>接警、处警、结案一体化管理</span>
            </div>
          </li>
          <li>
            <span class="feature-icon"><el-icon><FolderOpened /></el-icon></span>
            <div>
              <strong>案件与人员关联研判</strong>
              <span>案件、人员、物品、场所关联分析</span>
            </div>
          </li>
          <li>
            <span class="feature-icon"><el-icon><Warning /></el-icon></span>
            <div>
              <strong>智能预警与处置</strong>
              <span>规则引擎实时扫描，处置流程可追溯</span>
            </div>
          </li>
          <li>
            <span class="feature-icon"><el-icon><Share /></el-icon></span>
            <div>
              <strong>跨部门数据共享</strong>
              <span>按需申请、审批、留痕，安全可控</span>
            </div>
          </li>
        </ul>

        <div class="brand-foot">公安信息化 · 智慧警务平台</div>
      </section>

      <section class="login-panel">
        <div class="login-card">
          <div class="login-card-head">
            <h2>欢迎登录</h2>
            <p>请使用分配的账号登录系统</p>
          </div>

          <el-form ref="formRef" :model="form" :rules="rules" size="large" @submit.prevent="handleLogin">
            <el-form-item prop="username">
              <el-input
                v-model="form.username"
                :prefix-icon="User"
                placeholder="请输入登录账号"
                clearable
                autocomplete="username"
                aria-label="登录账号"
              />
            </el-form-item>
            <el-form-item prop="password">
              <el-input
                v-model="form.password"
                type="password"
                :prefix-icon="Lock"
                placeholder="请输入登录密码"
                show-password
                autocomplete="current-password"
                aria-label="登录密码"
              />
            </el-form-item>

            <div class="login-options">
              <el-checkbox v-model="form.remember">记住登录状态</el-checkbox>
              <span class="login-demo-tip">演示账号：admin / 123456</span>
            </div>

            <el-button class="login-submit" type="primary" native-type="submit" :loading="loading">
              {{ loading ? '正在登录...' : '登 录' }}
            </el-button>
          </el-form>

          <div class="login-copyright">© 2026 智慧公安综合管理系统</div>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
// 登录页：校验表单 → 登录拿令牌 → 拉取 /auth/info 与 /auth/routers → 再跳转目标页。
// 这样进入布局时用户信息、权限与动态路由都已就绪，不会出现先空白再闪现菜单的情况。
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Bell, FolderOpened, Warning, Share } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import { getRemember } from '@/utils/auth'
import { safeRedirect } from '@/router/guard'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()

const formRef = ref(null)
const loading = ref(false)
const form = reactive({
  username: '',
  password: '',
  remember: getRemember()
})

const rules = {
  username: [{ required: true, message: '请输入登录账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入登录密码', trigger: 'blur' }]
}

async function handleLogin() {
  if (loading.value) return
  try {
    await formRef.value.validate()
  } catch (error) {
    return
  }

  loading.value = true
  let tokenObtained = false
  try {
    await userStore.login({ username: form.username, password: form.password, remember: form.remember })
    tokenObtained = true
    // 两个接口互不依赖，并行请求减少登录等待时间
    await Promise.all([userStore.fetchInfo(), permissionStore.generateRoutes()])
    ElMessage.success('登录成功')
    router.replace(safeRedirect(route.query.redirect))
  } catch (error) {
    // 登录接口关闭了拦截器提示（silentError），失败信息由这里展示；
    // 后续 info/routers 失败已由拦截器提示过，这里不再重复弹窗。
    if (!tokenObtained) {
      ElMessage.error((error && error.message) || '登录失败，请稍后重试')
    }
    // 清理可能已写入的令牌与动态路由，避免半登录状态残留
    permissionStore.resetRoutes()
    userStore.resetState()
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 24px;
  overflow: hidden;
  background: radial-gradient(circle at 15% 15%, #1b4fa8 0%, #0d2a57 38%, #07172e 100%);
}

.login-grid {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image:
    linear-gradient(rgba(120, 170, 255, 0.07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(120, 170, 255, 0.07) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.8), transparent 85%);
}

.login-decor {
  position: absolute;
  pointer-events: none;
  border-radius: 50%;
  filter: blur(4px);
}

.decor-one {
  top: -140px;
  right: -100px;
  width: 420px;
  height: 420px;
  background: radial-gradient(circle, rgba(59, 130, 246, 0.45), transparent 68%);
}

.decor-two {
  bottom: -180px;
  left: -120px;
  width: 520px;
  height: 520px;
  background: radial-gradient(circle, rgba(14, 165, 233, 0.28), transparent 68%);
}

.login-shell {
  position: relative;
  z-index: 1;
  display: flex;
  width: min(1080px, 94vw);
  overflow: hidden;
  background: rgba(9, 25, 52, 0.55);
  border: 1px solid rgba(130, 175, 255, 0.22);
  border-radius: 20px;
  box-shadow: 0 24px 60px rgba(2, 10, 25, 0.55);
  backdrop-filter: blur(8px);
}

.brand-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  padding: 44px 46px 34px;
  color: #fff;
}

.brand-top {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 38px;
}

.brand-badge {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  font-size: 19px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #3b82f6, #1d4ed8);
  border-radius: 10px;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.28), 0 4px 12px rgba(0, 0, 0, 0.25);
}

.brand-en {
  font-size: 12px;
  font-weight: 600;
  color: rgba(190, 215, 255, 0.78);
  letter-spacing: 2px;
}

.brand-title {
  margin: 0 0 14px;
  font-size: 38px;
  font-weight: 700;
  line-height: 1.28;
  letter-spacing: 2px;
  color: #fff;
  text-shadow: 0 4px 16px rgba(0, 20, 60, 0.45);
}

.brand-desc {
  margin: 0 0 30px;
  font-size: 15px;
  color: rgba(201, 220, 250, 0.82);
  letter-spacing: 1px;
}

.brand-features {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 0;
  margin: 0;
  list-style: none;
}

.brand-features li {
  display: flex;
  align-items: center;
  gap: 12px;
}

.feature-icon {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  font-size: 18px;
  color: #8fc0ff;
  background: rgba(59, 130, 246, 0.16);
  border: 1px solid rgba(120, 170, 255, 0.25);
  border-radius: 10px;
}

.brand-features strong {
  display: block;
  margin-bottom: 2px;
  font-size: 14px;
  font-weight: 600;
  color: #f0f6ff;
}

.brand-features div span {
  font-size: 12.5px;
  color: rgba(185, 208, 242, 0.7);
}

.brand-foot {
  margin-top: auto;
  padding-top: 28px;
  font-size: 12px;
  color: rgba(173, 198, 236, 0.5);
  letter-spacing: 1px;
}

.login-panel {
  display: flex;
  flex: 0 0 440px;
  align-items: center;
  padding: 38px 40px;
  background: #fff;
}

.login-card {
  width: 100%;
}

.login-card-head {
  margin-bottom: 26px;
}

.login-card-head h2 {
  margin: 0 0 8px;
  font-size: 24px;
  font-weight: 700;
  color: #16243a;
}

.login-card-head p {
  margin: 0;
  font-size: 13.5px;
  color: #8492a6;
}

.login-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: -4px 0 20px;
}

.login-demo-tip {
  font-size: 12px;
  color: #8a97a8;
}

.login-submit {
  width: 100%;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 2px;
  border-radius: 8px;
  box-shadow: 0 6px 16px rgba(31, 95, 219, 0.25);
}

.login-copyright {
  margin-top: 26px;
  font-size: 12px;
  color: #a3aebb;
  text-align: center;
}

@media (max-width: 960px) {
  .login-shell {
    width: min(440px, 94vw);
  }

  .brand-panel {
    display: none;
  }

  .login-panel {
    flex: 1;
    padding: 34px 28px;
  }
}

@media (max-height: 720px) and (min-width: 961px) {
  .brand-panel {
    padding: 30px 40px 24px;
  }

  .brand-top {
    margin-bottom: 20px;
  }

  .brand-title {
    font-size: 32px;
  }

  .brand-desc {
    margin-bottom: 18px;
  }

  .brand-features {
    gap: 10px;
  }

  .brand-foot {
    padding-top: 14px;
  }

  .login-panel {
    padding: 26px 36px;
  }

  .login-card-head {
    margin-bottom: 18px;
  }
}
</style>
