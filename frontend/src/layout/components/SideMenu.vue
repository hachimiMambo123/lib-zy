<script setup lang="ts">
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute } from 'vue-router'

import SideMenuItem from '@/layout/components/SideMenuItem.vue'
import { usePermissionStore } from '@/stores/permission'

const route = useRoute()
const permissionStore = usePermissionStore()
const { menuTree } = storeToRefs(permissionStore)

/** 折叠成图标条时由父布局传入（布局里的折叠按钮控制） */
defineProps<{ collapsed: boolean }>()

/** 菜单高亮跟随当前路由 */
const activeMenu = computed(() => route.path)
</script>

<template>
  <el-scrollbar class="side-menu">
    <!--
      折叠相关：collapse 由布局的折叠按钮控制；collapse-transition 关掉（Element Plus 的
      折叠动画同样依赖渲染帧，渲染被节流时会停在中间状态，见 layout/index.vue 的说明）；
      popper-offset 与线上一致——弹出子菜单离图标条 12px。
    -->
    <el-menu
      v-if="menuTree.length"
      :default-active="activeMenu"
      :collapse="collapsed"
      :collapse-transition="false"
      :popper-offset="12"
      popper-class="side-menu__popup"
      router
    >
      <SideMenuItem v-for="menu in menuTree" :key="menu.id" :menu="menu" />
    </el-menu>
    <!--
      菜单来自后端菜单树（sys_menu）。本期已实现的页面（主页、个人中心）都是框架级页面，
      业务页面落地前这里为空属预期，数据由「三、系统管理·菜单管理」维护。
    -->
    <p v-else class="side-menu__empty">暂无可见菜单</p>
  </el-scrollbar>
</template>

<style scoped>
.side-menu {
  flex: 1;
  min-height: 0;
  /* 深色侧栏配色对照线上系统：底 #2d4362，选中项 #3badf0 */
  --el-menu-bg-color: transparent;
  --el-menu-text-color: #ffffff;
  --el-menu-active-color: #ffffff;
  --el-menu-hover-bg-color: rgba(255, 255, 255, 0.12);
}

.side-menu :deep(.el-menu) {
  border-right: none;
}

/*
  只高亮当前所在的叶子菜单。父级目录不跟着上色（对照线上系统：选中「日志审计 → 文档变更日志」时，
  父级标题仍是侧栏底色 #2d4362；折叠成图标条后线上也不标父级），否则父级与子项同时是蓝底，
  看不出当前实际在哪一页。折叠态下"当前页在哪"由弹出子菜单里的白字项标记。
*/
.side-menu :deep(.el-menu-item.is-active) {
  background-color: #3badf0;
}

/*
  折叠成图标条：宽度按线上实测的 48px（Element Plus 默认 64px）。
  文字与箭头由 Element Plus 自己收起，这里只把左右内边距从 20px 收到 12px，
  图标即从 12px 处开始（线上也是 12px；我们的图标槽是 24px，因此在 48px 里正好居中）。
*/
.side-menu :deep(.el-menu--collapse) {
  width: 48px;
}

.side-menu :deep(.el-menu--collapse .el-sub-menu__title),
.side-menu :deep(.el-menu--collapse .el-menu-item) {
  padding-right: 12px;
  padding-left: 12px;
}

.side-menu__empty {
  margin: 24px 0 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.65);
  text-align: center;
}
</style>

<!--
  折叠后从图标条里弹出的子菜单。这段必须写成**全局**样式：Element Plus 把弹层 teleport 到 body，
  它既拿不到 .side-menu 上的 CSS 变量，也不带组件作用域，scoped 的 :deep() 选不中它，
  所以挂在 el-menu 的 popper-class（也就是这里的 .side-menu__popup）上。
  配色按线上实测的深色弹层：底 #232324、圆角 4px、上下内边距 4px、项高 36px、文字 #c9cdd4；
  当前页那一项在线上是用白字标记（不带底色），这里照做——折叠态下它是唯一的位置提示。

  注意 el-menu 的 popper-class 会同时落在 .el-popper 和内层 .el-menu--popup-container 上，
  两处都加内边距会叠成 8px，所以内边距统一写在最内层的 .el-menu--popup 上。
-->
<style>
/* 外壳：弹层带的是 is-light（浅色 tooltip）样式，这里按 2 个类的选择器把它盖成深色面板 */
.el-popper.side-menu__popup {
  padding: 0;
  background: #232324;
  border: none;
  border-radius: 4px;
  box-shadow: 0 4px 10px rgb(0 0 0 / 10%);
}

.side-menu__popup .el-menu--popup-container {
  padding: 0;
}

.side-menu__popup .el-menu--popup {
  min-width: 0;
  padding: 4px 0;
  background-color: #232324;
}

.side-menu__popup .el-menu-item {
  height: 36px;
  padding: 0 12px;
  font-size: 14px;
  line-height: 36px;
  color: #c9cdd4;
}

.side-menu__popup .el-menu-item:hover {
  color: #ffffff;
  background-color: rgba(255, 255, 255, 0.08);
}

.side-menu__popup .el-menu-item.is-active {
  font-weight: 400;
  color: #ffffff;
  background-color: transparent;
}
</style>
