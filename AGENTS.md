# AGENTS.md — 企业图文档管理系统

> 本文件是本仓库的 AI 协作与开发指导书。任何在本仓库内工作的 AI Agent（以及新加入的开发人员）动手前先读完本文。
> 文件名用 `AGENTS.md` 是工具约定（自动发现），不是笔误。
> 最后更新：2026-10-26（补演示数据脚本、首页扩展字段与 UI/UX 改版说明）

---

## 硬规则（最高优先级，违反即返工）

> 以下四条是项目硬约束，任何情况下都不得违反。与本文档其他任何描述冲突时，**以本节为准**。编号 R1–R4 供后续引用。

### R1 照线上做，不要自我发挥

- **交互与口径**以线上系统为准：交互流程、按钮位置与名称、字段显示口径、状态取值与文案、提示语、列表列与筛选项，**一律以线上系统 `http://twd.mgkjhz.cn` 的实际表现为准**。需求文档没写清楚的地方，去线上系统看，而不是自己设计一套。
- **配色与整体页面布局允许有自己的风格**（2026-09-24 项目负责人确认）：颜色、留白、卡片与表格的排版不必逐值照搬线上，以"看得清、和本项目其它页面一致"为准。上一条的交互与口径不受此豁免，仍以线上为准。
- **线上没有、或线上看不到的东西**（例如线上库里没有待处理任务、拿不到某个按钮的形态）：按《软件需求规格说明书》《功能说明文档（用户版）》与本项目现有实现来定，**不要停在"待对照"上**；定下来的口径记到 `docs/待办清单.md` 第三节。
- 不新增线上系统没有的字段、按钮、页面、流程分支；不夹带"顺手优化"、不加未被要求的通用化设计、不提前做范围外的可扩展点。
- 冲突裁定：**表结构**以 `doc_center.sql` 为准；**交互、口径与功能行为**以线上系统为准（**配色与整体布局除外**，见上）；**做不做某个功能**以《功能模块与开发进度表》（第 2 节）为准。
- **只对照本期范围内的模块**。线上系统里含制造资料、审批平台、审批日志等本期明确不做的内容（见第 2 节），这些一律不对照、不实现、不预留。
- 若认为线上实现存在明显缺陷或风险，**先记录到 `docs/` 并提出，得到确认再动**；不要默默"修正"成自己认为合理的样子。

### R2 功能实现必须严谨有逻辑

- **状态流转必须穷举并闭环**：每个状态有哪些合法入口与出口要能列清，非法流转必须在服务端被拦下，不能只靠前端隐藏按钮。
- **事务与并发**：跨表写入必须同一事务；并发场景用唯一索引、乐观锁兜底，不允许"先查后写"裸奔（见第 6 节由表结构决定的写入规则）。
- **权限与数据范围必须在服务端落地**：每个接口都要能说清"谁能调、能看到哪些数据"，前端隐藏只是体验，不是权限。
- **边界条件必须处理**：空数据、重复提交、超长文本、超大文件、越权访问、并发冲突、外部依赖（数据库/对象存储）失败，都要有明确行为。
- **不留烂尾**：TODO/FIXME 必须登记到 `docs/待办清单.md`；不提交"暂时先这样"的临时代码。
- 提交前自问：这个功能的**输入、处理、输出、异常、回滚**分别是什么？答不上来就是没写完。

### R3 禁止对线上版本做任何修改性操作（只读）

- 线上系统 `http://twd.mgkjhz.cn` 是**参考环境，只读**。允许的操作只有：浏览器查看页面、查看已有数据的列表与详情、查看已上传文件的预览。
- **严禁**任何写入或变更，包括但不限于：新增／编辑／删除任何业务数据（文档、分类、扩展字段、标签、版本、用户、角色、部门、系统配置、审批单等）；上传、覆盖或删除文件；提交审批、审批通过／驳回、发布、作废、归档、回滚；停用或调整账号与角色权限（含改自己的密码与资料）；修改审批平台等任何配置；执行任何 SQL 写操作（INSERT / UPDATE / DELETE / DDL）；调用线上任何写接口。
- **不得用线上环境做开发自测**，所有验证一律在本地库与本地环境进行（见第 10 节）。
- 需要线上数据辅助调试时，**只允许只读导出或截图**，不得回写。
- （说明：用管理员账号登录以便查看页面本身是允许的；登录会在 `sys_login_log` 留一条记录，这不属于"修改业务数据"。数据库层面的连接本次未授权，如需只读查询须另行确认。）

### R4 允许（并鼓励）对照线上版本开发

- 开发过程中应当打开线上系统逐页对照：左侧菜单结构、列表列与筛选项、表单字段与校验提示、状态与操作按钮的联动、详情页各页签、空态与错误提示。
- 对照结果记录到 `docs/页面清单.md`：**菜单路径 → 页面 → 关键交互与字段**，作为开发与验收的共同依据。
- 只对照**结构与交互**，不要照搬线上系统里的敏感值（密钥、Token、真实客户数据、真实文件内容）。
- 对照与第 5 节的优先级配合使用：结构看 `doc_center.sql`，行为看线上，范围看进度表。

---

## 1. 项目是什么

面向制造型企业的**图纸与文档一体化管理平台**：完成技术资料与业务文件的分类归档、统一台账、版本管理、访问权限、审批流转与操作审计。

- 线上参考系统：<http://twd.mgkjhz.cn>（管理员账号 `admin`；**口令不入库**，需要时向项目负责人索取）。它是**交互细节与字段显示口径的参考实现**；需求文档描述不够具体时，以线上系统的实际表现为准。
- 交付形态：前后端分离 Web 系统，后端 REST 接口 + 前端单页应用，文件存对象存储。

---

## 2. 本期范围：做什么、不做什么

### 做（10 个模块 / 58 项原定子功能，另含 2026-12-11 用户确认的站内通知追加项）

| 模块 | 子功能数 | 主要内容 |
|---|---|---|
| 一、登录认证与个人中心 | 6 | 登录、密码显隐、会话与权限加载、退出、个人中心 |
| 二、首页工作台 | 4 | 指标卡片、文件类型分布、近 7 日趋势、操作类型分布 |
| 三、系统管理 | 11 | 用户、部门、菜单、角色与数据范围、系统配置 |
| 四、文档中心·分类与扩展字段 | 7 | 分类树维护、分类权限、扩展字段定义与继承 |
| 五、文档中心·台账与文档详情 | 11 | 台账查询、新增/编辑/归档/作废、详情各页签、标签 |
| 六、文档中心·版本规则与权限规则 | 4 | 版本号规则、分类/文档级权限规则 |
| 七、审批流程 | 3 | 审批任务列表、任务处理、任务刷新与状态 |
| 八、日志审计 | 5 | 登录日志、操作日志、文档访问日志、文档变更日志 |
| 九、文件服务 | 4 | 通用上传、文件查询、预览/下载链接、在线预览 |
| 十、开放接口 | 3 | 开放分类树、组合查询文档、结果过滤与调用约束 |

