-- ==========================================================================
-- 本地开发初始化数据（仅本机开发用，不要导入生产环境）
-- ==========================================================================
-- 用途：doc_center.sql 只有表结构没有数据，登录、权限加载、系统管理这些功能需要基础数据才能验证，
--       因此单独准备这份初始化数据，与结构定义分开维护（doc_center.sql 不动）。
--
-- 执行（凭据见 .env.local）：
--   mysql8 -h127.0.0.1 -P3307 -uroot -p --default-character-set=utf8mb4 doc_center \
--     < scripts/init-local-data.sql
--
-- 可重复执行：主键固定，冲突时同步部门/角色/用户/菜单/配置的基础属性；
--   **不会覆盖已修改过的密码**，需要重置密码请自行执行 UPDATE。
--
-- 初始账号（密码均为 123456，BCrypt 密文）：
--   admin    / 123456   系统超管（is_admin = 1），跳过权限标识校验
--   zhangsan / 123456   普通用户：只授了「系统管理 → 用户管理」的查看权限，
--                       用于验证菜单按角色下发、按钮按权限标识显隐、无权限接口返回 403
--
-- 菜单数据（sys_menu）的结构与权限标识逐项对照线上系统取得，口径见 docs/页面清单.md 第 2、4 节；
--   这里只录入**已实现页面**的菜单（模块三的五个页面 + 模块四的分类管理），其余模块的菜单随对应模块补录，
--   避免出现"菜单点进去但页面还不存在"的 404。
--
-- 文档分类（doc_category）、分类扩展字段（doc_category_field）与版本规则（doc_version_rule）：
--   分类树按需求 M04 里举的资料类型取名（管理体系文件 / 技术文件 …），不从线上抄真实业务分类；
--   版本规则本属模块六，但模块四的分类编辑要绑定规则、页面得有下拉项，先录几条（编码与
--   doc.defaultVersionRuleCode 的取值对齐），模块六落地时按线上补齐其余字段与维护页面。
--
-- 系统配置（sys_config）只录入本期范围内、且后续模块要读的四个键（模块六/七/九），
--   对照线上系统同名配置的取值；制造资料与 ERP 相关的 mfg.* 配置属于本期不做的范围，不录入。
-- ==========================================================================

-- ----------------------------
-- 部门：总公司（根） / 技术部 / 管理部
-- ----------------------------
INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status, remark)
VALUES (1, 0, '总公司', 'HQ', 1, 1, '本地开发初始化数据'),
       (2, 1, '技术部', 'TECH', 1, 1, '本地开发初始化数据'),
       (3, 1, '管理部', 'MGMT', 2, 1, '本地开发初始化数据') AS new
ON DUPLICATE KEY UPDATE dept_name = new.dept_name,
                        parent_id = new.parent_id,
                        dept_code = new.dept_code,
                        sort_no   = new.sort_no,
                        status    = new.status;

-- ----------------------------
-- 角色：data_scope 1本人 2本部门 3本部门及下级 4全部 5自定义部门
-- ----------------------------
INSERT INTO sys_role (id, role_name, role_code, data_scope, status, remark)
VALUES (1, '超级管理员', 'ADMIN', 4, 1, '本地开发初始化数据'),
       (2, '普通用户', 'USER', 2, 1, '本地开发初始化数据') AS new
ON DUPLICATE KEY UPDATE role_name  = new.role_name,
                        role_code  = new.role_code,
                        data_scope = new.data_scope,
                        status     = new.status;

-- ----------------------------
-- 用户
-- password 为 BCrypt 密文（明文 123456）：冲突时不更新该列，避免覆盖本地已改过的密码
-- ----------------------------
INSERT INTO sys_user (id, username, password, real_name, mobile, email, dept_id, job_title, status, is_admin, remark)
VALUES (1, 'admin',
        '$2a$10$mbq9yygQXKvwJIaWawvTUe.MXuLo.KYXnPq7eEYcIGTKOqVCnzRMS',
        '超级管理员', '13800000000', 'admin@example.com', 3, '系统管理员', 1, 1, '本地开发初始化数据'),
       (2, 'zhangsan',
        '$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW',
        '张三', '13800000001', 'zhangsan@example.com', 2, '工程师', 1, 0, '本地开发初始化数据') AS new
