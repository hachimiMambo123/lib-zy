import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import 'element-plus/dist/index.css'
import '@/styles/index.css'

import App from '@/App.vue'
import { permissionDirective } from '@/directives/permission'
import router from '@/router'

const app = createApp(App)

// 菜单图标名由 sys_menu.icon 以字符串下发，需要按名字取组件，因此全量注册图标
for (const [name, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(name, component)
}

app.use(createPinia())
app.use(ElementPlus, { locale: zhCn })
app.use(router)
app.directive('permission', permissionDirective)

app.mount('#app')