**追加需求（2026-12-11）**：审批提交通知当前审核候选人、审批结论通知发起人并展示意见、发布通知当前有权查看文档的用户；顶部通知入口、未读数、历史列表与已读管理。该追加项由用户明确授权，不改变原 58 项的历史统计。

**追加需求（2026-12-20）**：每日北京时间 09:00 及应用启动时检查异常账号，向启用超管发送站内汇总提醒。按已确认设计检查 90 天未登录、资料不完整、账号状态异常和角色组合可能过宽；正常停用账号排除，只提醒人工检查，不改变账号权限。通知可不关联文档/版本，旧库执行 `scripts/upgrade-account-check-notifications.sql`。规则与验收见工程文档，本追加项不改变原 58 项统计。

逐项明细见 `企业图文档管理系统/企业图文档管理系统_功能模块与开发进度表.xlsx`（116 行任务，含前端/后端两行）。

### 推进顺序（已确认，按此开发）

进度表里的模块编号是**范围编号**（一～十），**不是开发顺序**。实际推进按下面这张表，顺序由依赖决定：
先有账号与导航（一、三），再有文件与文档地基（九、四、六），然后是文档主流程与审批（五、七），
最后才是需要业务数据才有意义的部分（八、十、二）。每完成一个模块：在进度表标记状态、更新 `docs/页面清单.md`
的线上对照结果、把新增的未完成项登记到 `docs/待办清单.md`。

| 顺序 | 模块 | 为什么排在这 |
|---|---|---|
| 1 | 一、登录认证与个人中心 | 已完成。系统入口，其余模块的接口都要带登录态 |
| 2 | 三、系统管理 | 已完成。用户、部门、角色（数据范围）、菜单、系统配置是权限与导航的地基；菜单数据录入后左侧导航才真正可用，也才谈得上逐页对照 |
| 3 | 九、文件服务 | 已完成。通用上传与预览／下载链接是文档版本（五）和开放接口（十）的前置；先做掉，五就不必自己搓上传 |
| 4 | 四、文档中心·分类与扩展字段 | 已完成。文档必须有归档分类；扩展字段与分类权限在这里定义，是四之后所有文档能力的前提 |
| 5 | 六、文档中心·版本规则与权限规则 | 已完成。五生成版本号、判定文档可见性都要用这两套规则，因此要先于五 |
| 6 | 五、文档中心·台账与文档详情 | 已完成。文档主流程，依赖 四／六／九；审批相关的两处入口（版本行的「提交审核」、详情的「审批流程」页签）已随第 7 步模块七接入 |
| 7 | 七、审批流程 | 已完成。只做本地审批：提交审核 → 审批任务 → 通过／驳回 → 回写文档与版本状态 |
| 8 | 八、日志审计 | 已完成。登录日志、操作日志、文档访问日志、文档变更日志四个只读查询页；文档类日志按文档可见性裁剪 |
| 9 | 十、开放接口 | 已完成。免登录查询已发布分类树与文档（`/open/api/**`），不含制造图纸查询；不加鉴权，靠网络访问控制限定范围 |
| 10 | 二、首页工作台 | 已完成。4 个指标卡片与 3 个图表全部取自文档、版本、审批与日志；口径见 `docs/接口说明.md` 第 12 节 |

**本期 10 个模块（一～十）按上表顺序已全部落地**：进度表 116 行任务全部标记完成。
后续新增需求或修缺陷时，仍按本节的硬规则办（结构看 `doc_center.sql`、范围看进度表、行为看线上）。

顺序要调整时，先改本节并写明原因，不要默默跳序。

### 不做（明确排除）

- **制造资料**：品号维护、工艺路线、ERP 同步监控 —— 以及 `mfg_*`、`int_*` 全部表。
- **审批平台**：企业微信／钉钉对接、外呼审批、回调接收、审批日志页面 —— 以及 `wf_provider_config`、`wf_approval_event`。本期只做**本地审批**（`provider_type = 1`）。
- **ERP（SQL Server）**的任何读取与写入。
- 分类中的「品号资料／工艺资料」两个固定根分类。
- 开放接口中的「制造图纸查询」（按品号/工艺查图纸）。

范围内没有的功能，一律不要实现、不要预留半成品。想加先说。

---

## 3. 技术栈与运行环境

| 层 | 选型 |
|---|---|
| 后端 | Java 21 + Spring Boot 3.x + Maven，MyBatis-Plus，Jakarta Validation |
| 前端 | Vue 3 + TypeScript + Vite + Element Plus + Pinia + Vue Router + Axios |
| 数据库 | MySQL 8.0，库名 `doc_center`，utf8mb4 / `utf8mb4_0900_ai_ci` |
| 文件存储 | MinIO（S3 兼容），预览与下载走预签名 URL |
| 缓存/会话 | Redis（登录态、Token、字典缓存） |
| 认证 | JWT 无状态；权限标识与 `sys_menu.permission_code` 对齐 |
| 部署 | 单体应用 + Nginx（静态资源与 `/api` 转发），单机可部署 |

**本机开发环境已配好**（详见 `docs/部署说明.md`）：

| 组件 | 版本 | 监听 | 说明 |
|---|---|---|---|
| MySQL | 8.0.43（绿色版） | 127.0.0.1:**3307** | 本机 3306 是另一个项目的 5.7，**不要动**；库 `doc_center` 已建好，原结构 35 张表；通知追加项增加 `sys_notification` |
| Redis | 5.0.14（已有服务） | 127.0.0.1:**6380** | 带密码，非 6379 |
| MinIO | RELEASE.2025-09-07 | 127.0.0.1:**9000**（控制台 9001） | 无服务，用脚本启停 |
| JDK / Maven / Node | Temurin 21.0.8 / 3.9.14 / 22.16 | — | 均符合技术栈要求 |
| 后端服务 | — | 127.0.0.1:**8080** | `cd backend && mvn spring-boot:run` |
| 前端开发服务 | — | **localhost:5173** | `cd frontend && npm run dev`；Vite 只监听 IPv6 localhost，`127.0.0.1:5173` 连不上 |

