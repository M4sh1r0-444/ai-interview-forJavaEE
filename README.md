# AI 模拟面试与能力提升平台（ai-interview）

本项目是一个 JavaEE 课程设计。学生可以选择岗位，上传简历，参加文字或语音面试，并根据逐题反馈和能力变化安排后续练习。

## 1. 项目简介

业务闭环：

```text
选择岗位 → 题库组卷 → AI 多轮面试 → 动态追问
        → 多维评估 → 生成报告 → 学习推荐 → 能力成长记录
增量：上传简历 → 脱敏解析 → 六维分析（改进建议）
        → 个性化面试（偏好组卷/题干改写/项目深挖/简历实测对比）
```

核心能力（后端）：

- **面试状态机**：CREATED → RUNNING → WAITING_USER ⇄ PROCESSING_AI → FINISHED/ABORTED/TIMEOUT，数据库状态为唯一事实源，条件更新乐观锁防并发（双击重复提交天然被拒）。
- **组卷算法**：按题型比例（技术 50% / 项目 20% / 场景 20% / 行为 10%）+ 难度带 + 技能覆盖贪心抽样；主问题序列在 start 时一次性落库，杜绝"答题中换题"。
- **动态追问规则引擎**：方案定义的 7 条追问规则（缺失要点追问、模糊回答要求举例、失分点边界追问、覆盖充分升难度、连续低分降难度、连续高分深挖、同题追问 ≥3 强制换题），M3 起接入逐题评分输入。其中"升/降难度"作用于**追问难度与提示强度**（difficultyDelta 进入追问指令），主问题难度在 start 组卷时锁定、回答期间不漂移（决策 D37，B 方案）。
- **多维评估与报告**：逐题评分（关键得分点覆盖率规则引擎）→ 难度加权六维聚合（technical/depth/logic/match/communication/voice）→ 总分（内容×0.5+表达×0.3+应变×0.1+匹配×0.1，岗位可调权重）→ 报告含分数/证据/亮点/不足/建议与逐题明细；finish 幂等兼报告失败重试入口，TIMEOUT 自动收卷。
- **语音面试链路**：音频回答 multipart 受理（webm/wav/mp3 白名单 + UUID 落盘），前端 Web Speech 转写后与文字同一分析链路；语速/停顿/语气词指标换算 voice 维度；受保护音频回放。
- **知识库轻量 RAG**：回答经词典法关键词提取（能力模型 + 知识库 keywords 聚合、最长匹配）→ MySQL ngram FULLTEXT 检索 Top5 知识片段 → 注入评分与出题 Prompt；管理端新增片段即被检索。
- **AI 双实现**：`MockAiProvider` 离线规则实现（默认，无网可完整演示）+ `OpenAiCompatibleProvider`（OpenAI 兼容 API，如通义千问 qwen-plus）；三级容错：JSON 容错解析 → 失败重试 1 次 → Mock 降级 → 连续 3 次失败会话锁定 mock；**用户级 AI 配置（V9）**：每人在个人中心配置自己的 OpenAI 兼容端点（apiKey AES-256-GCM 密文落库），经 RoutingAiProvider 按用户路由即时生效，无配置回退平台默认。
- **简历分析与个性化面试（增量 R1~R4）**：四格式（pdf/docx/md/txt）上传 → 魔数/白名单校验 → 文本抽取 → PII 先脱敏再入库送模型 → 规则解析（板块/技能/项目）→ AI 六维评分（basic/education/skill/project/experience/expression）+ 高/中/低风险分级建议（3~8 条带证据句）；个性化面试四环节：组卷带内优先命中简历技能（PROJECT 保底）、题干批量改写结合项目经历（失败降级整场原题干、questionId 与评分基准不变）、追问注入简历要点（项目深挖）、报告"简历 vs 实测"对比条目；focus-skills 重点技能预览（matched/gaps/hitRatio）；配额 20 份/每日 10 次。
- **实时推送**：WebSocket `/ws/interviews/{id}`，下行 QUESTION / FOLLOW_UP / TRANSCRIPT / TIMER / PROGRESS / REPORT_READY / ERROR 消息；query token 鉴权 + 心跳。
- **安全**：BCrypt 密码、JWT 无状态认证（Redis 黑名单）、登录限流、接口权限（STUDENT/ADMIN）、面试记录归属校验、统一错误码。

## 2. 技术栈

