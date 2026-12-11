# ai-interview backend —— AI 模拟面试与能力提升平台（后端）

Spring Boot 3.3 单体后端：**简历上传与多维分析 → 个性化 AI 模拟面试（文字/语音）→ 六维评估报告 → 能力成长与个性化推荐**。
本 README 面向第一次接手的新同学，目标：**从零开始 30 分钟内把系统跑起来并完成一场面试**。

> 课程文档与全程开发/验证记录在仓库根 `开发计划/` 目录（系统实现方案 = 需求基线、后端开发计划 = 任务分解、进度记录 = 唯一进度事实源）。本文件只讲"怎么跑、怎么测、怎么部署、怎么排错"。

---

## 1. 环境要求

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 17 | `maven.compiler.release=17`；更高版本 JDK 编译目标仍是 17，但运行建议直接用 17（ByteBuddy/CGLIB 兼容） |
| Maven | 3.9+ | 国内网络建议配阿里云镜像（本仓库 `docker-maven-settings.xml` 有一份参考） |
| Docker | 任意可运行 compose 的环境 | 提供 MySQL 8 + Redis 7 + Qdrant（可选，向量索引）；Docker Hub 直连超时可换镜像加速源 |
| Node | ≥ 18（可选） | 仅手工验证 WebSocket 时用（原生 `WebSocket` 客户端）；不装不影响开发 |

> 本项目开发机约定（供参考，其他机器按自身环境调整）：JDK 17 装在 `~/tools/jdk-17.0.20.1+1`，运行前 `export JAVA_HOME=~/tools/jdk-17.0.20.1+1/Contents/Home`；本机 6379 被别的项目占用，开发期 Redis 固定映射 **6380**（`application-dev.yml` 与 `docker-compose.dev.yml` 已一致）。

## 2. 快速开始（约 5 分钟）

```bash
# 0) 进入后端工程（仓库根为 ai-interview/），并确认 JDK 17（FIX-17：构建带 enforcer 门禁，
#    JDK 25 会在构建最开始明确报错"本项目要求 JDK 17"，避免测试期 Byte Buddy 难懂失败）
cd ai-interview
echo $JAVA_HOME          # 应指向 jdk-17…；不对就执行下一行
export JAVA_HOME=~/tools/jdk-17.0.20.1+1/Contents/Home && export PATH="$JAVA_HOME/bin:$PATH"
"$JAVA_HOME/bin/java" -version   # openjdk version "17…"

# 1) 起开发依赖：MySQL 8（3306）+ Redis 7（宿主机 6380）
docker compose -f docker-compose.dev.yml up -d
docker ps          # 等 aiinterview-mysql / aiinterview-redis 变成 (healthy)

# 2) 启动后端（dev profile：Flyway 自动建 14 张业务表并灌种子 V2~V6 + 简历功能 V8 + 用户级 AI 配置 V9 + 知识向量索引 V10）
cd backend
mvn spring-boot:run

# 3) 健康检查（另开终端）
curl http://127.0.0.1:8080/actuator/health        # {"status":"UP"}

# 4) 登录验证（种子账号见下）
curl -s -X POST http://127.0.0.1:8080/api/auth/login \
  -H 'Content-Type: application/json' -d '{"username":"demo01","password":"123456"}'
```

种子账号（V2 迁移自带）：