ON DUPLICATE KEY UPDATE real_name = new.real_name,
                        mobile    = new.mobile,
                        email     = new.email,
                        dept_id   = new.dept_id,
                        job_title = new.job_title,
                        status    = new.status,
                        is_admin  = new.is_admin;

-- ----------------------------
-- 用户角色绑定
-- ----------------------------
INSERT IGNORE INTO sys_user_role (user_id, role_id)
VALUES (1, 1),
       (2, 2);

-- ----------------------------
-- 菜单：模块三「系统管理」的五个页面及其页面内操作项
-- 目录/菜单带 path 与 component（前端据此注册动态路由），按钮只带权限标识；
-- 按钮的 visible 与线上一致为 0（不进导航，只参与权限判定）。
-- ----------------------------
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, permission_code, icon, sort_no, visible,
                      status, remark)
VALUES
    -- 目录
    (1, 0, '系统管理', 1, '/system', NULL, 'system', 'Setting', 1, 1, 1, '模块三·系统管理'),
    -- 用户管理
    (101, 1, '用户管理', 2, '/system/users', 'system/user/index', 'system:user:view', 'User', 1, 1, 1, NULL),
    (1011, 101, '用户新增', 3, NULL, NULL, 'system:user:add', NULL, 1, 0, 1, NULL),
    (1012, 101, '用户编辑', 3, NULL, NULL, 'system:user:edit', NULL, 2, 0, 1, NULL),
    (1013, 101, '用户删除', 3, NULL, NULL, 'system:user:delete', NULL, 3, 0, 1, NULL),
    (1014, 101, '用户重置密码', 3, NULL, NULL, 'system:user:resetPassword', NULL, 4, 0, 1, NULL),
    (1015, 101, '用户状态修改', 3, NULL, NULL, 'system:user:updateStatus', NULL, 5, 0, 1, NULL),
    (1016, 101, '用户分配角色', 3, NULL, NULL, 'system:user:assignRole', NULL, 6, 0, 1, NULL),
    -- 部门管理
    (102, 1, '部门管理', 2, '/system/depts', 'system/dept/index', 'system:dept:view', 'OfficeBuilding', 2, 1, 1, NULL),
    (1021, 102, '部门新增', 3, NULL, NULL, 'system:dept:add', NULL, 1, 0, 1, NULL),
    (1022, 102, '部门编辑', 3, NULL, NULL, 'system:dept:edit', NULL, 2, 0, 1, NULL),
    (1023, 102, '部门删除', 3, NULL, NULL, 'system:dept:delete', NULL, 3, 0, 1, NULL),
    (1024, 102, '部门状态修改', 3, NULL, NULL, 'system:dept:updateStatus', NULL, 4, 0, 1, NULL),
    -- 角色管理
    (103, 1, '角色管理', 2, '/system/roles', 'system/role/index', 'system:role:view', 'Avatar', 3, 1, 1, NULL),
    (1031, 103, '角色新增', 3, NULL, NULL, 'system:role:add', NULL, 1, 0, 1, NULL),
    (1032, 103, '角色编辑', 3, NULL, NULL, 'system:role:edit', NULL, 2, 0, 1, NULL),
    (1033, 103, '角色删除', 3, NULL, NULL, 'system:role:delete', NULL, 3, 0, 1, NULL),
    (1034, 103, '角色状态修改', 3, NULL, NULL, 'system:role:updateStatus', NULL, 4, 0, 1, NULL),
    (1035, 103, '角色分配菜单', 3, NULL, NULL, 'system:role:assignMenu', NULL, 5, 0, 1, NULL),
    (1036, 103, '角色分配部门范围', 3, NULL, NULL, 'system:role:assignDeptScope', NULL, 6, 0, 1, NULL),
    -- 菜单管理
    (104, 1, '菜单管理', 2, '/system/menus', 'system/menu/index', 'system:menu:view', 'Menu', 4, 1, 1, NULL),
    (1041, 104, '菜单新增', 3, NULL, NULL, 'system:menu:add', NULL, 1, 0, 1, NULL),
    (1042, 104, '菜单编辑', 3, NULL, NULL, 'system:menu:edit', NULL, 2, 0, 1, NULL),
    (1043, 104, '菜单删除', 3, NULL, NULL, 'system:menu:delete', NULL, 3, 0, 1, NULL),
    -- 系统配置
    (105, 1, '系统配置', 2, '/system/configs', 'system/config/index', 'system:config:view', 'Tools', 5, 1, 1, NULL),
    (1051, 105, '配置新增', 3, NULL, NULL, 'system:config:add', NULL, 1, 0, 1, NULL),
    (1052, 105, '配置编辑', 3, NULL, NULL, 'system:config:edit', NULL, 2, 0, 1, NULL),
    (1053, 105, '配置删除', 3, NULL, NULL, 'system:config:delete', NULL, 3, 0, 1, NULL),
    -- 文档管理（模块四：分类与扩展字段；其余页面随模块五、六补录）
    (2, 0, '文档管理', 1, '/doc', NULL, 'doc', 'Folder', 2, 1, 1, '模块四·文档中心'),
    (201, 2, '分类管理', 2, '/doc/categories', 'doc/category/index', 'doc:category:view', 'CollectionTag',
     1, 1, 1, NULL),
    (2011, 201, '分类新增', 3, NULL, NULL, 'doc:category:add', NULL, 1, 0, 1, NULL),
    (2012, 201, '分类编辑', 3, NULL, NULL, 'doc:category:edit', NULL, 2, 0, 1, NULL),
    (2013, 201, '分类删除', 3, NULL, NULL, 'doc:category:delete', NULL, 3, 0, 1, NULL),
    (2014, 201, '分类自定义字段配置', 3, NULL, NULL, 'doc:category:fieldConfig', NULL, 4, 0, 1, NULL),
    (2015, 201, '分类绑定版本权限规则', 3, NULL, NULL, 'doc:category:bindVersionRule', NULL, 5, 0, 1, NULL),
    (202, 2, '版本规则', 2, '/doc/version-rules', 'doc/version-rule/index', 'doc:versionRule:view', 'SetUp',
     2, 1, 1, NULL),
    (2021, 202, '规则新增', 3, NULL, NULL, 'doc:versionRule:add', NULL, 1, 0, 1, NULL),
    (2022, 202, '规则编辑', 3, NULL, NULL, 'doc:versionRule:edit', NULL, 2, 0, 1, NULL),
    (2023, 202, '规则删除', 3, NULL, NULL, 'doc:versionRule:delete', NULL, 3, 0, 1, NULL),
    (2024, 202, '规则状态修改', 3, NULL, NULL, 'doc:versionRule:updateStatus', NULL, 4, 0, 1, NULL),
    (203, 2, '权限规则', 2, '/doc/permission-rules', 'doc/permission-rule/index', 'doc:permission:view',
     'Lock', 3, 1, 1, NULL),
    (2031, 203, '权限规则新增', 3, NULL, NULL, 'doc:permission:add', NULL, 1, 0, 1, NULL),
    (2032, 203, '权限规则编辑', 3, NULL, NULL, 'doc:permission:edit', NULL, 2, 0, 1, NULL),
    (2033, 203, '权限规则删除', 3, NULL, NULL, 'doc:permission:delete', NULL, 3, 0, 1, NULL),
    -- 文档台账（模块五；提交审核与查看审批流程两个按钮由模块七在下方补录）
    (204, 2, '文档台账', 2, '/doc/documents', 'doc/document/index', 'doc:document:view', 'Document',
     4, 1, 1, NULL),
    (2041, 204, '文档新增', 3, NULL, NULL, 'doc:document:add', NULL, 1, 0, 1, NULL),
    (2042, 204, '文档编辑', 3, NULL, NULL, 'doc:document:edit', NULL, 2, 0, 1, NULL),
    (2043, 204, '文档删除', 3, NULL, NULL, 'doc:document:delete', NULL, 3, 0, 1, NULL),
    (2044, 204, '上传初版', 3, NULL, NULL, 'doc:document:uploadInitial', NULL, 4, 0, 1, NULL),
    (2045, 204, '上传新版本', 3, NULL, NULL, 'doc:document:uploadVersion', NULL, 5, 0, 1, NULL),
    (2046, 204, '发布版本', 3, NULL, NULL, 'doc:document:publish', NULL, 6, 0, 1, NULL),
    (2047, 204, '版本回滚', 3, NULL, NULL, 'doc:document:rollback', NULL, 7, 0, 1, NULL),
    (2048, 204, '文档作废', 3, NULL, NULL, 'doc:document:void', NULL, 8, 0, 1, NULL),
    (2049, 204, '文档归档', 3, NULL, NULL, 'doc:document:archive', NULL, 9, 0, 1, NULL),
    (2050, 204, '下载文件', 3, NULL, NULL, 'doc:document:download', NULL, 10, 0, 1, NULL),
    (2051, 204, '在线预览', 3, NULL, NULL, 'doc:document:preview', NULL, 11, 0, 1, NULL),
    (2052, 204, '设置文档版本规则', 3, NULL, NULL, 'doc:document:setVersionRule', NULL, 12, 0, 1, NULL),
    (2053, 204, '文档重新启用', 3, NULL, NULL, 'doc:document:enable', NULL, 13, 0, 1, NULL),
    -- 模块七补录：提交审核与查看审批流程挂在「文档台账」下（线上也是这两个按钮的位置）
    (2054, 204, '提交审核', 3, NULL, NULL, 'doc:document:submitApproval', NULL, 14, 0, 1, NULL),
    (2055, 204, '查看审批流程', 4, NULL, NULL, 'doc:document:viewHistory', NULL, 15, 0, 1, NULL),
    -- 标签管理（模块五）
    (205, 2, '标签管理', 2, '/doc/tags', 'doc/tag/index', 'doc:tag:view', 'Tickets', 5, 1, 1, NULL),
    (2061, 205, '标签新增', 3, NULL, NULL, 'doc:tag:add', NULL, 1, 0, 1, NULL),
    (2062, 205, '标签编辑', 3, NULL, NULL, 'doc:tag:edit', NULL, 2, 0, 1, NULL),
    (2063, 205, '标签删除', 3, NULL, NULL, 'doc:tag:delete', NULL, 3, 0, 1, NULL),
    -- 审批管理（模块七）：审批任务一个菜单，通过/驳回两个按钮；撤回线上没有入口，不录
    (3, 0, '审批管理', 1, '/workflow', NULL, 'workflow', 'Stamp', 3, 1, 1, '模块七·审批流程'),
    (301, 3, '审批任务', 2, '/workflow/tasks', 'workflow/task/index', 'workflow:task:view', 'Finished',
     1, 1, 1, NULL),
    (3011, 301, '审批通过', 3, NULL, NULL, 'workflow:instance:approve', NULL, 1, 0, 1, NULL),
    (3012, 301, '审批驳回', 3, NULL, NULL, 'workflow:instance:reject', NULL, 2, 0, 1, NULL),
    -- 日志审计（模块八）：四个日志页，都是只读列表，没有按钮权限
    (4, 0, '日志审计', 1, '/log', NULL, 'log', 'Files', 4, 1, 1, '模块八·日志审计'),
    (401, 4, '登录日志', 2, '/log/login-logs', 'log/login/index', 'log:login:view', 'Key', 1, 1, 1, NULL),
    (402, 4, '操作日志', 2, '/log/oper-logs', 'log/oper/index', 'log:oper:view', 'Memo', 2, 1, 1, NULL),
    (403, 4, '文档访问日志', 2, '/log/doc-access-logs', 'log/doc-access/index', 'log:docAccess:view',
     'View', 3, 1, 1, NULL),
    (404, 4, '文档变更日志', 2, '/log/doc-change-logs', 'log/doc-change/index', 'log:docChange:view',
     'EditPen', 4, 1, 1, NULL) AS new