| 层 | 技术 | 说明 |
|---|---|---|
| JDK | Java 17 | `maven.compiler.release=17` |
| 框架 | Spring Boot 3.3.12 / Spring MVC | 单体后端 |
| 安全 | Spring Security 6 + JWT (jjwt 0.12) | 无状态认证 + Redis 黑名单/限流 |
| ORM | MyBatis-Plus 3.5.7 | boot3 starter；JSON 列 JacksonTypeHandler |
| 数据库 | MySQL 8.0（utf8mb4 + FULLTEXT ngram） | 表结构由 Flyway 迁移脚本维护 |
| 向量库 | Qdrant v1.20.2（可选） | 知识向量索引副本，权威原文仍在 MySQL；默认 `rag.mode=fulltext` 不访问它 |
| 缓存 | Redis 7 | token 黑名单、限流、推荐缓存 |
| 实时 | Spring WebSocket | 面试过程推送 |
| AI | OpenAI 兼容 Chat API / Mock | 默认 `ai.provider=mock` 离线可演示；qwen 模式含三级容错；用户级端点路由（V9） |
| HTTP 客户端 | Spring WebClient | 调用大模型（30s 超时、API Key 日志脱敏） |
| 文档解析 | Apache POI 5.3 / PDFBox 3.0 | 简历 docx/pdf 文本抽取（md/txt 走 JDK 内置解码） |
| 前端 | Vue 3.5 + TypeScript + Vite 5 + Element Plus + Pinia + Vue Router + Axios + ECharts | F1 基座/认证/布局 + F2 面试主流程 + F3 报告与历史 + F4 语音/成长/推荐/个人中心 + F5 管理端 7 页 + F6 质量/部署/验收；RF1~RF5 简历管理/六维分析详情/个性化面试/E2E 契约视觉收口已交付 |
| 迁移 | Flyway | V1 建表 + V2~V6 种子 + V7 报告证据/时长 + V8 简历功能 + V9 用户级 AI 配置 + V10 知识向量索引 |
| 构建 | Maven 3.9 | |

## 3. 仓库结构

| 路径 | 内容 |
| --- | --- |
| [后端](ai-interview/backend/README.md) | Spring Boot 服务、数据库迁移、接口示例与测试 |
| [前端](ai-interview/frontend/README.md) | Vue 应用、组件测试与 Playwright 端到端测试 |
| [部署配置](ai-interview/docker-compose.yml) | MySQL、Redis、Qdrant、后端、前端构建与 Nginx |
| [测试工具](ai-interview/qa/) | 离线验证、接口检查、简历测试样例与检索评测 |
| [检索评测](ai-interview/qa/rag/README.md) | 向量索引、检索模式与评测命令 |

## 4. 快速开始

前置：JDK 17、Maven 3.9、Docker（colima/Docker Desktop 均可）。JDK 检查（FIX-17：构建带 enforcer 门禁，JDK 25 会在构建最开始明确报错）：

```bash
echo $JAVA_HOME && "$JAVA_HOME/bin/java" -version   # 应为 17.x；否则：
export JAVA_HOME=~/tools/jdk-17.0.20.1+1/Contents/Home && export PATH="$JAVA_HOME/bin:$PATH"
```
在仓库根目录执行下列命令。环境配置和常见问题见[后端 README](ai-interview/backend/README.md)。

```bash
# 1) 起开发依赖（MySQL 3306 + Redis 6380）
cd ai-interview
docker compose -f docker-compose.dev.yml up -d

# 2) 启动后端（dev profile，Flyway 自动建表+种子）
cd backend
mvn spring-boot:run

# 3) 健康检查
curl http://127.0.0.1:8080/actuator/health
```

种子账号：`admin / Admin@123456`（管理员）、`demo01 / 123456`（演示学生）。

另开终端，在仓库根目录启动前端。需要 Node.js 20 或更高版本，详见[前端 README](ai-interview/frontend/README.md)。

```bash
cd ai-interview/frontend
npm ci
npm run dev       # http://127.0.0.1:5173；/api 与 /ws 代理到 127.0.0.1:8080
# 若后端跑在 18080：echo 'VITE_PROXY_TARGET=http://127.0.0.1:18080' > .env.development.local
# 质量门禁：npm run check（lint + type-check + coverage + build）
# E2E（需后端可达；globalSetup 校验 health 并单次登录 demo01/admin）
# E2E/契约并行登录会超过默认 5 次/分限流，测试环境请加：APP_SECURITY_LOGIN_RATE_LIMIT_PER_MINUTE=1000
npm run test:e2e
# 契约检查（39 REST + 15 简历契约 + 7 错误码，输出 artifacts/contract-check.json）
npm run test:contract
```

核心流程演示（详见 `ai-interview/backend/api.http`，用例 1~32）：