| 账号 | 密码 | 角色 |
|---|---|---|
| `admin` | `Admin@123456` | 管理员（可访问 /api/admin/**） |
| `demo01` | `123456` | 学生（演示用） |

**8080 被占用时**：`mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=18080`（后续 curl 换端口即可）。

## 3. 10 分钟跑通一场完整面试

推荐直接用 IDEA 打开 `backend/api.http`（108 组用例，按里程碑编号，与开发计划附录 C 同步），或按下面的最小链路手工走：

```bash
BASE=http://127.0.0.1:8080
# 登录取 token
TOKEN=$(curl -s -X POST $BASE/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"demo01","password":"123456"}' | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['token'])")
AUTH="Authorization: Bearer $TOKEN"

# 建会话（Java 岗，文字面试，5 轮）→ start 出首题
SID=$(curl -s -X POST $BASE/api/interviews -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"positionId":1,"mode":"TEXT","difficulty":3,"rounds":5,"durationMinutes":15}' \
  | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['id'])")
curl -s -X POST $BASE/api/interviews/$SID/start -H "$AUTH"

# 提交回答（异步受理：AI 追问稍后落库，轮询 messages 或连 WS 获取）
curl -s -X POST $BASE/api/interviews/$SID/messages/text -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"roundNo":0,"content":"缓存击穿指热点key过期瞬间大量请求直达数据库；对策有互斥锁、逻辑过期、热点永不过期加异步刷新。首先讲清三件套的区别：穿透是查不存在的key、击穿是热点过期、雪崩是大量key同时过期。其次……"}'
sleep 2 && curl -s $BASE/api/interviews/$SID/messages -H "$AUTH"   # 看 AI 追问/下一题

#（重复作答直到 5 轮用尽自动收卷，或直接）结束 → 取报告 → 看成长闭环
curl -s -X POST $BASE/api/interviews/$SID/finish -H "$AUTH"
sleep 3 && curl -s $BASE/api/interviews/$SID/report -H "$AUTH"      # 六维分+总分+逐题证据
curl -s "$BASE/api/users/me/history?page=1&size=10" -H "$AUTH"      # 历史
curl -s "$BASE/api/users/me/growth?positionId=1" -H "$AUTH"         # 成长曲线（报告落库自动折算掌握度）
curl -s "$BASE/api/users/me/recommendations?positionId=1" -H "$AUTH" # 短板识别 + 学习资源/错题重练

# WebSocket（可选，Node ≥18 一行收推送：QUESTION/FOLLOW_UP/TRANSCRIPT/TIMER/REPORT_READY…）
node -e 'const ws=new WebSocket(`ws://127.0.0.1:8080/ws/interviews/'$SID'?token='$TOKEN'`);ws.onmessage=e=>console.log(e.data)'
```

语音面试：把会话 `mode` 换成 `"AUDIO"`，回答改提交 `multipart/form-data` 到 `/messages/audio`
（字段：`file`（webm/wav/mp3，≤10MB）+ `roundNo` + `asrText`（前端 Web Speech 转写文本）+ `durationMs`）；
报告的 `dimensionScores` 会多出 `voice` 维度（语速/停顿/语气词换算）。

### 3.1 简历分析与个性化面试（R1~R4，mock 离线可完整跑通）

```bash
# ① 上传简历（pdf/docx/md/txt ≤10MB；positionId 可选）→ 异步六维分析（mock 秒级完成）
RID=$(curl -s -X POST $BASE/api/resumes -H "$AUTH" \
  -F "file=@../qa/samples/resume_demo.md;type=text/markdown" -F "positionId=1" \
  | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['id'])")
sleep 2 && curl -s $BASE/api/resumes/$RID/analysis -H "$AUTH"   # 六维/总分/分级建议 3~8 条/证据句

# ② 简历技能 vs 岗位能力模型（纯规则预览）：matched / gaps / hitRatio
curl -s "$BASE/api/resumes/$RID/focus-skills?positionId=1" -H "$AUTH"

# ③ 带 resumeId 创建面试 → start 首题即「结合你在《…项目》……」改写题干（questionId 不变，评分基准不变）
SID=$(curl -s -X POST $BASE/api/interviews -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"positionId\":1,\"mode\":\"TEXT\",\"difficulty\":3,\"rounds\":5,\"durationMinutes\":15,\"resumeId\":$RID}" \
  | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['id'])")
curl -s -X POST $BASE/api/interviews/$SID/start -H "$AUTH"
# 之后的作答/finish/报告与普通面试完全一致；报告会多出「简历 vs 实测」对比条目（简历中的 XX 经受住了追问验证）
```

- 上传同步完成四格式文本抽取（PDFBox/POI/纯文本），成功置 `ANALYZING`、失败置 `FAILED`（带 `[PARSE]`/`[AI]` 前缀 failReason，`GET /{id}/analysis` 分别映射 10008/10007，进行中 10006）。
- **PII 先脱敏再入库与送模型**（手机/邮箱/身份证），详情/分析/组卷 digest 均无明文联系方式。
- 配额：每人保留 20 份、每日上传 10 次（超出 10010）；删除为逻辑删，文件保留审计。
- 真实 Provider 冒烟（qwen 模式，本地 stub 校验 Bearer + JSON 契约 + 真实链路标记）：`bash qa/verify_resume_feature.sh`。

## 4. 运行测试与质量门禁

```bash
cd backend
mvn test      # 377 个用例（67 个测试类，其中 34 个集成测试类）：单测 + 集成测试（@SpringBootTest + MockMvc）
              #   13 个真实 Qdrant 用例需 RAG_QDRANT_IT=true 才运行，未开启时跳过（不计通过）
mvn verify    # 全量质量门禁：测试 + JaCoCo 行覆盖率 ≥60% 检查（核心业务代码口径，当前 89.95%）
```

- 集成测试使用**独立测试库** `ai_interview_test`（`createDatabaseIfNotExist`，同一 MySQL 容器、不污染 dev 库）与 6380 Redis；
  所以跑测试前 dev 容器需要在跑。
- 覆盖率报告：`target/site/jacoco/index.html`。
- 测试清单（分组）：状态机/组卷（含简历偏好组卷）/追问七规则/解析容错/评分公式/语音指标/关键词词典/真实 Provider 容错（Bearer 鉴权头/401 降级）/掌握度/短板/推荐引擎/简历四格式抽取/PII 脱敏解析/六维聚合与建议分级/Mock 简历分析器/题干改写契约 + 认证/岗位/文字面试闭环/报告/音频/知识库/安全边界/历史成长/推荐/管理端/简历上传分析流/个性化面试/用户级 AI 配置 + 验收修复 IT（WS 心跳存活、WS Origin、终态竞态、Prompt 历史过滤、报告证据持久化、时长重启恢复、处理中会话恢复、登录限流、协议错误、分页校验、掌握度并发幂等、知识召回回退、管理端校验）。

## 5. 配置项

全部走环境变量覆盖（`application.yml` 内有默认值，开发开箱即用）：

| 环境变量 | 默认 | 说明 |
|---|---|---|
| `DB_HOST` / `MYSQL_PASSWORD` | 127.0.0.1 / root123456 | 数据源（库名固定 `ai_interview`） |
| `REDIS_HOST` / `REDIS_PORT` | 127.0.0.1 / 6379 | dev profile 会用 6380 |
| `JWT_SECRET` | dev 专用默认值 | 生产必须换（≥32 字节） |
| `AI_PROVIDER` | `mock` | `mock`=离线规则引擎（无网可完整演示）；`qwen`=真实大模型 |
| `AI_API_URL` / `AI_API_KEY` / `AI_MODEL` | 空 / 空 / qwen-plus | qwen 模式必填 URL+KEY，否则**启动即失败**（显式暴露配置错误）；运行期失败自动重试 1 次→降级 mock→连续 3 次锁定该会话 |
| `APP_RESUME_MAX_COUNT_PER_USER` / `APP_RESUME_DAILY_UPLOAD_LIMIT` | 20 / 10 | 简历保留/每日上传配额（超出 10010）；另有 `app.resume.{allowed-types,min-text-chars,max-analysis-chars}` 见 application.yml |
| `RAG_MODE` / `QDRANT_URL` / `RAG_EMBEDDING_API_URL` / `RAG_EMBEDDING_API_KEY` 等 28 个 `rag.*` 键 | `fulltext` / 空 / 空 / 空 | 向量 RAG（V10）：默认 `fulltext` 仅全文检索，不访问 Qdrant / Embedding 即可启动；`vector` 为向量优先 + 全文回退，需端点 / Key / Qdrant 齐备否则启动失败。全部键与默认值见 `ai-interview/.env.example` 与《开发计划/向量RAG改造/README.md》§4 |
| `APP_CIPHER_KEY` | 内置开发密钥 | 用户级 AI 配置 apiKey 的 AES-256-GCM 密钥（base64 32B），生产必换 |
| `UPLOAD_DIR` | `./uploads` | 音频/简历落盘目录（prod 指向卷 `/app/uploads`） |
| `APP_WEBSOCKET_ALLOWED_ORIGINS` | dev：5173 两源；prod：含 `http://127.0.0.1`、`http://localhost` | WS 握手 Origin 白名单（逗号分隔，FIX-04；生产经 Nginx 80 入口必含同源两源） |
| `APP_CORS_ALLOWED_ORIGINS` | 同上 | HTTP CORS 白名单（仅作用于 `/api/**`） |

WS 心跳参数（FIX-03）：`app.websocket.heartbeat-interval-ms`（默认 30000）与 `app.websocket.pong-timeout-ms`（默认 60000）；
心跳超时关闭码 4408，与鉴权失败 4401 区分。

切换真实大模型示例：

```bash
AI_PROVIDER=qwen AI_API_URL=https://dashscope.aliyuncs.com/compatible-mode/v1 \
AI_API_KEY=<your-key> AI_MODEL=qwen-plus mvn spring-boot:run
```

**用户级 AI 服务配置（V9）**：学生在个人中心「AI 服务配置」（`/api/users/me/ai-config`）保存自己的
OpenAI 兼容端点（apiUrl/apiKey/model，apiKey AES-256-GCM 密文落库、只回掩码）后，出题/追问/评分/报告/
简历分析经 RoutingAiProvider **按用户路由到个人端点，即时生效**；无配置或端点不可用时回退平台默认
（`AI_*` 全局配置），互不影响。

**平台 Embedding 配置（V11）**：管理员在同一「AI 服务配置」页面维护知识库共用的完整
`/embeddings` 地址、API Key、模型和向量维度。接口为 `/api/admin/ai-config/embedding`
（GET/PUT/DELETE）及 `POST /test`，密钥使用同一 SecretCipher 加密、仅回掩码。
页面保存的配置优先于 `RAG_EMBEDDING_*`，清除后恢复环境配置；应用、后台 worker 与独立索引 CLI
均读取同一数据库配置。保存即时生效，每次检索/索引任务固定配置快照。更换模型或维度后应按迁移手册
重建并切换匹配索引，现有 fingerprint 门禁会让不匹配的在线检索回退全文。

## 6. 工程结构与模块职责

```text
src/main/java/com/example/interview/
├── auth/         # 注册/登录/登出、JWT 签发与黑名单、用户资料、Security 配置、登录限流
├── position/     # 岗位与能力模型（7 技能 × 权重，学生侧只读）
├── question/     # 题库实体与组卷（题型比例 + 难度带 + 技能贪心覆盖 + 简历命中偏好）
├── interview/    # 核心：会话/状态机（条件更新乐观锁）、TurnEngine 编排、追问规则引擎、
│                 #   WebSocket 推送、超时定时器与重启恢复、音频存储、个性化组卷/改写集成
├── resume/       # 简历上传与解析闭环（R1~R3）：四格式抽取、PII 脱敏解析、异步六维分析编排、
│                 #   评分聚合与分级建议、技能匹配（组卷/报告/focus-skills 同口径）、8 个 REST 端点
├── aiconfig/     # 用户级 AI 服务配置（V9）：端点 CRUD、AES 密文、连通性测试
├── ai/           # AiProvider 双实现（MockAiProvider 规则引擎 / OpenAiCompatibleProvider WebClient）
│                 #   + RoutingAiProvider 按用户路由、PromptBuilder、AiResponseParser（容错 + 重试 + 降级）
├── knowledge/    # 知识片段、ngram FULLTEXT 检索、词典法关键词提取（管理端新增即时刷新词典）
├── assessment/   # 逐题评分快照、六维聚合（岗位可调权重）、语音指标、报告生成与落库（含简历对比条目）
├── growth/       # 掌握度更新（0.7/0.3 折算 + 幂等）、历史、成长曲线、短板识别 + 推荐引擎
├── admin/        # 管理端：题库/知识库/岗位与权重/学习资源/用户/统计看板（ROLE_ADMIN + 审计日志）
└── common/       # 统一响应 {code,message,data,traceId}、异常与错误码、JWT 工具、切面、配置
src/main/resources/db/migration/   # Flyway V1~V10 原迁移 + V11 平台 Embedding 配置
api.http                           # IDEA HTTP Client 用例 108 组（与开发计划附录 C / 简历协议同步）
```

## 7. 接口概览（51 REST + 1 WS）

| 分组 | 前缀 | 接口 |
|---|---|---|
| 认证 | `/api/auth` | 注册 / 登录 / 登出（POST ×3） |
| 用户 | `/api/users` | GET/PUT `me`；GET/PUT/DELETE `me/ai-config` + POST `me/ai-config/test`（用户级 AI 配置 4 个） |
| 岗位 | `/api/positions` | 列表 / 详情 / `/{id}/skills` |
| 简历 | `/api/resumes` | 上传、列表分页、详情、analysis、reanalyze、设默认、删除、focus-skills（8 个，R-01~R-08） |
| 面试 | `/api/interviews` | 建会话（可选 `resumeId`）、start、文字回答、音频回答、音频回放、finish、abort、详情、消息、报告（10 个） |
| 成长 | `/api/users/me` | history / growth / recommendations |
| 管理端 | `/api/admin` | 题库 CRUD 4、知识片段新增+索引重建 2、岗位列表/详情/新增/修改/权重 5、学习资源 CRUD 4、用户列表/启停 2、看板 1（共 18 个） |
| WebSocket | `/ws/interviews/{id}?token=` | 下行 QUESTION / FOLLOW_UP / TRANSCRIPT / TIMER / PROGRESS / REPORT_READY / ERROR；30s 心跳 |

统一契约：业务失败 **HTTP 200 + code** 区分（0=成功），协议级错误用 HTTP 状态码（400/401/403/404/405/415/429/500）；错误码表见开发计划附录 A。FIX-11 新增协议级错误码：**40400**（资源不存在，HTTP 404，区别于归属隐藏的 40401/HTTP 200）、**40501**（方法不支持）、**41501**（Content-Type 不支持）；列表接口分页参数 `page≥1、size 1~100`，越界统一 400/40001（简历列表按简历协议 size 1~50、越界 40002）。简历域业务码：**10006** 分析进行中 / **10007** AI 分析失败可重试 / **10008** 解析失败 / **10009** 简历未完成分析不可用于个性化面试 / **10010** 配额超限 / **10011** AI 配置不合法。

**前端联调要点（异步契约）**：
- 文字/音频回答与 finish 均为**异步受理**：接口立即返回 `{accepted:true,...}`，AI 追问、下一题、报告经 WS 推送 + `GET messages` / `GET report` 轮询获取；报告未就绪时 report 返回 code=10004，finish 可幂等重试。
- 会话主问题在 start 时一次性预写（`round_no` 0..N-1），前端按「可见 AI 消息中 USER 未答数」驱动界面，勿用"新消息数"判断轮次推进。
- 音频转写由前端 Web Speech 完成后随表单上送（后端不做 ASR）。

## 8. 正式部署（Docker 五服务）

```bash
cd ai-interview
cp .env.example .env                 # 按需改 MYSQL_PASSWORD / JWT_SECRET / AI_*（默认 mock）
docker compose up -d --build         # mysql + redis + backend(多阶段构建) + frontend(构建期) + nginx
# 入口：http://127.0.0.1（静态页 + /api 反代 + /ws 升级）
docker compose down                  # 收栈（卷保留）
```

- 正式栈与 dev 栈**共用 mysql-data 卷**：切换前先 `docker compose -f docker-compose.dev.yml stop`，用完 `docker compose down` 再恢复 dev 栈，两个 mysql 禁止同时跑。
- **离线（断网）演练**（答辩演示第 15 步）：

```bash
bash qa/m6_offline_drill.sh         # 一键：切栈 → 断网证明 → 面试→报告→推荐全流程 → 恢复 dev 栈
```

## 8.x 向量 RAG（V10，阶段一与阶段二）

生产默认继续 **全文检索**（`rag.mode=fulltext`）。阶段二已接入题目主导的向量优先检索、MySQL 回源校验及有界全文降级，同一次知识结果复用于逐题评分和追问。真实 Embedding 未配置，状态为**代码完成但环境待验证**，详见《开发计划/向量RAG改造/阶段二_面试检索接入与降级.md》§6。阶段一基础设施包括：`knowledge_chunk` 增 `content_version / content_hash / updated_at`，新增 `knowledge_index_job / knowledge_index_task` 两表；平台统一的 Embedding 客户端与 Qdrant 适配器（`knowledge/embedding`、`knowledge/vector`）；以及一个独立的批量索引命令。状态为**代码完成但环境待验证**（真实 Embedding 未验证），交接见《开发计划/向量RAG改造/阶段一_基础设施与存量索引.md》§7。

```bash
# 从仓库根目录运行；脚本自动选用 JDK 17 并在需要时重新打包，无需自己拼 classpath
bash ai-interview/qa/rag_index.sh build --collection knowledge_v1 --report /tmp/rag-p1-build.json     # 需 RAG_EMBEDDING_API_URL / RAG_EMBEDDING_API_KEY
bash ai-interview/qa/rag_index.sh verify --collection knowledge_v1 --report /tmp/rag-p1-verify.json
bash ai-interview/qa/rag_index.sh alias-inspect --alias knowledge_active
```

命令执行前会打印**实际生效的目标数据库**，每次都先核对这一行。打包 jar 不含测试配置，`--spring.profiles.active=test` 会让数据源静默回落到默认库——CLI 会直接拒绝这种 profile；对测试库演练请用 `--spring.datasource.url=…ai_interview_test…` 显式指定。没有真实 Key 时的 stub 演练与报告约定见 [`qa/rag/README.md`](../qa/rag/README.md)。

阶段二运行约定：显式设置 `RAG_MODE=vector`、平台 Embedding 配置、已绑定的读 alias 和 `RAG_MIN_SCORE` 才尝试向量链路；缺配置、未设阈值、不兼容 profile 或故障时回退全文。阈值 0.5 仅用于测试，真实阈值仍需阶段四标定。查询模板已升级为 **query-v2**，必须构建新的 collection/fingerprint，旧 query-v1 索引不能直接复用。知识上下文默认总 3000、每来源 900 code point；完整 Prompt 不再写日志。

SQL 查询使用 MySQL 毫秒执行上限与 JDBC 网络限时，Hikari 获取连接上限为 500ms（validation 250ms）；`RagSqlDeadline` 同步预留取连接和 TLS 关闭预算，部署覆盖连接等待配置后须一并复测。`search` 和 `searchForAnswer` 保持全文兼容入口。阶段三已实现后台索引与管理接口，部署仍默认 worker=false，启用说明见下文。

```bash
# 后端目录，JDK 17；需要本地 MySQL / Redis
mvn -B -o verify
# 显式真实 Qdrant + 本地 Stub Embedding，只验证协议；唯一测试 collection/alias 用后删除
RAG_QDRANT_IT=true RAG_P2_WRITE_REPORT=true mvn -B -o -Dtest=RagSqlDeadlineIT,P2VectorRetrievalIT test
```

报告见 [`qa/rag/p2-integration.json`](../qa/rag/p2-integration.json)，明确不代表真实语义质量。

## 9. 常见问题（按实际踩坑整理）

| 现象 | 原因与处理 |
|---|---|
| 起后端报 6379 连接失败 | 本机 6379 被其他项目占用——本项目 dev 固定用 **6380**；确认 `docker-compose.dev.yml` 的 redis 在跑 |
| 登录返回 42901 | 登录限流：每 IP 每分钟 **5 次失败**尝试（成功登录清零，FIX-09/D2）；跑完大量错误登录测试后立刻手工登录会触发，等 60s 窗口重置。IP 口径：`app.security.trust-proxy=false`（dev 直连）取 `getRemoteAddr()`；`true`（prod/Compose，Nginx 前置）取 Nginx 覆写的 `X-Real-IP`，`X-Forwarded-For` 一律不信任 |
| 8080 起不来 | 端口被占：换 `--server.port=18080`（不影响测试，测试用 RANDOM_PORT） |
| mysql/redis 镜像拉取超时 | Docker Hub 直连问题：经镜像加速源拉取后重打官方 tag |
| `docker compose up` 后 backend 反复重启 | 检查 `.env`：qwen 模式缺 `AI_API_URL/KEY` 会启动即失败（故意的 fail-fast）；演示用 mock |
| 集成测试失败提示库冲突 | 确认 dev 容器在跑（测试用同一 MySQL 实例的 `ai_interview_test` 库）；测试互踢残留可重跑一次 |
| mvn verify 覆盖率不过 | JaCoCo 门禁 ≥60%（行）当前 90%，若新增大量未测代码需补测试或检查排除配置 |
| 简历上传返回 40001 | 四格式白名单（pdf/docx/md/txt）≤10MB；`.doc` 需另存 `.docx`；Content-Type 与扩展名不符会被拒 |
| 简历 status=FAILED / analysis 返回 10006~10008 | 10006=分析进行中（稍后再查）；10008=解析失败（扫描件/加密 PDF/文本过短，`failReason` 带 `[PARSE]` 前缀）；10007=AI 分析失败（`[AI]` 前缀，可 `POST /{id}/reanalyze` 重试） |
| 上传简历提示 10010 | 配额：保留 20 份/每日 10 次；删除旧简历（逻辑删）即释放额度 |

## 10. 相关文档

- 需求基线与最终验收标准：`开发计划/AI模拟面试与能力提升平台_开发方案.md`
- 可执行开发计划（DDL/接口/里程碑/风险）：`开发计划/AI模拟面试与能力提升平台_开发计划.md`
- 简历分析与个性化面试（增量功能）：`开发计划/AI模拟面试与能力提升平台_简历分析与个性化面试_{总体开发方案,接口协议,后端开发计划}.md`（R1~R4 已全部交付）
- 进度与决策/偏差记录（唯一事实源）：`开发计划/AI模拟面试与能力提升平台_进度记录.md`
- AI 质量抽测记录（M6-6.2，40/40 分差 ≤15）：`开发计划/AI模拟面试与能力提升平台_验收与质量记录.md`
- 答辩演示脚本（15 步 + 简历环节第 16 步）：`ai-interview/答辩演示脚本.md`

阶段二最新验收（2026-12-01）：JDK 17 `mvn -B -o verify` **BUILD SUCCESS：440 项测试，426 项通过、14 项按显式 Qdrant 开关跳过，0 失败/0 错误**；JaCoCo 报告总体行覆盖 **90.49%**，原有 ≥60% 门禁通过，后端 jar 打包成功。 真实 Embedding 未验证；正式模式仍为 fulltext。

### 向量 RAG 阶段三：持久化任务与管理端

默认仍为 `RAG_MODE=fulltext`、`RAG_INDEX_WORKER_ENABLED=false`。显式开启 worker 前配置平台 Embedding 与 `QDRANT_URL`、`RAG_WRITE_COLLECTION`（物理 collection）；在线写目标应与已激活读别名指向一致。首次未激活时先在隔离环境验证，迁移/切换流程见阶段四。

创建知识与 INCREMENTAL job/task 同事务提交，响应新增 `indexStatus`、`indexJobId`。配置不完整返回 `NOT_CONFIGURED` 且不创建任务；配置完整但 worker 关闭时为 `PENDING`。原文保存成功即可参与全文检索，索引故障通过任务重试修复，勿重复提交原文。关键词词典提交后刷新，刷新失败不会把已保存结果误报成保存失败。

仅 ADMIN 可用（沿用审计日志）：

| 接口 | 行为 |
|---|---|
| `POST /api/admin/knowledge/rebuild` | 原 FULLTEXT 维护，仍返回 `{rebuilt:true}` |
| `POST /api/admin/knowledge/vector/rebuild` | 异步 REBUILD，创建 `knowledge_<indexVersion>_j<jobId>`，不自动激活 |
| `GET /api/admin/knowledge/index-jobs/{jobId}` | 来源计数、扫描状态、失败摘要及过期跳过来源 |
| `POST /api/admin/knowledge/index-jobs/{jobId}/retry` | 仅 FAILED job 的 FAILED tasks 重排队，原目标/profile 固定 |

缺配置返回 `40002`；worker 关闭、重复重建、非法重试或维护窗口返回 HTTP 200/code `10012`；未知 job 为 `40401`。`RAG_ADMIN_WRITE_ENABLED=false` 冻结知识创建/内部变更和新重建，查询任务与面试检索继续运行。已有失败任务的重试仍需原 profile 可重放；配置发生变化时请恢复原 profile 或新建构建，不能混写。

worker 使用独立 `knowledgeIndexExecutor`（并发 1、队列 1），数据库 SKIP LOCKED 领取、递增 lease token、版本/hash 确认；每批检查所有权并续租。自动重试最多 5 次，等待 5/30/120/600 秒，Retry-After 最多 600 秒，等待保存在数据库而不占线程。鉴权、维度/profile 等永久错误立即失败。重启后从扫描游标与过期租约继续；成功来源不重复累计。内部 `KnowledgeAdminService.synchronize` 同事务递增来源版本并排 UPSERT/DELETE，未新增完整知识 CRUD API。

阶段四可使用：

```bash
bash ai-interview/qa/rag_index.sh verify --collection <构建返回的物理目标> --report /tmp/rag-verify.json
bash ai-interview/qa/rag_index.sh cleanup --collection <物理目标> --dry-run --report /tmp/rag-cleanup-dry.json
bash ai-interview/qa/rag_index.sh cleanup --collection <物理目标> --apply --report /tmp/rag-cleanup-applied.json
```

cleanup 默认 dry-run，显式 apply 仅删除该 collection 中对账发现的具体过期 point ID；保留更高源版本，源 hash 异常先拒绝清理并要求修复。清理不会切别名，构建快照完成也不等于可切换。所有 CLI 命令先核对实际目标数据库。


阶段三最终验收（2026-12-01）：`RAG_QDRANT_IT=true RAG_P3_WRITE_REPORT=true mvn -B -o verify` **BUILD SUCCESS：469 项，468 通过、1 项容器重启测试因未配置专用开关跳过、0 失败/错误**，报告总体行覆盖 **90.53%**，≥60% 门禁通过。默认不开启 Qdrant 时 452 通过/17 跳过。后台 46 来源构建期间 Mock 文字面试实测 13.8ms 受理、50.1ms 完成；仅证明隔离协议与线程池工作正常，不代表真实模型负载。真实服务/剩余环境项见[阶段三交接](../../开发计划/向量RAG改造/阶段三_索引任务与管理端.md)。

## 第四阶段评测与迁移

新增独立 `RagEvaluateCli`（`qa/rag_evaluate.sh`），不启动 Web、Redis 或业务调度，复用 `KnowledgeSearchService`/全文 retriever。输出 Recall@5、Hit@5、MRR、负样本错误率、raw/validated/final 三层向量来源和阶段耗时；数据 hash/唯一来源不符先失败。真实 Key 或阈值缺失时输出 NOT_VERIFIED；本地 Stub 须显式 protocol-only，不能通过语义门禁。正式留出要求精确冻结配置和一次曝光标记。

`qa/rag_index.sh` 新增 `activation-check`/`activate`。需要成功且扫描完成的全量 job、相同 profile、数据库无在途任务、fulltext/冻结/worker 关闭配置与维护确认，以及 expected-old（首次用 first-activation）。MySQL 命名锁串行化迁移，实时对账通过后才原子切 alias；不自动更新 backend 环境。回滚使用当前 MySQL 补齐旧目标和同一套门禁。

在线向量检索拒绝 alias 与 write-collection 不一致；verify 同时对账 payload 岗位/状态/段号/正文。详见 [QA 与实际限制](../qa/rag/README.md) 和 [迁移与回滚手册](../qa/rag/迁移与回滚手册.md)。默认 fulltext、worker=false；真实语义验收待平台 Embedding 配置。