ON DUPLICATE KEY UPDATE menu_name       = new.menu_name,
                        parent_id       = new.parent_id,
                        menu_type       = new.menu_type,
                        path            = new.path,
                        component       = new.component,
                        permission_code = new.permission_code,
                        icon            = new.icon,
                        sort_no         = new.sort_no,
                        visible         = new.visible,
                        status          = new.status,
                        remark          = new.remark;

-- ----------------------------
-- 角色菜单授权
-- 超级管理员角色（ADMIN）授全部系统管理与文档管理菜单；普通用户（USER）只授「系统管理 → 用户管理」，
-- 用于验证按钮按权限标识显隐、无权限接口在服务端被拦下（AGENTS.md 第 7 节）。
-- 注意：admin 用户是系统超管（is_admin = 1），即使不授菜单也能看到全部启用菜单。
-- ----------------------------
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
VALUES (1, 1), (1, 101), (1, 1011), (1, 1012), (1, 1013), (1, 1014), (1, 1015), (1, 1016),
       (1, 102), (1, 1021), (1, 1022), (1, 1023), (1, 1024),
       (1, 103), (1, 1031), (1, 1032), (1, 1033), (1, 1034), (1, 1035), (1, 1036),
       (1, 104), (1, 1041), (1, 1042), (1, 1043),
       (1, 105), (1, 1051), (1, 1052), (1, 1053),
       (1, 2), (1, 201), (1, 2011), (1, 2012), (1, 2013), (1, 2014), (1, 2015),
       (1, 202), (1, 2021), (1, 2022), (1, 2023), (1, 2024),
       (1, 203), (1, 2031), (1, 2032), (1, 2033),
       (1, 204), (1, 2041), (1, 2042), (1, 2043), (1, 2044), (1, 2045), (1, 2046), (1, 2047),
       (1, 2048), (1, 2049), (1, 2050), (1, 2051), (1, 2052), (1, 2053), (1, 2054), (1, 2055),
       (1, 205), (1, 2061), (1, 2062), (1, 2063),
       (1, 3), (1, 301), (1, 3011), (1, 3012),
       (1, 4), (1, 401), (1, 402), (1, 403), (1, 404),
       (2, 1), (2, 101);

