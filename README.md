# 企业图文档管理系统（LibZY）

面向制造型企业的**图纸与文档一体化管理平台**：技术资料与业务文件的分类归档、统一台账、版本管理、
访问权限、审批流转与操作审计。

| 层 | 选型 |
|---|---|
| 后端 | Java 21 · Spring Boot 3.5 · MyBatis-Plus · Jakarta Validation |
| 前端 | Vue 3 · TypeScript · Vite · Element Plus · Pinia · Vue Router |
| 数据库 | MySQL 8.0（库名 `doc_center`，utf8mb4 / `utf8mb4_0900_ai_ci`） |
| 缓存 / 会话 | Redis（登录态、Token 与字典缓存） |
| 文件存储 | MinIO（S3 兼容；预览与下载走**预签名 URL**） |
| 部署形态 | 前后端分离的**单体应用** + Nginx（托管前端静态资源并同源转发 `/api`） |

功能范围、接口口径与开发规范分别见 `企业图文档管理系统/`、`docs/`、`AGENTS.md`。

---

## 目录结构

```
LibZY/
├── backend/                  Spring Boot 3 后端（REST 接口，监听 8080）
├── frontend/                 Vue 3 + Vite 前端（开发服务 5173）
├── docs/                     部署说明、接口说明、页面清单、待办清单
├── scripts/                  本地环境启停脚本 + 本地初始化数据（init-local-data.sql）
├── 企业图文档管理系统/        需求文档、进度表、doc_center.sql（库结构唯一依据）
└── AGENTS.md                 开发规范与硬规则（**动手前先读**）
```

---

## 一、本地启动

### 0. 先装好这些

| 组件 | 版本要求 | 默认监听 | 说明 |
|---|---|---|---|
| JDK | 21（Temurin 21.0.8 实测） | — | 后端 |
| Maven | 3.9+（3.9.14 实测） | — | 后端构建 |
| Node / npm | 22（22.16.0 / 10.9.2 实测） | — | 前端 |
| MySQL | **8.0**（8.0.43 实测） | 127.0.0.1:**3307** | 库结构与初始数据用了 `utf8mb4_0900_ai_ci`，**8.0 才有**，5.7 导入会失败 |
| Redis | 5+（5.0.14 实测） | 127.0.0.1:**6380** | 带密码；端口按自己的实例调整 |
| MinIO | 任意近期版本 | 9000（控制台 9001） | 文件存储，bucket 应用启动时自动创建 |

端口都可以改，改哪里见下面第 1 步的说明；本文按上表的默认值写。

### 1. 准备凭据文件（两个，都不进仓库）

**① 仓库根 `.env.local`** —— 启停脚本读它取端口与凭据（已 gitignore，脚本本身不含密码）：

```ini
MYSQL_HOST=127.0.0.1
MYSQL_PORT=3307
MYSQL_DATABASE=doc_center
MYSQL_USER=doc_app
MYSQL_PASSWORD=改成你自己的
MYSQL_ROOT_USER=root
MYSQL_ROOT_PASSWORD=改成你自己的

REDIS_HOST=127.0.0.1
REDIS_PORT=6380
REDIS_PASSWORD=改成你自己的
REDIS_DATABASE=0

MINIO_ENDPOINT=http://127.0.0.1:9000
MINIO_CONSOLE=http://127.0.0.1:9001
MINIO_ROOT_USER=改成你自己的
MINIO_ROOT_PASSWORD=改成你自己的
MINIO_BUCKET=doc-center
```

**② 后端 `backend/src/main/resources/application-local.yml`** —— 把同目录下的
`application-local.yml.example` 复制一份改名即可（同样已 gitignore），里面的值从上面的键取。
其中 `app.jwt.secret` **没有**对应变量，自行生成一个（HS256 要求至少 32 字节）：

```bash
openssl rand -hex 32
```

