# 智慧医养大数据公共服务平台 · 医生服务系统

> Spring Boot + React 19 + Vite + TailwindCSS / shadcn-ui + Recharts 的老年健康管理平台。

面向社区医生 / 护士的老年健康管理平台。后端 Spring Boot 2.7，前端 React 19 + TypeScript + Vite 单页应用，采用「墨青 · 临床守护」浅色视觉主题（青绿色主色、天蓝点缀，支持深色模式切换），签名元素为生命体征 ECG 律动。

---

## 一、技术栈

### 后端

| 层 | 技术 | 版本 |
|----|------|------|
| 运行环境 | JDK | 17+（推荐 17 / 21） |
| 后端框架 | Spring Boot | 2.7.18 |
| ORM | MyBatis-Plus | 3.5.4 |
| 连接池 | Druid | 1.2.20 |
| 数据库 | MySQL | 5.7+ / 8.0+ |
| 缓存 | Redis（Spring Data Redis） | 7.x / 8.x，Windows 版已内置 |
| 认证 | JWT（jjwt） | 0.9.1 |
| 工具库 | Hutool | 5.8.22 |
| 数据导出 | EasyExcel | 3.3.2 |
| API 文档 | Knife4j | 3.0.3 |
| AI 助手 | LangChain4j + Kimi | 1.17.2 |
| 消息（可选） | Spring Kafka | 由 Spring Boot 管理，默认关闭 |
| 邮件（可选） | Spring Boot Starter Mail | 由 Spring Boot 管理，默认关闭 |

### 前端（`frontend/`）

| 层 | 技术 | 版本 |
|----|------|------|
| 框架 | React | 19 |
| 语言 | TypeScript | ~6.0 |
| 构建工具 | Vite | 8 |
| 样式 | TailwindCSS + shadcn/ui（Radix UI） | 3.4 |
| 状态 / 数据 | Zustand + TanStack React Query | 5.x |
| 路由 | React Router | 7 |
| 图表 | Recharts | 3.9 |
| 动效 / 3D | GSAP + Three.js（React Three Fiber） | 3.15 / 0.185 |
| 请求 | Axios | 1.18 |
| 移动端 | Capacitor | 8（Android） |
| 代码检查 | oxlint + TypeScript | — |

### 流式处理（可选）

| 组件 | 版本 | 说明 |
|------|------|------|
| Kafka | 3.8（bitnami） | 体征事件流，KRaft 单节点 |
| Flink | 1.19（Java 17） | 实时窗口规则计算，独立作业 `streaming/flink-vital-job` |
| ClickHouse | 24.8 | 体征 / 预警历史明细与聚合分析 |

### 构建与部署

| 组件 | 说明 |
|------|------|
| Maven Wrapper | 免装 Maven，`mvnw` / `mvnw.cmd` |
| Docker Compose | 基础模式（MySQL + Redis + 应用 + Nginx）与 `streaming` profile |
| Nginx | 反向代理（`deploy/nginx/nginx.conf`） |

> 前端构建与部署：`npm run build` 生成 `frontend/dist/`；`npm run deploy` 会将构建产物同步到 Spring Boot 的 `src/main/resources/static/`，由后端统一托管，`SpaForwardController` 将前端路由转发回 `index.html`。

---

## 二、环境配置要求（重点）

拉取项目后，**只有 2 样需要你自己安装并配置**：JDK 和 MySQL。
Maven 和 Redis 已随仓库提供，无需另装。逐项说明如下。

### 2.1 JDK（必须自备）

| 项目 | 要求 |
|------|------|
| 最低版本 | **JDK 17** |
| 推荐版本 | JDK 17 或 JDK 21（均已验证可用） |
| 下载地址 | <https://adoptium.net/>（选 Temurin 17 / 21） |

**安装后验证**（命令行执行）：

```bash
java -version
```

看到 `version "17"` 或 `"21"` 即可。若提示命令未找到，需把 JDK 的 `bin` 目录加入系统环境变量 `PATH`，并建议设置 `JAVA_HOME` 指向 JDK 安装目录。

### 2.2 MySQL（必须自备）