- 启停：`scripts\start-env.cmd` / `scripts\status-env.cmd` / `scripts\stop-env.cmd`——**本机自用的 Windows 脚本，
  不在仓库里**（`.gitignore` 排除了 `scripts/*.cmd`，因为里面写死了本机安装路径）；MySQL 与 MinIO 不是
  Windows 服务，**重启电脑后要重新执行 start**。仓库里 `scripts/` 放跨平台的初始化与升级 SQL。
- 连接凭据写在 **`.env.local`**（已 gitignore，不提交）；脚本 `.cmd` 本身不含密码。
- MySQL 8 客户端封装：`mysql8` / `mysqldump8` / `mysqladmin8`（在 PATH 上）。

> ⚠️ **MySQL 版本**：目标库是 **8.0**，本机 5.7 与 8.0 并存。`doc_center.sql` 用的 `utf8mb4_0900_ai_ci` 是 8.0 才有的，**导入 5.7 会失败**。开发一律连 3307，不要为了迁就 5.7 去改 `doc_center.sql` 的字符集与排序规则。

---

## 4. 仓库结构（约定）

### 4.1 完整目录树

```
LibZY/                               ← Git 仓库根（见第 12 节）
├── AGENTS.md                        # 本文：开发规范与硬规则
├── README.md                        # 给使用者的入口：本地启动、测试构建、生产部署、文档索引
├── .gitignore                       # 构建产物 / 依赖 / 敏感配置 / 临时渲染件（完整清单见第 12.3 节）
├── .env.local                       # 本机凭据与端口（**不入库**，键名见 `docs/部署说明.md`）
│
├── 企业图文档管理系统/                # 需求与进度资料（除进度表状态列外只读）
│   ├── 企业图文档管理系统_软件需求规格说明书.docx
│   ├── 企业图文档管理系统_功能说明文档_用户版.docx
│   ├── 企业图文档管理系统_功能模块与开发进度表.xlsx
│   ├── doc_center.sql               # **数据库结构唯一依据**（原 35 张表 + 用户确认的通知表）
│   └── _生成脚本/                    # 进度表生成脚本（build.py + content.py，改范围时用脚本重建）
│
├── docs/                            # 四份工程文档，命名固定
│   ├── 部署说明.md                   # 环境搭建、组件版本、端口、已知坑
│   ├── 接口说明.md                   # 全部接口、权限口径、业务规则、取数口径
│   ├── 页面清单.md                   # 页面清单与线上对照记录（R4 的产物）
│   └── 待办清单.md                   # 未完成项 / 待对照项 / 已定口径 / 会被问到的现象
│
├── scripts/                         # 只放**跨平台**的东西，保证别的系统也能用
│   ├── init-local-data.sql          # 本地初始化数据：部门、角色、账号、菜单、系统配置
│   ├── upgrade-notifications.sql    # 既有库增加站内通知表
│   └── seed-demo-data.py            # 可重复执行的演示数据：文档、版本、文件、审批与日志
│                                    # 启停脚本是本机自用的 .cmd，不入库（见第 3 节与 12.3 节）
│
├── backend/                         # Spring Boot 3（Java 21，Maven 坐标 com.twd:doccenter）
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/twd/doccenter/
│       │   ├── DocCenterApplication.java
│       │   ├── common/              # api（统一响应）/ constant（状态字典）/ dto / exception / health / tx / web
│       │   ├── config/              # MyBatis-Plus、Redis、MinIO、WebMvc、PasswordEncoder…
│       │   ├── security/            # JWT、登录态、@RequiresPermission
│       │   └── module/              # 业务模块，每个模块内部固定分层：
│       │       ├── auth/            #   controller（参数校验 + 权限注解）/ service（业务与事务边界）/
│       │       ├── system/          #   mapper（MyBatis-Plus，复杂 SQL 写 XML）/ entity / dto / vo
│       │       ├── document/        #   （模块三、四、五、六：分类、扩展字段、台账、版本与权限规则）
│       │       ├── file/            #   （模块九：文件服务）
│       │       ├── workflow/        #   （模块七：本地审批）
│       │       ├── notification/    #   （站内审批与发布通知，用户 2026-12-11 追加）
│       │       ├── audit/           #   （模块八：四类日志）
│       │       ├── dashboard/       #   （模块二：首页工作台）
│       │       └── open/            #   （模块十：开放接口，`/open/api/**` 免登录）
│       ├── main/resources/
│       │   ├── application.yml      # 公共与非敏感配置（端口、上传上限、预签名有效期、放行路径）
│       │   ├── application-local.yml(.example)   # 连接凭据与密钥（**真文件不入库**）
│       │   └── mapper/**/*.xml      # 各模块的复杂 SQL
│       └── test/java/com/twd/doccenter/          # `*Test` 单测（不依赖外部环境）
│                                                 # `*ApiTest` 本地环境接口测试（需 TWD_LOCAL_ENV=true）
│
└── frontend/                        # Vue 3 + TS + Vite（包名 doc-center-web）
    ├── package.json / vite.config.ts / tsconfig.json / index.html
    ├── .env.development / .env.production        # 公开配置（VITE_*，例外入库）
    ├── public/                                    # 静态资源（favicon）
    └── src/
        ├── main.ts / App.vue
        ├── api/           # 按后端模块拆：request.ts（axios 封装）+ 各模块接口函数
        ├── components/    # 通用组件：FileUpload / FilePreviewDialog / PermissionActionList / FilterLayout
        ├── composables/   # 组合式复用逻辑（useSession）
        ├── constants/     # 状态字典与选项（与后端 common/constant 对齐）
        ├── directives/    # v-permission
        ├── layout/        # 布局：index.vue + SideMenu / SideMenuItem / TabsBar / UserMenu
        ├── router/        # 静态路由 + 守卫（业务路由由后端菜单树动态注册）
        ├── stores/        # Pinia：user / permission / tabs
        ├── styles/        # 全局样式
        ├── types/         # 与后端 VO/DTO 一一对应的类型
        ├── utils/         # 小工具（token 存取等）
        └── views/         # 页面：目录按业务域分，**目录名与菜单路径的语义一致**，
                           # 路径用复数、目录用单数（`/system/users` ↔ `views/system/user/index.vue`）