```bash
BASE=http://127.0.0.1:8080
# 登录
TOKEN=$(curl -s -X POST $BASE/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"demo01","password":"123456"}' | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['token'])")
AUTH="Authorization: Bearer $TOKEN"
# 建会话 → 开始（返回首题）
SID=$(curl -s -X POST $BASE/api/interviews -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"positionId":1,"mode":"TEXT","difficulty":3,"rounds":5,"durationMinutes":15}' \
  | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['id'])")
curl -s -X POST $BASE/api/interviews/$SID/start -H "$AUTH"
# 提交回答（受理后 AI 追问异步落库；知识检索命中片段会注入 Prompt，DEBUG 日志可观测）
curl -s -X POST $BASE/api/interviews/$SID/messages/text -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"roundNo":0,"content":"缓存击穿是热点key过期瞬间大量请求直达数据库，可用互斥锁或逻辑过期缓解 42。"}'
# 消息 / 详情
curl -s $BASE/api/interviews/$SID/messages -H "$AUTH"
curl -s $BASE/api/interviews/$SID -H "$AUTH"
# 结束 → 报告（六维评分 + 逐题证据；报告异步生成，稍候）→ 历史
curl -s -X POST $BASE/api/interviews/$SID/finish -H "$AUTH"
sleep 2 && curl -s $BASE/api/interviews/$SID/report -H "$AUTH"
curl -s "$BASE/api/users/me/history?page=1&size=10" -H "$AUTH"
# 成长曲线（报告落库时自动写能力掌握度：首次直取，此后 旧×0.7+本次×0.3）与个性化推荐
curl -s "$BASE/api/users/me/growth?positionId=1" -H "$AUTH"
curl -s "$BASE/api/users/me/recommendations?positionId=1" -H "$AUTH"
# 简历上传 → 异步六维分析（R1~R4；四格式白名单，PII 先脱敏再入库送模型）
# RID=$(curl -s -X POST $BASE/api/resumes -H "$AUTH" \
#   -F "file=@../qa/samples/resume_demo.md;type=text/markdown" -F "positionId=1" \
#   | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['id'])")
# sleep 2 && curl -s $BASE/api/resumes/$RID/analysis -H "$AUTH"    # 六维/总分/分级建议/证据句
# curl -s "$BASE/api/resumes/$RID/focus-skills?positionId=1" -H "$AUTH"  # matched/gaps/hitRatio
# 个性化面试：建会话时带 "resumeId":$RID → start 首题结合简历项目改写（questionId 与评分基准不变）
# 音频回答（mode=AUDIO 会话；转写由前端 Web Speech 完成后随表单上送）
# printf '\x1aE\xdf\xa3fake' > /tmp/a.webm
# curl -s -X POST $BASE/api/interviews/$SID/messages/audio -H "$AUTH" \
#   -F "file=@/tmp/a.webm;type=audio/webm" -F "roundNo=0" \
#   -F "asrText=缓存击穿可用互斥锁或逻辑过期缓解……" -F "durationMs=120000"
# WebSocket（Node 22 原生客户端，可收 QUESTION/FOLLOW_UP/TRANSCRIPT/TIMER/REPORT_READY）
# node -e 'const ws=new WebSocket(`ws://127.0.0.1:8080/ws/interviews/'$SID'?token='$TOKEN'`);ws.onmessage=e=>console.log(e.data)'
```

在 `ai-interview/backend` 目录运行 `mvn test`。集成测试使用独立测试库 `ai_interview_test`，需要 MySQL 和 Redis。

**切换真实大模型**（可选，默认 mock 离线可演示）：

```bash
AI_PROVIDER=qwen AI_API_URL=https://dashscope.aliyuncs.com/compatible-mode/v1 \
AI_API_KEY=<your-key> AI_MODEL=qwen-plus mvn spring-boot:run
```

> 已接入三级容错（M4）：缺少 API Key/URL 时启动即失败（配置错误显式暴露）；运行期调用失败自动重试 1 次后降级 Mock，连续 3 次失败锁定该会话为 mock，面试流程不中断。

**正式部署**：

```bash
cd ai-interview
cp .env.example .env          # 按需改 MYSQL_PASSWORD / JWT_SECRET / AI_*（默认 mock）
docker compose up -d --build  # mysql + redis + qdrant + backend(多阶段构建) + frontend(node:20 构建 + 产物卷) + nginx
# 演示入口：http://127.0.0.1:80（真实 Vue 页面 + /api 反代 + /ws 升级；页面含产品名，P9 已修复）
docker compose down           # 收栈（卷保留；正式栈与 dev 栈共用 mysql-data 卷，勿同时运行两个 mysql）
```

在仓库根目录运行 `bash ai-interview/qa/m6_offline_drill.sh` 可验证离线环境中的面试、报告和推荐流程。该脚本会切换本地 Compose 服务。

启动后端后，可运行 `python3 ai-interview/qa/m6_ai_quality_sampling.py http://127.0.0.1:8080` 抽测评分结果。

## 5. 运行约定

- 接口统一返回 `{code, message, data, traceId}`。业务错误和 HTTP 状态码的对应关系见[错误码定义](ai-interview/backend/src/main/java/com/example/interview/common/result/ResultCode.java)。
- 开发期 Redis 宿主机端口为 **6380**（本机 6379 被占用），与 `docker-compose.dev.yml` 一致。
- 默认启用 `RAG_MODE=fulltext`，关闭索引后台任务。切换向量模式前先配置 Embedding 和 Qdrant，参见[检索评测说明](ai-interview/qa/rag/README.md)。
