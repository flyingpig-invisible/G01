# G01 智能知识库问答平台

面向慢性病健康科普场景的前后端分离知识库问答系统：医护人员上传科普资料，管理员审核发布；患者用自然语言提问，系统只在**已发布**资料中检索并给出带原文依据的回答；依据不足时拒答并转入人工，患者可按科室指定医生，医生在待办中查看会话上下文并作答，答复回传患者并进入后续问答上下文。系统提供角色权限、状态机、处理记录、状态日志、操作审计与命中率 / 拒答率统计。

技术栈：Java 21、Spring Boot 3.3.4、MyBatis-Plus 3.5.7、MySQL 8、JWT（jjwt 0.12.6）、Knife4j 4.5.0、Vue 3、Vite 5、Pinia、Axios

角色：患者 `PATIENT`、医护 `DOCTOR`、管理员 `ADMIN`

规模：11 张表、34 个 REST 接口、14 个页面（含登录页）、4 个公共组件

当前课程报告：`课程设计报告.docx`（按模板排版）、`docs/课程设计报告.md`（Markdown 源稿）

## 1. 功能清单

| 模块 | 功能 |
|---|---|
| 认证与账号 | 注册（患者 / 医护，医护必须选科室）、登录、当前用户、用户分页与启停 |
| 基础数据 | 慢性病分类查询与维护、医生列表与科室列表 |
| 知识资料 | 上传（Markdown / TXT / PDF / DOCX，SHA-256 去重）、抽取正文、切片向量化、五态流转（草稿 / 待审核 / 已发布 / 已驳回 / 已下线）、驳回、下线、删除、重建索引 |
| 智能问答 | 多轮会话、向量检索优先 + 关键词打分补充、引用依据、无依据拒答、会话重命名与逻辑删除 |
| 人工介入 | 拒答后转人工、按科室指定医生、医生待办、会话上下文、人工作答回传、仅指定医生可作答 |
| 反馈与关闭 | 评分 / 是否解决 / 文字反馈、重复反馈拦截、关闭问答 |
| 过程留痕 | 处理记录、状态变更日志、单据详情时间线 |
| 统计分析 | 问答总量、有效作答、检索到依据 / 未检索到依据、命中率 / 拒答率、按病种下钻、已发布资料数 |
| 安全审计 | 每次写操作记录操作人、角色、动作、路径、结果（ALLOW / DENIED）、错误码、耗时；不记录请求体 |

## 2. 目录结构

```text
G01-project/
├── backend/                     # Spring Boot 后端
│   ├── pom.xml
│   ├── run-local.bat            # Windows 本地启动示例（按本机 JDK 路径修改）
│   └── src/main/
│       ├── java/com/g01/kb/
│       │   ├── ai/              # AI 客户端、向量索引、关键词打分
│       │   ├── common/          # Result、错误码、异常处理、角色与用户上下文
│       │   ├── config/          # MVC、MyBatis-Plus、OpenAPI、启动建索引、生产配置校验
│       │   ├── controller/      # 10 个控制器
│       │   ├── dto/             # 请求 DTO 与校验注解
│       │   ├── entity/          # 11 个实体，对应 11 张表
│       │   ├── mapper/          # 11 个 MyBatis-Plus Mapper
│       │   ├── security/        # JWT 工具、认证拦截器、审计拦截器
│       │   ├── service/         # 服务接口与实现（含 impl）
│       │   ├── storage/         # 本地文件存储与文本抽取
│       │   └── vo/              # 响应 VO
│       └── resources/
│           ├── application.yml       # 公共配置
│           ├── application-dev.yml   # 开发 / 演示配置（开启 Knife4j）
│           └── application-prod.yml  # 生产配置（敏感项无默认值，关闭接口文档）
├── frontend/                    # Vue 3 + Vite 前端
│   ├── package.json
│   ├── vite.config.js           # /api 代理到 8080
│   └── src/
│       ├── api/                 # Axios 封装与接口定义
│       ├── components/          # 公共组件
│       ├── layouts/             # 主布局
│       ├── router/              # 路由与角色守卫
│       ├── store/               # Pinia
│       ├── styles/
│       └── views/               # 页面
├── database/
│   ├── schema.sql               # 建库建表（11 张表、外键、索引）
│   ├── seed.sql                 # 演示数据（含 1024 维向量，文件约 743 KB）
│   └── sample-uploads/          # 12 份可上传示例资料
├── docs/
│   ├── requirements.md          # 需求说明：角色、功能、状态流转、接口清单
│   ├── database-design.md       # ER 图、表结构、索引说明
│   ├── api-doc.md               # 接口文档（与 Knife4j 同步的 34 个接口）
│   ├── api-test/                # Newman / Postman 集合、环境、夹具、执行结果
│   ├── business-flow-record.md  # 主流程、异常流程、统计的测试数据与结果
│   ├── contribution-table.md    # 项目贡献表
│   ├── ai-usage-statement.md    # AI 使用说明
│   ├── img/                     # ER 图与运行截图
│   └── 课程设计报告.md          # 课程设计报告源稿
├── README.md
└── 课程设计报告.docx            # 按模板生成的 Word 报告
```