```

### 4.2 命名口径（已确认，不要再改）

| 项 | 取值 |
|---|---|
| 基础包名 | `com.twd.doccenter` |
| Maven groupId / artifactId | `com.twd` / `doccenter` |
| 数据库名 | `doc_center`（与 `doc_center.sql` 一致；表名前缀 `sys_` / `doc_` / `wf_` 与此无关） |

**跨层引用的名字是"承重"的，改名要连带改数据**（这几处最容易踩）：

| 名字 | 谁在引用 | 改名时要一起改 |
|---|---|---|
| `sys_menu.component`（如 `system/user/index`） | 前端 `views/` 下的**视图路径**：`import.meta.glob('../views/**/*.vue')` 按它找组件 | 菜单数据（`sys_menu`）+ `scripts/init-local-data.sql` |
| `sys_menu.path`（如 `/system/users`） | 前端路由与左侧菜单、顶部标签 | 菜单数据 + 页面清单文档 |
| `sys_menu.icon` | Element Plus 图标名（全局注册，按名字取组件） | 图标名要与 `@element-plus/icons-vue` 里的名字一致 |
| Java 包名 | 与 `src/main/java` 下的**目录结构**一一对应 | 目录 + 所有 import + `package` 声明 |
| `.env.local` 的键名 | `scripts/*.cmd`、`application-local.yml.example` 的注释映射 | 三者要同步 |
| `doc_center.sql` 表名 / 列名 | 实体与 Mapper XML | 结构文件本身（**非必要不改**，见第 11 节） |

命名风格约定：数据库 `snake_case`、Java `camelCase`、前端组件 `PascalCase`、前端页面一律 `index.vue`（同一目录里的第二个页面才另起名，如 `doc/document/detail.vue`）、文档用四字中文名（`部署说明.md` 等）。

两处**跨层名字不同但都是有意保留**的（看起来像不一致，别"顺手"统一）：

- **模块八**：库里与菜单里叫「日志审计」，所以前端是 `views/log/**`、菜单路径 `/log/*`（页面标题也是"登录日志/操作日志…"）；后端模块目录叫 `audit`（对齐需求 M08 的叫法）。前端 `api/audit.ts`、`types/audit.ts` 跟的是后端叫法。
- **模块九**：后端是 `module/file`（`/api/files/**`），前端组件叫 `FileUpload` / `FilePreviewDialog`；权限标识沿用文档模块的 `doc:document:*`（线上没有独立的文件权限位，见 `docs/页面清单.md` 第 7 节）。

`common` / `config` / `security` 这些**框架级**代码不放进 `module/`；`module/` 下按业务域分包，域内固定 `controller / service / mapper / entity / dto / vo` 六层，不跨层调用（controller 不直接调 mapper）。

注意：线上系统地址 `twd.mgkjhz.cn` 只是参考环境，**不要**把它的公司域名写进包名、artifactId、数据库名、页面标题或任何交付物。

---

## 5. 权威依据与优先级

出现歧义时按下列顺序裁定，序号靠前者优先：

1. **`doc_center.sql`** —— 表名、字段、索引、注释。数据库结构不得凭空发明。
2. **《功能模块与开发进度表》** —— 本期做哪些、不做哪些，以及进度。
3. **线上系统 `http://twd.mgkjhz.cn`** —— 页面行为、交互流程、字段显示与文案的**首选参照**（照做，不自我发挥；只读，不得修改）。
4. **《软件需求规格说明书》（V1.0，模块 M01–M11，需求编号 M01-001 起）** —— 功能条目与业务规则的文字依据，用于解释线上行为。
5. **《功能说明文档（用户版）》** —— 页面用途、操作结果、注意事项与状态含义。

> 使用这条顺序时配合 R1–R4：**结构**看第 1 条，**范围**看第 2 条，**行为与界面**看第 3 条；第 4、5 条用于理解"为什么这么做"。第 3 条只用于本期范围内（第 2 节）的模块，线上系统中本期不做的部分不对照。

---

## 6. 数据模型

### 在用表（27 张）

- **系统管理与通知（11）**：`sys_user`、`sys_dept`、`sys_role`、`sys_user_role`、`sys_role_menu`、`sys_role_dept_scope`、`sys_menu`、`sys_config`、`sys_login_log`、`sys_oper_log`、`sys_notification`
- **文档中心（12）**：`doc_category`、`doc_category_field`、`doc_document`、`doc_document_ext`、`doc_version`、`doc_version_rule`、`doc_file_object`、`doc_permission_rule`、`doc_tag`、`doc_document_tag`、`doc_access_log`、`doc_change_log`
- **审批流程（4）**：`wf_business_record`、`wf_approval_instance`、`wf_approval_task`、`wf_approval_log`

本期**不得使用**的表：`mfg_item`、`mfg_process_route`、`mfg_process_route_detail`、`mfg_item_document`、`mfg_process_document`、`int_erp_sync_run`、`int_erp_sync_error`、`wf_provider_config`、`wf_approval_event`。

### 状态字典（前后端、文案、判空逻辑必须一致，禁止自造码值）

| 字段 | 取值 |
|---|---|
| 用户/部门/角色/菜单/配置/分类/字段 状态 | 1 启用，0 停用 |
| 角色数据范围 `sys_role.data_scope` | 1 本人，2 本部门，3 本部门及下级，4 全部，5 自定义部门 |
| 菜单类型 `menu_type` | 1 目录，2 菜单，3 按钮，4 接口 |
| 分类字段类型 `field_type` | 1 文本，2 数字，3 日期，4 下拉，5 布尔 |
| 文档状态 `doc_document.status` | 1 草稿，2 待审核，3 已发布，4 已作废，5 已归档 |
| 访问策略 `access_policy` | 1 公开，2 继承分类，3 自定义 |
| 密级 `confidentiality_level` | 1 普通，2 内部，3 受限，4 机密 |
| 受控级别 `control_level` | 1 非受控，2 受控 |
| 锁定状态 `lock_status` | 0 未锁定，1 已锁定 |
| 来源类型 `source_type` | 1 内部文件，2 外来文件 |
| 版本状态 `doc_version.status` | 1 草稿，2 待审核，3 已发布，4 已驳回，5 已作废 |
| 版本类型 `version_type` | 1 初版，2 修订版，3 回滚生成版 |
| 文件上传状态 `file_upload_status` | 0 待上传，1 上传中，2 上传成功，3 上传失败 |
| 版本号规则 `rule_type` | 1 字母递增，2 主版本递增，3 主次版本递增，4 日期+流水，5 手工输入（正则校验），6 自定义预留 |
| 权限规则目标 `target_type` | 1 分类，2 文档 |
| 权限规则主体 `subject_type` | 1 角色，2 部门，3 用户 |
| 文档访问类型 `access_type` | 1 查看详情，2 在线预览，3 下载原件，4 下载受控件，5 查看历史版本 |
| 变更类型 `change_type` | `CREATE_DOC`、`UPDATE_META`、`UPLOAD_VERSION`、`PUBLISH`、`VOID`、`ROLLBACK`、`SUBMIT_APPROVAL`、`APPROVE`、`REJECT` |
| 业务审核状态 `wf_business_record.status` | 1 待发起，2 审核中，3 已通过，4 已驳回，5 已撤回，6 已关闭，7 异常 |
| 审核实例状态 `wf_approval_instance.status` | 1 待提交，2 提交中，3 审核中，4 已通过，5 已驳回，6 已撤回，7 已关闭，8 异常 |
| 提交状态 `submit_status` | 1 未提交，2 提交中，3 提交成功，4 提交失败 |
| 审核任务状态 `wf_approval_task.task_status` | 1 待处理，2 已通过，3 已驳回，4 已转交，5 已撤回，6 已取消，7 已跳过 |
| 审核动作 `wf_approval_log.action_type` | `CREATE`、`SUBMIT`、`APPROVE`、`REJECT`、`RECALL`、`CALLBACK`、`SYNC`、`CLOSE`、`ERROR` |

### 由表结构决定的写入规则（踩过就会出脏数据，务必照做）

- `wf_business_record.active_business_id` 是**生成列**（`status in (1,2)` 时等于 `business_id`），配合唯一索引 `uk_wf_business_record_active` 保证「同一业务对象同时只允许一个进行中审核」。发起审批**依赖数据库唯一约束**兜底，捕获冲突后提示"已有进行中的审核"，不要只在应用层查一次。
- `doc_version` 的 `(document_id, version_no)`、`(document_id, version_seq)` 均为唯一索引：新版本序号须在文档内递增，并发冲突靠唯一索引兜底并重试，不要用 `max(seq)+1` 裸奔。
- 同一文档只能有一条 `is_current = 1` 的版本；发布新版本时必须在**同一事务**内更新 `doc_version.is_current` 与 `doc_document.current_version_id`、`latest_version_no`。
- `doc_document_ext` 唯一索引 `(document_id, field_id)`：保存扩展字段值用 upsert 语义。
- `doc_file_object.object_key` 全局唯一：`object_key` 必须含 UUID，禁止用可重复的业务名拼路径。
- 乐观锁字段：`doc_document.version`、`wf_approval_instance.version`、`wf_approval_task.version`。更新时带版本号并校验影响行数，冲突要重试或明确报错。
- `created_at` / `updated_at` 由数据库默认值维护（`DEFAULT CURRENT_TIMESTAMP` / `ON UPDATE`），实体插入时不要手工覆盖。
- 日志类表（`sys_login_log`、`sys_oper_log`、`doc_access_log`、`doc_change_log`、`wf_approval_log`）**只插入，不更新不删除**。
- `doc_document.parent_document_id` 上有外键（`fk_doc_document_parent`，RESTRICT）：删除父文档前先处理子文档关系。

---

## 7. 关键业务规则（必须实现，不得简化）

### 权限模型

- 三层控制：**菜单范围 + 部门数据范围 + 文档访问策略**。
- 数据范围取 `sys_role.data_scope`；取值 5（自定义部门）时以 `sys_role_dept_scope` 为准。
- 文档访问策略 `access_policy`：公开 / 继承分类 / 自定义。文档级规则与分类级规则同时存在时，以文档级优先；规则明细在 `doc_permission_rule`，主体可为角色、部门或用户，动作含查看、下载、上传版本、编辑元数据、发布、审核、作废。
- 前端按 `permission_code` 控制按钮显隐，**后端必须再校验一次**，不得只靠前端隐藏。
- 账号停用、重置密码、角色权限调整后旧会话必须失效，重新登录后按最新权限加载。

### 文档与版本生命周期

- 文档：草稿 → 待审核 → 已发布 →（已作废 / 已归档）。历史资料优先归档或作废，**不要用删除代替**；删除前确认无审计保留要求。
- 文档台账存主数据，文件内容挂在版本上；评价一份文档的核心信息是分类、所属部门、负责人、访问策略、密级、管控级别。
- 版本号由分类绑定的 `doc_version_rule` 生成：字母递增、主版本递增、主次版本递增、日期+流水、手工输入（受 `allow_manual_input` 与 `regex_pattern` 约束）。
- 归档与作废、发布、回滚都要写 `doc_change_log`（含 `before_json` / `after_json` 快照）。

### 审批（仅本地审批）

- 流程：提交审核 → `wf_business_record`（状态 2 审核中）+ `wf_approval_instance` + `wf_approval_task` → 通过 / 驳回 → 回写文档与版本状态。
- **驳回必须填写审批意见**；驳回后版本状态置 4 已驳回，申请人修改后可重新提交。
- 每个动作写 `wf_approval_log`（含动作类型、来源、操作人、前后状态、结果、意见），前后状态不得留空。
- 一个业务对象同时只允许一个进行中审核（见上节唯一索引规则）。
- **业务对象是文档版本**：业务单号取文档编号、业务标题取"文档名称 + 版本号"，`business_id` 存版本ID；
  重新提交（被驳回后）新建业务单与新实例，历史单据原样保留。
- **状态流转（已实现，别再另立一套）**：提交审核 版本草稿/已驳回 → 待审核、文档草稿 → 待审核
  （已发布的文档**保持已发布**，在用的版本仍有效）；审批通过 版本回草稿 + `approval_status = 2 审批通过`
  （`autoPublishAfterApproved = 1` 时改为直接发布并设为当前版本）；驳回 版本 → 已驳回；
  **文档作废／归档时同一事务关闭它名下进行中的审核**（单据 6 已关闭、实例 7 已关闭、任务 6 已取消、
  版本退回草稿）。审核中的版本**不能直接发布**。
- 权限：提交审核用权限规则里的**上传版本**动作 + 权限标识 `doc:document:submitApproval`；
  处理用**可审核**动作 + `workflow:instance:approve` / `workflow:instance:reject`（超管恒可审，
  允许自审）。细节见 `docs/接口说明.md` 第 9 节。

### 首页工作台（数据看板）

- 取数一律**复用其它模块的表与口径**，不另立一套统计：今日操作流水 = 当天操作日志条数、
  文档总数与各类型文件数量按**文档可见性**裁剪、当日上传文档与趋势的「上传数」都以"新增版本"为准、
  访问量取文档访问日志、当日审批数量取审批日志的通过/驳回动作。数字要与"点进去的页面对得上"。
- 首页另外返回文档状态分布、当前用户的待办审批、最近更新文档与最近文档动态，用于登录后的工作入口；
  这些列表同样复用文档可见性与审批任务口径，不另建统计表。
- **环比**是 `(本期-上期)/上期` 的百分比；上期为 0 而本期有值记 **+100%**，两期都为 0 记 0%。
- `/api/dashboard` **只要求登录、不要求权限标识**（首页是登录后的落地页）；页面上不加刷新按钮，
  重新进入首页即重新取数。细节见 `docs/接口说明.md` 第 12 节。

### 分类与扩展字段

- 分类树由 `parent_id` 自关联；分类绑定的版本规则是其下文档的默认版本规则。
- 字段定义可继承（父分类的启用字段在全部后代分类生效），**字段值不继承**。
- 必填字段在保存文档、提交审批前必须补齐；字段停用后不再要求录入。

### 审计

- 登录成功与失败都写 `sys_login_log`（含 IP、User-Agent、失败原因）。
- 关键写操作写 `sys_oper_log`（模块、业务类型、业务 ID、操作结果、错误信息、**操作人姓名**，不要传登录账号）；
  不向前端暴露底层请求细节（查询里不 SELECT `request_uri` / `request_method`）。
- 文档的查看详情 / 在线预览 / 下载原件 / 下载受控件 / 查看历史版本写 `doc_access_log`（`access_type` 1–5）；
  查看详情在 `DocumentService.detail` 里写（`version_id` 留空）。字典里的 5「查看历史版本」目前没有入口、
  不产生记录（见 `docs/待办清单.md`）。
- 文档生命周期变化写 `doc_change_log`，含变更摘要与前后快照。
- **四类日志由模块八提供只读查询页**：登录日志与操作日志按权限标识把关、看全部记录；
  文档访问日志与文档变更日志还要按**文档可见性**（部门数据范围 + 访问策略 + 权限规则）裁剪——
  看不见的文档，它的访问与变更记录也不可见。四个 `<select>` 都只查不写，不提供任何增删改入口。
- 时间范围查询按日期收（开始日期 00:00:00、结束日期 23:59:59.999），别把日期直接丢给 SQL 比较，
  否则结束日期当天的记录会被漏掉。

### 文件服务

- 上传成功后必须回填 `doc_version.file_id`（预览件回填 `preview_file_id`），并维护 `file_upload_status` 与 `file_upload_error`。
- 预览与下载链接用 MinIO 预签名，短有效期；能否预览、能否下载以权限判定为准。
- **文件接口是两层把关**：权限标识（`doc:document:view/preview/download`）之后还要过文档级判定
  （可见性 + 该文档上的预览/下载动作，复用模块六的判定，文件模块不另写规则）。
  文件**还没回填到版本**时（通用上传后的中间态）没有文档可判：**只允许上传人自己取、超管放行**，
  否则拿 fileId 就能枚举到别人尚未归档的临时文件。细节见 `docs/接口说明.md` 第 8.1 节。
- 大文件：单文件大小上限读 `sys_config`（上传限制为可配置项），按需实现分片或断点续传。

### 开放接口

- 免登录，仅开放接口路径放行（`/open/api/**`）。
- **只返回**未删除、文档状态 = 3 已发布、且当前版本原文件 `file_upload_status = 2` 的文档。
- 分页每页有上限（默认 100，硬上限 200），返回临时预览 / 下载链接。
- 与现有实现保持一致：应用层不校验调用方身份，靠网络访问控制限定范围。**不要擅自加鉴权**而破坏调用方约定；确需加鉴权先确认。
- 已实现的三个接口：`GET /open/api/categories`（启用分类树 + 每类可搜索字段，字段含继承）、
  `GET /open/api/documents`（简单条件）、`POST /open/api/documents/query`（含自定义字段组合）。
  分类编码**精确匹配**、不做子树；分页越界直接 400（不静默截断）。
- **开放接口不写 `doc_access_log`**：调用方没有身份，而该表 `operator_user_id` 不允许为空，
  硬写只会留下假的操作人；访问留痕交给网络层。可预览格式的判定复用 `FileService.isPreviewable`，
  不要在开放接口里另写一份。细节见 `docs/接口说明.md` 第 11 节。

---

## 8. 编码与接口规范

- REST 风格，统一前缀 `/api`（开放接口 `/open/api`）；统一响应体 `{ code, message, data }`，分页统一 `{ records, total, pageNum, pageSize }`。
- 分层：controller（参数校验 + 权限注解，不写业务）/ service（业务逻辑与事务边界）/ mapper（MyBatis-Plus，复杂查询写 XML）/ entity、dto、vo 分离。controller 不得直接调 mapper。
- DTO 用 Jakarta Validation 注解，错误信息用中文；全局异常处理统一转响应体，不向前端抛堆栈。
- 一次业务写入跨表时必须在 service 上开事务；失败整体回滚，并保留失败日志。
- 命名：数据库 `snake_case`，Java `camelCase`，前端组件 `PascalCase`；时间字段统一 `LocalDateTime`，接口传输 ISO8601 字符串。
- 前端：路由与左侧菜单由后端返回的菜单树动态生成；统一「左侧菜单 + 顶部多标签 + 中间工作区」布局，多标签用 `keep-alive` 缓存并按权限过滤；axios 拦截 401 跳登录页（登录后回跳原目标页）、403 提示无权限。
- 带筛选的列表页统一使用 `FilterLayout`：卡片标题 + 右侧操作按钮，主筛选单行，更多条件在下方展开；不要在各页面重新手写 inline 筛选布局。
- 不引入范围外的重量级依赖（工作流引擎、消息队列、微服务框架等）。本项目是单体应用。

---

## 9. 常用命令

> 下面是**本机（Windows）**的命令：`mysql8` / `mysqldump8` / `mysqladmin8` 是本机对 8.0 客户端的封装，
> 启停脚本是本机自用的 `.cmd`（不入库）。换到 Linux/macOS 把 `mysql8` 换成 `mysql`、启停换成自己平台的
> 方式（见 `README.md` 第 2 步）即可，其余命令（`mvn` / `npm` / `curl`）通用。

```bash
# ---- 环境启停（MySQL 8 与 MinIO 无服务，需手动启动）----
# 三个 .cmd 是**本机自用**脚本，不入库（见第 3 节）；别的系统用自己的启停方式
cd C:\Workspace\Personal\LibZY
scripts\start-env.cmd        # 启动 MySQL 8 + MinIO（已在跑则跳过）并打印状态
scripts\status-env.cmd       # 查看 3307 / 6380 / 9000 / 9001 四个端口
scripts\stop-env.cmd         # 停止 MySQL 8 + MinIO（Redis 服务不动）

# ---- 数据库（本地 MySQL 8.0.43 在 3307；密码见 .env.local）----
mysql8 -h127.0.0.1 -P3307 -udoc_app -p doc_center            # 连接
mysql8 -h127.0.0.1 -P3307 -uroot -p -e "CREATE DATABASE IF NOT EXISTS doc_center DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
mysql8 -h127.0.0.1 -P3307 -uroot -p --default-character-set=utf8mb4 doc_center < "企业图文档管理系统/doc_center.sql"
# 本地初始化数据（账号 admin / zhangsan，初始密码 123456；可重复执行，不覆盖已改过的密码）
mysql8 -h127.0.0.1 -P3307 -uroot -p --default-character-set=utf8mb4 doc_center < "scripts/init-local-data.sql"
# 演示数据（可选；日期按执行当天生成，文件真实写入 MinIO；可重复执行）
python scripts/seed-demo-data.py

# ---- Redis（本机已有服务，6380，带密码）----
redis-cli -h 127.0.0.1 -p 6380 -a <密码> ping

# ---- MinIO ----
# 控制台 http://127.0.0.1:9001 ｜ bucket: doc-center（应用启动时自动创建）

# ---- 后端 ----
cd backend && mvn spring-boot:run            # 本地启动（8080）
curl http://127.0.0.1:8080/api/health        # 依赖自检：MySQL/Redis/MinIO 三项应为 UP
cd backend && mvn test                       # 单元测试（不依赖外部环境）
cd backend && TWD_LOCAL_ENV=true mvn test    # 冒烟测试（需先起 MySQL/Redis/MinIO）
cd backend && mvn -DskipTests package        # 打包

# ---- 前端 ----
cd frontend && npm install
cd frontend && npm run dev                   # http://localhost:5173（Vite 只监听 IPv6 localhost，别用 127.0.0.1）
cd frontend && npm run build                 # 先 vue-tsc 类型检查再打包，交付前必须通过

# ---- 进度表：范围或拆分项变化时用脚本重建，不要手改 Excel 的行 ----
cd 企业图文档管理系统/_生成脚本 && python build.py
```

> PowerShell 里调用上面这些 `.cmd` 封装时，参数要逐个加引号（`'-h127.0.0.1'`），否则会被拆成两个参数；cmd 与 Git Bash 无此问题。细节见 `docs/部署说明.md` 第 6 节。

---

## 10. 交付与验证要求

- **改完必须自证**：后端给出可复现的自测（单测或 curl 请求与响应）；前端 `npm run build` 通过，并在浏览器里把该功能真点一遍。**全部在本地环境进行**——线上系统只读，不得用来跑测试（R3）。
- **端到端链路**至少跑通一次（本地库）：登录 → 建分类与扩展字段 → 新增文档 → 上传初始版本 → 提交审批 → 审批通过 → 发布 → 预览 / 下载 → 权限校验（无权限用户被拦住）→ 各日志留痕。
- 需要一套可演示的数据时执行 `python scripts/seed-demo-data.py`：脚本生成日期贴近当天的文档、版本、真实文件、
  审批与日志，可重复执行，只清理自己写入的 ID 段与 MinIO 的 `demo/` 前缀。
- 涉及数据库写入的功能，用 mysql 客户端核对落库结果：字段值、状态码、日志是否成对写入。
- **本地环境的接口测试只断言自己造的数据**（`TWD_` / `TWD-` 前缀、固定主键）：本地库里常有手工调试与
  演示留下的数据，**不要断言全表条数或"按类型查出来的条数"**——`RuleApiTest` 就是踩了这条
  （断言权限规则全表 2 条，被手工测试留下的 2 条规则顶成 4 条而失败，2026-09-25 改成"按自己的目标筛 + 列表包含自己的 ID"）。
- **用 ZCode 内置浏览器做实测时的两条限制与替代做法**（2026-09-25 记，都是实测踩到的）：
  - **不能选文件**（点上传框会返回 `File uploads are not supported by iab`）：改为在页面内构造真实 `File`
    注入 `input[type=file]` 后再派发 `change` 事件——走的仍是同一条 el-upload → 接口 → 落库链路，
    未覆盖的只有操作系统的文件对话框本身（属浏览器外壳）。
  - **定位器动作可能整段失灵**（`locator.click()` 一律等不到元素可操作，而同一个元素的 `locator.count()`、
    `page.evaluate` 都正常，`screenshot()` 也可能超时报 `surface preparation timed out`；换新标签仍复现）：
    改为在 `evaluate` 里取元素、`el.click()` 页面内派发。点的仍是页面上的真实按钮，只是不走自动化通道。
  - 浏览器**下载落盘由浏览器外壳负责**，改为校验预签名链接能取回文件字节（HTTP 200 / 大小 / 文件头）
    + `doc_access_log` 有对应记录；带 `keyCode` 的真实键盘事件（分类字段的「下拉选项」控件）也必须在页面内派发。
- 不接受"看起来能跑"就交付；不允许注释掉校验、绕过权限、跳过事务来让流程走通。
- 进度登记：完成子功能后更新《功能模块与开发进度表》的状态列（该表为纯表格，生成时状态列留空，进度列由人手填）；范围调整请改 `_生成脚本/content.py` 后重新生成，不要在 Excel 里插行（会破坏合并单元格）。
  重建不会丢进度：脚本按「子功能内容」原文把已填的状态／日期列带回新表（内容改写的条目视为新条目），改过内容后重建仍要扫一眼状态列。
  该表每个子功能占**两行**：第 1 行前端任务、第 2 行后端任务（表头 I1 的批注里写明了这条），
  **两行都要填**状态与完成日期，同一子功能两行用同一个完成日期；「开始日期」列按需填，不填视为未记录。

---

## 11. 红线

- 不实现第 2 节列出的范围外功能（制造资料 / 企微钉钉审批平台 / ERP 对接）。
- **不对线上系统做任何写操作**（R3）：不改数据、不传文件、不提交审批、不动账号与配置、不执行 SQL 写操作、不拿它做测试。只能看。
- **不要使用官方标识**：包名、artifactId、数据库名、页面标题、页脚、注释、示例数据里都不得出现参考系统的公司域名（`mgkjhz.cn`）或公司名。线上地址只作为参考环境出现在本文档中，不得进入代码与交付物。项目自身的缩写 `twd`（图文档）可以正常使用。
- 不擅自修改 `doc_center.sql` 的表结构。确需变更（例如补索引）必须单独说明理由，并保持原有定义可追溯。
- 数据库密码、MinIO AK/SK、JWT 密钥等敏感配置不得硬编码、不得提交；统一走 `application-local.yml` / `.env`，并加入 `.gitignore`。
- 日志与审计记录不得更新或删除；已发布版本的原文件不得覆盖（新内容只能作为新版本产生）。
- **提交与仓库内容**：仓库里不要存放渲染件、PDF/PNG 临时产物、`node_modules`、`target` 等（见 `.gitignore`）；
  提交用**明确路径**或先 `git status` 看一眼，不要把无关文件带进去。远端与推送口径见第 12 节
  （2026-09-24 起允许推送到项目负责人自己的 Gitee 仓库）。

---

## 12. Git 使用规范（本地仓库 + Gitee 远端）

### 12.1 仓库与远端

| 项 | 取值 |
|---|---|
| 远端 | `origin` → `https://gitee.com/ccmu04/lib-zy.git` |
| 主干分支 | `main` |
| 凭据 | HTTPS 需要 Gitee 的账号 + 私人令牌（或密码），**配在本机（凭据管理器 / `git config`），不写进仓库** |

- **2026-09-24 变更**：本节此前规定"不配置远端（remote）、不 push、不上传到任何代码托管平台"。
  项目负责人明确要求改为推送到上表这个 Gitee 仓库，**原禁令作废**；仓库也已按第 12.2 节重新初始化。
- 该仓库当前可匿名读取（建仓时是空的，尚无提交）。**公开可见就意味着"发布"**：删掉也可能被缓存或索引，
  所以推之前按 12.4 的自检清单过一遍，尤其别把密钥、真实客户数据、参考系统的地址与口令带上去。
- 远端目前**只用于备份与协作**：CI/CD、发布流水线、`.github/` 目录、部署钩子仍未引入，要加另说。
- 重要节点（如每个模块完成）除了推送，仍建议自行把仓库目录压缩备份一份；不要把几十上百 MB 的安装包塞进仓库。

### 12.2 仓库形态（2026-09-24 起）

**仓库根目录是 `C:\Workspace\Personal\LibZY`**（`git init -b main` 于 2026-09-24），即项目本体：

```
C:\Workspace\Personal\
└── LibZY\          ← 仓库根（有 .git）
    ├── AGENTS.md
    ├── backend/  frontend/  docs/  scripts/  企业图文档管理系统/
    └── .gitignore
```

- 提交记录里的路径是项目内相对路径（`backend/...`、`docs/...`），不再有 `LibZY/` 前缀。
- **历史备注**：本文件此前记录"仓库根是 `C:\Workspace\Personal`，根下还有 3 个与项目无关的个人文件
  （`dsh-screenshot-*.png`、`screenshot-dsh.cmd`、`screenshot-dsh.ps1`）与一个根 `.gitignore`"。
  本机当前 `C:\Workspace\Personal` 下只有 `LibZY` 一个目录，那 3 个文件与根 `.gitignore` 都不在了，
  因此仓库根下移到 `LibZY`。**若在别的机器上还留着旧的父目录仓库，不要与新仓库混用**——
  两者路径前缀不同（旧的是 `LibZY/...`），混推会让远端历史出现两套目录结构。
- 根下没有个人文件了，所以 `git add -A` 只会影响项目内文件；即便如此，提交前仍要 `git status` 看一眼
  有没有"本该忽略却没忽略"的东西（构建产物、日志、本地配置）。

### 12.3 忽略文件（`LibZY/.gitignore`）

```
# 后端
backend/target/
**/*.class
*.log
.idea/
*.iml
# 前端
frontend/node_modules/
frontend/dist/
frontend/.vite/
# 敏感配置（见第 11 节红线）
**/application-local.yml
.env
*.local
# 临时渲染件与导出件：统一放这些目录并整体忽略，不要按扩展名全局忽略
tmp/
.render/
# 本机自用的启停脚本（Windows 专有 + 写死了本机安装路径），不进仓库
scripts/*.cmd
# 例外：前端构建期公开配置（VITE_* 会被内联进产物，本身不含密钥），要靠仓库传递
!frontend/.env.development
!frontend/.env.production
```

补充（实际执行的 `.gitignore` 比上面这份摘要更细）：除 `application-local.yml` 外还忽略了
`.env` / `.env.*` / `*.key` / `*.pem` / `.vscode/` 等；`.env.*` 会连前端 `.env.development`、
`.env.production` 一起忽略，因此对这两个文件单独开了例外。

> **仓库里不要放平台专有的东西**（2026-09-24 确认）：Windows 的 `.cmd`/`.ps1`、写死本机绝对路径的脚本、
> 只对某一台机器有效的安装说明都归"本机自用"，放仓库外或加进 `.gitignore`。
> 需要进仓库的脚本一律写成跨平台形式（`.sh` 或直接写命令），文档里也不要出现 `C:\Users\<某人>\...` 这类路径。

### 12.4 提交与推送习惯

- **粒度**：一个子功能或一个可独立验证的改动一次提交；不要把多个不相关改动攒成一大坨。
- **信息格式**：`<type>: <说明>`，type 用 `feat` / `fix` / `refactor` / `docs` / `chore` / `test`，说明用中文写清"改了什么、为什么"。例如：`feat: 新增文档台账列表查询与扩展字段筛选`。
- **分支**：主干 `main` 保持可用；实验性改动开分支（如 `feature/doc-ledger`），自测通过再合并回主干。
- **推送**：首次 `git push -u origin main`，之后 `git push`；远端是 Gitee，HTTPS 会要账号与令牌
  （凭据配在本机，不要写进仓库）。推之前先 `git log --oneline -5` 与 `git status` 看一眼要推什么。
- **提交/推送前自检**：能编译、`npm run build` 通过、没有把密码/密钥/Token 带进去、`git status` 里没有本该忽略的文件。允许提交 WIP，但不要把它标成"完成"。

## 智能检索追加范围（2026-12-16 用户确认）

在原 58 项之外追加智能检索与文档问答，采用 MySQL ngram 关键词与自托管 Qdrant 向量混合检索。仅当前已发布版本，逐篇复用文档权限并在模型调用前、返回前复核。管理员须在系统配置中确认云端数据范围；部署开关和业务开关默认均关闭。支持 PDF、DOCX、UTF-8 TXT，不含 OCR/CAD；不保存问答历史。派生数据表为 doc_search_chunk、doc_search_task，结构以本仓库 doc_center.sql 为准。迁移、接口与验收口径见工程文档追加节。该追加功能以本次确认设计为依据，线上参考环境没有对应页面，不做线上写入或自测。