-- ----------------------------
-- 系统配置：本期范围内、后续模块要读的四个键，取值对照线上系统同名配置
-- ----------------------------
INSERT INTO sys_config (id, config_key, config_name, config_value, value_type, remark, status)
VALUES (1, 'doc.maxUploadSizeMb', '文档最大上传大小(MB)', '200', 2, '单文件最大上传大小限制', 1),
       (2, 'doc.allowedFileExt', '允许上传文件后缀',
        'pdf,doc,docx,xls,xlsx,ppt,pptx,dwg,dxf,jpg,jpeg,png,txt,zip,rar,7z', 1, '上传文件类型白名单', 1),
       (3, 'doc.defaultVersionRuleCode', '文档默认版本号规则编码', 'MAJOR_MINOR_SEQ', 1,
        '当文档和分类都未配置版本规则时使用', 1),
       (4, 'workflow.approval.globalSetting', '审批全局配置',
        '{"approvalEnabled":1,"approvalMode":1,"providerType":1,"autoPublishAfterApproved":0,"allowRecall":1,"allowResubmitAfterReject":1,"remark":""}',
        4,
        'approvalEnabled：是否启用审批，0 否 1 是；approvalMode：审批模式，1 本地简易审核 2 外部审批平台 3 免审直发；providerType：审批提供方，1 本地 2 企业微信 3 钉钉；autoPublishAfterApproved：审批通过后是否自动发布版本，0 否 1 是；allowRecall：是否允许撤回，0 否 1 是；allowResubmitAfterReject：驳回后是否允许重新提交，0 否 1 是',
        1) AS new