## 3. 环境要求

| 软件 | 版本 | 说明 |
|---|---|---|
| JDK | 21（`pom.xml` 指定 `<java.version>21</java.version>`） | 使用 JDK 21 构建；更高版本可能因 Lombok 兼容性需要调整 |
| Maven | 3.8+ | 构建后端 |
| MySQL | 8.0 | 库名 `kb_platform`，字符集 `utf8mb4` |
| Node.js | 18+（开发环境为 22.x） | 启动前端 |

## 4. 初始化数据库

在 MySQL 8 中依次执行（`schema.sql` 会创建 `kb_platform` 库并重建表）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < database/schema.sql
mysql -uroot -p --default-character-set=utf8mb4 < database/seed.sql
```

把示例资料复制到后端上传目录，供种子数据中的资料详情与问答使用：

```bash
# 在项目根目录执行；Linux / macOS 示例
mkdir -p backend/data/uploads
cp database/sample-uploads/* backend/data/uploads/
```

Windows 可在项目根目录执行：

```powershell
New-Item -ItemType Directory -Force backend\data\uploads | Out-Null
Copy-Item database\sample-uploads\* backend\data\uploads\ -Force
```

> `seed.sql` 中的资料切片带有向量 JSON，导入后无需重新生成向量；如果清空或修改了已发布资料，启动时会自动重建进程内索引。索引重建需要 AI Key 才能生成新向量，未配置时系统会降级为关键词检索，仍可启动。

## 5. 启动后端

### 5.1 环境变量

`application.yml` 已为本地开发提供默认值，常用变量如下：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `SERVER_PORT` | `8080` | 后端端口 |
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev` 开启 Knife4j；`prod` 要求敏感变量必填并关闭接口文档 |
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | MySQL 地址 |
| `DB_NAME` | `kb_platform` | 数据库名 |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `123456` | 数据库账号（dev 默认值，生产必须覆盖） |
| `JWT_SECRET` | 本地开发默认值 | HS256 密钥，长度不少于 32 字节；生产必填 |
| `JWT_EXPIRATION_MINUTES` | `120` | Token 有效期 |
| `AI_BASE_URL` | `https://dashscope.aliyuncs.com/compatible-mode/v1` | OpenAI 兼容接口地址 |
| `AI_API_KEY` | 空 | 百炼 / 兼容服务密钥；**禁止写入源码**，为空时降级 |
| `AI_CHAT_MODEL` / `AI_EMBEDDING_MODEL` | `qwen4-max` / `text-embedding-v4` | 对话与向量模型 |
| `AI_EMBEDDING_DIMENSION` | `1024` | 向量维度 |
| `AI_TIMEOUT_SECONDS` | `60` | AI 调用超时 |
| `AI_SIMILARITY_THRESHOLD` / `AI_TOP_K` | `0.7` / `3` | 余弦相似度阈值与返回片段数 |
| `APP_STORAGE_DIR` | `./data/uploads` | 资料原文存储目录（相对启动目录） |
| `APP_STORAGE_MAX_MB` | `20` | 单文件大小上限（MB） |
| `MAX_FILE_SIZE` / `MAX_REQUEST_SIZE` | `20MB` / `22MB` | Spring Multipart 限制 |

开发环境启动示例（PowerShell）：

```powershell
$env:DB_PASSWORD = "123456"
$env:AI_API_KEY = "sk-xxxx"     # 不设置也可以启动，只是问答会降级为关键词检索
cd backend
mvn clean package -DskipTests
java -jar target/kb-backend-0.0.1-SNAPSHOT.jar
```

Linux / macOS：

```bash
export DB_PASSWORD=123456
export AI_API_KEY=sk-xxxx
cd backend
mvn clean package -DskipTests
java -jar target/kb-backend-0.0.1-SNAPSHOT.jar
```

`application-dev.yml` 只开启 Knife4j 与开发日志，不包含明文 AI Key；未显式设置 `AI_API_KEY` 时不会发起外部模型调用。

> 仓库中的 `backend/run-local.bat` 是作者本机的示例脚本，使用了 `D:\jdk21` 与 `D:\jwhw` 路径；在本机使用时请把 JDK 路径、项目路径和 JWT 密钥文件路径改成自己的实际位置。

### 5.2 访问地址

| 地址 | 说明 |
|---|---|
| `http://localhost:8080/api/health` | 健康检查（免登录） |
| `http://localhost:8080/doc.html` | Knife4j 在线接口文档（dev） |
| `http://localhost:8080/v3/api-docs` | OpenAPI JSON（dev） |

### 5.3 生产配置（可选）

```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_URL='jdbc:mysql://127.0.0.1:3306/kb_platform?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false'
export DB_USERNAME=...
export DB_PASSWORD=...
export JWT_SECRET='至少32字节的随机字符串'
export AI_API_KEY=...
export APP_STORAGE_DIR='/data/kb/uploads'
java -jar target/kb-backend-0.0.1-SNAPSHOT.jar
```

`prod` 配置中数据库 URL / 账号 / 密码、JWT 密钥、上传目录缺失会导致启动失败（fail-fast），并关闭 Knife4j 与 `/v3/api-docs`。

## 6. 启动前端

```bash
cd frontend
npm install
npm run dev
```

访问 `http://localhost:5173`。Vite 会把 `/api` 代理到 `http://localhost:8080`；如需指向其他后端，可设置 `VITE_API_TARGET`。

构建前端静态文件：

```bash
npm run build      # 输出到 frontend/dist
```

## 7. 演示账号

所有种子账号密码均为 `123456`：

| 账号 | 角色 | 姓名 / 科室 | 说明 |
|---|---|---|---|
| `admin` | ADMIN | 系统管理员 | 全部管理能力 |
| `doctor01` | DOCTOR | 张心内科 / 心血管内科 | 资料上传、转接待办、人工作答 |
| `doctor02` | DOCTOR | 李内分泌 / 内分泌科 | 验证科室筛选与非指定医生越权 |
| `doctor03` | DOCTOR | 王呼吸科 / 呼吸内科 | 医护账号 |
| `patient01` | PATIENT | 陈建国 | 患者提问、反馈、转人工 |
| `patient02` | PATIENT | 刘桂英 | 验证水平越权 |

## 8. 测试

接口测试集合位于 `docs/api-test/`，可导入 Apifox / Postman，也可用 Newman 执行：

```bash
npx newman run docs/api-test/G01-api.postman_collection.json \
  -e docs/api-test/G01-local.postman_environment.json \
  --reporters cli,json --reporter-json-export docs/api-test/run-result.json
```

当前记录：2026-12-15 基线 43 请求 / 122 断言全部通过；2026-12-18 新增 4 请求 / 13 断言单独复测通过，累计 47 请求 / 135 断言，失败 0。执行结果见 `docs/api-test/执行结果.md`、`docs/api-test/执行结果.html` 与 `docs/api-test/run-result.json`。

主流程、异常流程与统计结果的详细记录见 `docs/business-flow-record.md`。

## 9. 课程文档

| 文件 | 内容 |
|---|---|
| `docs/requirements.md` | 角色、功能需求、权限矩阵、状态流转、异常场景、接口清单 |
| `docs/database-design.md` | 11 张表的 ER 图、字段、约束、索引与种子数据规模 |
| `docs/api-doc.md` | 34 个接口的路径、参数、响应与错误说明 |
| `docs/api-test/` | Newman / Postman 集合、环境、夹具与执行结果 |
| `docs/business-flow-record.md` | 主流程、异常流程、统计的测试数据与结果 |
| `docs/contribution-table.md` | 成员分工、任务分解、代码规模与验收对照 |
| `docs/ai-usage-statement.md` | AI 使用范围、核验方式与责任边界 |
| `docs/课程设计报告.md` | 报告 Markdown 源稿 |
| `课程设计报告.docx` | 按学校模板排版的最终 Word 报告（含正文、截图、代码、测试与总结） |

## 10. 常见问题

1. **启动时报数据库连接失败。** 确认 MySQL 已启动、`kb_platform` 已按第 4 节初始化，并检查 `DB_HOST`、`DB_PORT`、`DB_USERNAME`、`DB_PASSWORD`。
2. **问答一直拒答或没有引用。** 检查 `AI_API_KEY` 是否设置、资料是否为 `PUBLISHED`、启动日志是否打印「向量索引重建完成」。未配置密钥时会降级为关键词检索，仍可能返回依据，但不会调用大模型。
3. **`/doc.html` 打不开。** 确认当前 profile 为 `dev`；`prod` 会关闭接口文档。
4. **上传资料后检索不到。** 资料必须先「提交审核」并由管理员「审核通过」，只有 `PUBLISHED` 资料参与检索。
5. **Maven 依赖下载失败。** 检查 Maven `settings.xml` 中的镜像是否可用；本机离线缓存可在 `~/.m2/repository`。预编译环境可使用 `mvn -o`。
6. **AI 服务不可用。** 系统会捕获异常并走降级路径，接口仍返回 `1000`；可在日志中查看模型调用失败原因。生产环境请配置可用的 `AI_API_KEY`。