| 配置项 | 要求 / 默认值 |
|--------|--------------|
| 版本 | MySQL 5.7+ 或 8.0+ |
| 运行地址 | `localhost:3306` |
| 账号 | `root` |
| 密码 | `123456` |
| 数据库名 | `medical_doctor`（**无需手动创建**） |
| 字符集 | utf8mb4 |

> **关键**：应用配置了 `createDatabaseIfNotExist=true` 且 `sql.init.mode=always`，
> 首次启动会**自动创建数据库 `medical_doctor`、自动建表、自动灌入测试数据**，你无需手动执行任何 SQL。

**如果你的 MySQL root 密码不是 `123456`**：打开 [src/main/resources/application.yml](src/main/resources/application.yml)，修改第 15 行：

```yaml
spring:
  datasource:
    username: root
    password: 你的真实密码   # ← 改这里
```

**安装后验证**（命令行执行）：

```bash
mysql -u root -p        # 输入密码后能进入 mysql> 即正常
```

### 2.3 Redis（Windows 免装 / Mac·Linux 需装）

| 配置项 | 默认值 |
|--------|--------|
| 运行地址 | `localhost:6379` |
| 密码 | 无 |
| 数据库索引 | 0 |

- **Windows**：仓库已内置 Redis（目录 `Redis-8.8.0-Windows-x64-cygwin-with-Service/`），
  `start.bat` 会自动启动，**无需安装**。
- **macOS / Linux**：内置的是 Windows 二进制，用不了，需自行安装：
  ```bash
  # macOS
  brew install redis && brew services start redis
  # Ubuntu / Debian
  sudo apt install redis-server && sudo systemctl start redis
  ```

### 2.4 Maven（完全免装）

仓库已内置 **Maven Wrapper**（`mvnw` / `mvnw.cmd`）。首次运行时会自动下载对应版本的 Maven 和全部依赖，你**无需安装 Maven**。首次下载依赖耗时较长，属正常现象。

---

## 三、快速启动

### 方式一：一键脚本（推荐）

**Windows** —— 双击 `start.bat`，或在项目根目录执行：

```bat
start.bat
```

脚本自动完成：检查 Java → 启动内置 Redis → 下载依赖并启动应用。

**macOS / Linux** —— 先确认 Redis 已启动（见 2.3），再执行：

```bash
./start.sh
```

### 方式二：手动启动（任意平台）

```bash
# 第 1 步：启动 Redis
#   Windows: 双击 Redis-8.8.0-Windows-x64-cygwin-with-Service\redis-server.exe
#   Mac/Linux: brew services start redis  或  sudo systemctl start redis

# 第 2 步：启动应用（mvnw 自动下载 Maven 与依赖）
./mvnw spring-boot:run        # macOS / Linux
mvnw.cmd spring-boot:run      # Windows
```

启动成功的标志（控制台输出）：

```
Tomcat started on port(s): 8080 (http)
Started MedicalDoctorApplication in x.x seconds
```

### 启动前核对清单

| # | 检查项 | 验证方式 |
|---|--------|----------|
| 1 | JDK 17+ 已装 | `java -version` |
| 2 | MySQL 已启动，密码匹配 | `mysql -u root -p` |
| 3 | Redis 已启动 | Windows 内置自动起 / Mac·Linux `redis-cli ping` 返回 PONG |

### 方式三：Docker 一键部署（无需自备 JDK / MySQL / Redis）

只需装好 **Docker** 和 **Docker Compose**，一条命令拉起全套环境（MySQL + Redis + 应用 + Nginx 反向代理），
数据库、缓存、JDK 全部在容器里，无需在本机安装任何东西：

```bash
docker compose up -d --build
```

首次构建会下载依赖、编译打包，耗时较久，之后启动很快。启动后访问：

- **<http://localhost>** （经 Nginx 反向代理，80 端口）
- 或 <http://localhost:8080>（如需直连应用，可在 compose 中给 app 服务放开端口映射）

常用命令：

```bash
docker compose logs -f app     # 查看应用日志
docker compose ps              # 查看各服务状态
docker compose down            # 停止并移除容器（数据保留在数据卷）
docker compose down -v         # 连同数据卷一起删除（清空数据库）
```

