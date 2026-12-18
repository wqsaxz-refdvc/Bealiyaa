import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
import 'element-plus/dist/index.css'
import '@/styles/index.css'

import App from './App.vue'
import router from './router'
import { setupRouterGuard } from './router/guard'
import { setupDirectives } from './directives'
import { ICON_COMPONENTS } from '@/utils/icons'

dayjs.locale('zh-cn')

const app = createApp(App)
const pinia = createPinia()

app.use(pinia)
app.use(ElementPlus, { locale: zhCn })

// 全局注册 Element Plus 图标，业务页可直接写 <el-icon><User /></el-icon>
Object.entries(ICON_COMPONENTS).forEach(([name, component]) => {
  app.component(name, component)
})

setupDirectives(app)

// 守卫必须在 app.use(router) 首次导航之前注册（Pinia 已安装，守卫内可安全使用 store）
setupRouterGuard()
app.use(router)

app.mount('#app')