> ⚠️ 脚本 `scripts/start-env.cmd` 里还有 `MYSQL_HOME`、`MINIO_HOME` 两个**绝对路径**（指向作者本机的绿色版安装目录）。
> 换机器要先把这两行改成自己的 MySQL 8 / MinIO 安装目录，否则脚本拉不起来。

### 2. 起依赖（MySQL 8 + Redis + MinIO）

```bat
scripts\start-env.cmd      :: 启动 MySQL 8 + MinIO（已在跑则跳过），最后打印四个端口状态
scripts\status-env.cmd     :: 只看端口状态
scripts\stop-env.cmd       :: 停止 MySQL 8 + MinIO
```

- MySQL 8 与 MinIO 若按绿色版/免安装方式部署（没注册成服务），**重启电脑后要重新执行 `start-env.cmd`**。
- Redis 一般装成 Windows 服务、开机自启，脚本不管它。

### 3. 建库 + 导入结构与初始化数据

```bat
:: 建库
mysql8 -h127.0.0.1 -P3307 -uroot -p -e "CREATE DATABASE IF NOT EXISTS doc_center DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"

:: 表结构（唯一依据，不要手改）：35 张表
mysql8 -h127.0.0.1 -P3307 -uroot -p --default-character-set=utf8mb4 doc_center < "企业图文档管理系统\doc_center.sql"

:: 本地初始化数据：部门、角色、账号、系统管理菜单、四个系统配置
mysql8 -h127.0.0.1 -P3307 -uroot -p --default-character-set=utf8mb4 doc_center < "scripts\init-local-data.sql"
```

- `doc_center.sql` **只有结构、没有数据**，空库里没有任何账号，登录相关功能无法验证，所以要再跑一次 `init-local-data.sql`。
- 初始化脚本**可重复执行**：主键固定，冲突时只同步基础属性，不会覆盖你改过的密码。
- 里面创建的账号是 **`admin`**（超管）与 **`zhangsan`**（只授了「系统管理 → 用户管理」的查看权限），
  初始密码都是 `123456`。**这份数据只用于本地开发，生产不要导入。**
- 如果本机没装 `mysql8` 这类封装，直接用完整路径调用 `mysql.exe`，或把 `mysql8` 换成 `mysql`。

### 4. 起后端

```bash
cd backend
mvn spring-boot:run                      # 监听 http://127.0.0.1:8080
```

起来后先自检依赖连通性（三项都应是 `UP`）：

```bash
curl http://127.0.0.1:8080/api/health
```

### 5. 起前端

```bash
cd frontend
npm install
npm run dev                              # 打开 http://localhost:5173
```

> ⚠️ **地址要用 `localhost`，不要写 `127.0.0.1`**：Vite 默认只监听 IPv6 的 localhost（`[::1]:5173`），
> `127.0.0.1:5173` 会连不上。

开发期前端把 `/api`、`/open/api` 代理到后端（目标见 `frontend/.env.development` 的 `VITE_PROXY_TARGET`），
因此本地不涉及跨域，后端也不需要配 CORS。

### 6. 登录

浏览器打开 <http://localhost:5173>，用 `admin` / `123456` 登录；想看"按角色下发菜单"的效果就用 `zhangsan`。

---

## 二、测试与构建

```bash
# 后端单元测试：不依赖外部环境，随时可跑
cd backend && mvn test

# 后端冒烟测试：需要 MySQL / Redis / MinIO 已启动（跑真实 HTTP + 数据库 + 对象存储链路）
cd backend && TWD_LOCAL_ENV=true mvn test

# 后端打包：产出 target/doccenter-0.1.0-SNAPSHOT.jar
cd backend && mvn -DskipTests package

# 前端：先跑 vue-tsc 类型检查再打包，交付前必须通过
cd frontend && npm run build
```

`/api/health` 是运维／开发用的连通性自检接口（不属于业务模块）：不进菜单、不参与权限体系、
不返回业务数据，只回 MySQL／Redis／MinIO 的通断与当前 profile。

---

## 三、生产部署

### 3.1 依赖服务