> 容器编排说明：MySQL 通过健康检查就绪后应用才启动；数据库首启自动建表灌数据；
> MySQL 数据持久化在 Docker 数据卷 `mysql-data`，重启不丢。

---

## 四、访问系统

启动后浏览器打开：**<http://localhost:8080>**

| 地址 | 说明 |
|------|------|
| `http://localhost:8080` | 登录页 |
| `http://localhost:8080/druid` | Druid 连接池 / SQL 监控（登录 `admin` / `123456`） |

### 测试账号

| 账号 | 密码 | 角色 |
|------|------|------|
| `admin` | `admin123` | 系统管理员 |
| `doctor01` | `doctor123` | 医生（张医生） |
| `doctor02` | `doctor123` | 医生（李医生） |
| `nurse01` | `nurse123` | 护士 |

> 登录需输入页面上的图形验证码，点击图片可刷新。

---

## 五、常见问题

**Q1：端口 8080 被占用**
```bash
# Windows：查占用并结束进程
netstat -ano | findstr :8080
taskkill /F /PID <上一步查到的PID>
```
或改端口启动：`mvnw.cmd spring-boot:run -Dspring-boot.run.arguments="--server.port=8088"`

**Q2：MySQL 连接失败 `Access denied` / `Communications link failure`**
1. 确认 MySQL 服务已启动（Windows：`services.msc` 找 MySQL；Mac：`brew services list`）
2. 确认 `application.yml` 里的密码与你本机 root 密码一致
3. 确认 MySQL 监听 3306：`netstat -ano | findstr :3306`

**Q3：首次启动很慢**
Maven Wrapper 正在下载 Maven 和依赖，属正常，耐心等待（取决于网速，可能几分钟）。

**Q4：登录后页面空白 / 样式不对**
浏览器按 `Ctrl+F5` 强制刷新清缓存；或在控制台执行 `localStorage.clear()` 后重新访问。

**Q5：Redis 连接失败**
确认 Redis 已启动并监听 6379。Windows 用内置的；Mac/Linux 执行 `redis-cli ping`，返回 `PONG` 即正常。

---

## 六、项目结构

```
├── src/main/java/com/medical/     # 后端源码（controller/service/mapper/entity/realtime/streaming/analytics/assistant）
├── src/main/resources/
│   ├── application.yml             # 应用配置（端口/数据库/Redis/JWT）
│   ├── db/                         # 自动执行的建表与测试数据 SQL
│   └── static/                     # 前端构建产物（npm run deploy 同步，含 index.html）
├── frontend/                       # 前端源码（React 19 + TypeScript + Vite）
│   └── src/pages/                  # 医生/护士/管理员分角色页面
├── streaming/
│   ├── flink-vital-job/            # 独立 Flink 实时体征作业
│   └── clickhouse/init/            # ClickHouse 建表与物化视图 DDL
├── sql/                            # 数据库脚本备份
├── docs/                           # 需求/设计/数据库等文档
├── Redis-8.8.0-Windows-x64-.../    # 内置 Windows 版 Redis
├── mvnw / mvnw.cmd / .mvn/         # Maven Wrapper（免装 Maven）
├── start.bat / start.sh            # 一键启动脚本
├── docker-compose.yml              # Docker Compose（基础 + streaming profile）
└── pom.xml                         # Maven 项目配置
```

---

## 七、安全提示

仓库中的数据库密码为本地开发用弱密码（`123456`）。**若部署到真实/公网环境，请务必**：
- 改用强密码，并通过环境变量注入，而非硬编码进 `application.yml`
- 修改 JWT 密钥（`application.yml` 中 `jwt.secret`）
- 为 Redis 设置访问密码

---

## 八、实时体征流处理与大数据分析

系统已在原有 Spring Boot 业务能力上实现四阶段渐进式实时数据架构。基础模式继续使用 MySQL + Redis；需要大吞吐实时处理和历史分析时，开启 Kafka、Flink 与 ClickHouse。

### 8.1 总体架构

