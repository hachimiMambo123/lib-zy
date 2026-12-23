# 异常账号提醒 Implementation Plan

**Goal:** 按用户已确认的四类规则，每日生成仅启用超管可见的站内汇总通知。

**Architecture:** system 模块负责分批只读账号查询与纯规则判断；notification 模块负责事务内写入和调度。现有通知 Mapper 对账号事件使用独立的实时超管权限分支，文档事件沿用原权限过滤。

**Tech Stack:** Java 21、Spring Scheduling、MyBatis、MySQL 8、Vue 3、TypeScript。

本会话直接执行，不另开代理；工作区已有多项用户改动，保留它们，不创建包含无关改动的提交。

## 1. 规则与批量查询

- [x] 新建 `module/system/vo/AccountCheckUserVo.java`、`AccountCheckRoleVo.java`，仅投影检查需要的列。
- [x] 新建 `module/system/mapper/AccountCheckMapper.java` 与 `mapper/system/AccountCheckMapper.xml`：按 ID 游标每批 200 人，排除 status=0；关联部门并批量查询启用角色，禁止查询密码列。
- [x] 新建 `module/system/service/AccountCheckRules.java`：纯函数返回全部命中原因；测试恰好 90 天、从未登录、新账号、资料空白、非法状态、部门与角色状态、超管例外和两类过宽组合。

## 2. 事务通知与每日调度

- [x] 新建 `module/notification/service/AccountCheckService.java`：检查全部账号，按 12000 字符分条，启用超管收件；事件键 `ACCOUNT_CHECK:日期:分条号` 复用 insertOnce 唯一索引。
- [x] 新建 `module/notification/service/AccountCheckScheduler.java`：09:00 Asia/Shanghai 和 ApplicationReadyEvent 调用事务服务，捕获失败记录日志。
- [x] 测试正常停用账号不提醒、空结果、不同收件人、分条、失败传播和事件键稳定。

## 3. 存储与权限隔离

- [x] 修改权威 `企业图文档管理系统/doc_center.sql` 和初始通知建表脚本，仅将文档/版本关联列改为 NULL。
- [x] 新建 `scripts/upgrade-account-check-notifications.sql`，用幂等 ALTER 支持旧库升级。
- [x] 修改 `mapper/notification/NotificationMapper.xml`：LEFT JOIN 文档；收件人条件下明确区分 ACCOUNT_CHECK 与文档事件；账号分支同时要求 access.admin 和数据库启用超管记录。列表、计数和已读共用条件。
- [x] 扩展 NotificationMapperTest 验证账号无文档可见、普通账号/撤销超管不可见、已读隔离、唯一键及事务回滚。

## 4. 前端与交付

- [x] 修改 `frontend/src/types/notification.ts` 的可空关联字段、`NotificationCenter.vue` 的账号提醒图标/跳转及多行正文。
- [x] 在 AGENTS.md、接口说明、页面清单、待办清单与部署说明登记追加范围、规则、迁移、历史快照和失败重试口径。
- [x] 运行 `mvn test` 与 `npm run build`，核查修改范围；本地环境可用时执行隔离 MySQL 实测及浏览器通知流程。环境阻碍须记录实际原因，不把未执行的验收写成通过。


## 验证记录

- Maven 全量 208 个测试：90 通过、118 个依赖专用环境的测试按既有条件跳过，0 失败。通知相关实测 9 个均在临时 MySQL 13307 上执行，其中覆盖旧 NOT NULL 表迁移、历史已读保留、真实服务事务回滚与两个并发扫描。
- `npm run build` 类型检查及构建通过。浏览器使用独立前端 5174、后端 18080 和临时库，已验证管理员提醒/单条及全部已读/用户管理跳转，以及普通账号通知隔离。
- 全量测试编译时发现既有 `SearchApiTest` 构造器缺少新增 `BusinessQueryService` 参数，仅补 mock 以恢复整套测试编译，未改变检索业务代码。
- 独立测试库导入现有初始化 SQL 时遇到既有智能检索目录/子菜单重复 permission_code 的唯一键冲突；本次只使用此前已导入的账号/菜单进行通知验证，未修改初始化逻辑。
- 按项目生成器重建进度表，逐格确认原 119 行值保留，仅追加前端/后端两行完成状态（2026-12-20）。
- 当前开发业务库未迁移、现有开发服务未重启；部署前执行账号提醒升级 SQL 并重启后端。