ON DUPLICATE KEY UPDATE config_name  = new.config_name,
                        config_value = new.config_value,
                        value_type   = new.value_type,
                        remark       = new.remark,
                        status       = new.status;

-- ----------------------------
-- 版本规则（模块六的页面，模块四先用它做分类绑定）
-- 五条规则的类型、格式模式、初始版本、流水号长度、日期格式与三个开关，逐项对照线上
-- 「版本规则」页里的现成规则取值；「自定义扩展预留」类型线上也没有实例，不录入。
-- 规则类型：1字母递增 2主版本递增 3主次版本递增 4日期+流水 5手工输入（正则校验） 6自定义预留
-- 编码与 sys_config 的 doc.defaultVersionRuleCode（MAJOR_MINOR_SEQ）保持同一套取值。
-- ----------------------------
INSERT INTO doc_version_rule (id, rule_name, rule_code, rule_type, format_pattern, regex_pattern,
                              initial_version, seq_length, date_pattern, allow_manual_input,
                              allow_major_increment, allow_minor_increment, description, sort_no, status, remark)
VALUES (1, '字母递增版本', 'ALPHA_SEQ', 1, '{ALPHA}', NULL, 'A', 0, NULL, 0, 1, 0,
        '适用于A、B、C……Z、AA、AB、AZ、BA……的版本号规则', 1, 1, '本地开发初始化数据'),
       (5, '主版本递增', 'MAJOR_SEQ', 2, '{MAJOR}.0', NULL, '1.0', 0, NULL, 0, 1, 0,
        '适用于1.0、2.0、3.0的版本号规则', 2, 1, '本地开发初始化数据'),
       (2, '主次版本递增', 'MAJOR_MINOR_SEQ', 3, '{MAJOR}.{MINOR}', NULL, '1.0', 0, NULL, 0, 1, 1,
        '适用于1.0、2.0、2.1、2.2、3.0的版本号规则', 3, 1, '本地开发初始化数据'),
       (3, '日期流水版本', 'DATE_SEQ', 4, '{DATE}-{SEQ}', NULL, NULL, 3, 'yyyyMMdd', 0, 0, 0,
        '适用于20260423-001这类日期加流水的版本号规则', 4, 1, '本地开发初始化数据'),
       (4, '手工输入版本', 'MANUAL_REGEX', 5, NULL, '^[A-Za-z0-9._-]{1,64}$', NULL, 0, NULL, 1, 0, 0,
        '适用于历史导入、外部文件或特殊版本号手工输入', 5, 1, '本地开发初始化数据') AS new