```mermaid
flowchart LR
  D[设备或模拟体征数据] --> A[Spring Boot 数据接入]
  A --> M[(MySQL 业务库)]
  A --> R[(Redis 最新状态与实时窗口)]
  R --> S[定时规则判断]
  S --> W[HealthWarning 健康预警]
  W --> P[Redis Pub/Sub]
  P --> E[医生端 SSE 推送]
  A -. 可选 .-> K[(Kafka medical.vitals)]
  K --> C[Spring Kafka 消费者]
  C --> I[(MySQL vital_event_inbox)]
  K --> F[Flink 1.19 实时作业]
  F --> M
  F --> R
  F --> H[(ClickHouse 分析库)]
  H --> X[分析 REST API]
```

| 组件 | 职责 |
|---|---|
| MySQL | 事务性业务数据、`vital_sign_data`、`health_warning`、Kafka 幂等消费台账 |
| Redis | 最新体征、短期窗口、预警冷却状态与 Pub/Sub 推送 |
| Kafka | 解耦数据接入、持久化和实时计算的体征事件流 |
| Flink | 基于事件时间、水位线和滑动窗口的实时规则计算 |
| ClickHouse | 体征与预警历史明细、小时级聚合和分析查询 |

### 8.2 第一阶段：Spring Boot + Redis 模拟 Flink 能力

```text
设备/API 上传体征
 -> MySQL vital_sign_data
 -> Redis Sorted Set 滑动窗口
 -> 每 10 秒扫描活跃窗口
 -> 最近 10 分钟内异常样本数 >= 3
 -> 创建 HealthWarning
 -> Redis Pub/Sub：medical:warning:realtime
 -> /api/warnings/stream（SSE）推送给医生端
```

核心实现：

- `src/main/java/com/medical/realtime/RealtimeVitalWindowService.java`
- `src/main/java/com/medical/realtime/RealtimeVitalWindowScheduler.java`
- `src/main/java/com/medical/realtime/RealtimeVitalWindowSnapshot.java`
- `src/main/java/com/medical/realtime/RealtimeVitalProperties.java`
- `src/main/java/com/medical/service/impl/VitalSignServiceImpl.java`

| 环境变量 | 默认值 | 说明 |
|---|---:|---|
| `REALTIME_VITAL_ENABLED` | `true` | 第一阶段实时规则开关 |
| `REALTIME_VITAL_WINDOW_SECONDS` | `600` | 滑动窗口长度，默认 10 分钟 |
| `REALTIME_VITAL_MIN_ABNORMAL_SAMPLES` | `3` | 触发预警所需的最少异常样本数 |
| `REALTIME_VITAL_WARNING_COOLDOWN_SECONDS` | `1800` | 同一老人和体征类型的预警冷却时间，默认 30 分钟 |
| `REALTIME_VITAL_STATE_TTL_SECONDS` | `1800` | Redis 状态过期时间 |
| `REALTIME_VITAL_EVALUATION_INTERVAL_MS` | `10000` | 规则扫描间隔，默认 10 秒 |

实时状态接口：

```text
GET /api/vitals/realtime/{elderId}
GET /api/vitals/realtime/status
GET /api/warnings/stream?token=<JWT>&tokenId=<session-id>
```

> 浏览器端预警通道使用 SSE `EventSource`，当前不是 WebSocket 端点。

### 8.3 第二阶段：Spring Boot + Kafka 事件流

MySQL 事务提交后，`VitalSignKafkaPublisher` 将统一的 `VitalSignEvent` JSON 事件发布到 `medical.vitals`。`VitalSignKafkaConsumer` 消费该事件，并用 `INSERT IGNORE` 写入 `vital_event_inbox` 幂等台账，不会重复插入业务体征数据。

核心目录：

```text
src/main/java/com/medical/streaming/
|-- model/VitalSignEvent.java               统一体征事件模型
|-- event/VitalSignPersistedEvent.java      事务提交事件
|-- kafka/KafkaStreamingConfiguration.java  Kafka 配置
|-- kafka/KafkaStreamingProperties.java     Kafka 参数
|-- kafka/VitalSignKafkaPublisher.java      事件发布
|-- kafka/VitalSignKafkaConsumer.java       事件消费与幂等台账
```

默认关闭 Kafka，避免影响原有本地启动：

```yaml
streaming:
  kafka:
    enabled: false
    bootstrap-servers: localhost:9092
    vital-topic: medical.vitals
    group-id: medical-vital-persistence
```