- **MySQL 8.0**：建库 + 只导入 `doc_center.sql`（**不要**导入 `scripts/init-local-data.sql`），
  账号、初始管理员与业务数据的准备按你们的运维规范来。
- **Redis**：可直接复用现有实例，注意配 `requirepass`（对应 `spring.data.redis.password`）。
- **MinIO**：`app.minio.bucket` 是**必填项**（没有默认值，未配时启动即报错），
  应用启动时会自动创建这个桶（示例配置里填的是 `doc-center`）。

### 3.2 后端

```bash
cd backend && mvn -DskipTests package
java -jar target/doccenter-0.1.0-SNAPSHOT.jar \
  --spring.profiles.active=prod \
  --spring.config.additional-location=file:/opt/doccenter/config/
```

- 非敏感配置在 jar 内的 `application.yml`（端口、上传上限、预签名有效期、放行路径等）。
- 凭据与密钥放**外部**配置文件或环境变量（`spring.datasource.*`、`spring.data.redis.*`、
  `app.minio.*`、`app.jwt.secret`），不要写进仓库；默认 profile 是 `local`，
  生产用 `SPRING_PROFILES_ACTIVE` 覆盖成一个只存在于部署环境的 profile。
- 建议把 `/api/health` 接到存活探测上。

### 3.3 前端 + Nginx

```bash
cd frontend && npm run build          # 产物在 frontend/dist
```

Nginx 大致长这样（路径与域名换成自己的）：

```nginx
server {
    listen       80;
    server_name  your.domain.com;

    root  /opt/doccenter/dist;        # 即 frontend/dist 的内容
    index index.html;

    # 单页应用：找不到的路径交给前端路由
    location / {
        try_files $uri $uri/ /index.html;
    }

    # 业务接口与开放接口同源转发到后端
    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host              $host;
        proxy_set_header X-Real-IP         $remote_addr;
        proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
        client_max_body_size 200m;        # 不要小于后端的单文件上限
    }

    location /open/api/ {
        proxy_pass http://127.0.0.1:8080;
    }
}
```

### 3.4 生产环境必须注意的四件事

1. **对象存储地址必须浏览器可达**。预览与下载链接是后端签发的 MinIO **预签名 URL**，
   内容是浏览器直接去取的、**不经过 `/api` 代理**：`app.minio.endpoint` 要填浏览器能访问的地址
   （独立域名，或在 Nginx 上加一个 location 反代到 MinIO）。写成只有内网能连的地址时，
   页面上预览与下载会打不开，而接口本身却是成功的——很难排查。
2. **上传上限是两处取小值**：生效值 = `sys_config` 里的 `doc.maxUploadSizeMb`
   与 `spring.servlet.multipart.max-file-size` 中的**较小者**（Spring 会先拦下超限请求），
   Nginx 的 `client_max_body_size` 也不能比它小。
3. **凭据与密钥不进仓库**：数据库 / Redis / MinIO 的凭据与 `app.jwt.secret` 只放部署环境；
   `.env.local`、`application-local.yml`、`.env.*`、`*.key`、`*.pem` 都已在 `.gitignore` 中。
4. **开放接口免登录**：`/open/api/**` 按需求不校验调用方身份，**靠网络访问控制限定范围**——
   部署时在 Nginx / 防火墙层限定来源与调用频次，不要在应用里加鉴权而破坏调用方约定。

---

## 四、文档索引

| 文件 | 内容 |
|---|---|
| `AGENTS.md` | 硬规则、技术栈、状态字典、写入规则、编码与 Git 规范（**改代码前先读**） |
| `docs/部署说明.md` | 完整环境搭建细节（含本机绿色版安装、凭据位置与踩过的坑） |
| `docs/接口说明.md` | 全部接口、权限口径、业务规则与取数口径 |
| `docs/页面清单.md` | 页面清单、字段与交互对照记录 |
| `docs/待办清单.md` | 未完成项、待确认口径、已定口径 |
| `企业图文档管理系统/` | 需求规格说明书、用户版说明文档、`doc_center.sql`、功能模块与进度表 |