ON DUPLICATE KEY UPDATE rule_name             = new.rule_name,
                        rule_code             = new.rule_code,
                        rule_type             = new.rule_type,
                        format_pattern        = new.format_pattern,
                        regex_pattern         = new.regex_pattern,
                        initial_version       = new.initial_version,
                        seq_length            = new.seq_length,
                        date_pattern          = new.date_pattern,
                        allow_manual_input    = new.allow_manual_input,
                        allow_major_increment = new.allow_major_increment,
                        allow_minor_increment = new.allow_minor_increment,
                        description           = new.description,
                        sort_no               = new.sort_no,
                        status                = new.status,
                        remark                = new.remark;

-- ----------------------------
-- 文档分类：按需求 M04 举的资料类型取名（管理体系文件 / 技术文件 …），不抄线上真实分类
-- 层级：管理体系文件 → 制度文件 / 作业指导书；技术文件 → 图纸 / 工艺文件 / 检验规范
-- 技术文件绑定「日期流水版本」，用于验证"分类默认版本规则"这条链路。
-- ----------------------------
INSERT INTO doc_category (id, parent_id, category_name, category_code, version_rule_id, status, sort_no,
                          description)
VALUES (1, 0, '管理体系文件', 'SYS_DOC', NULL, 1, 1, '本地开发初始化数据'),
       (2, 0, '技术文件', 'TECH_DOC', 3, 1, 2, '本地开发初始化数据'),
       (11, 1, '制度文件', 'SYS_POLICY', NULL, 1, 1, '本地开发初始化数据'),
       (12, 1, '作业指导书', 'SYS_WI', NULL, 1, 2, '本地开发初始化数据'),
       (21, 2, '图纸', 'TECH_DRAWING', NULL, 1, 1, '本地开发初始化数据'),
       (22, 2, '工艺文件', 'TECH_PROCESS', NULL, 1, 2, '本地开发初始化数据'),
       (23, 2, '检验规范', 'TECH_INSPECTION', NULL, 1, 3, '本地开发初始化数据') AS new
ON DUPLICATE KEY UPDATE parent_id       = new.parent_id,
                        category_name   = new.category_name,
                        version_rule_id = new.version_rule_id,
                        status          = new.status,
                        sort_no         = new.sort_no,
                        description     = new.description;

-- ----------------------------
-- 分类扩展字段：给「管理体系文件」定义一个字段，用于验证"父分类字段在全部后代分类生效"
-- （制度文件、作业指导书会继承到它；字段值不继承，值与文档挂在模块五）
-- ----------------------------
INSERT INTO doc_category_field (id, category_id, field_code, field_name, field_type, is_required,
                                is_searchable, sort_no, options_json, status)
VALUES (1, 1, 'applicableScope', '适用范围', 1, 0, 1, 1, NULL, 1) AS new
ON DUPLICATE KEY UPDATE category_id   = new.category_id,
                        field_name    = new.field_name,
                        field_type    = new.field_type,
                        is_required   = new.is_required,
                        is_searchable = new.is_searchable,
                        sort_no       = new.sort_no,
                        options_json  = new.options_json,
                        status        = new.status;