PowerShell 开启方式：

```powershell
$env:STREAMING_KAFKA_ENABLED = "true"
$env:KAFKA_BOOTSTRAP_SERVERS = "localhost:29092"
$env:KAFKA_VITAL_TOPIC = "medical.vitals"
$env:KAFKA_VITAL_GROUP = "medical-vital-persistence"
```

Docker Compose 容器内使用 `kafka:9092`，宿主机一般使用 `localhost:29092`。

### 8.4 第三阶段：Kafka + Flink 实时规则计算

独立 Flink 作业位于 `streaming/flink-vital-job`，处理链路如下：

```text
Kafka medical.vitals
 -> JSON 解析与校验
 -> 事件时间与 30 秒乱序水位线
 -> 按 elderId + dataType 分组
 -> 10 分钟窗口、1 分钟滑动步长
 -> 异常样本数 >= 3
 -> keyed cooldown 状态去重
 -> MySQL health_warning
 -> Redis 最新体征 / 预警状态
 -> ClickHouse 历史明细
```

构建作业：

```powershell
cd streaming/flink-vital-job
mvn -q -DskipTests package
```

构建产物：`streaming/flink-vital-job/target/flink-vital-job-1.0.0.jar`。

启动流式服务后提交作业：

```powershell
docker cp .\streaming\flink-vital-job\target\flink-vital-job-1.0.0.jar medical-flink-jobmanager:/opt/flink/lib/flink-vital-job.jar
docker compose --profile streaming restart flink-jobmanager flink-taskmanager
docker exec medical-flink-jobmanager flink run -d `
  -c com.medical.flink.VitalSignFlinkJob `
  /opt/flink/lib/flink-vital-job.jar `
  --kafka-bootstrap kafka:9092 --kafka-topic medical.vitals `
  --kafka-group medical-flink-vital-rules `
  --redis-host redis --redis-port 6379 `
  --clickhouse-url http://clickhouse:8123 --clickhouse-database medical_analytics `
  --mysql-host mysql --mysql-port 3306 --mysql-database medical_doctor `
  --mysql-user root --mysql-password 123456 `
  --checkpoint-dir file:///opt/flink/checkpoints `
  --min-abnormal-samples 3 --window-minutes 10 --slide-minutes 1
```

Flink 控制台地址：`http://localhost:8081`。MySQL Sink 使用 `health_warning.source_event_key` 保证幂等写入。

### 8.5 第四阶段：MySQL + Redis + ClickHouse 分层分析

ClickHouse 初始化脚本：`streaming/clickhouse/init/001_vital_analytics.sql`。

它会在 `medical_analytics` 库中创建：

- `vital_sign_event`：体征历史明细表；
- `vital_sign_hourly_summary`：小时级体征聚合表；
- `flink_warning_event`：Flink 预警明细表；
- `warning_hourly_summary`：小时级预警聚合表；
- 明细表对应的物化视图。

Spring Boot 通过 ClickHouse HTTP 接口查询，不新增第二个 JDBC 数据源：

```yaml
analytics:
  clickhouse:
    enabled: false
    base-url: http://localhost:8123
    database: medical_analytics
    username: default
    password: ""
```

分析接口：

```text
GET /api/analytics/status
GET /api/analytics/vitals/trend?elderId=1&dataType=3&from=2026-08-01 00:00:00&to=2026-08-09 23:59:59
GET /api/analytics/warnings/summary?from=2026-08-01 00:00:00&to=2026-08-09 23:59:59
GET /api/analytics/elder/1/profile
GET /api/analytics/overview
```

### 8.6 完整流式模式启动

基础模式仍可直接使用：

```bash
docker compose up -d --build
```

完整流式模式会额外启动 Kafka、ClickHouse、Flink JobManager 和 Flink TaskManager：

```powershell
$env:STREAMING_KAFKA_ENABLED = "true"
$env:ANALYTICS_CLICKHOUSE_ENABLED = "true"
$env:KAFKA_BOOTSTRAP_SERVERS = "kafka:9092"
$env:CLICKHOUSE_URL = "http://clickhouse:8123"
docker compose --profile streaming up -d --build
```

常用命令：

```bash
docker compose --profile streaming ps
docker compose logs -f app
docker compose logs -f kafka
docker compose logs -f flink-jobmanager
docker compose --profile streaming down
```

> `docker compose --profile streaming down -v` 会删除 MySQL、Kafka、ClickHouse 和 Flink checkpoint 数据卷，请谨慎使用。

### 8.7 数据库迁移与验证

- `src/main/resources/db/schema.sql`：MySQL 初始化结构，包含 `vital_event_inbox` 与 `health_warning.source_event_key`。
- `sql/m4_realtime_vital_window.sql`：已有数据库的 Redis 实时窗口相关迁移脚本。
- `sql/m5_flink_warning_source_key.sql`：Flink 预警幂等字段迁移脚本；执行前请先备份数据库。
- `streaming/clickhouse/init/001_vital_analytics.sql`：ClickHouse 表、聚合表和物化视图。

验证命令：

```powershell
mvn -q -DskipTests compile
mvn -q test
cd streaming/flink-vital-job
mvn -q -DskipTests package
docker compose config
```

最小端到端验证：启动 `streaming` profile，提交 Flink JAR，上传或模拟异常体征数据，然后检查 Kafka、Flink UI、Redis、MySQL `health_warning`、ClickHouse 分析结果和预警 SSE 流。

> 同一批体征事件只能选择一个预警规则执行者。若 Spring 的第一阶段和 Flink 同时处理同一事件，可能生成重复预警。Flink 当前直写 MySQL 预警，不会自动创建 Spring `WarningService` 的时间线记录和 SSE 推送日志；生产环境建议将 Flink 预警写入专用 Kafka 主题，再由 Spring 预警消费者统一审计和推送。

---

## 九、AI 助手功能

系统内置 Kimi AI 助手，面向医生、护士和管理员提供健康数据查询、预警分析和受控业务操作辅助。AI 助手不能任意访问网络或执行任意 URL，只能使用白名单内的站内 API 工具。

### 9.1 功能特性

- 支持普通对话和 SSE 流式对话。
- 支持老人、体征、预警、护理、随访和健康报告等业务数据查询。
- 写操作会先创建待确认操作，必须由当前用户明确确认后才会执行。
- Redis 保存按会话 ID 管理的对话记忆，并设置 TTL。
- 继承当前用户 JWT 和 `tokenId`，按角色与路由白名单鉴权。
- 工具调用写入审计记录，便于追溯 AI 产生的业务行为。

### 9.2 AI 助手接口

```text
GET    /api/assistant/status                   查询 AI 配置和模型状态
POST   /api/assistant/chat                     同步对话
POST   /api/assistant/chat/stream              SSE 流式对话
POST   /api/assistant/actions/{token}/confirm  确认待执行操作
DELETE /api/assistant/actions/{token}          取消待执行操作
```

### 9.3 Kimi 配置

```yaml
assistant:
  kimi:
    api-key: KIMI_API_KEY
    base-url: https://api.kimi.com/coding/v1
    model: kimi-for-coding
    connect-timeout: 10s
    read-timeout: 60s
```

开发环境设置 `KIMI_API_KEY` 后即可调用实际模型。可通过 `/api/assistant/status` 检查模型是否已经配置。生产环境请使用环境变量或密钥管理服务，不要将真实密钥提交到仓库。

### 9.4 AI 安全执行流程

```text
用户提问
 -> AI 分析意图并选择受控工具
 -> 查询操作：直接返回结果
 -> 写操作：创建待确认 token
 -> 用户明确确认
 -> 继承用户 JWT 执行白名单 API
 -> 写入操作审计记录
```

受控写操作包括 AI 健康报告、随访计划、预警处理、护理记录、转诊状态和站内消息。路由白名单由 `AssistantInternalApiInvoker` 维护，禁止 AI 随意请求任意地址。

AI 助手代码位于：

```text
src/main/java/com/medical/assistant/
|-- agent/                         AI Agent 编排
|-- config/                        Kimi 与助手配置
|-- controller/AssistantController.java
|-- dto/                           请求和响应对象
|-- service/                       对话、记忆和操作确认服务
|-- tool/                          站内 API 工具与权限白名单
```
