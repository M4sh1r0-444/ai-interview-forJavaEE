# AI模拟面试与能力提升平台 —— 进度记录

> 本文档是项目的**唯一进度事实源**，实时记录完成进度与已交付产物。
> 基线文档：《AI模拟面试与能力提升平台_开发计划.md》（下称"计划"；第一篇后端 M1~M6 / 第二篇前端 F1~F6 / 第三篇简历后端 R1~R4，任务编号与各篇 §9/§11 逐一对应）；系统设计见《AI模拟面试与能力提升平台_开发方案.md》（下称"方案"，基线章节编号未变）；验收证据见《AI模拟面试与能力提升平台_验收与质量记录.md》。
> **2026-10-27 文档整合**：开发计划目录由 13 份合并为 4 份（方案重写融入简历内容，计划/验收按篇原文保留）；本文历史条目中出现的旧文档名一律按新文档定位——方案类→《开发方案》/《开发计划》，验收类→《验收与质量记录》，简历方案/协议章节按《开发方案》附录 A 对照。

## 维护规则

1. **何时更新**：每完成一个任务立即勾选状态；每次开发会话结束前更新"总体概览""产物清单""更新历史"三处；发现新问题/新决策当场登记。
2. **状态标记**：`⬜ 未开始` / `🔧 进行中` / `✅ 已完成` / `⏸ 暂停(注明原因)` / `❌ 取消(注明原因)`。
3. **完成标准**：任务勾选 ✅ 前必须先满足计划中该任务的"完成标准"（可运行验证），验证方式记入备注列。
4. **偏差处理**：实际实现与计划不一致时，不修改计划文档，在"变更与决策记录"登记偏差及原因，后续以本文档为准。

---

## 1. 总体概览

| 项 | 当前值 |
|---|---|
| 当前阶段 | **后端 M6 ✅ / 前端 F6 ✅（基线全部交付）；增量"简历分析与个性化面试"后端 R1~R4 ✅；简历功能前端 RF1~RF5 ✅；增量"向量 RAG 改造"阶段一、二、三 🔧 代码完成但环境待验证（2026-12-01，待真实 Embedding Key）** |
| 当前里程碑 | 基线：后端 M6 ✅（2026-10-15）、前端 F6 ✅（2026-10-18）；增量：**R1 ✅ R2 ✅ R3 ✅ R4 ✅（2026-10-26）；RF1 ✅ RF2 ✅（2026-10-29）、RF3 ✅ RF4 ✅ RF5 ✅（2026-11-05）**；向量 RAG 改造：**阶段一 🔧（2026-11-30）、阶段二 🔧（2026-12-01）、阶段三 🔧（2026-12-01）、阶段四 ⬜** |
| 整体进度 | 后端基线 6/6；前端 6/6；简历增量后端 **4/4**；简历功能前端 **5/5**；向量 RAG 改造 **0/4 验收**（阶段一基础设施、阶段二在线检索、阶段三可靠任务与管理端及真实 Qdrant 协议链路已完成；真实 Embedding、实际库 query-v2 索引和语义质量仍待验证） |
| 上次更新 | 2026-12-01 |
| 上次更新人 | Codex（向量 RAG 改造阶段三会话） |

### 里程碑状态

| 里程碑 | 内容（计划 §9） | 状态 | 开始日期 | 完成日期 |
|---|---|---|---|---|
| M1 | 基础工程 + 认证 + 岗位题库 | ✅ 已完成 | 2026-10-13 | 2026-10-13 |
| M2 | 文字面试闭环 | ✅ 已完成 | 2026-10-13 | 2026-10-13 |
| M3 | 评分 + 报告 + 历史 | ✅ 已完成 | 2026-10-14 | 2026-10-14 |
| M4 | 语音 + 知识库 RAG | ✅ 已完成 | 2026-10-14 | 2026-10-14 |
| M5 | 个性化 + 管理端补全 | ✅ 已完成 | 2026-10-15 | 2026-10-15 |
| M6 | 测试 + 部署 + 验收 | ✅ 已完成 | 2026-10-15 | 2026-10-15 |

### 前端里程碑状态（F1~F6 全部完成）

> 任务明细与验收标准见 [《AI模拟面试与能力提升平台_开发计划.md》](AI模拟面试与能力提升平台_开发计划.md) §11；F1~F6 任务粒度均已回填（F6 见 §3 F6 任务明细）。

| 里程碑 | 内容 | 状态 | 开始日期 | 完成日期 |
|---|---|---|---|---|
| F1 | 工程基座 + 认证 + 应用外壳 | ✅ 已完成 | 2026-10-17 | 2026-10-17 |
| F2 | 面试主流程（文字 + WS + 倒计时） | ✅ 已完成 | 2026-10-17 | 2026-10-17 |
| F3 | 报告 + 历史 | ✅ 已完成 | 2026-10-17 | 2026-10-17 |
| F4 | 语音 + 成长 + 推荐 + 个人中心 | ✅ 已完成 | 2026-10-18 | 2026-10-18 |
| F5 | 管理端 7 页 | ✅ 已完成 | 2026-10-18 | 2026-10-18 |
| F6 | 质量 + 部署修复 + 验收 | ✅ 已完成 | 2026-10-18 | 2026-10-18 |

### 简历分析与个性化面试里程碑状态（增量 R1~R4，仅后端）

> 依据《开发方案》（简历分析章节）与《开发计划》第三篇（产物 #25 三件套已整合）；任务编号 R1-1…R4-4 对应开发计划第三篇 §9。硬约束：不破坏基线验收项、基线 9 表结构不变（仅 `interview_session` 加可空列）、mock 下可离线演示、`mvn verify` 与 JaCoCo ≥60% 不回退。

| 里程碑 | 内容（简历计划 §9） | 状态 | 开始日期 | 完成日期 |
|---|---|---|---|---|
| R1 | 简历上传与解析闭环（依赖/配置/V8/存储/4 格式抽取/上传·列表·详情·默认·删除接口/配额） | ✅ 已完成 | 2026-10-26 | 2026-10-26 |
| R2 | 简历分析（ProfileParser 分段/脱敏/digest、AiProvider.analyzeResume 双实现、异步编排与状态机、评分聚合与分级建议、R-04/R-05 接口） | ✅ 已完成 | 2026-10-26 | 2026-10-26 |
| R3 | 个性化面试（resumeId 校验链、组卷偏好、题干改写与降级、追问/报告注入、focus-skills、详情新字段） | ✅ 已完成 | 2026-10-26 | 2026-10-26 |
| R4 | 测试与收口（全量 verify/覆盖率、qwen 冒烟脚本、README/进度记录/演示脚本收口） | ✅ 已完成 | 2026-10-26 | 2026-10-26 |

### 简历功能前端里程碑状态（RF1~RF5，增量）

> 依据《AI模拟面试与能力提升平台_简历功能前端开发计划.md》§8；RF1~RF5 已全部交付。RF1~RF5 的测试与视觉证据见产物 #31~#35 与 `frontend/docs/RF-验收记录.md`。

| 里程碑 | 内容（RF 计划 §8） | 状态 | 开始日期 | 完成日期 |
|---|---|---|---|---|
| RF1 | 契约基座：类型/API/错误码/工具/轮询 composable/路由与导航骨架 | ✅ 已完成 | 2026-10-29 | 2026-10-29 |
| RF2 | 简历管理页与上传闭环：上传面板/状态徽标/卡片列表/分页/默认/删除/列表轮询 | ✅ 已完成 | 2026-10-29 | 2026-10-29 |
| RF3 | 简历分析详情：轮询、六维雷达/维度条、分级建议、失败态与重分析 | ✅ 已完成 | 2026-11-05 | 2026-11-05 |
| RF4 | 个性化面试设置、房间与报告增量（focus-skills、resumeId、对比卡） | ✅ 已完成 | 2026-11-05 | 2026-11-05 |
| RF5 | 契约/E2E/视觉/文档与最终验收 | ✅ 已完成 | 2026-11-05 | 2026-11-05 |

### 向量 RAG 改造里程碑状态（增量，阶段一~四）

> 依据《开发计划/向量RAG改造/》（README 公共契约 + 四份阶段文档，2026-11-30 创建）。状态口径：未开始 / 进行中 / 代码完成但环境待验证 / 已验收。面试业务检索在阶段四切换前保持 fulltext；阶段一未修改 `TurnEngine`/`PromptBuilder`；阶段二已接入面试检索与知识 Prompt，阶段三已接入持久化索引任务、独立 worker 与管理端；真实 Embedding/正式部署待验证。

| 阶段 | 内容 | 状态 | 开始日期 | 完成日期 |
|---|---|---|---|---|
| 阶段一 | 基础设施与存量索引：RagProperties、独立 WebClient、Embedding 客户端、规范化/切分、Qdrant 适配、V10 迁移、批量索引 CLI、Compose/Qdrant | 🔧 代码完成但环境待验证 | 2026-11-30 | — |
| 阶段二 | 面试检索接入与降级 | 🔧 代码完成但环境待验证（真实 Embedding/语义质量待验证） | 2026-12-01 | — |
| 阶段三 | 索引任务与管理端 | 🔧 代码完成但环境待验证（本地协议/UI/契约通过，真实 Embedding 待验证） | 2026-12-01 | — |
| 阶段四 | 评测迁移与最终验收 | ⬜ 未开始 | — | — |

> ⚠ 2026-10-17 复核：M6-6.3 的"静态页 200"只验证了 HTTP 状态码，**未校验页面内容**；`frontend-dist` 卷实际为 nginx 默认欢迎页（见 P9）。
> ✅ 2026-10-17 FIX-02 先修复卷挂载（占位页）；2026-10-18 F6-4 用真实 Vue3 产物复验：80 页面含产品名、assets 200、gzip、/api、/ws 101，P9 最终关闭。

---

## 2. 已交付产物清单

| # | 产物 | 路径 | 交付日期 | 状态 | 说明 |
|---|---|---|---|---|---|
| 1 | 系统实现方案（需求基线） | `AI模拟面试与能力提升平台_开发方案.md` | —（项目启动时已有） | ✅ 基线冻结 | 全部需求的唯一来源，1105 行；**2026-10-27 已整合**：与简历总体方案、接口协议重写合并为《开发方案》，基线章节编号未变 |
| 2 | 后端开发计划 v1.0 | `AI模拟面试与能力提升平台_开发计划.md` | 2026-10-13 | ✅ 已交付 | 1235 行；9 张表完整 DDL、31 接口清单、M1~M6 任务分解、验收对照表 |
| 3 | 进度记录（本文档） | `AI模拟面试与能力提升平台_进度记录.md` | 2026-10-13 | 🔧 持续维护 | |
| 4 | 开发期容器编排（M1-1.1） | `ai-interview/docker-compose.dev.yml` | 2026-10-13 | ✅ 已交付 | MySQL 8.0（3306）+ Redis 7（宿主机 6380），两容器 healthy |
| 5 | 后端 Maven 工程（M1-1.2~1.7） | `ai-interview/backend/` | 2026-10-13 | ✅ 已交付 | Spring Boot 3.3.12 单体；common/auth/position/question/admin 五包；`mvn test` 全绿（10 用例） |
| 6 | Flyway 脚本 V1~V4（M1-1.3/1.8/1.9） | `backend/src/main/resources/db/migration/` | 2026-10-13 | ✅ 已交付 | V1 建 9 表；V2 账号+2 岗位+能力模型；V3/V4 两岗位各 30 题种子（已迁移验证） |
| 7 | 接口调试脚本（M1 起） | `backend/api.http` | 2026-10-13 | 🔧 持续维护 | IDEA HTTP Client，与计划附录 C 同步；M2 追加用例 12~18（面试闭环 + WS），M3 追加 19~21（finish/report/history），M4 追加 22~25（音频回答/回放 + 管理端知识库 + Provider 观测），M5 追加 26~32（成长曲线 + 个性化推荐 + 管理端扩展五组） |
| 8 | 文字面试闭环模块（M2-2.1~2.7） | `backend/` interview/ai 包等 | 2026-10-13 | ✅ 已交付 | interview（实体/状态机/服务/TurnEngine/规则引擎/WS/定时器）+ ai（Mock/Prompt/解析容错）；`mvn test` 38 用例全绿 |
| 9 | 评分+报告+历史模块（M3-3.1~3.5） | `backend/` assessment/growth 包等 | 2026-10-14 | ✅ 已交付 | assessment（ScoreCalculator/ReportService/EvaluationReport/TurnEvaluationStore）+ growth（history 接口）+ Mock 评分引擎与报告拼装 + finish/重试/TIMEOUT 收卷；`mvn test` 56 用例全绿（M3 新增 18） |
| 10 | 语音+知识库RAG+真实Provider模块（M4-4.1~4.6） | `backend/` knowledge/interview.storage/ai 包等 | 2026-10-14 | ✅ 已交付 | knowledge（实体/FULLTEXT检索/KeywordExtractor/管理服务）+ AudioStorageService + 音频回答/回放接口 + VoiceMetricsCalculator（AUDIO 场 voice 维度）+ V5 种子 42 条 + OpenAiCompatibleProvider（三级容错/会话熔断）+ WebClientConfig；`mvn test` 85 用例全绿（M4 新增 29） |
| 11 | 掌握度+成长曲线+推荐模块（M5-5.1~5.2） | `backend/` growth 包 + V6 种子 | 2026-10-15 | ✅ 已交付 | AbilityRecord/LearningResource 实体与 Mapper、MasteryUpdater（0.7/0.3 折算+难度加权+幂等）、ReportService 挂接掌握度更新、growth 曲线接口、RecommendationService（优先级公式+资源匹配+下场建议）、V6 学习资源种子 28 条（每岗 14）；`mvn test` 97 用例全绿（M5 新增 12） |
| 12 | 短板识别+推荐引擎+管理端扩展模块（M5-5.3~5.4） | `backend/` growth/engine + admin 包等 | 2026-10-15 | ✅ 已交付 | WeaknessDetector 四规则 + RecommendationEngine（优先级/错题重练/通用计划）、RecommendationVO 增 retryQuestions、Redis 推荐缓存（TTL 10min + 报告事件预生成）、管理端 dashboard/positions(+weights)/resources/users 五组接口 + DashboardVO/PositionAdminVO 等 DTO；`mvn test` 114 用例全绿（5.3/5.4 新增 17） |
| 13 | 质量门禁+AI抽测+五服务部署（M6-6.1~6.3） | `backend/pom.xml`(JaCoCo) + `backend/Dockerfile` + `docker-compose.yml` + `nginx/` + `frontend/` 占位页 + `.env(.example)` + `qa/m6_ai_quality_sampling.py` + `开发计划/AI模拟面试与能力提升平台_验收与质量记录.md` | 2026-10-15 | ✅ 已交付 | `mvn verify` 全绿（114 用例）+ JaCoCo 行覆盖 89.0%（≥60% 门禁固化）；双岗各 20 条抽测 40/40 分差 ≤15；`docker compose up -d` 一键起五服务，Nginx 80 静态页/`/api` 全链路/`/ws` 101 全通（D27~D29） |
| 14 | Mock 离线演练套件（M6-6.4） | `ai-interview/docker-compose.offline.yml` + `qa/m6_offline_drill.sh` + `qa/m6_offline_drill.py` + `qa/offline_drill_{env,result}.json` | 2026-10-15 | ✅ 已交付 | 一键脚本：停 dev 栈→起离线栈（核心服务 internal 网络零外网出口 + nginx 边缘入口）→断网证明 5 项（AI_PROVIDER=mock、外网 IP/DNS 不通、内网正常、宿主机入口 200）→业务演练 13/13（文字+语音面试→六维报告→历史/成长/推荐→管理端→WS）→恢复 dev 栈（数据无损） |
| 15 | 验收自检表（M6-6.5） | `开发计划/AI模拟面试与能力提升平台_验收与质量记录.md` | 2026-10-15 | ✅ 已交付 | 计划 §12 对照表 15 条全部 ✅ 并附验证方式与实测证据（SQL 计数/DEBUG 日志/接口实录/IT 用例/离线演练留存） |
| 16 | 后端 README + 答辩演示脚本（M6-6.6） | `ai-interview/backend/README.md` + `ai-interview/答辩演示脚本.md` | 2026-10-15 | ✅ 已交付 | README 按新人 30 分钟路径组织（环境/快速开始/一场面试/测试/配置/模块/接口/联调契约/部署/FAQ）；演示脚本将方案 §19 15 步逐条映射为可执行命令（含故障预案） |
| 17 | **前端开发计划 v1.1（F1~F6 + 液态玻璃）** | `开发计划/AI模拟面试与能力提升平台_开发计划.md` | 2026-10-17 | ✅ 已交付（计划 v1.1） | 2750+ 行；v1.1 新增液态玻璃视觉规范（§6.7/§8.3.1/F1-3/R-F18/D38）；基于后端 39 REST + 1 WS 实测契约；19 页规格 + 架构/状态机/测试/部署/验收 + 12 项契约差异；F1~F6 预估 26.5 人日；同时登记 P9（产物卷缺陷）、P10（答辩脚本权重 payload 错误）、P11（开发库测试残留） |
| 18 | **前端 Vue3 工程（F1-1~F1-8）** | `ai-interview/frontend/` + `frontend/docs/F1-验收记录.md` + `frontend/docs/screenshots/f1/` | 2026-10-17 | ✅ 已交付（F1） | Vite 5 + Vue 3 + TS + Element Plus + Pinia + Vue Router + Axios；设计令牌 + 液态玻璃视觉基座（AppBackdrop/GlassPanel/Element 覆盖/降级）/三种布局/Auth store/路由守卫/登录注册/403/404/离线条/traceId；39 REST + 1 WS API/类型骨架；`lint/type-check/test:unit/build` 全绿（34 用例）；Vite `/api` 登录与 `/ws` 101 代理实测通过；功能冒烟 16 项 + 液态玻璃视觉/降级检查 + 4 档视口无横向滚动；11 张截图；原占位页备份 `docs/legacy-placeholder-index.html` |
| 19 | **前端 F2 面试主流程（F2-1~F2-8，文字）** | `frontend/src/{views/student,views/interview,components/interview,composables,stores,utils}` + `frontend/e2e/` + `frontend/docs/F2-验收记录.md` + `frontend/docs/screenshots/f2/` | 2026-10-17 | ✅ 已交付（F2） | 首页/岗位列表/详情/设置/房间 5 页替换占位；`stores/interview` 唯一事实源 + `useInterviewRoom` 编排 + 原生 WS 客户端（退避重连/4401/断线 2s 轮询）+ 倒计时校准 + 文字作答（IME/Ctrl+Enter/乐观气泡/草稿/10005 刷新）+ finish/abort 二次确认与终态；`lint/type-check` 0/0，单测 **91/91**（F2 新增 57，`round/draft` 100%、interview store 80.31%），coverage 59.32%，build 成功，Playwright E2E **6/6**（首页导航/首页接口降级/文字闭环+刷新/中止+终态刷新/跨标签页结束/WS 断线轮询）；1440/1024/768/390 无横向滚动，0 pageerror；12 张截图；测试数据已清理（demo01 历史 7 场） |
| 20 | **前端 F3 报告与历史（F3-1~F3-6）** | `frontend/src/{views/interview/ReportView.vue,views/growth/HistoryView.vue,stores/report.ts,components/report,components/charts,components/common/PaginationBar.vue,composables/useEchart.ts,composables/usePagination.ts,composables/useAudioReplay.ts,utils/report.ts,utils/echarts.ts}` + `frontend/e2e/report.spec.ts` + `frontend/docs/F3-验收记录.md` + `frontend/docs/screenshots/f3/` | 2026-10-17 | ✅ 已交付（F3） | 报告页/历史页替换占位；报告缓存 + 10004 轮询（1s→2s→3s，60s 上限，隐藏暂停）+ finish 幂等重试 + 40401/ABORTED/未结束空态 + WS REPORT_READY；SVG 总分环、TEXT 5 维/AUDIO 6 维雷达（ECharts 按需注册）、维度条、逐题证据折叠、受保护音频回放、亮点/不足/建议、推荐 Top2、打印；历史服务端分页 10/20/50 + 当前页状态筛选 + page/size/status URL 同步；`lint/type-check` 0/0，单测 **133/133**（27 文件，F3 新增 42），coverage **68.31%**，build 成功，Playwright E2E **10/10**（F2 6 + F3 4）；16 张截图；测试数据已清理（demo01 历史 7 场） |
| 21 | **前端 F4 语音 + 成长 + 推荐 + 个人中心（F4-1~F4-7）** | `frontend/src/{composables/useAudioRecorder.ts,composables/useSpeechRecognition.ts,components/interview/AudioRecorder.vue,TranscriptPanel.vue,AudioAnswerPanel.vue,components/charts/GrowthLineChart.vue,views/growth/GrowthView.vue,RecommendationView.vue,views/user/ProfileView.vue,utils/audio.ts,growth.ts,url.ts}` + `frontend/e2e/audio-flow.spec.ts` + `frontend/scripts/f4-screenshots.mjs` + `frontend/docs/F4-验收记录.md` + `frontend/docs/screenshots/f4/` | 2026-10-18 | ✅ 已交付（F4） | 语音房间录音/转写/音频提交/受保护回放（MediaRecorder + Web Speech + 手工降级）；成长曲线（time 轴多技能/岗位切换/空态/dispose）；学习推荐（Top3/理由/资源/错题/下场建议/外链安全）；个人中心（资料回显保存/退出/不展示密码）；`lint/type-check` 0/0，单测 **176/176**（35 文件，F4 新增 43），coverage **72.13%**，build 成功，Playwright E2E **15/15**（F2 6 + F3 4 + F4 5）；9 张截图；测试数据清理后 demo01 历史 7 场 |
| 22 | **前端 F5 管理端 7 页（F5-1~F5-8）** | `frontend/src/{layouts/AdminLayout.vue,components/admin,components/charts/TrendBarLineChart.vue,views/admin,utils/admin.ts,utils/echarts.ts,styles/admin.scss}` + `frontend/e2e/admin.spec.ts` + `frontend/scripts/f5-screenshots.mjs` + `frontend/docs/F5-验收记录.md` + `frontend/docs/screenshots/f5/` | 2026-10-18 | ✅ 已交付（F5） | 看板四卡 + 近 7 日柱线（null 断点/双轴）；题库 CRUD + 筛选分页 URL 同步 + 40003 冲突覆盖/放弃 + 逻辑删；岗位/技能权重动态行 + 三组评分权重实时校验/回读 + `?tab=weights` 与 `/admin/evaluation` 别名；资源 CRUD/下架；用户搜索/启停/自禁用保护；知识库新增/重建并明确无列表；管理端菜单 query 高亮 + 移动端提示；`lint/type-check/format:check` 0/0，单测 **214/214**（40 文件，F5 新增 38），coverage **76.54%**，build 成功，Playwright E2E **20/20**（F2 6 + F3 4 + F4 5 + F5 5）；10 张截图、0 pageerror；测试数据清理后 demo01 历史 7 场 |
| 23 | **前端 F6 质量/部署/验收（F6-1~F6-6）** | `frontend/src/api/__tests__/modules.spec.ts`、`frontend/e2e/auth.spec.ts`、`frontend/scripts/contract-check.mjs`、`frontend/artifacts/contract-check.json`、`frontend/Dockerfile`、`docker-compose.yml`、`nginx/nginx.conf`、`frontend/README.md`、`qa/cleanup_e2e_data.sh`、`frontend/docs/F6-验收记录.md`、`frontend/docs/screenshots/f6/` | 2026-10-18 | ✅ 已交付（F6） | 单测 **231/231**（41 文件，F6 新增 17）、覆盖率行 **90.09%**/分支 **82.85%**（阈值 70/60 固化）；E2E **21/21**（新增 E2E-01）；契约 **39/39 REST + 7/7 错误码**；Dockerfile 多阶段构建 + 产物写 `frontend-dist` 卷，Nginx gzip/缓存，80 端口页面含产品名、assets 200、gzip、`/api`、`/ws` 101、离线栈可启动；frontend README/根 README/答辩脚本（P10 修正）/15 张 f6 截图；`qa/cleanup_e2e_data.sh` 清理后 2 岗位/demo01 7 场；修复首页 404（nginx root 继承）与 favicon 403（镜像权限） |

| 24 | **后端验收修复 Phase 3/4（FIX-09~20，P2 收口 + 重新验收）** | 后端 FIX-09~18 代码与 32 个新用例、`nginx/nginx.conf`、`docker-compose.yml`、`pom.xml`（enforcer）、`application*.yml`、`backend/api.http`、`qa/verify_compose_acceptance.sh`、`qa/verify_real_provider_auth.sh`、`qa/cleanup_e2e_data.sh`（--yes）、`qa/m6_offline_drill.sh`（内容断言）、《验收自检_M6_v2.md》、《修复验证记录_20261018.md》 | 2026-10-18 | ✅ 已交付 | Gate 3：JDK17 `mvn -B verify` **166/166 全绿**（基线 134 + 新增 32），JaCoCo 行覆盖 **89.55%**，26 个 IT 类；JDK25 enforcer 明确报错。Gate 4：全新 Compose 验收 **PASS 13/13**（页面内容/assets/401/岗位/同源 WS 101+95s 存活 4×PING/限流 D2 序列/伪造 XFF 仍 429/日志无 token）；本地 Bearer stub 冒烟 PASS（三路径鉴权+零降级）；离线演练复跑 **13/13**（含 hostPageContentOk=1）；#6/#14 按 D5 维持协议级通过（无真实 key，不宣称 15/15）；P10/P11 维持关闭（本轮交叉验证+--yes 加固） |
| 25 | **简历分析与个性化面试规划三件套** | `开发计划/AI模拟面试与能力提升平台_开发方案.md` + `_开发计划.md`（三件套 2026-10-27 已整合：方案与协议入《开发方案》，后端计划为《开发计划》第三篇） | 2026-10-26 | ✅ 已交付（规划） | 总体方案（需求/六维评分/高中低风险建议/个性化四环节/V8 库表/安全/测试/验收 12 条）；接口协议（新增 8 + 扩展 2 端点 R-01~R-10，错误码 10006~10010，轮询契约）；后端开发计划（R1~R4 约 6.5 天任务分解、resume 包类清单、既有文件 12 处改动点、单测/IT 清单） |
| 26 | **简历功能后端 R1：上传与解析闭环（R1-1~R1-5）** | `backend/pom.xml`(poi-ooxml 5.3.0/pdfbox 3.0.3)、`application.yml`(app.resume.*)、`ResultCode`(+10006~10010)、`common/config/ResumeProperties`、`db/migration/V8__resume_feature.sql`、`resume/{entity/Resume,ResumeAnalysis,ResumeStatus; mapper/ResumeMapper,ResumeAnalysisMapper; storage/ResumeStorageService; service/ResumeTextExtractor,ResumeService; controller/ResumeController; dto/UploadResumeVO,ResumeItemVO,ResumeDetailVO,ResumeAnalysisVO,SuggestionDTO}`、`InterviewSession.resumeId`、测试 `resume/{ResumeFixtures,ResumeUploadIT,service/ResumeTextExtractorTest,ResumeQuotaTest,storage/ResumeStorageServiceTest}`、`backend/api.http`(R-01~R-07)、`qa/samples/resume_demo.md`+`resume_short.txt` | 2026-10-26 | ✅ 已交付（R1） | V8 新增 resume/resume_analysis 两表 + interview_session.resume_id 可空列（空库 V1→V8 与存量库 V7→V8 双路径均验证，dev/测试库已在 V8）；四格式（PDF/DOCX/MD/TXT）魔数校验 + 文本抽取（PDFBox 3 文本层 / POI 段落+表格按文档流 / UTF-8→GBK 回退 + 控制字符占比护栏）；上传同步解析：成功 ANALYZING、失败 FAILED+`[PARSE]` 前缀原因（code=0）；白名单/Content-Type/空文件/岗位非法 → 400/40001；配额保留 20/每日 10 → 10010，逻辑删除释放额度；列表分页倒序（越界 40002）、详情、默认简历（仅 ANALYZED、互斥）、逻辑删除（@TableLogic，文件保留审计）、归属 40401；`mvn verify` **205/205 全绿**（基线 166 + R1 新增 39），JaCoCo 行覆盖 89.94%（resume.service 97.4% / storage 95.9% / controller 100%）；curl 冒烟 R-01/01b/01c/02/03/06/07 全部符合协议 |

| 27 | **用户级 AI 服务配置（V9，个人中心「AI 服务配置」全栈）** | `backend/src/main/resources/db/migration/V9__user_ai_config.sql`、`aiconfig/{entity/UserAiConfig,mapper/UserAiConfigMapper,service/UserAiConfigService,controller/UserAiConfigController,dto/SaveAiConfigRequest+AiConfigVO+AiConfigTestVO}`、`common/util/SecretCipher`、`ai/{model/AiEndpoint,provider/AiProviderFactory+RoutingAiProvider}`、`OpenAiCompatibleProvider`（AiEndpoint 化）、三 Context +userId、`AiConfig`（路由装配）、`ResultCode`(+10011)、`application.yml`(app.cipher-key)；前端 `views/user/AiConfigView.vue`、`api/aiConfig.ts`、`types/aiConfig.ts`、`ProfileView` 入口卡、`router/index.ts`+`router/guards.ts`、`e2e/ai-config.spec.ts`；测试 `aiconfig/UserAiConfigIT`、`aiconfig/service/UserAiConfigServiceTest`、`common/util/SecretCipherTest`、`ai/provider/RoutingAiProviderTest` | 2026-10-26 | ✅ 已交付 | 每用户一条 OpenAI 兼容端点配置（apiUrl / apiKey AES-256-GCM 密文 / model），保存即时生效：面试出题/追问/评分/报告经 RoutingAiProvider 优先走个人端点（三级容错 + 按配置组合熔断），无配置/密钥不可用回退平台默认，主链路（TurnEngine/ReportService/InterviewService/WS）零改动；接口 GET/PUT/DELETE `/api/users/me/ai-config` + POST `/test` 连通性测试（掩码回显、Key 留空保留、8s 超时、结果不落库）；前端子页面 `/profile/ai-config`（状态标签/掩码摘要/表单校验/测试结果条/清除确认/密钥不可解提示）；`mvn test` **226/226**（新增 21），`npm run check` 全绿，Playwright ai-config **3/3** |
| 28 | **简历功能后端 R2：简历分析（R2-1~R2-5）** | `resume/{service/ResumeProfileParser,ResumeScoreCalculator,ResumeAnalysisService; dto/ResumeProfile,ResumeDigest}`、`ai/model/{ResumeAnalysisContext,AiResumeAnalysis}`、`ai/provider/AiProvider`(+analyzeResume) + `MockAiProvider`（六维规则引擎）+ `OpenAiCompatibleProvider`（真实实现+缺维降级）+ `RoutingAiProvider`（userId 路由）、`ai/prompt/PromptBuilder`(+buildAnalyzeResumePrompt)、`ResumeService`(+analysisOf/reanalyze)、`ResumeController`(+R-04/R-05，事务提交后触发异步分析)；测试 `resume/service/{ResumeProfileParserTest,ResumeScoreCalculatorTest}`、`ai/provider/MockResumeAnalyzerTest`、`OpenAiCompatibleProviderTest`(+3)、`resume/ResumeAnalysisFlowIT`、`ResumeUploadIT` 改造、4 桩 Provider 补委托；`backend/api.http`(R-04/R-05) | 2026-10-26 | ✅ 已交付（R2） | 上传 → `@Async("aiExecutor")` 异步分析：重抽取 → PII 脱敏 → 规则解析（分段/技能/项目/教育/经历，46 词条典∪岗位技能）→ AI 六维评分（Mock 规则引擎 / qwen JSON+三级容错，Provider 自报实际产出方）→ ScoreCalculator 聚合（clamp/缺维补 40/加权总分/建议 riskLevel 重算+排序+3~8 约束）→ ANALYZED 落 resume_analysis + profile_json/digest_json；R-04 analysis（10006/10007/10008/40401 状态映射）、R-05 reanalyze（覆盖重分析 + 10006 挡并发）；PII 契约：脱敏先于入库与送模型，profile/digest 无联系方式（IT 断言原文零残留）；`mvn verify` **263/263 全绿**（新增 37），JaCoCo 行覆盖 **91.03%** |
| 29 | **简历功能后端 R3：个性化面试（R3-1~R3-6）** | `interview/service/{PaperAssembler(+digest 重载),InterviewService(+create 校验链/start 改写与降级/detail 文件名),TurnEngine(+digest 注入/落库文本推送)}`、`interview/dto/{CreateInterviewRequest(+resumeId),InterviewDetailVO(+3 字段)}`、`question/service/QuestionService`(+四参组卷透传)、`assessment/service/ReportService`(+resumeDigest 注入/对比条目)、`ai/model/{QuestionPersonalizeContext,AiQuestionPersonalization}`、`ai/provider/AiProvider`(+personalizeQuestions) 三实现、`ai/prompt/PromptBuilder`(+buildPersonalizePrompt/简历要点段)、`ai/model/{NextQuestionContext,ReportContext}`(+resumeDigest)、`resume/{service/ResumeSkillMatcher,dto/FocusSkillsVO,service/ResumeService(+focusSkills),controller/ResumeController(+R-08)}`；测试 `interview/service/PersonalizedPaperAssemblerTest`、`ai/provider/MockPersonalizeTest`、`ai/prompt/PromptBuilderResumeTest`、`interview/PersonalizedInterviewIT`、4 桩 Provider 补委托；`backend/api.http`(R-08~R-10) | 2026-10-26 | ✅ 已交付（R3） | F2 个性化四环节全部落地：创建面试带 resumeId（40401/10009 校验链落库 resume_id）→ start 偏好组卷（带内命中优先/PROJECT 保底/零命中回退）+ 批量改写题干（all-or-nothing 降级整场原题干、question_id 保留）→ 追问注入简历要点（Prompt 段 + Mock 项目深挖池）→ 报告"简历 vs 实测"对比条目（<60 弱项/≥80 强项写入既有列）；R-08 focus-skills 纯规则预览、R-09/R-10 创建与详情增量字段；`mvn verify` **287/287 全绿**（新增 24），JaCoCo 行覆盖 **90.36%** |

| 30 | **简历功能后端 R4：测试与收口（R4-1~R4-4）** | `qa/verify_resume_feature.sh`（qwen 冒烟：本地 Bearer stub 五路应答 + 18 项 JSON 契约断言 + 43 次鉴权断言）、`backend/README.md`（功能节/§3.1 简历演示/配置/结构/51 接口/FAQ 收口）、根 `README.md`（简介/技术栈/仓库结构/R1~R4 进度/快速开始收口）、`答辩演示脚本.md`（+第 16 步简历环节 4 小节，mock 离线可完整演示，+故障预案 2 行）、`api.http`（R-01~R-10 一致性复核 46 路径全对齐） | 2026-10-26 | ✅ 已交付（R4） | R4-1：JDK17 `mvn -B verify` **287/287 全绿**、JaCoCo 行覆盖 **90.36%**（check 门禁通过，较 R3 持平）；R4-2：冒烟脚本 PASS（上传→ANALYZED 六维契约/provider=qwen/PII 零残留/focus-skills/首题真实改写 questionId 保留/报告 stub 标记+「简历中的 Spring Boot 经受住了追问验证」对比条目/43 次调用 Authorization 全部精确 Bearer，独立库验后即删）；R4-3：backend/README（11 表/287 用例/108 组 api.http/51 REST/简历 FAQ）、根 README（R1~R4 行/51 REST/287/90.36%）、进度记录四处与实现一致；R4-4：演示脚本第 16 步 API 主路径（16.1 上传分析→16.2 PII 脱敏证明→16.3 focus-skills+个性化面试→16.4 报告对比），mock 全程离线可跑，样例简历随仓库自带 |
| 31 | **简历功能前端 RF1：契约基座** | `frontend/src/types/resume.ts`、`types/api.ts`（+10006~10010）、`types/interview.ts`（resumeId/personalized 增量）、`utils/constants.ts`（错误码文案）、`api/resume.ts`（8 函数）、`api/index.ts`、`utils/resume.ts`（校验/格式化/风险分组/对比拆分/雷达 option）、`composables/useResumePolling.ts`、`router/index.ts`（2 路由）、`layouts/StudentLayout.vue`（简历管理菜单）、`views/resume/ResumeDetailView.vue`（RF3 前占位）；测试 `api/__tests__/resume.spec.ts`、`utils/__tests__/resume.spec.ts`、`composables/__tests__/useResumePolling.spec.ts` | 2026-10-29 | ✅ 已交付（RF1） | 8 个 API 函数与附录 A 签名一致（上传 FormData 不手设 Content-Type、GET 20s/上传 60s/重分析 30s、signal 透传）；业务码 10006~10010 与兜底文案；文件校验（4 格式/.doc 特判/10MB/空文件）、失败前缀分类、HIGH→MEDIUM→LOW 分组、报告前缀拆分、六维雷达（缺维不补 0）；轮询 composable 串行 2s、60s 超时、AbortController、隐藏暂停/恢复补拉、连续错误上限与 40401 致命停止；`/resumes`、`/resumes/:id` 受 STUDENT 守卫且详情占位不白屏。新增单测 **29/29** 全绿；`lint`/`type-check` 0/0；未修改后端 |
| 32 | **简历功能前端 RF2：简历管理页与上传闭环** | `frontend/src/components/resume/{ResumeUploadPanel,ResumeStatusTag,ResumeCard}.vue`、`views/resume/ResumeListView.vue`；测试 `components/resume/__tests__/{ResumeUploadPanel,ResumeStatusTag,ResumeCard}.spec.ts`、`views/resume/__tests__/ResumeListView.spec.ts` | 2026-10-29 | ✅ 已交付（RF2） | 上传卡（可选岗位、拖拽/点击、进度、提交锁、客户端预校验）；列表卡（状态徽标/总分色带/默认标记/失败提示/操作分发）；列表服务端分页 10/20/50 + URL 同步与非法值回写、空/错/骨架、traceId；上传成功停留列表并刷新至第 1 页 + 2s 轮询（60s 上限/隐藏暂停/卸载清理），status=FAILED 走失败提示而非“分析中”，10010 就地提示 + 去清理旧简历；设默认/删除（二次确认、当前页最后一条回退）/重新分析（10006、40401、二次确认）；失败卡因列表 DTO 无 failReason 同时提供重传与重分析入口（D71）。RF2 新增测试 **21/21**；全量 **282/282**、覆盖率行 **91.41%** / 分支 **84.2%**（阈值 70/60 通过）、`build` 成功；Playwright 以 mock API 在 1440/1024/768/390 四档验证无横向滚动、0 pageerror，FAILED 分支截图核对，10010 由组件/视图测试覆盖；真实后端 E2E/契约留待 RF5 |
| 33 | **简历功能前端 RF3：简历分析详情** | `frontend/src/views/resume/ResumeDetailView.vue`、`frontend/src/components/resume/{ResumeAnalysisProgress,ResumeScorePanel,ResumeRadarChart,ResumeSuggestionGroup}.vue`、`frontend/src/components/report/ScoreRing.vue`（precision=0）、`frontend/docs/screenshots/rf/*`；测试 `components/resume/__tests__/{ResumeAnalysisProgress,ResumeScorePanel,ResumeRadarChart,ResumeSuggestionGroup}.spec.ts`、`views/resume/__tests__/ResumeDetailView.spec.ts` | 2026-11-05 | ✅ 已交付（RF3） | 详情页以 R-03 为唯一事实源：进入即拉取并 2s 串行轮询，ANALYZED/FAILED 停止、40401 空态、路由 ID 变化/卸载 abort 旧请求；ANALYZED 缺 analysis 补 R-04，10006 继续轮询，非 10006 页面内 warning；总分整数环 + Provider 来源 + summary + 六维雷达/维度条（缺维显示“—”、不补 0、<3 维不画图）；强项/亮点、HIGH→MEDIUM→LOW 建议分组（HIGH/MEDIUM 默认展开、LOW 折叠，标题/issue/suggestion/evidence 全量文本插值）、脱敏摘要折叠；`[PARSE]`/`[AI]`/未知原因分类与去前缀展示，`[PARSE]` 主“重新上传文本型文件”、`[AI]` 主“重新分析”，R-05 后清空旧结果重新轮询、10006 提示“正在分析”，删除二次确认含历史报告说明；设默认仅 ANALYZED。测试：RF3 组件 13 + 详情 14 = **27** 条，另 ScoreRing precision 1 条；全量 **314/314**、覆盖率行 **91.46%** / 分支 **84.6%**、`lint`/`type-check` 0/0、`build` 成功。真实后端（MySQL/Redis + dev 18080 mock）以 `qa/samples/resume_demo.md` 验收：ANALYZED 总分 80、六维齐全、4 条建议；`resume_short.txt` FAILED `[PARSE]` 展示重传/重分析；R-05 重分析回 ANALYZED、设默认回显、40401 空态、1440/390 无横向滚动、0 pageerror；截图 4 张入库；本轮 2 份简历已删除（列表 0）。D71 关闭，D70 维持列表回跳 |

| 34 | **简历功能前端 RF4：个性化面试闭环** | `frontend/src/views/interview/{SetupView,RoomView,ReportView}.vue`、`frontend/src/components/report/ResumeComparisonCard.vue`、`frontend/src/views/interview/__tests__/{SetupView,RoomView,ReportView}.spec.ts`、`frontend/src/components/report/__tests__/ResumeComparisonCard.spec.ts` | 2026-11-05 | ✅ 已交付（RF4） | Setup 开关默认关闭/只列 ANALYZED/默认选中 isActive/关闭时 payload 无 `resumeId`；R-08 命中/缺口/命中率 + AbortController/`focusSeq` 作废旧请求，失败不阻塞；10009/40401 就地处理并刷新；Room 个性化标签与来源文件名降级；Report 仅在 `personalized=true` 时拆分固定前缀并渲染对比卡，原亮点/不足不重复，普通报告零差量；新增 19 条测试，全量 333/333，行覆盖 91.84%/分支 84.66%；mock 视觉 1440/390，截图 6 张；登记 D75/D76 |
| 35 | **简历功能前端 RF5：E2E/契约/视觉/文档最终收口** | `frontend/e2e/resume.spec.ts`、`frontend/e2e/helpers.ts`（简历 API 准备/轮询/清理）、`frontend/scripts/contract-check.mjs`（RF01~RF15）、`frontend/scripts/rf5-visual-check.mjs`、`frontend/artifacts/{contract-check,rf5-visual-check}.json`、`frontend/docs/RF-验收记录.md`、`frontend/docs/screenshots/rf/rf5-*.png`（18 张）、`frontend/README.md`、根 `README.md` | 2026-11-05 | ✅ 已交付（RF5） | 正式 E2E 3 条（上传→分析详情→设默认→删除、FAILED 重传、个性化设置→房间标识），全量 **27/27**；契约新增 **15** 条简历断言（R-01~R-10/PII/10008/10009/40002/40401/基线无 resumeId），REST 39/39 + 简历 15/15 + 错误码 7/7、失败 0；四档视口 16/16 无横向滚动、`.doc` 校验、个性化报告对比卡 1 强 1 弱、普通房间/报告零增量、PII 零泄露、0 pageerror；`npm run check` 全绿（333 单测、行 91.84%/分支 84.66%、build 成功）；截图 18 张入库；登记 D77（本机 MySQL/Redis 直跑等价环境）/D78（可选 E2E-RF-04 证据来源）/D79（testid 命名映射） |

| 36 | **向量 RAG 改造规划（公共契约 + 四份阶段执行文档）** | `开发计划/向量RAG改造/{README.md, 阶段一_基础设施与存量索引.md, 阶段二_面试检索接入与降级.md, 阶段三_索引任务与管理端.md, 阶段四_评测迁移与最终验收.md}` | 2026-11-30 | ✅ 已交付（规划） | 公共契约：仓库基线、固定架构与不变量（10 条）、配置契约（28 键）、数据模型契约（V10 / job / task / Qdrant point）、跨阶段接口约定、测试与交接规则；四份阶段文档含任务编号、验收标准、测试清单与交接区。2026-11-30 阶段一实施后 README 状态与 §4 / §6 已同步实施结果 |
| 37 | **向量 RAG 改造阶段一：基础设施与存量索引（P1-01~P1-06）** | `backend/src/main/java/com/example/interview/common/config/RagProperties.java`、`knowledge/{config/RagClientConfig+RagIndexConfig; embedding/EmbeddingProvider+OpenAiCompatibleEmbeddingProvider+EmbeddingError+EmbeddingException; vector/VectorStore+QdrantVectorStore+VectorStoreError+VectorStoreException; model/Deadline+EmbeddingProfile+KnowledgeSegment+VectorPoint+VectorSearchHit+PointMeta+IndexManifest+IndexReport; service/KnowledgeSegmenter+KnowledgeIndexService+IndexCommandException; cli/RagIndexCli+RagIndexCliConfig; entity/KnowledgeIndexJob+KnowledgeIndexTask; mapper/KnowledgeIndexJobMapper+KnowledgeIndexTaskMapper}`、`db/migration/V10__knowledge_vector_index.sql`、`KnowledgeChunk`/`KnowledgeChunkMapper`/`KnowledgeAdminService` 增量、`application*.yml`（rag.*）、`pom.xml`（mainClass）、三个 Compose、`.env.example`、`qa/rag_index.sh`、`qa/rag/{README.md, stub_embedding_server.py, stub-build-*.json, stub-verify.json}`；测试 9 类 90 用例（`RagPropertiesTest`、`EmbeddingProviderTest`、`KnowledgeSegmenterTest`、`QdrantVectorStoreTest`、`RagIndexCliTest`、`KnowledgeVectorMigrationIT`、`KnowledgeBatchIndexFlowIT`、`KnowledgeBatchIndexIT`、`QdrantVectorStoreIT`）+ 工具 `StubEmbeddingServer`、`FakeQdrant` | 2026-11-30 | 🔧 代码完成但环境待验证 | Flyway **V10**（knowledge_chunk +content_version/content_hash/updated_at；新表 knowledge_index_job、knowledge_index_task），空库 V1→V10 与存量 V9→V10 双路径在独立临时库验证；dev / 测试库已迁 V10（dev 迁移前备份 `~/backups/ai_interview_pre_v10_20261130_203804.sql`）；28 个 `rag.*` 配置键全部落地并透传；Qdrant 固定 `qdrant/qdrant:v1.20.2`；独立索引命令 `qa/rag_index.sh build/verify/alias-inspect`（独立 Spring 上下文，`--resume-job-id` 恢复、熔断、逐来源对账）；JDK17 `mvn verify` **377/377 全绿**（基线 287 + 新增 90；13 个真实 Qdrant 用例未开关时跳过），JaCoCo 行覆盖 **89.95%**；显式开关下真实 Qdrant **13/13、0 跳过**（幂等 / 过滤 / 版本删除 / 分页 / 别名 / 容器重启）；全文模式在 Qdrant 停止、Embedding 为空时正常启动（探针 0 连接）；**未验证**：真实 Embedding 与实际库真实构建（本机无 Key，登记 P26） |
| 38 | **向量 RAG 改造阶段二：面试检索接入与降级（P2-01～P2-06）** | `knowledge/model/{KnowledgeSearchRequest,KnowledgeRetrievalHit,KnowledgeSearchResult,RetrievalType,FallbackReason}`、`knowledge/service/{KnowledgeSearchService,FulltextKnowledgeRetriever,KnowledgeQueryBuilder,KnowledgeContextFormatter}`、`knowledge/config/RagSqlDeadline`、`knowledge/mapper/OnlineKnowledgeSql`、Mapper 限时查询、`TurnEngine`、`PromptBuilder`、词典预热与 MDC 传播；新增 10 个测试类 / 63 用例（含显式真实 Qdrant 1 项）；`qa/rag/p2-integration.json` | 2026-12-01 | 🔧 代码完成但环境待验证 | query-v2、向量/全文结构化结果、严格 MySQL 源校验、总/单来源 code point 预算、SQL 毫秒执行上限与驱动网络限时；文字/语音同轮一次检索复用；真实 Qdrant + Stub 协议链路通过；真实 Embedding/语义质量待验证，默认仍 fulltext |

| 39 | **向量 RAG 改造阶段三：索引任务与管理端（P3-01～P3-06）** | `knowledge/service/{KnowledgeIndexJobService,KnowledgeIndexScanner,KnowledgeIndexLeaseService,KnowledgeIndexRetryPolicy,KnowledgeIndexWorker}`、`KnowledgeAdminService/KnowledgeIndexService`、V10 Mapper SQL、专用执行器、3 个 DTO、ADMIN 3 接口/10012、CLI cleanup；前端任务组件/轮询/API/types、E2E/契约；`qa/rag/p3-*.json`、三端 README 与阶段三交接 | 2026-12-01 | 🔧 代码完成但环境待验证 | MySQL 原文/任务事务、扫描与租约恢复、版本边界/幂等重试；最终真实 Qdrant verify 468 通过/1 容器重启项跳过、行覆盖 90.53%；前端 343 单测，管理端 E2E/5 组向量契约通过；默认 fulltext/worker=false，不切 alias |

> 后续产物（backend 工程、Flyway 脚本、docker-compose 等）交付时在此表**按序追加**，注明对应里程碑任务编号。前端产物的任务编号使用 F1~F6（见前端开发计划 §11），不占用 M 编号。

---

## 3. 里程碑任务明细

### M1 基础工程 + 认证 + 岗位题库 ✅（2026-10-13 完成）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录/备注 |
|---|---|---|---|---|
| 1.1 | Compose 起 MySQL/Redis | ✅ | 2026-10-13 | `docker compose -f docker-compose.dev.yml ps`：aiinterview-mysql / aiinterview-redis 均 healthy；Redis 宿主机端口改 6380（见决策 D6） |
| 1.2 | 工程骨架（pom/yml/主类/common 包） | ✅ | 2026-10-13 | `mvn spring-boot:run`（JDK 17）启动 8.4s 无错；`GET /actuator/health` = {"status":"UP"}；common 包含 Result/ResultCode/BizException/GlobalExceptionHandler/TraceIdFilter/JwtUtils/JsonUtils/SecurityConfig/MybatisPlusConfig/AuditLogAspect |
| 1.3 | Flyway V1 建表 + V2 账号/岗位 | ✅ | 2026-10-13 | 启动自动迁移 V1~V4 成功；`SHOW TABLES` 业务表=9 张；V2 含 admin/demo01 账号与 2 岗位（技能权重和=1，JSON_TABLE 校验通过） |
| 1.4 | Security + JWT + 黑名单 + 限流 | ✅ | 2026-10-13 | 附录 C 用例 1~3 通过（注册/登录/岗位，curl 全流程）；用例 4~5 依赖 M2 interview 模块，M1 以等价安全用例补验：登出后旧 token 401、无 token 401、篡改 token 401、学生访问 admin 403、限流 42901（5 次/分/IP）、禁用账号 10003 |
| 1.5 | auth 接口 5 个 | ✅ | 2026-10-13 | AuthFlowIT 2 用例通过（注册→登录→me→PUT me→logout→401；重复注册 10001/错误密码 10002/参数 40001） |
| 1.6 | position 接口 3 个 | ✅ | 2026-10-13 | PositionApiIT 2 用例通过（两岗位可见；每岗 skills 权重和=1；未登录 401）；curl 验证列表/详情(skillCount=7)/技能清单 |
| 1.7 | 题库 CRUD 4 个 | ✅ | 2026-10-13 | AdminCrudIT CRUD 部分通过：建题(version=1)→带 version 改题(→2)→旧 version 冲突 40003→列表分页→逻辑删 status=DISABLED；学生 403 |
| 1.8 | 种子题 V3（Java 岗 30 题） | ✅ | 2026-10-13 | 断言 SQL：position 1 共 30 题（TECHNICAL 15/PROJECT 6/SCENARIO 6/BEHAVIORAL 3）；全部含参考答案(≥150字)/得分点(≥3)/失分点(≥2)/追问模板(≥2) |
| 1.9 | 种子题 V4（前端岗 30 题） | ✅ | 2026-10-13 | 同上，position 2 共 30 题，比例 15/6/6/3，字段完整性同上通过 |

> 测试汇总：`mvn test` = 10 用例全绿（JwtUtilsTest 4、AuthFlowIT 2、PositionApiIT 2、AdminCrudIT 2）。

### M2 文字面试闭环 ✅（2026-10-13 完成）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录/备注 |
|---|---|---|---|---|
| 2.1 | interview 实体/建会话/start + 状态机 | ✅ | 2026-10-13 | curl：建会话(CREATED)→start 返回首题（附背景合并题干）；重复 start 10005；状态机条件更新乐观锁（casStatus SQL）；RUNNING 为事务内中间态外部不可见 |
| 2.2 | 组卷 assemblePaper | ✅ | 2026-10-13 | PaperAssemblerTest 4 用例通过（rounds 5~8 比例 ±1、难度均值差 ≤1、行为题不在首位、题库不足 TECHNICAL 补位、技能贪心覆盖）；IT 全流程 5 轮跑通 |
| 2.3 | MockAiProvider + PromptBuilder + 解析容错 | ✅ | 2026-10-13 | AiResponseParserTest 5 用例通过（正常/围栏/半截/前后缀文本/无 JSON）；mock 追问按 followupTemplates 轮转 + 通用池循环，联调中持续产出（IT 12 轮回答验证）；qwen 显式回退 mock（决策 D14） |
| 2.4 | TurnEngine 文字回答编排 | ✅ | 2026-10-13 | curl + IT：POST 文字回答受理 {accepted:true}→异步 aiExecutor 产出追问落库→状态回 WAITING_USER；PROCESSING_AI 竞争（abort/timeout）时丢弃产出；异常恢复回退 WAITING_USER + WS ERROR |
| 2.5 | 追问规则引擎（7 条规则） | ✅ | 2026-10-13 | FollowupRuleEngineTest 9 用例通过（七条规则各一 + 长回答模糊变体 + 默认策略）；追问≥3 强制换题在 InterviewTextFlowIT 联调可见（轮 0 连续模糊回答：3 次追问后第 4 次强制进入轮 1） |
| 2.6 | WebSocket 推送 | ✅ | 2026-10-13 | Node 22 原生 WebSocket 实测依次收到 QUESTION（首题）/FOLLOW_UP（追问）/TIMER（remainSeconds=1199）；WebSocketPushIT 2 用例通过（推送链路 + 无效 token close 4401）；连接鉴权=验签+黑名单+归属；30s PING/60s 踢除心跳 |
| 2.7 | 定时器与 abort | ✅ | 2026-10-13 | InterviewTextFlowIT.timeout：注入过期截止时间→自动 TIMEOUT（finishedAt 回填）→答题 10005；abort 终态后答题/再 abort 均 10005（curl 复验）；重启恢复按 started_at+60min 上界重挂定时器 |

> M2 测试汇总：`mvn test` = **38 用例全绿**（M1 10 + M2 28：InterviewStatusTest 3、PaperAssemblerTest 4、FollowupRuleEngineTest 9、AiResponseParserTest 5、InterviewTextFlowIT 5、WebSocketPushIT 2）。测试类数 10 个，达成计划"单元 ≥10 测试类"下限的类数口径（含集成 6 个）。

### M3 评分 + 报告 + 历史 ✅（2026-10-14 完成）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录/备注 |
|---|---|---|---|---|
| 3.1 | 逐题评分 + 六维聚合 | ✅ | 2026-10-14 | ScoreCalculatorTest 11 用例通过（手算样例 78.28 误差≤0.01、缺失维度权重归一化、岗位自定义权重生效、clamp 0~100、难度加权聚合 0.6~1.4、应变分映射）；MockAiProvider.evaluateTurn 规则评分引擎（key_points 命中率→technical、长度比→depth、结构信号→logic、语气词密度→communication、技能标签→match）；TurnEngine 每答评分入 TurnEvaluationStore，评分输入接入追问规则引擎（D15 唤醒，联调验证每轮 R1/R4 追问×3 后 R7 换题） |
| 3.2 | 报告生成与落库 | ✅ | 2026-10-14 | InterviewReportFlowIT.fullInterviewGeneratesCompleteReport：完整一场 → report 返回完整 ReportVO（五维均 0~100、totalScore 回填 session、亮点/不足/建议/评语/逐题证据含 covered/missing/证据句/理由）；WebSocketPushIT.finishPushesProgressAndReportReady：finish → WS 依次收 PROGRESS(FINISHED)/REPORT_READY{reportId}；curl 冒烟（18080）跑通 finish→report 63.77 分→history |
| 3.3 | finish / TIMEOUT 自动收卷 | ✅ | 2026-10-14 | InterviewReportFlowIT：中途 finish 与注入过期定时器 TIMEOUT 均自动生成报告（TIMEOUT 报告含轮 0 逐题证据）；CREATED 会话 finish 10005；重启恢复路径实测——昨日遗留 WAITING_USER 会话（id=2）启动恢复自动 TIMEOUT 并出报告 55.66 分；InterviewTextFlowIT 5 用例适配新规则动态后全绿 |
| 3.4 | history 接口 | ✅ | 2026-10-14 | HistoryGrowthIT.historyListsStartedSessionsNewestFirst：完成场（FINISHED+总分）+中止场共 2 条按时间倒序，CREATED 未开始会话不入历史，分页 total=2/size=1 正确，未登录 401、新用户空历史；curl 冒烟 history 返回 3 条（含 M2 遗留 ABORTED/TIMEOUT 场） |
| 3.5 | 报告失败重试 | ✅ | 2026-10-14 | ReportRetryIT：@SpyBean 使 generateReport 首调抛 AiFallbackException（模拟断开 AI）→ report 10004 → 再次 POST finish（重试入口）→ 报告生成成功 code=0 → 再 finish 幂等直接返回 reportId；未 finish/ABORTED 场 report 10004（InterviewReportFlowIT.reportNotReadyReturns10004） |

> M3 测试汇总：`mvn test` = **56 用例全绿**（M2 38 + M3 新增 18：ScoreCalculatorTest 11、InterviewReportFlowIT 4、ReportRetryIT 1、HistoryGrowthIT 1、WebSocketPushIT 增 1）；测试类 14 个。六维中 voice 维度排期 M4（AUDIO 场语音指标）。

### M4 语音 + 知识库 RAG ✅（2026-10-14 完成）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录/备注 |
|---|---|---|---|---|
| 4.1 | 音频上传与存储 | ✅ | 2026-10-14 | AudioAnswerIT 3 用例通过：AUDIO 会话 multipart 提交（webm/wav/mp3 白名单 + Content-Type 复核 + UUID 命名落盘 `uploads/audio/yyyyMM/`）→ 消息含 inputType/asrText/audioPath/audioDurationMs/keywords；非音频扩展名、text/plain、缺 asrText、durationMs 越界均 40001 且状态不受影响；TEXT 会话提交 40002；受保护回放接口本人 200/他人 40401（D21）；超 10MB 由 multipart 全局限制 + GlobalExceptionHandler → 40001。curl（18080）实测落盘 `audio/202610/<uuid>.webm`、回放 200（35 bytes，audio/webm）、TRANSCRIPT 推送按计划 §5.6 |
| 4.2 | 语音指标计算 | ✅ | 2026-10-14 | VoiceMetricsCalculatorTest 8 用例通过（600 字/200 秒 → 语速 180；空转写/零时长不除零；停顿标记计数；满速带 90~100；过慢/过快封顶 60；无时长中性 55；分段线性边界值）。TurnEngine 运行期与 ReportService 重算路径均对 AUDIO 场注入 voice 维度；curl AUDIO 场报告 dimensionScores 含 voice=60.0（语速极端区封顶生效，决策 D19） |
| 4.3 | 知识检索（V5 种子 + FULLTEXT） | ✅ | 2026-10-14 | V5__seed_knowledge_chunks.sql 两岗位各 21 条（7 技能 × 3，content 300~800 字、keywords 8+ 个、skill_tags 对齐能力模型），dev/test 库 Flyway 自动迁移。SQL 手验（utf8mb4 客户端）：`+缓存 +击穿`/`+互斥锁 +逻辑过期` 召回「缓存穿透、击穿、雪崩的区别与对策」为 Top1（score 12/33）；岗位隔离（岗位 2 查 `+缓存 +redis` 为空）；KnowledgeSearchIT 5 用例含种子召回/无匹配空列表 |
| 4.4 | 知识片段注入 Prompt | ✅ | 2026-10-14 | KeywordExtractor（词典法：能力模型技能名/编码 + 知识库 keywords 聚合、最长匹配去重、英文技术词正则、停用词与单字过滤、TopN10、BOOLEAN 查询词 >4 取前 4）→ keywords_json 入库（文字/音频回答统一）→ TurnEngine 检索 Top5 注入 evaluateTurn 与 nextQuestion 上下文。DEBUG 日志实测：`知识检索 positionId=1 query=+readview +可重复读 +mvcc +版本链 命中 2/5 条`，prompt 含【参考知识片段】《…》；KeywordExtractorTest 8 用例通过 |
| 4.5 | admin knowledge 接口 + rebuild | ✅ | 2026-10-14 | POST /api/admin/knowledge（校验 title/content≤8000/keywords/skillTags、岗位存在性，落库 sourceType=MANUAL）+ 词典即时刷新；POST /api/admin/knowledge/rebuild（OPTIMIZE TABLE）。curl 实测新增片段（id=43）后提交事务类回答立即召回 2 条（含新片段）；学生 403（HTTP 403/code 40301）；参数缺失 40001、岗位不存在 40002 |
| 4.6 | 真实 Provider（OpenAiCompatible） | ✅ | 2026-10-14 | OpenAiCompatibleProvider：WebClient POST {api-url}/chat/completions（system 限定只输出 JSON + response_format=json_object + temperature 0.3，超时 ai.timeout）；三级容错=失败重试 1 次（退避 1s）→ Mock 降级 → 连续 3 次失败锁会话（sessionId 熔断）。OpenAiCompatibleProviderTest 5 用例（JDK HttpServer 模拟）：正常解析/围栏剥壳/5xx 重试降级/坏 JSON 连续 3 次锁定（第 4 次不再打服务端）/报告降级。实测：qwen 缺 AI_API_URL/KEY 启动即失败（信息明确，D20）；不可达端点跑完一场（真实调用失败→WARN 降级 mock→面试照常出追问）；AiConfig 移除 D14 的 mock 回退 |

### M5 个性化 + 管理端补全 ✅（2026-10-15 完成）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录/备注 |
|---|---|---|---|---|
| 5.1 | 掌握度更新 MasteryUpdater | ✅ | 2026-10-15 | MasteryUpdaterTest 11 用例通过（首次直取、旧70本次90→76、clamp、难度加权聚合 1.2/0.8→72、多技能标签、幂等/空输入/当前掌握度查询）。挂接 ReportService：报告事务提交后独立事务追加 ability_record（按 source_session_id 幂等，报告重试/并发/重启恢复路径均不重复折算）。curl（18080）实测两场面试（round0 恰同为 spring 题）→ ability_record 同技能两条 52.53→48.95（0.7×52.53+0.3×40.59 折算吻合）；dev/test 库均验证 |
| 5.2 | growth / recommendations 接口 | ✅ | 2026-10-15 | HistoryGrowthIT 2 用例全绿（新增 growthAndRecommendationsAfterTwoInterviews：两场后曲线点数=场数、records 升序、current=最新、技能名来自能力模型；recommendations 非空 ≤Top3 且优先级降序、资源/练习来自 V6、建议非空；未登录 401、新用户 growth 空/推荐走默认岗位）。curl 实测 growth 返回 spring 两点曲线、recommendations Top3=java_basics/concurrency_jvm/mysql（未考察技能按 0 参与 15.0 优先级居首）资源匹配 V6；V6 迁移 dev/test 库（每岗 14 条，类型 ARTICLE7/QUESTION4/PRACTICE2/PROJECT1） |
| 5.3 | 短板识别 + 推荐引擎 | ✅ | 2026-10-15 | WeaknessDetectorTest 5 用例通过（四规则各一 + 不误报：单次 55 不触发①、一次低分不触发④）；RecommendationEngineTest 3 用例通过（优先级排序含未考察按 0、短板技能资源/错题必现且理由挂靠、无短板输出通用计划不点名重点覆盖）。RecommendationIT 2 用例全链路：规则①注入 7 技能两条 <60 记录后接口可见"均低于 60"、Redis 键 rec:{uid}:{positionId} TTL∈(0,600s]、删键重算一致；糟糕回答一场 → 顶级推荐=答题技能（规则②"低于岗位要求"）+ retryQuestions 来自最近一场 missingPoints 命中题目。ReportService 增 evidenceOf 公共证据查询 + ReportGeneratedEvent → RecommendationCacheWarmer 报告落库后预生成缓存（异步线程内执行，失败不影响报告）；curl 实测 recommendations 含 retryQuestions 字段、Redis 出现 rec:* 键、权重为空时 fallback 理由恒非空 |
| 5.4 | 管理端扩展接口 ★ | ✅ | 2026-10-15 | SecurityIT 3 用例（新增，补齐计划 §8.2 清单）：无 token 401（9 路径）、学生访问全部管理端（含 M5 新增 dashboard/positions/weights/resources/users）403/code=40301、跨用户读面试 40401/ADMIN 放行。AdminExtendedIT 4 用例：dashboard 对照 SQL 实算（userCount/sessionCount/questionCount/avgScore 与 AVG 全等、近 7 日 7 条升序含今日、注册+开考后计数+1）；岗位维护（新增学生侧立即可见、权重调整持久化回读、组和≠1→40001、重复编码/技能权重和≠1→40001、停用后学生不可见且建面试 40401）；资源 CRUD（新增/列表过滤/修改/下架 enabled=0、类型·技能未对齐→40001、岗位不存在→40401）；用户启停（禁用登录 10003、恢复可登录、非法 status→40001、不存在→40401、自禁用→40001）。curl（18080）实测 dashboard（4 用户/8 场/61 题/均分 59.07/7 日趋势）、weights 0.35 写入回读、资源建删、禁用→10003→恢复 |

> M5 测试汇总：`mvn test` = **114 用例全绿**（M4 85 + M5-5.1/5.2 新增 12 + M5-5.3/5.4 新增 17：WeaknessDetectorTest 5、RecommendationEngineTest 3、RecommendationIT 2、SecurityIT 3、AdminExtendedIT 4）；测试类 25 个。

### M6 测试 + 部署 + 验收

| 任务 | 内容 | 状态 | 完成日期 | 验证记录/备注 |
|---|---|---|---|---|
| 6.1 | 全量测试（mvn verify 全绿） | ✅ | 2026-10-15 | `mvn verify` BUILD SUCCESS：114 用例 0 失败；JaCoCo 行覆盖 89.0%（2943 行覆盖 2619），BUNDLE ≥60% 门禁固化进 pom，核心包最低 interview.websocket 69.3% 全部达标（口径见 D27） |
| 6.2 | AI 质量抽测（人工 20 问答） | ✅ | 2026-10-15 | 双岗各 4 场 × 5 轮 = 40 条（好 16/中 12/差 12），**40/40 分差 ≤15（100%，达标线 80%）**；追问相关性/报告完整/建议对短板四项核对全过；记录表《AI模拟面试与能力提升平台_验收与质量记录.md》，脚本 qa/m6_ai_quality_sampling.py（执行方式见 D28） |
| 6.3 | Dockerfile + docker-compose.yml | ✅ | 2026-10-15 | backend 多阶段 Dockerfile + nginx.conf + frontend 占位页 + 五服务编排 + .env(.example)；`docker compose up -d` 一键起，Nginx 80：静态页 200、/api 全链路（登录→…→报告 64.46→推荐）、/ws 101 升级全通（落地细节见 D29） |
| 6.4 | Mock 离线演练 | ✅ | 2026-10-15 | `bash qa/m6_offline_drill.sh` 一键：断网证明 5 项（backend 容器内对外网 IP/DNS 均不通、AI_PROVIDER=mock、内网链路正常、宿主机经 Nginx 可访问）+ 业务演练 **13/13 项通过**：文字面试（Java 岗，75.66 分/追问 15 次）+ 语音面试（前端岗，含 voice 维度）→ 报告 → 历史/成长/推荐 → 管理端看板与知识片段新增 → WS QUESTION 推送；结果留存 qa/offline_drill_{env,result}.json；演练后 dev 栈自动恢复（数据无损）。断网模拟方式见 D30 |
| 6.5 | 验收自检（对照表 15 条） | ✅ | 2026-10-15 | 计划 §12 逐条 ✅ 并附验证方式与实测证据（双岗/题量/题型比例 SQL、追问消息表实录、知识检索 DEBUG 日志、报告六维与五要素实录、两场后成长曲线 5 条全 2 点、推荐 Top3 实录、管理端 IT、双模式、compose 一键+15 步映射），产出《AI模拟面试与能力提升平台_验收与质量记录.md》 |
| 6.6 | README + 答辩演示脚本 | ✅ | 2026-10-15 | backend/README.md（环境→快速开始→一场面试→测试门禁→配置→模块→接口与联调契约→部署→FAQ，新人 30 分钟启动路径）；ai-interview/答辩演示脚本.md（方案 §19 15 步逐条映射可执行命令 + 演示前准备清单 + 故障预案） |

### R1 简历上传与解析闭环 ✅（2026-10-26 完成，简历计划 §9-R1）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录/备注 |
|---|---|---|---|---|
| R1-1 | pom 依赖 + `app.resume.*` 配置 + ResultCode 5 新码 | ✅ | 2026-10-26 | `poi-ooxml 5.3.0` + `pdfbox 3.0.3`（不引 poi-scratchpad）；`app.resume.{allowed-types,min-text-chars,max-analysis-chars,max-count-per-user,daily-upload-limit}` 绑定 `ResumeProperties`（@ConfigurationProperties，环境变量 `APP_RESUME_*` 覆盖）；`RESUME_NOT_READY 10006 / RESUME_ANALYSIS_FAILED 10007 / RESUME_PARSE_FAILED 10008 / RESUME_NOT_ANALYZED 10009 / RESUME_QUOTA_EXCEEDED 10010`（均 HTTP 200）；JDK17 编译通过 |
| R1-2 | Flyway V8（2 表 + session 加列）+ 实体/Mapper | ✅ | 2026-10-26 | `V8__resume_feature.sql`：`resume`（含 `idx_resume_user(user_id,deleted)`、`fk_resume_user`）+ `resume_analysis`（`uk_analysis_resume`、`fk_analysis_resume`）+ `interview_session.resume_id BIGINT NULL` + `idx_session_resume`，风格对齐 V1；**空库 V1→V8 全量**（临时库 `ai_interview_r1check`：11 张业务表、resume_id 可空、索引齐全，验后已删）与 **存量库 V7→V8 增量**（测试库 + dev 库，迁移前 mysqldump 至 `~/backups/`）均成功；实体 `Resume`（@TableLogic deleted）/`ResumeAnalysis`（JacksonTypeHandler 三 JSON 列）/`ResumeStatus`，`ResumeMapper.casStatus` 条件更新预留给 R2 状态机 |
| R1-3 | ResumeStorageService + ResumeTextExtractor | ✅ | 2026-10-26 | 存储：扩展名白名单（.doc 提示另存 .docx）→ Content-Type 复核（放行 octet-stream，剥离 charset 参数）→ 空文件/10MB 兜底 → UUID 落盘 `resume/yyyyMM/` → `resolve` 防穿越；抽取：入口魔数（`%PDF-` / `PK\x03\x04` / OLE2 头单独提示老格式或加密 Word）→ PDFBox 3 `Loader.loadPDF`+`PDFTextStripper`（加密 → "简历已加密"）/ POI 按 `getBodyElements` 文档流遍历段落+表格（单元格空格拼接）/ UTF-8 严格解码失败退 GBK、控制字符占比 >5% 判二进制 → 规整（BOM/换行/空白折叠）→ `< min-text-chars` 判扫描件；`ResumeTextExtractorTest` **19** 用例 + `ResumeStorageServiceTest` **7** 用例全绿 |
| R1-4 | 上传受理 + 列表/详情/删除/active 接口 | ✅ | 2026-10-26 | `ResumeController` 5 端点（R-01 POST / R-02 GET 分页 / R-03 GET 详情 / R-06 PUT active / R-07 DELETE）；`ResumeService.upload`：配额 → 岗位存在且启用（40001）→ 落盘 → 同步抽取 → 成功 `ANALYZING` + charCount / 失败 `FAILED` + `[PARSE] ` 前缀原因（HTTP 200、code=0）；列表 createdAt/id 倒序、ANALYZED 批量带 overallScore、分页越界 40002；详情 NON_NULL 省略未就绪的 analysis/digest/profile；active 仅 ANALYZED（否则 40001）+ 同用户互斥 + 幂等；删除 @TableLogic 逻辑删（同时清默认标记，文件保留）；归属统一 `checkOwnership` → 40401（ADMIN 亦按本人数据）；`ResumeUploadIT` **8** 用例全绿；api.http 增 R-01/01b/01c/02/03/06/07 并以 curl 对 dev 后端（18080）实测全部符合协议 |
| R1-5 | 配额校验 | ✅ | 2026-10-26 | `checkQuota`：未删除计数 ≥ `max-count-per-user`(20) → 10010"保留数量已达上限"；当日零点（Asia/Shanghai）起未删除计数 ≥ `daily-upload-limit`(10) → 10010"今日上传次数已达上限"；保留先判、直接 COUNT 不走 Redis；`ResumeQuotaTest` **5** 用例（边界/顺序/可配置）+ IT `dailyQuotaExceededThenReleasedByDelete`（10 次后第 11 次 10010，删 1 份后再传成功）全绿 |

> R1 测试汇总：JDK17 `mvn verify` = **205 用例全绿**（基线 166 + R1 新增 39：ResumeTextExtractorTest 19、ResumeStorageServiceTest 7、ResumeQuotaTest 5、ResumeUploadIT 8），JaCoCo 行覆盖 **89.94%**（≥60% 门禁通过；resume.service 97.4% / storage 95.9% / controller 100%）；既有 IT（InterviewTextFlowIT、AudioAnswerIT、WebSocket*、Admin* 等 26 类）零回归。
> R1 边界说明：上传成功后状态停留 `ANALYZING`，异步 AI 分析（→ ANALYZED/FAILED）、R-04 analysis / R-05 reanalyze 接口与 profile/digest 写入均属 **R2**；因此 R1 阶段 R-06 在真实数据上只能命中 40001 分支，互斥规则由 IT 直接置 ANALYZED 验证。ResumeUploadIT 的"轮询至 ANALYZED → 详情含 analysis/digest"断言随 R2 补入。

### R2 简历分析 ✅（2026-10-26 完成，简历计划 §9-R2）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录/备注 |
|---|---|---|---|---|
| R2-1 | ResumeProfileParser（分段/识别/脱敏/digest） | ✅ | 2026-10-26 | 纯函数解析器（@Component 无依赖，直接 new 可单测）：`maskPii`（手机 `前3+****+后2` / 邮箱首字符+`***`+域名 / 身份证 `前3+**********+后2`，前后数字 lookaround 防长数字串误命中、幂等）；分段按标题词典（`#`/`【】`/`**`/序号 修饰兼容，全无命中 → RAW 兜底）；技能识别 = 内置 46 词条典（LANGUAGE/BACKEND/FRONTEND/DATABASE/MIDDLEWARE/DEVOPS/COMMON 分类）∪ 岗位能力模型技能名，最长匹配去子串重合（Spring Boot 命中不再记 Spring）、分层词（精通/熟悉/掌握/了解）取技能名前 8 字符最近词；项目切分（"项目名(称)："/`《…》` 行首分段，techStack = 技能交集、亮点句量化优先 ≤2 句）；教育（学历/专业/学校正则）、经历（日期区间 → 月数 + 2 空格分段取机构/角色，描述行跳过）、基础信息（姓名/求职意向，**不含联系方式键**）；`toDigest` 契约结构（skills 含 category/level）；`ResumeProfileParserTest` **14** 用例全绿（含正则坑修复：`专业?`→`(?:专业)?`） |
| R2-2 | AiProvider.analyzeResume：Mock 规则 + 模型类 | ✅ | 2026-10-26 | 模型类 `ai/model/{ResumeAnalysisContext(userId/resumeId/maskedText/profile/positionName/positionSkills), AiResumeAnalysis(provider/dimensionScores/strengths/suggestions/summary)}`；`AiProvider` +`analyzeResume`（显式实现，R3 再加 personalizeQuestions）；Mock 六维规则引擎（计划 §6.6 权重表逐行落地：basic 40+要素 12×3+板块 5×4；education 学历词 30/25/15/8+专业 15+排名课程 15；skill 30+覆盖率×50+分层词 10−堆砌 10，无岗位按 10 项通用核心词典、覆盖匹配含英文词干前缀互配"Spring Boot"↔"Spring生态"；project 30+项目数 15/25+STAR 每词 8 封顶 24+量化比例 15/8+复杂度 6；experience 40+实习 25+竞赛开源 15+证书 10+岗位相关 10；expression 40+动词开头/量化比例 15/8+字数带 15/7−重复行 10）；建议按 §3.4 分档生成（<40 HIGH / 40~69 MEDIUM / Top2≥70 LOW），issue 文案携带覆盖率/比例信号、证据句取板块首句；provider 自报 "mock"；`MockResumeAnalyzerTest` **7** 用例（确定性 equals、六维齐全、分档一致性、好坏简历区分、空文本容错）全绿 |
| R2-3 | OpenAiCompatible 实现 + PromptBuilder 分析 Prompt | ✅ | 2026-10-26 | `PromptBuilder.buildAnalyzeResumePrompt`：岗位（含权重）+ 脱敏全文 + 六维定义（含权重与分档标准）+ 强约束 JSON Schema（suggestions 3~8 条按风险排序、evidence 引原文）；`OpenAiCompatibleProvider.analyzeResume`：复用 `call`（重试 1 次）+ 六维齐全性校验（<6 维降级）+ 内部降级 Mock（成功自报 provider=qwen、降级结果为 mock，落库"实际产出 Provider"语义准确）；**不参与会话熔断**（resumeId 与 sessionId 同为自增 Long 会键冲突误锁面试会话，D62）；`RoutingAiProvider` 按 ctx.userId 路由（不记 sessionDelegates）；`OpenAiCompatibleProviderTest` 增 **3** 用例（合法 JSON 解析+qwen 标注 / 坏 JSON 重试后降级 mock / 缺维度降级）全绿；qwen 真实冒烟留待 R4-2（无真实 key，D5 口径） |
| R2-4 | ResumeAnalysisService 异步编排 + 状态机 + reanalyze | ✅ | 2026-10-26 | `@Async("aiExecutor") analyze`：状态守卫（仅 ANALYZING 继续）→ 读文件重抽取（文件缺失/再解析失败 → FAILED+`[PARSE]`）→ `maskPii` → `parse` → 截断 max-analysis-chars → `aiProvider.analyzeResume`（Provider 内部三级容错）→ `ScoreCalculator.aggregate` → 事务内 delete 旧 analysis + insert 新 + 条件更新 resume（`WHERE status=ANALYZING` 并发兜底，profile_json/digest_json 落库、failReason 清空）；异常统一 `markFailed`（`[AI]` 前缀、首条可读信息 ≤500 字）；触发点在 **Controller 事务提交后**（跨 Bean 代理保 @Async，模式同 TurnEngine，D63）；reanalyze：FAILED/ANALYZED → ANALYZING+清 failReason，ANALYZING/PENDING → 10006 挡并发；`ResumeAnalysisFlowIT` **4** 用例（契约+10006 状态固定、PII 不落库、覆盖重分析行替换+并发挡板、10008/10007 映射与恢复）全绿 |
| R2-5 | ResumeScoreCalculator + analysis 接口 | ✅ | 2026-10-26 | 聚合约束链（Mock 与真实 AI 输出统一过闸）：clamp 0~100、缺维补 40、总分加权（.10/.10/.25/.25/.10/.20）四舍五入；建议过滤非法维度 → **riskLevel 按维度分重算** → HIGH→MEDIUM→LOW+维度次序排序 → 去重 → 截断 8（高风险在前）→ 不足 3 按分数补齐（≥70 未覆盖维度补 LOW 亮点 / 最低分补 MEDIUM）；strengths ≤5 空 兜底生成、summary ≤500 截断、provider 空兜底 mock；R-04 `GET /{id}/analysis`：ANALYZED→数据 / ANALYZING·PENDING→10006 / FAILED→按 `[PARSE]`/`[AI]` 前缀映射 10008/10007（message 剥前缀透出）；R-05 `POST /{id}/reanalyze`；`ResumeScoreCalculatorTest` **9** 用例全绿；api.http 增 R-04/R-05；ResumeUploadIT 同步改造（D64） |

> R2 测试汇总：JDK17 `mvn verify` = **263 用例全绿**（基线 226 + R2 新增 37：ResumeProfileParserTest 14、MockResumeAnalyzerTest 7、ResumeScoreCalculatorTest 9、OpenAiCompatibleProviderTest +3、ResumeAnalysisFlowIT 4），JaCoCo 行覆盖 **91.03%**（≥60% 门禁通过，较 R1 89.94% 提升）；既有 IT 零回归（4 个测试桩 Provider 补 analyzeResume 委托）。
> R2 边界说明：qwen 真实 Provider 冒烟（上传→分析→报告 JSON 契约）按计划属 **R4-2**（当前无真实 key，D5"协议级通过"口径）；digest 由规则解析器确定性产出（Mock/qwen 语义一致，F2 契约稳定），`AiResumeAnalysis` 不含 digest 字段；个性化面试（R-08~R-10、组卷偏好、题干改写）属 R3。

### R3 个性化面试 ✅（2026-10-26 完成，简历计划 §9-R3）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录/备注 |
|---|---|---|---|---|
| R3-1 | resumeId 入参与校验链 + 会话关联 | ✅ | 2026-10-26 | `CreateInterviewRequest` +可选 `resumeId`（无校验注解，Service 校验）；`InterviewService.create` 校验链 = 既有参数校验(40002) → `ResumeService.checkOwnership`(40401) → 状态非 ANALYZED(10009) → 落库 `resume_id`（V8 列 R1 已建）；简历绑定岗位与面试岗位允许不同（digest 与岗位无关，技能匹配按面试岗位能力模型）；普通面试零回归（InterviewTextFlowIT 全绿 + PersonalizedInterviewIT 内联回归用例：不带 resumeId → personalized=false、resumeId 缺席、start 正常） |
| R3-2 | PaperAssembler 简历偏好重载 + QuestionService 透传 | ✅ | 2026-10-26 | `assemble(qs, difficulty, rounds, ResumeDigest)` 四参重载：题型配额/难度带/行为题首位/TECHNICAL 补位全部复用，仅替换带内挑选比较器——①未覆盖技能∧命中简历 ②命中简历 ③未覆盖技能（现状）④随机（现状）；PROJECT 存在命中题时保证 ≥1 道入选（命中题在难度带外时先换入带尾）；零命中回退三参算法（INFO 一次，同种子输出与三参逐题一致）；`QuestionService.assemblePaper` 四参透传（原三参保留委托）；匹配抽公共 `resume/service/ResumeSkillMatcher`（tagMatches 词干包含/asciiHead 前缀 + nameMatches 归一化互含/前缀，组卷/报告对比/focus-skills 三处同口径，D67）；`PersonalizedPaperAssemblerTest` **9** 用例（命中优先全选、优先级①>③、PROJECT 带外保底、零命中回退逐题一致、null digest 一致、固定种子复现、rounds 5~8 比例/行为题首位/无重复、多种子命中数统计 ≥9/10、PROJECT 缺口补位）全绿 |
| R3-3 | personalizeQuestions 双实现 + start 集成与降级 | ✅ | 2026-10-26 | `ai/model/{QuestionPersonalizeContext(sessionId/userId/positionName/digest/questions[ID,题型,技能,原题干]), AiQuestionPersonalization(items + isValidFor：questionId 集合一致∧每条 10~500 字)}`；`AiProvider` +`personalizeQuestions`（显式实现，4 个测试桩 Provider 补委托）；Mock = 模板拼接（"结合你在《{项目}》项目中使用 {技术栈前2} 的经历——"+原题干，无项目→技术栈版前缀、都无→原题干，questionId 原样、确定性）；OpenAiCompatible = `buildPersonalizePrompt`（岗位+digest 摘要+题目列表+强约束 JSON）一次批量调用 + isValidFor 校验 + 失败链 重试1次→降级 Mock 模板（参与会话熔断，D65）；RoutingAiProvider 按会话路由；`InterviewService.start`：digest 加载（缺失/解析失败 → 无 digest 继续，WARN）→ 四参组卷 → 批量改写 + 服务侧复核（isValidFor 再校验）→ 成功 content_text=改写文本/question_id 不变，任何异常整场原题干（all-or-nothing，WARN 不打断 start）；WS QUESTION 推送（首题与轮次推进）改用落库文本（D66）；`MockPersonalizeTest` **7** 用例（三档前缀/确定性/questionId 保留/isValidFor 契约 6 分支/项目深挖轮转/非 PROJECT 或无 digest 不注入）+ PersonalizedInterviewIT 改写与降级分支（抛错桩）绿 |
| R3-4 | TurnEngine/PromptBuilder 追问注入 + Mock 项目深挖 | ✅ | 2026-10-26 | `NextQuestionContext` +`resumeDigest`/`questionType`；`TurnEngine.buildContext` 个性化会话加载 digest（缺失/失败 null+WARN）；`PromptBuilder.buildNextQuestionPrompt` 在知识片段段后追加固定段【候选人简历要点】技术栈{≤8}；主要项目{≤2，名+亮点}。追问可结合其项目深挖实现细节、技术选型原因、遇到的困难——**digest=null 不追加，与基线逐字节一致**（`PromptBuilderResumeTest` 断言）；Mock `pickFollowupContent`：PROJECT 轮且有项目 → 项目深挖池 3 模板按追问次数轮转（选型对比内插替代技术/落地细节/十倍流量重设计，引用《项目名》），VAGUE/非 PROJECT/无 digest 走原模板链不变 |
| R3-5 | ReportService 对比条目 + focus-skills 接口 | ✅ | 2026-10-26 | `ReportContext` +`resumeDigest`；报告生成后 `appendResumeComparison`：digest 技能 ↔ 相关题目（skill_tags tagMatches）加权平均内容分，<60 → weaknesses"简历中自述掌握 {skill}，但相关题目表现偏弱（{score} 分），建议重点巩固"、≥80 → strengths"简历中的 {skill} 经受住了追问验证"，写入既有 strengths/weaknesses（不加列），每侧 ≤2 条取最极端（D68），Mock/qwen 同规则；R-08 `GET /api/resumes/{id}/focus-skills?positionId=`：纯规则（digest.skills ∩ 岗位能力模型，nameMatches），matched（权重降序+matchedTerms）/gaps/hitRatio（命中权重占比），positionId 缺省用简历绑定岗位、两者皆空 40001、digest 缺失按空技能（ratio=0 通用策略）；`FocusSkillsVO`；PersonalizedInterviewIT 断言命中 5 项含 java_basics/spring/mysql/redis_mq、缺口 project_design/communication、换岗位（前端）仅 vue3、零命中 ratio=0/gaps=7、无岗位 40001、报告含"简历中自述掌握…"条目、追问引用项目名 |
| R3-6 | InterviewDetailVO 扩展 + 面试详情新字段 | ✅ | 2026-10-26 | `InterviewDetailVO` +`resumeId`/`resumeFileName`（@JsonInclude(NON_NULL)，普通面试缺席）+`personalized`（恒出现，= resumeId 非空）；`detail()` 按会话 resume_id 反查文件名（简历已删则缺席，历史会话报告不受影响）；R-09 create 响应 data 天然携带增量字段（create 返回 detail）；PersonalizedInterviewIT 断言创建响应 {resumeId, personalized=true} 与详情三新字段、普通面试 personalized=false 且新字段缺席 |

> R3 测试汇总：JDK17 `mvn verify` = **287 用例全绿**（R2 后 263 + R3 新增 24：PersonalizedPaperAssemblerTest 9、MockPersonalizeTest 7、PromptBuilderResumeTest 3、PersonalizedInterviewIT 5），JaCoCo 行覆盖 **90.36%**（≥60% 门禁通过；新增分支较多的 Service 编排代码摊薄 0.67pp，仍高于 R1 的 89.94%）；既有 IT 零回归（4 个测试桩 Provider 补 personalizeQuestions 委托）；api.http 增 R-08/R-08b/R-09/R-09b/R-10/R-10b。
> R3 边界说明：qwen 模式 start 批量改写 1 次调用受 ai.timeout 约束（协议 §4.1 已注明变慢为已接受权衡，异步化列为后续可选）；改写降级链 = Provider 内部 重试→Mock 模板→（Mock 也异常时）Service 整场原题干（总方案 §4.4 口径，开发计划 §6.6 的"抛出→start 降级"由 Service 侧复核与 try/catch 兜底覆盖，IT 以抛错桩验证）；R4 收口项（qwen 冒烟脚本、README/演示脚本、样例简历集 qa/samples）不在本期。

### R4 测试与收口 ✅（2026-10-26 完成，简历计划 §9-R4）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录/备注 |
|---|---|---|---|---|
| R4-1 | 全量 `mvn verify` + 覆盖率复核 | ✅ | 2026-10-26 | JDK17 `mvn -B verify` **BUILD SUCCESS：287 用例 0 失败**（58 测试类 / 30 IT 类）；JaCoCo check（BUNDLE 行 ≥60%）通过，实测行覆盖 **90.36%**（LINE missed=486/covered=4553，与 R3 持平无回退；INSTRUCTION 91.40%）；报告 `backend/target/site/jacoco/` |
| R4-2 | qwen 真实 Provider 冒烟脚本 | ✅ | 2026-10-26 | `qa/verify_resume_feature.sh` **PASS**（D5 协议级口径，同 verify_real_provider_auth 模式）：本地 OpenAI 兼容 stub（精确 Bearer + 按 Prompt 类型五路应答：analyzeResume 六维/personalize 从 Prompt 解析 questionId 一一对应/评分/报告/追问）→ 独立库 `ai_interview_resume_stub` + Redis db6 + 18083 起后端（AI_PROVIDER=qwen 指向 stub）→ **18 项断言全过**：R-01 受理→ANALYZED、R-04 契约（六维 0~100/总分 83/建议 3~8 条风险降序——注意 Calculator 按维度分重算 riskLevel，stub 送 MEDIUM/experience=72 被重算为 LOW，契约行为正确）、provider=qwen（非降级）、摘要 stub 标记、**PII 明文零残留**、digest 14 技能、R-08 matched=5/gaps=2/hitRatio=0.75、R-09 personalized=true、R-10 首题真实改写标记 + questionId=22 保留、5 轮收卷 FINISHED、报告 stub 标记 + 「简历中的 Spring Boot 经受住了追问验证（相关题目平均 87 分）」对比条目；stub 侧 **43 次调用 Authorization 全部精确 Bearer**；独立库/进程验后清理。真实千问 key 端到端取证按 D5 另行人工执行（换 AI_API_URL/KEY 即可复用本脚本） |
| R4-3 | 文档收口（backend/README、根 README、进度记录、api.http） | ✅ | 2026-10-26 | backend/README：功能主线加简历、11 张表 V1~V9、§3.1 简历最小链路演示、测试 287/58 类/覆盖 90.4%、配置表 +`APP_RESUME_*`/`APP_CIPHER_KEY` + 用户级路由说明、结构 +resume/aiconfig、**51 REST** 接口概览（+简历 8 +ai-config 4）+ 业务码 10006~10011、FAQ +3 行、相关文档 +简历三件套；根 README：简介/闭环/核心能力 +简历与 V9、技术栈 11 表 +POI/PDFBox、仓库结构 +resume/aiconfig/V1~V9/108 组 api.http、进度表 +R1~R4/V9 行、已交付 51 REST/287/90.36%、快速开始 +简历 curl、后续工作更新；进度记录：本表 + 概览/里程碑/产物 #30/决策 D69/更新历史；api.http：R-01~R-10/AC-01~04 与实现一致性复核（46 唯一路径全部命中实际路由，含故意构造的协议错误用例） |
| R4-4 | 演示脚本增补（简历环节） | ✅ | 2026-10-26 | `答辩演示脚本.md` 头部声明增量环节 + **第 16 步**（API 主路径，前端页面另行排期）：16.1 上传→异步六维分析（R-01/R-04 契约与讲解词）、16.2 PII 脱敏证明（明文手机号/邮箱残留断言两行 False）、16.3 focus-skills 预览→带 resumeId 创建→start 首题改写题干（questionId 保留断言）→个性化四环节讲解词、16.4 finish→报告「简历中的 XX 经受住了追问验证」对比条目；样例简历 `qa/samples/resume_demo.md` 随仓库自带；故障预案 +2 行（上传 40001 白名单/魔数、analysis 10006~10008 状态码）；截图索引注明第 16 步佐证材料。**mock 模式全程离线可完整演示两新功能**（上传解析→分析→个性化面试→报告全链路规则实现） |

> R4 测试汇总：简历计划全部任务（R1-1~R4-4）✅；`mvn verify` 287/287 全绿 + JaCoCo 90.36% 门禁通过；真实 Provider 冒烟 18 断言 + 43 鉴权断言 PASS；四处文档与实现一致。**简历分析与个性化面试后端（R1~R4）至此全部交付**；前端页面按《简历分析与个性化面试_接口协议》另行排期。
> **2026-11-05 状态更新**：简历前端 RF1~RF5 已全部交付（产物 #31~#35），正式 E2E/契约/四档视觉/文档收口完成；上文"前端页面另行排期"仅指 R4 收口当时的状态。
> R4 边界说明：样例简历集维持 `qa/samples/{resume_demo.md,resume_short.txt}` 两份（IT fixture 由 ResumeFixtures 内存生成 PDF/DOCX，人工检查场景以 demo 简历覆盖优秀档 + short 覆盖解析失败档，未再扩充优秀 docx/普通 pdf/扫描件实体文件——计划 §8.3 的五份样例本意为 IT fixture 与人工检查服务，IT 已内存生成全覆盖，人工检查以 demo/short + 冒烟脚本断言覆盖）。

### F1~F6 前端阶段（F1~F6 ✅ 全部完成）

> 任务编号、产出物、完成标准（DoD）见 [前端开发计划 §11](AI模拟面试与能力提升平台_开发计划.md)。F1~F6 已按任务粒度回填，详见下方任务表与《F1-验收记录》~《F6-验收记录》。

| 里程碑 | 任务数 | 状态 | 开工条件 | 备注 |
|---|---|---|---|---|
| F1 工程基座 + 认证 | 8（F1-1~F1-8） | ✅ 已完成（2026-10-17） | 本文交付即可开工 | 脚手架/规范/API/类型/守卫/登录注册 |
| F2 面试主流程（文字） | 8（F2-1~F2-8） | ✅ 已完成（2026-10-17） | F1 完成 | 首页/岗位/设置/房间/WS/倒计时/finish |
| F3 报告 + 历史 | 6（F3-1~F3-6） | ✅ 已完成（2026-10-17） | F2 完成 | 报告轮询/雷达/证据/历史 |
| F4 语音 + 成长 + 推荐 + 个人中心 | 7（F4-1~F4-7） | ✅ 已完成（2026-10-18） | F2、F3 完成 | 录音/ASR/回放/成长/推荐/资料 |
| F5 管理端 | 8（F5-1~F5-8） | ✅ 已完成（2026-10-18） | F1 完成；F3 可并行 | 看板/题库/岗位/权重/知识库/资源/用户 |
| F6 质量 + 部署 + 验收 | 6（F6-1~F6-6） | ✅ 已完成（2026-10-18） | F1~F5 完成 | 单测/E2E/契约/产物卷修复/文档/验收 |

> **前置阻塞已解除**：F6-4 已用真实 Vue 产物替换占位页并验证 `frontend-dist` 卷（P9 关闭）；F6-5 修正答辩脚本 `scoreWeights`（P10 关闭）；F6-6 清理测试残留（P11 关闭）。F1~F6 全部完成。

#### F1 任务明细（2026-10-17 ✅）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录 |
|---|---|---|---|---|
| F1-1 | Vite+Vue3+TS 脚手架、依赖、别名、env、.gitignore | ✅ | 2026-10-17 | Node 22.23.3；Vite 5 固定 5173 + `strictPort`；`@` 别名；`.env.development/.production/.example`；`npm run dev` 200、`vite build` 成功 |
| F1-2 | ESLint/Prettier/vue-tsc/Vitest 配置与 scripts | ✅ | 2026-10-17 | `lint` 0/0、`type-check` 0 error、`test:unit` 7 文件 34 用例全绿、`test:coverage` 通过；scripts 对齐计划 §3.7 |
| F1-3 | 设计令牌、液态玻璃视觉基座、Element Plus 覆盖、Auth/Student/Admin 布局、403/404 | ✅ | 2026-10-17 | `tokens.css`/`element-overrides.scss`/`global.scss`/`print.scss` + `AppBackdrop`/`GlassPanel`；玻璃层覆盖认证/Shell/错误页/公共组件/Element 浮层；`@supports`/reduced-transparency/打印白底降级；403/404 可达；4 档视口（1440/1024/768/390）无横向滚动 |
| F1-4 | http.ts + authSession.ts + types + 错误映射 + API 模块骨架 | ✅ | 2026-10-17 | 39 REST 全部函数骨架；BizError/401 单次事件/403 事件/blob 鉴权；8 个类型文件；单测覆盖拦截器 7 用例（HTTP 200+code、401 并发去重、网络错误、blob JSON） |
| F1-5 | auth store、路由表、守卫、启动 restore、按角色跳转 | ✅ | 2026-10-17 | 21 个视图路由（学生 12 + 管理 7 + 403/404）+ 3 个重定向（`/`、`/admin`、`/admin/evaluation`）；刷新保持登录；过期清 token；学生/管理员跳转、管理员回管理端、profile 例外；跨标签页 storage 同步 |
| F1-6 | 登录/注册页 + 表单校验 + 错误码处理 | ✅ | 2026-10-17 | demo01→`/home`、admin→`/admin/dashboard`；10002 就地提示、10003 弹窗+提示、42901 60s 倒计时、10001 用户名定位、密码不一致前端拦截；注册→登录预填 |
| F1-7 | 全局错误处理、离线条、traceId、路由懒加载兜底 | ✅ | 2026-10-17 | `AppErrorBoundary` + `app.config.errorHandler` + `unhandledrejection`；离线/在线事件条；`TraceIdText` 复制；`router.onError` 识别 chunk 失效并提示刷新 |
| F1-8 | API 联调冒烟（Vite 代理） | ✅ | 2026-10-17 | 5173 `/api/positions` 返回 40101、登录 code=0、`/api/users/me` code=0（Bearer 透传）；`/ws/interviews/21?token=…` open（101）；UI 冒烟 16 项通过、0 pageerror |

> F1 验收细节、截图与复现命令见 [`frontend/docs/F1-验收记录.md`](../ai-interview/frontend/docs/F1-验收记录.md)。

#### F2 任务明细（2026-10-17 ✅）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录 |
|---|---|---|---|---|
| F2-1 | 首页仪表盘 | ✅ | 2026-10-17 | 欢迎区 + 4 快捷入口 + 最近面试 + 岗位入口 + 推荐预览；`Promise.allSettled` 分区降级；最近面试按状态给继续/报告/重开按钮；截图 01 |
| F2-2 | 岗位列表/详情 | ✅ | 2026-10-17 | `/positions` 2 个启用岗位；`/positions/1` 7 技能权重条、要求等级、权重和 100%、评分口径；`/positions/999` 40401 空态；CTA 到设置；截图 02/03 |
| F2-3 | 面试设置 + 能力检测 | ✅ | 2026-10-17 | TEXT/AUDIO 卡片；`useInterviewCapabilities` 检测 MediaRecorder/getUserMedia/Web Speech/webm MIME；难度 1~5；轮次 clamp 5~8（默认 6）；时长 15/30/45/60；防重复提交；E2E #2 |
| F2-4 | 房间骨架 + 数据加载 + 轮次算法 | ✅ | 2026-10-17 | `stores/interview` 唯一事实源；`utils/round.ts` 可作答算法（0-based/追问不推进/AI>USER/最后一条 AI）；CREATED 自动 start；WAITING/PROCESSING/TERMINAL 渲染；刷新恢复；E2E #2 |
| F2-5 | WS 客户端 + 重连 + 对账 | ✅ | 2026-10-17 | 原生 WS；1/2/4/8/15s × 8；4401 不重连；非法 JSON/未知 type 容错；事件后统一 refresh；断线 2s 轮询；E2E #4/#5 |
| F2-6 | 文字作答 + 乐观气泡 + 轮询 | ✅ | 2026-10-17 | Ctrl/Cmd+Enter + IME 保护；负 id 乐观气泡；服务端 ID/内容对账；失败保留文本不重发；10005/40002 自动刷新；草稿按轮次恢复；单测 + E2E #2 |
| F2-7 | 倒计时、状态徽标、finish/abort | ✅ | 2026-10-17 | TimerBadge（≤60s 警示）、WsStatusBadge（重连按钮）、RoundProgress（追问 n/3）、StatusTag；FinishConfirmDialog 展示已答题数/轮次/剩余；FINISHED/TIMEOUT/ABORTED 终态；截图 07~11 |
| F2-8 | 房间边界与 E2E 冒烟 | ✅ | 2026-10-17 | 刷新（E2E #2/#3）、WS 断线（E2E #5）、双击（store 单测只调 1 次 API）、他端结束（E2E #4）、超时（手工 session 6 + 后端 IT）、40401（手工）、首页接口降级（E2E #6）；Playwright **6/6** 全绿；4 档视口无横向滚动 |

> F2 验收细节、截图与复现命令见 [`frontend/docs/F2-验收记录.md`](../ai-interview/frontend/docs/F2-验收记录.md)。

#### F3 任务明细（2026-10-17 ✅）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录 |
|---|---|---|---|---|
| F3-1 | 报告页壳 + 轮询/重试 | ✅ | 2026-10-17 | `stores/report` 缓存 + 10004 轮询（1s→2s→3s，60s）+ `POST finish` 幂等重试 + 40401/ABORTED/未结束空态 + WS REPORT_READY；单测 10 条、E2E #2/#3（10004 自动恢复、clock 快进 60s 后重试成功） |
| F3-2 | 总分环、雷达、维度条 | ✅ | 2026-10-17 | SVG 总分环（64.46/62.90）；ECharts 雷达按需注册（Radar/Tooltip/Legend/Canvas），TEXT 5 轴/AUDIO 6 轴，ResizeObserver；维度条固定顺序 + 色带；单测 10 条（ScoreRing 3/DimensionBars 4/Radar 3）+ 截图 01/04 |
| F3-3 | 逐题证据折叠 | ✅ | 2026-10-17 | 按 roundNo 升序、默认展开首题、可多开/折叠；得分点/失分点/证据句/理由；空数组降级；AUDIO 按 roundNo 对齐 audioPath 回放（单实例 blob，失败中文降级）；单测 5 条 + 截图 03/04b/04c |
| F3-4 | 亮点/不足/建议 + 资源预览 | ✅ | 2026-10-17 | 三栏独立空态；推荐 Top2 + 首条资源，失败不阻塞报告；CTA 重练/成长/推荐/打印；截图 02/01 |
| F3-5 | 历史列表 | ✅ | 2026-10-17 | `usePagination` 防竞态/越界回退；10/20/50；当前页状态筛选（全部/进行中/已完成/已中止）+ 标注；`page/size/status` URL 同步；FINISHED/TIMEOUT→报告、进行中→继续、ABORTED→重开；单测 9 条（usePagination 6/PaginationBar 3）+ E2E #4 + 截图 07~10/12 |
| F3-6 | 报告/历史 E2E | ✅ | 2026-10-17 | `e2e/report.spec.ts` 4 条：完整报告、10004 恢复、60s 重试、历史分页/筛选/URL；全套 F2 6 + F3 4 = **10/10**；helpers 扩展独立学生注册/登录/鉴权注入/状态轮询 |

#### F4 任务明细（2026-10-18 ✅）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录 |
|---|---|---|---|---|
| F4-1 | 录音能力检测与 MediaRecorder | ✅ | 2026-10-18 | `useAudioRecorder`（能力/权限检测、`audio/webm;codecs=opus` 回退、200ms 计时、600s/10MB 上限、重复 start 防护、停止/重录/卸载释放 MediaStream）+ `AudioRecorder`（录音/停止/计时/本地预览/重录/错误）；单测 7 条（权限拒绝/超大自动停止/超时自动停止/reset 释放 track） |
| F4-2 | Web Speech 转写 + 降级 | ✅ | 2026-10-18 | `useSpeechRecognition`（final 累加/interim 独立、resultIndex 增量、错误映射、onend 重启上限 3、权限拒绝不重启、network 直接引导手工转写）+ `TranscriptPanel`（实时字幕/可编辑/手工降级/字数）；单测 8 条 + 组件 4 条 |
| F4-3 | 音频提交 + 回放 | ✅ | 2026-10-18 | `AudioAnswerPanel` 单录音实例 + 提交前 1~5000 字/1~600000ms/≤10MB 校验；`stores/interview.submitAudio` multipart + 乐观气泡 + TRANSCRIPT 对账；房间 AUDIO 消息回放（blob 带 JWT、单实例、错误降级）；E2E 录音→转写→提交→服务端消息落库→回放请求 200 |
| F4-4 | 成长曲线 | ✅ | 2026-10-18 | `GrowthView` + `GrowthLineChart`：time 轴多技能折线、岗位切换写 URL、技能卡 current/delta/记录点、空态/错误/traceId、`useEchart` dispose；E2E 有数据/切岗位空态/切回全部通过 |
| F4-5 | 学习推荐 | ✅ | 2026-10-18 | `RecommendationView`：Top3 优先级降序、短板理由、资源/练习、错题 `<details>`、下场建议；外链仅 http(s)+`noopener noreferrer`，无 URL 降级纯文本；"开始下一场"解析建议难度并回填设置页；E2E 外链属性/CTA 通过 |
| F4-6 | 个人中心 | ✅ | 2026-10-18 | `ProfileView`：账号卡（用户名/姓名/专业/角色/状态/ID，无密码）、资料回显与保存（`auth.applyUser` 同步持久化）、未变更/超长禁用、退出二次确认；E2E 保存回显、页面无 password/散列、退出清 localStorage |
| F4-7 | 语音/离线 E2E | ✅ | 2026-10-18 | `e2e/audio-flow.spec.ts` 5 条：语音闭环+voice 报告+回放、ASR network 手工转写、成长/岗位切换、推荐、个人中心；全套 **15/15**（37.0s）；截图脚本 `scripts/f4-screenshots.mjs` 输出 9 张截图、0 pageerror、1440/390 无横向滚动 |

> F4 验收细节、口径偏差与截图见 [`frontend/docs/F4-验收记录.md`](../ai-interview/frontend/docs/F4-验收记录.md)。

#### F5 任务明细（2026-10-18 ✅）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录 |
|---|---|---|---|---|
| F5-1 | 管理外壳、菜单、路由守卫、权限 | ✅ | 2026-10-18 | `AdminLayout` 7 页菜单（看板/岗位/评分权重/题库/知识库/资源/用户）；`AppShell` 新增 `activeMenu` 支持 `/admin/positions?tab=weights` 高亮；学生访问 `/admin/*` 守卫跳 `/403`（E2E 验证）；刷新通过 `auth.restore` 保持；`/admin/evaluation` 重定向到 `?tab=weights`；<768 顶部提示建议桌面端 |
| F5-2 | 看板 | ✅ | 2026-10-18 | `DashboardView` 四卡 + `TrendBarLineChart`（柱=场次/线=均分双轴、`connectNulls:false`、null 均分「—」、移动端旋转标签）；加载骨架/错误重试/刷新；E2E 与 `GET /admin/dashboard` 数字逐项一致并验证刷新请求 |
| F5-3 | 题库 CRUD | ✅ | 2026-10-18 | `QuestionAdminView` 岗位/题型/难度筛选 + 分页 URL 同步；新增/编辑（version）→ 40003 冲突拉取最新版本并展示最新题干/版本，支持覆盖或放弃；逻辑删 DISABLED 行保留；`JsonArrayEditor` 三数组每行一条、>10 条阻止保存；E2E 全链路通过 |
| F5-4 | 岗位 + 技能权重 + 评分权重 + evaluation 别名 | ✅ | 2026-10-18 | `PositionAdminView` 列表/新增/编辑/查看 + `?tab=weights`；`SkillWeightsEditor` 动态行/实时和/重复编码/至少 1 行；`WeightsView` + `WeightsEditorPanel` 三组 5/5/4 项实时校验、默认值恢复、保存回读；E2E 验证权重和 1.20 时保存禁用、恢复默认保存 0.30、学生可见性、停用后不可见、evaluation 重定向 |
| F5-5 | 学习资源 CRUD | ✅ | 2026-10-18 | `ResourceAdminView` 岗位/技能/类型筛选 + 分页 URL 同步；技能下拉随岗位能力模型联动；新增/编辑全量提交；DELETE=下架 enabled=0，已下架可编辑重新启用；外部链接仅 http(s)；E2E 新增/编辑/下架通过 |
| F5-6 | 用户管理 | ✅ | 2026-10-18 | `UserAdminView` 用户名/真实姓名搜索 + 分页 URL 同步；启用/禁用二次确认并即时更新行；当前登录账号「当前」标记且开关禁用（后端 40001 兜底）；E2E 临时用户启停 API 状态 0/1 与 admin 自禁用保护通过 |
| F5-7 | 知识库新增/重建 | ✅ | 2026-10-18 | `KnowledgeAdminView` 说明卡（关键词→FULLTEXT Top5→Prompt）+ 能力边界；岗位/标题/内容/keywords/技能多选/difficulty 校验；成功回显片段 ID/岗位/技能/关键词；重建索引二次确认与 `rebuilt:true` 提示；页面明确无列表/编辑/删除接口；E2E 新增+重建通过 |
| F5-8 | 管理端 E2E | ✅ | 2026-10-18 | `e2e/admin.spec.ts` 5 条串行：学生 403+看板、题库 CRUD+40003、岗位权重、资源+用户、知识库；`global-setup` 单次登录 admin 写 storageState/token；全套 **20/20**（52.2s），F5 单文件 5/5（23.3s） |

> F5 验收细节、口径偏差与截图见 [`frontend/docs/F5-验收记录.md`](../ai-interview/frontend/docs/F5-验收记录.md)。

#### F6 任务明细（2026-10-18 ✅）

| 任务 | 内容 | 状态 | 完成日期 | 验证记录 |
|---|---|---|---|---|
| F6-1 | 单测/组件覆盖率达标 | ✅ | 2026-10-18 | 新增 `src/api/__tests__/modules.spec.ts` 17 用例覆盖 39 API 函数（URL/method/data/params/timeout/FormData/Blob/cleanParams）；`vite.config.ts` 固化 70/60 阈值；单测 **231/231**（41 文件）、行 **90.09%**、分支 **82.85%**、函数 **89.90%**；`test:coverage` 通过 |
| F6-2 | E2E 全量套件 | ✅ | 2026-10-18 | 新增 `e2e/auth.spec.ts`（E2E-01 错误密码/学生登录/登出/管理员跳转）；全套 **21/21**（F1 1 + F2 6 + F3 4 + F4 5 + F5 5），首轮 49.2s、`verify` 复跑 42.7s；15 个用例断言 pageerror 为空；测试环境放宽登录限流（R-F7） |
| F6-3 | 契约检查脚本 | ✅ | 2026-10-18 | `scripts/contract-check.mjs`（Node 22 fetch，零依赖）覆盖 **39/39 REST + 7/7 错误码**；输出 `artifacts/contract-check.json`；覆盖注册/登录/登出、岗位、面试 10、成长 3、管理端 18 与 10002/40101/40301/40001/10005/40401/10004 |
| F6-4 | Docker 产物卷修复 + gzip | ✅ | 2026-10-18 | Dockerfile 改 node:20 多阶段 + alpine 初始化容器 + `chmod`；compose 卷 `frontend-dist:/usr/share/nginx/html` + build arg NPM_REGISTRY；nginx gzip/index no-cache/assets 长缓存；80 页面含产品名、JS/CSS 200 + gzip、SPA fallback、favicon 200、/api code=0、/ws 101；frontend `Exited (0)`、nginx Up；离线叠加栈页面/API 正常且 backend 外网不通；修复首页 404（root 继承）与 favicon 403（0600 权限） |
| F6-5 | 文档/答辩/截图 | ✅ | 2026-10-18 | `frontend/README.md`（30 分钟上手/门禁/E2E 限流/契约/部署/FAQ/已知限制）；根 README 更新到前端 6/6；答辩脚本 15 步改 UI 主路径 + API 兜底，P10 权重 payload 修正为完整 `scoreWeights` 三组；`docs/screenshots/f6/` 15 张 + 15 步索引 |
| F6-6 | 验收自检与数据清理 | ✅ | 2026-10-18 | `qa/cleanup_e2e_data.sh` 清理 E2E/契约/历史冒烟数据与 Redis `rec:*`/限流键；清理后 `GET /positions` 仅 2 个种子岗位、启用 2、demo01 历史 7 场、总场次 30；§12.1 26 条逐项 ✅（F6 记录 §7.3）；残留：真实麦克风手工复验（P19）、ECharts moderate 审计项（无修复） |

> F6 验收细节、部署验证命令与 §12 对照见 [`frontend/docs/F6-验收记录.md`](../ai-interview/frontend/docs/F6-验收记录.md)。

### 向量 RAG 改造阶段一（P1-01~P1-06，2026-11-30，代码完成但环境待验证）

> 任务编号对应《开发计划/向量RAG改造/阶段一_基础设施与存量索引.md》§3；逐项复选与完整交接见该文件 §7。

| 任务 | 内容 | 状态 | 完成日期 | 验证方式与结果 |
|---|---|---|---|---|
| P1-01 | 配置和基础设施 | ✅ | 2026-11-30 | `RagProperties` 分模式校验（嵌套 `@Valid` 级联，拒绝原因落到字段，`RagPropertiesTest` 8）；独立 `ragEmbeddingWebClient` / `ragQdrantWebClient`；Qdrant v1.20.2 固定版本 + `qdrant-data` 卷；dev 仅绑定 `127.0.0.1:6333`、主栈仅内网且 backend 不依赖；离线叠加强制 fulltext / worker=false / mock；三条 Compose `config --quiet` 通过；全文模式在 Qdrant 容器停止、Embedding 为空时 10.09s 启动、health UP、探针 0 连接 |
| P1-02 | 数据迁移与兼容性 | ✅ | 2026-11-30 | V10 迁移；`KnowledgeVectorMigrationIT` 3（独立临时库，用后 DROP）：空库 V1→V10、存量 V9→V10（44 行原有列逐值不变、12 组召回矩阵一致、V1~V9 checksum 未变）、互斥键唯一约束；dev 库迁移后核对 44 行原文 / 命中与排序 / checksum 不变（`KnowledgeSearchIT`、`KnowledgeSearchRecallIT` 在 V10 后通过）；MATCH 数值分数在 DDL 后变化属 InnoDB 既有行为（D83） |
| P1-03 | Embedding 客户端 | 🔧 代码完成但环境待验证 | 2026-11-30 | OpenAI 兼容完整端点、Bearer、`model/input/dimensions`、按 `data[].index` 还原、批次 / 维度 / 有限数值 / 非零校验、可分类异常、不含 Key 的 fingerprint、不重试（`EmbeddingProviderTest` 16，本地 stub）；在线 / 后台不同超时并取剩余预算较小值；**真实接口未实测、真实查询 / 文档向量未生成（缺 Key，P26）** |
| P1-04 | 规范化与切分 | ✅ | 2026-11-30 | 规范 source hash（长度前缀序列化，保留内部空白，只统一 BOM 与换行；Python 独立实现复算一致）；≤800 code point 整段，长文目标 700 / 上限 800 / 重叠 80，段落 > 句边界 > 硬切，按 code point 推进不切断代理对；doc-v1 / query-v1 模板；UUID v5 稳定 point ID（`KnowledgeSegmenterTest` 19） |
| P1-05 | Qdrant 适配 | ✅ | 2026-11-30 | collection + 5 个 payload 索引；分批 upsert `wait=true` 且必须 completed；只删更低版本 / 同版本异 hash；Query API 固定岗位 / ENABLED / fingerprint 过滤；count / 分页 scroll / 配置检查 / alias-inspect / 原子切换；不兼容拒绝不重建。真实 Qdrant `QdrantVectorStoreIT` 10（含容器重启持久化）+ `QdrantVectorStoreTest` 19（内存 fake） |
| P1-06 | 批量索引和命令入口 | 🔧 代码完成但环境待验证 | 2026-11-30 | `qa/rag_index.sh build/verify/alias-inspect`：独立 Spring 上下文、显式物理 collection、游标扫描全部 ENABLED、BOOTSTRAP job / task、`--resume-job-id`、写入后复核来源版本、稳定 ID 不增量、逐来源对账、熔断与全局故障中止、退出码。`KnowledgeBatchIndexFlowIT` 7（默认，内存 fake）+ `KnowledgeBatchIndexIT` 3（真实 Qdrant）+ `RagIndexCliTest` 5；测试库端到端演练失败 → 恢复 → 对账通过（stub 报告 `qa/rag/stub-*.json`）；**实际库 44 来源 / 预期 44 段的真实构建未做（缺 Key，P26）** |

---


### 向量 RAG 改造阶段二（2026-12-01，代码完成但环境待验证）

| 任务 | 实际交付与验证 | 状态 |
|---|---|---|
| P2-01 | 提取全文严格→宽松两级检索，旧 search/searchForAnswer 始终全文；默认模式无向量调用；回答提词/词典刷新保留 | ✅ 实现与回归通过 |
| P2-02 | query-v2 固定模板，实际展示主问题/当前已发追问/有效回答或 ASR，600/300/800 code point；空答/不会/答偏/未来题隔离有测试 | ✅ 实现与协议测试通过 |
| P2-03 | alias/维度/Cosine/成功构建 profile 校验；岗位/ENABLED/fingerprint 强过滤；批量 MySQL 回查、版本/hash/原文重算/稳定 point ID/段正文校验；按来源 TopK、同分技能增强 | ✅ 真实 Qdrant + Stub 协议通过；真实语义待验证 |
| P2-04 | 2500/1800ms 共享 deadline；外部不重试；MySQL MAX_EXECUTION_TIME 毫秒 hint + JDBC networkTimeout；Hikari 等待 500ms；错误分类、有界降级与空知识继续面试 | ✅ HTTP 取消、SQL 3024、驱动超时、连接池恢复实测通过 |
| P2-05 | 稳定来源标记、总 3000/每源 900 code point、保留代码空白与去重；Prompt 资料边界、候选人证据规则和原 JSON 输出结构 | ✅ 单元/契约测试通过 |
| P2-06 | traceId/session/round/岗位/类型/候选/合格/耗时/fingerprint 前缀/原因；MDC 传播，取消完整 Prompt 与远端错误体日志 | ✅ 实现与日志隐私测试通过 |

详情与可复现命令见 `开发计划/向量RAG改造/阶段二_面试检索接入与降级.md` §6。阶段三未开始，真实 Embedding 缺 Key 不切换生产默认。


## 4. 变更与决策记录

| 日期 | 类型 | 内容 | 影响范围 |
|---|---|---|---|
| 2026-10-13 | 决策 | 交付边界=仅后端 `ai-interview/backend`，前端不在后端计划范围（**后端阶段边界**；前端已由 2026-10-17 的 D31 另行立项，见前端开发计划） | 计划 §1.3 |
| 2026-10-13 | 决策 | MySQL 8 + Redis 7 由 Docker Compose 提供（本机 colima）；不上本机安装 | 计划 §2.2 |
| 2026-10-13 | 决策 | AI 双实现，默认 `ai.provider=mock` 离线可演示；环境变量切真实千问 | 计划 §6.8 |
| 2026-10-13 | 决策 | 管理员操作日志走 SLF4J 应用日志（audit.log），不建第 10 张表，严守 9 张表约束 | 计划 §7 |
| 2026-10-13 | 决策 | 业务失败统一 HTTP 200 + code 区分错误，仅协议级错误用 HTTP 状态码（需与前端联调前确认） | 计划 附录 A |
| 2026-10-13 | 偏差 | **D6：开发期 Redis 宿主机端口固定 6380**（compose 映射 6380:6379，application-dev.yml 同步）。原因：本机 6379 已被其他项目的 `interview-redis` 容器占用，不改他人环境 | 计划 §2.2 / 附录 B |
| 2026-10-13 | 偏差 | **D7：镜像经 daocloud 加速源拉取后重打标签**（`docker.m.daocloud.io/library/mysql:8.0` → `mysql:8.0`）。原因：Docker Hub 直连超时；compose 文件保持计划原文不动 | 计划 §2.2 |
| 2026-10-13 | 偏差 | **D8：JDK 17 以 Adoptium tarball 装至 `~/tools/jdk-17.0.20.1+1`**（brew cask 需交互式 sudo，不可行）。运行统一 `JAVA_HOME=~/tools/jdk-17.0.20.1+1/Contents/Home`，编译仍用 release=17 | 计划 §2.1 |
| 2026-10-13 | 偏差 | **D9：集成测试复用 dev 容器**（MySQL 独立测试库 `ai_interview_test` + `createDatabaseIfNotExist=true`，Redis 6380），不用 Testcontainers。原因：Testcontainers 需额外配置 colima socket，且 colima 2C/2G 起双 MySQL 有 OOM 风险（计划 §11 R2）；测试有效性等价（仍是真实 MySQL 8） | 计划 §8.2 |
| 2026-10-13 | 偏差 | **D10：M1 验证口径调整**——计划 1.4 的"附录 C 用例 1~5"中用例 4（创建面试）/5（start）依赖 M2 才开发的 interview 模块，M1 以等价安全用例补验（登出 401/篡改 token 401/403/限流/禁用账号），用例 4~5 留待 M2 完成时验证 | 计划 §9-1.4 |
| 2026-10-13 | 决策 | 登录限流阈值做成配置 `app.security.login-rate-limit-per-minute`（默认 5），集成测试放宽为 1000 防用例互相干扰 | 计划 §7 补充 |
| 2026-10-13 | 决策 | 种子账号：admin/Admin@123456（管理员）、demo01/123456（演示学生），BCrypt 散列生成后本地验证通过写入 V2；Maven surefire 增配 `**/*IT.java` 使集成测试随 `mvn test` 执行 | 计划 §3.4 / §8.2 |
| 2026-10-13 | 决策 | **D11：文字回答异步契约**——POST messages/text 受理即返 `{accepted:true,roundNo}`，AI 追问/下一题经 WS 推送 + messages 接口获取（计划 §5.3#11 允许的异步形态）；前端契约自 M2 固定，M4 接真实 Provider 不再变更 | 计划 §5.3-11 / §4.4 |
| 2026-10-13 | 决策 | **D12：主问题序列在 start 事务内一次性写入 interview_message**（round_no 0..N-1，此后不重新组卷防漂移）；学生/ADMIN 视角按 `round_no > current_round` 隐藏未问到的主问题防偷题，followupIndex 由消息序推导不落库 | 计划 §6.3 |
| 2026-10-13 | 决策 | **D13：durationMinutes 不落库**（严守 9 表约束），start 时注册内存定时器；重启按 `started_at+最大时长60min` 上界恢复（超界直接收卷）；到期转 TIMEOUT 后报告生成于 M3 接入 | 计划 §5.3-9 / §6.1 |
| 2026-10-13 | 决策 | **D14：ai.provider 非 mock 时（qwen）显式 WARN 并回退 MockAiProvider**，真实 OpenAiCompatibleProvider 排期 M4-4.6；M2 交付 Mock + PromptBuilder + AiResponseParser（三级容错的第一级防线） | 计划 §6.8 / §9-M4 |
| 2026-10-13 | 决策 | **D15：追问规则 R5/R6（连续两轮低/高分调难度）M2 运行期休眠**——评分输入（lastTwoScores/coveredRatio/missingPoints）排期 M3 evaluateTurn；引擎与单测已按方案 §6.5 七条规则完整交付 | 计划 §6.4 |
| 2026-10-14 | 决策 | **D16：finish 异步契约**——返回 `{accepted:true, status, reportId}`，偏离计划 §5.3#13 的同步 `{reportId}`。理由：报告生成 @Async 防阻塞（计划 §4.4/R12），reportId 经 WS REPORT_READY / finish 幂等调用 / GET report 获取；FINISHED/TIMEOUT 且报告缺失时再调 finish 即重试入口（M3-3.5） | 计划 §5.3-13 |
| 2026-10-14 | 决策 | **D17：逐题评分结果不落库**（严守 9 表约束）——进程内 TurnEvaluationStore 按 (session, round) 暂存累积评分快照（供应变得分），报告读取时缺漏轮次用 Mock 引擎确定性重算；真实 Provider 的 Redis 报告缓存排期 M4。AiReport.summary 与 reportText 合并存 report_text 列（无独立列），读取按首个空行拆分 | 计划 §6.6 / §3.1 |
| 2026-10-14 | 偏差 | **D18：history 返回 `Page<HistoryItemVO>`**（records+total，与管理端题库列表分页契约一致），计划 §5.4#20 写的是裸数组；未 start（CREATED）的会话不入历史（started_at 非空才计入） | 计划 §5.4-20 |
| 2026-10-14 | 说明 | **D15 于 M3 落地**：TurnEngine 每答先 evaluateTurn 再喂规则引擎（coveredRatio/missingPoints/lastTwoScores 全接入）。因引擎既定优先级 R1（缺得分点即追问）先于 R5/R6，通用回答下换题恒由追问上限 R7 触发；R5/R6 在题目无得分点数据等边角场景运行期可达，七条规则行为仍由 FollowupRuleEngineTest 全覆盖 | 计划 §6.4 |
| 2026-10-14 | 偏差 | **D19：pauseCount 表单参数接受但不落库**——interview_message 无 pause_count 列且 9 表 DDL 冻结，停顿次数由转写中的省略号/破折号/显式标记推断（正则，先长后短防 `——` 双计）。VoiceMetricsCalculator：语速=字数÷分钟、语气词密度/百字、停顿按每 2 分钟折算；voice=语速×0.5+停顿×0.2+语气词×0.3，语速 <120 或 >320 字/分时封顶 60（语速为一票否决项）；无时长/无转写中性 55 | 计划 §5.3-12 / §6.6 |
| 2026-10-14 | 偏差 | **D20：D14 于 M4 落地**——ai.provider=qwen 真实启用 OpenAiCompatibleProvider（WebClient），缺 AI_API_URL/AI_API_KEY 启动即抛错（配置错误显式暴露，优于静默降级）；运行期三级容错：重试 1 次（1s 退避）→ Mock 降级 → 连续 3 次失败会话锁定 mock。NextQuestionContext/TurnEvaluationContext/ReportContext 增 sessionId 字段支撑会话级熔断；PromptBuilder 补 evaluateTurn/generateReport 两套 Prompt | 计划 §6.8 / §9-M4-4.6 |
| 2026-10-14 | 偏差 | **D21：MessageVO 补 audioPath 字段**（计划 §4.3 MessageVO 未列，音频回答验证/前端展示需要）；计划 §6.9 的"可选回放接口"交付：GET /api/interviews/{id}/messages/{mid}/audio（归属本人/ADMIN，FileSystemResource 流式 + Content-Type 按扩展名） | 计划 §4.3 / §6.9 |
| 2026-10-14 | 说明 | KeywordExtractor 检索/匹配用字符串列名 QueryWrapper（非 lambda），脱离 Spring 容器可运行，纯单测无需起 MyBatis-Plus 上下文；词典为 volatile 快照整体替换（refresh 由管理端新增触发 + 首次使用懒加载） | 计划 §6.5 |
| 2026-10-15 | 决策 | **D22：掌握度口径与幂等**——命中技能 = 已作答轮题目 skill_tags（种子题均单标签，一题一技能）；技能本次得分 = 该技能相关轮"最新一次内容分"的难度加权均分（权重复用 ScoreCalculator.difficultyWeight）；applyForSession 以 source_session_id 存在性幂等（9 表无唯一约束兜底），报告重试/并发生成/重启恢复收卷均不重复折算；掌握度更新在报告事务提交后独立 @Transactional（计划 §4.4 原文口径） | 计划 §3.8 / §6.7 |
| 2026-10-15 | 偏差 | **D23：5.2 交付推荐基础版**——RecommendationService 按 §6.7 优先级公式 (100-掌握度)×技能权重 取 Top3 + learning_resource 匹配（resources=ARTICLE/QUESTION、practices=PRACTICE/PROJECT）+ 下一次面试配置建议；weaknessReasons 初版仅两条简单规则（未考察/低于 requiredLevel），四规则 WeaknessDetector + 错题重练 + Redis 推荐缓存（TTL 10min）随 5.3 交付；未考察技能按掌握度 0 参与优先级（完全未覆盖视为最需补齐）。V6 学习资源种子（每岗 14 条）随 5.2 交付——recommendations 资源匹配的数据依赖 | 计划 §6.6 / §6.7 / §9-M5 |
| 2026-10-15 | 说明 | **D24：growth/recommendations 的 positionId 参数语义**（计划 §5.4 只写 `?positionId=` 可选）——growth：可选过滤，缺省按 skillCode 跨岗位合并（技能序 = 涉及岗位能力模型序，技能名取先出现岗位）；recommendations：显式指定（不存在→40401）> 最近一条能力记录的岗位 > 首个启用岗位（新用户也有默认推荐） | 计划 §5.4 #18/#19 |
| 2026-10-15 | 偏差 | **D25：5.3 推荐契约扩展与规则落点**——RecommendationVO 增 `retryQuestions[{questionId,questionContent,missingPoints}]`（计划 §5.4 #19 未列，§6.7 明确要求错题重练输出）；规则④（communication/voice 维度连续两次<60）产生的理由挂靠能力模型的 `communication` 技能条目（维度短板无可独立输出的载体）；规则③/错题重练数据源 = 最近一场 FINISHED/TIMEOUT 会话的逐题证据，复用 ReportService.evidenceOf（评分快照已清则确定性重算，与报告读取同口径）；无任何规则命中时 weaknessReasons 输出兜底说明（未考察→摸底建议、已达标→相对提升），保证接口契约恒非空；全部候选无短板 → nextInterviewSuggested 切换通用计划文案（不点名重点覆盖、难度+1）。缓存：Redis 键 `rec:{uid}:{positionId}` TTL 10min，报告落库后经 ReportGeneratedEvent（Spring 事件，报告异步线程内同步消费）预生成；推荐缓存与报告解耦（事件失败仅 WARN） | 计划 §5.4 #19 / §6.6 / §6.7 |
| 2026-10-15 | 决策 | **D26：管理端扩展接口语义**（计划 §5.5 #27~31★ 未细化部分）——dashboard：场次=started_at 非空（CREATED 草稿不计）、平均分=全部出分场次总分均值、近 7 日趋势 sessionCount 按 started_at 日期、avgScore 按 finished_at 日期，聚合走 MyBatis-Plus selectMaps 静态列名表达式；岗位 PUT=部分更新（非 null 生效，name 仅新增必填防破坏部分更新语义），岗位不提供删除（被题库/历史引用）；weights PUT=按组合并（提供的组须完整且组内和=1±0.01，未提供的组保留）；资源 DELETE=下架（enabled→0，与推荐匹配口径一致），skillCode 强校验对齐岗位能力模型；用户启停禁止管理员禁用自己（40001 防锁死）；审计切面（admin.controller 包切点）自动覆盖全部新接口 | 计划 §5.5 / §7 |
| 2026-10-15 | 说明 | SecurityIT 落位 `common` 包（横切关注）：M1 期间以分散等价用例补验（D10），M5-5.4 补齐计划 §8.2 的独立 SecurityIT（无 token 401 / 学生 admin 403 / 跨用户 40401），403 覆盖面扩至 M5 全部新增管理端路径；另发现并修复共享测试库残留问题——AdminExtendedIT 中途失败会遗留启用岗位污染 PositionApiIT，已加 @AfterEach 自愈清理（tp% 岗位强制停用） | 计划 §8.2 |
| 2026-10-15 | 决策 | **D27：6.1 覆盖率口径**——JaCoCo 0.8.12 接入 pom（prepare-agent + verify 阶段 report/check），BUNDLE 行覆盖 ≥60% 作为门禁固化；统计范围 = `com.example.interview.**` 业务实现代码，剔除 dto/entity/mapper/config/主类（纯数据与装配类不参与核心质量口径）。实测 89.0%（2943 行覆盖 2619），核心包最低 interview.websocket 69.3%、ai.prompt 72.9%，全部达标 | 计划 §9-M6-6.1 |
| 2026-10-15 | 偏差 | **D28：6.2 抽测执行方式**——"人工作答"由脚本按三档标准构造（好=全 4 得分点+结构化分点+因果衔接；中=前 2 得分点+约 150 字；差=零要点模糊短答），人工评分基准 85/62/35 并逐条复核（覆盖 3/4 的中档复核 68 更贴切，仍按 62 保守记录）；每岗 4 场 × 5 轮 = 20 条（好 8/中 6/差 6），逐题对比报告 `questionEvidence[].contentScore`。抽测脚本发现并修正两处测试侧问题：轮次推进依赖"消息差集"而非新消息（D12 预写主问题，推进无新 AI 消息）、失分词清洗需排除得分点同名词。结果 **40/40 分差 ≤15（100%，达标线 80%）**，记录表见《AI模拟面试与能力提升平台_验收与质量记录.md》 | 计划 §8.3 / §9-M6-6.2 |
| 2026-10-15 | 偏差 | **D29：6.3 部署落地细节**——①frontend 为占位静态页（alpine 拷贝式构建容器，真实 Vue3 前端联调阶段替换为 node:20 构建，计划 §8.3 已界定前端不在后端范围）；②nginx depends_on frontend `service_completed_successfully`（防 nginx 默认页先初始化 frontend-dist 卷）；③backend `mem_limit: 768m`（§11-R2 落地）+ 容器内构建走阿里云 settings；④正式栈与 dev 栈同项目名共用 `mysql-data` 卷（dev 数据延续，**两个 mysql 禁止同时运行**，切换用 `docker compose down` / `up -d`）；⑤nginx /ws/ 增 `proxy_read_timeout 3600s`。验证：`up -d` 一键起五服务，80 端口静态页 200、/api 全链路（登录→岗位→建会话→start→作答→finish→报告 64.46 分→推荐）、/ws 101 升级全通 | 计划 §10 / §9-M6-6.3 |
| 2026-10-15 | 决策 | **D30：6.4 断网模拟方式**——宿主机不真断网（不影响其他项目与会话），以 compose override（docker-compose.offline.yml）把核心服务（mysql/redis/backend/frontend）置于 `internal: true` 网络实现零外网出口，nginx 另挂普通边缘网络仅作 80 端口入口（nginx 仅静态页+反代、自身不发起外部请求）；断网证据 = backend 容器内 `/dev/tcp` 对外网 IP 与域名均不通（实测 Network unreachable / bad address）+ `printenv AI_PROVIDER=mock`。演练经 Nginx 入口走与浏览器演示同路径；qa/m6_offline_drill.sh 一键完成 停 dev 栈→起离线栈→断网证明→全流程演练→收栈恢复 dev 栈（同项目名同卷，切换经 compose recreate，数据无损）。演练答案构造复用 6.2 抽测脚本的三档构造器（import 复用） | 计划 §9-M6-6.4 |
| 2026-10-17 | 决策 | **D31：前端开发计划立项**——按方案 §3.1 固定技术栈（Vue 3.4 + TypeScript + Vite 5 + Element Plus + Pinia + Axios + ECharts + 原生 WebSocket + MediaRecorder + Web Speech）实施；范围为学生端 12 页 + 管理端 7 页 + 工程/测试/部署/答辩，F1~F6 预估 26.5 人日；后端不改接口 | 前端计划 §1/§3/§11 |
| 2026-10-17 | 决策 | **D32：面试交互采用"WS 通知 + REST 对账"模型**——回答/finish 异步受理；WS 事件到达后必须重新拉取 detail+messages，按服务端消息 ID 去重；轮次以 `detail.currentRound` 为唯一依据（不用消息数推断）；报告 10004 视为正常态轮询 + finish 重试 | 前端计划 §2.3/§2.4/§5.7/§7 |
| 2026-10-17 | 决策 | **D33：管理端知识库与评分权重页按现有契约落地**——知识库只做"新增片段 + 重建索引"（后端无列表接口，页面明确说明，不新增后端接口）；方案 §11 的 `/admin/evaluation` 复用 `PUT /admin/positions/{id}/weights`，实现为评分权重页 | 前端计划 §5.15/§5.17/附录 D |
| 2026-10-17 | 决策 | **D34：前端产物部署链路修复与离线构建策略**——frontend 构建容器必须把 `dist` 写入共享 `frontend-dist` 卷（compose 为 frontend 增加该卷），验收以页面内容 + assets 200 为准；离线演练前预构建镜像/预装依赖，断网时不执行 `npm ci`；ASR 离线不可用时以文字模式/手工转写兜底 | 前端计划 §10.3/§10.5/§13 |
| 2026-10-17 | 决策 | **D35：F1 实现口径**——依赖按计划 `^` 范围解析为 Vue 3.5.x / Element Plus 2.14.x / Axios 1.20.x（Axios 响应泛型为条件类型，`request<T>()` 边界收窄）；unplugin-vue-components 生成的 `src/components.d.ts` 入库，保证全新克隆直接 `vue-tsc` 可过；F2~F5 的 17 个页面以统一 `PlaceholderView` 占据最终路由，F2 起逐页替换；原 `index.html` 备份为 `docs/legacy-placeholder-index.html`，Dockerfile 保持不动到 F6-4 | F1-1~F1-8 |
| 2026-10-17 | 决策 | **D36：F1 启动与角色跳转落地**——`main.ts` 在挂载前 await `auth.restore()` + `router.isReady()`，避免无权页面闪现；`GET /me` 网络失败保留 token 并标记“服务暂不可达”，仅 40101/10003 清空；管理员访问学生区回 `/admin/dashboard`（个人中心例外），学生访问管理区跳 `/403`；`/` 同时用 redirect 与守卫按角色纠正 | F1-5 |
| 2026-10-17 | 决策 | **D37：难度自适应口径（修复计划 D1，选 B 方案）**——R5/R6（连续低/高分）明确定义为「**追问难度/提示强度自适应**」：规则引擎产出的 difficultyDelta 只进入追问 Prompt 指令，主问题在 start 组卷时按目标难度一次性锁定、回答期间不漂移（原实现即如此；核实确认 difficultyDelta 从不影响选题）。README 首屏表述已由「难度自适应」改为「追问难度/提示强度自适应；主问题组卷时锁定」。若课程验收明确要求主问题动态换难度，另立 A 方案任务（预组多难度候选），不并入本轮 | FIX-13（Phase 3 文档收尾复核） |
| 2026-10-17 | 决策 | **D38：液态玻璃视觉体系（计划 v1.1）**——纯 CSS 三层结构：`AppBackdrop`（渐变 + 4 光斑 + 网格 + 颗粒）+ `GlassPanel`/`.card`/`.glass-surface`（backdrop-filter + 高光 + 多层阴影）+ Element Plus 浮层玻璃化；认证页品牌区/卡片、Shell 侧栏顶栏、403/404、公共状态组件全部接入；强制 `@supports`、`prefers-reduced-transparency`、`prefers-reduced-motion`、打印白底降级；不新增依赖/外部图片；F2~F5 新页面复用 | 计划 §6.7/§8.3.1/F1-3 |
| 2026-10-17 | 决策 | **D39：F2 房间交互口径**——房间以 `stores/interview` 为唯一事实源，`useInterviewRoom` 统一编排 WS/轮询/倒计时/终态；CREATED 进入房间即自动 start（先连 WS 再 start，start 返回首题兜底）；提交/finish 只当受理，AI 产出以 WS 通知 + REST 对账；FINISHED/TIMEOUT/ABORTED 停留在房间展示结果与报告/历史 CTA，不自动跳转（报告页归 F3，F3 落地后再接 10004 轮询与自动跳转）；AUDIO 会话在 F4 录音 UI 交付前以文字作答兜底并明确提示，不伪造 voice 维度；移动端不自动聚焦输入框，避免把题面顶出屏幕 | F2-4~F2-7 / 计划 §5.7/§7.5/§7.8 |
| 2026-10-17 | 决策 | **D40：F2 测试与数据口径**——单元/组件测试覆盖 round/draft/countdown/WS/capabilities/store 与 6 个关键组件；E2E 用 Playwright + 系统 Chrome，`globalSetup` 只登录一次 demo01 写 storageState（规避 5 次/分钟登录限流），用例内用 API 准备会话；F2 验收产生的 16+ 场测试会话通过 abort + SQL 删除 message/report/ability/session 清理，demo01 历史恢复 7 场；覆盖率阈值（70%）与 API 模块补齐留 F6-1 | F2-8 / 计划 §9.4/§14.2 |
| 2026-10-17 | 决策 | **D41：F3 报告页口径**——报告以 REST 为唯一事实源，`stores/report` 按 sessionId 缓存；10004 正常态轮询（1s→2s→3s，60s 上限，隐藏暂停/恢复立即补一次），60s 后允许 `POST finish` 幂等重试；WS REPORT_READY 仅作加速；TEXT 5 维、AUDIO 6 维，缺失 voice 不补 0；音频回放走受保护 blob + 单实例 Audio；推荐预览失败不阻塞报告；房间终态保持停留（不自动跳转），报告页自处理 10004；登出/切号清空报告缓存 | F3-1~F3-4 / 计划 §5.8/§7.7 |
| 2026-10-17 | 决策 | **D42：F3 历史与 E2E 数据口径**——历史服务端分页 10/20/50，状态筛选为当前页客户端筛选并明确标注；`page/size/status` 与 URL 同步（router.replace），越界页码回退最后一页；E2E 因登录限流 5 次/分/IP 改为串行执行，报告用例共享独立 E2E 用户、历史用例单独用户；测试数据用 `e2e_*` 前缀并在验收后清理，demo01 历史恢复 7 场 | F3-5/F3-6 / 计划 §5.9/§9.4/§9.7 |
| 2026-10-18 | 决策 | **D43：F4 语音链路口径**——`useAudioRecorder` 首次点击才申请麦克风，优先 `audio/webm;codecs=opus`，600s/10MB 上限，停止/重录/卸载均释放 MediaStream；录音状态只由 `AudioRecorder` 内部实例持有，`AudioAnswerPanel` 通过事件接收 blob/时长（修复双实例导致按钮禁用）；Web Speech final 累加/interim 独立，权限/服务错误不重启、network 直接引导手工转写；音频提交与文字共用异步受理 + WS/REST 对账，TRANSCRIPT 按 messageId 回填；房间 AUDIO 消息回放走受保护 blob + 单实例 Audio；不支持录音时引导新建 TEXT 会话，不伪造 voice 维度 | F4-1~F4-3 / 计划 §5.7.5/§7.4 |
| 2026-10-18 | 决策 | **D44：F4 成长/推荐/个人中心口径**——成长曲线用 time 轴（同日多场生成多点、`connectNulls:false`），岗位切换写 `?positionId=` 并回退首个启用岗位；推荐只把 http(s) 渲染为外链（`target=_blank rel=noopener noreferrer`），无 contentUrl 显示站内资源文案；`nextInterviewSuggested` 只解析"难度 1~5"，解析失败仅带岗位；设置页读取 `?difficulty=` 作为建议难度；个人中心保存后 `auth.applyUser` 更新内存 + localStorage，不展示密码/散列 | F4-4~F4-6 / 计划 §5.10~§5.12 |
| 2026-10-18 | 决策 | **D45：F4 测试与清理口径**——E2E 在 Chromium 注入假 MediaStream/MediaRecorder + SpeechRecognition stub（本机 macOS Chrome 即使加 fake-device 参数 `getUserMedia` 仍超时，按计划允许的"伪造麦克风或手工转写"路径）；音频提交后等待服务端 USER 消息落库再 finish，避免乐观气泡导致报告 0 题；截图用临时 `shots_f4_*` 账号 + 独立脚本；验收后删除全部 `e2e_*`/`shots_f4_*` 用户及关联会话（多轮合计，含最终回归），demo01 历史恢复 7 场、2 个种子岗位不变，清理 `rec:*` 缓存 | F4-7 / 计划 §5.7.5/§9.4/§9.7 |
| 2026-10-18 | 决策 | **D46：F5 管理端口径**——管理端 7 页按计划 §5.13~§5.19 落地；菜单“评分权重”指向 `/admin/positions?tab=weights`，`AppShell` 增加 activeMenu 支持 query 高亮，`/admin/evaluation` 重定向该地址；评分权重独立页与岗位 tab 复用 `WeightsEditorPanel`，默认权重与后端 `ScoreCalculator`/V2 种子一致，未配置时提示并允许保存写入；题库 40003 因后端无单题 GET，改为按 positionId 分页查找最新版本，弹窗展示版本/时间/题干，支持覆盖或放弃；知识库只做新增+重建（D33），页面明确边界；管理端 E2E 使用 admin storageState、F5 describe 串行；<768 管理端顶部提示但不阻塞，表格在卡片内部横向滚动 | F5-1~F5-8 / 计划 §5.13~§5.19、§7.10 |
| 2026-10-18 | 决策 | **D47：F6 质量门禁与契约检查口径**——覆盖率统计范围固定为 `src/api`/`src/stores`/`src/utils`，阈值 70%/60% 写入 `vite.config.ts`（低于即失败）；补齐 39 个 API 函数的单测（URL/method/payload/FormData/Blob/cleanParams），组件测试不计入该阈值；E2E 新增 E2E-01 登录/错误密码/角色跳转/登出，测试环境用 `APP_SECURITY_LOGIN_RATE_LIMIT_PER_MINUTE=1000` 启动后端避免并行登录 429（生产仍 5/次/分）；契约检查独立为 `scripts/contract-check.mjs`（Node 22 fetch，零依赖），覆盖 39 REST + 7 错误码并输出 `artifacts/contract-check.json`，临时数据由 `qa/cleanup_e2e_data.sh` 清尾 | F6-1~F6-3 / 计划 §9.1/§9.4/§9.5 |
| 2026-10-18 | 决策 | **D48：F6 部署与产物口径**——frontend 改为 node:20 多阶段构建 + alpine 初始化容器，产物经 `frontend-dist` 卷交给 nginx（不把 dist 打进 nginx 镜像）；compose 增加 `NPM_REGISTRY` build arg（默认 npmmirror，可 .env 覆盖）；Nginx server 级 `root` + gzip + index no-cache + assets 长缓存 + SPA fallback；镜像内 `chmod -R a+rX` 保证非 root worker 可读；验收必须校验页面内容/assets/gzip/`/api`/`/ws` 101，并跑离线叠加栈。实测修复两个部署缺陷：`location = /index.html` 缺 root 导致首页 404、宿主机 0600 文件导致 favicon 403 | F6-4 / 计划 §10.3/§10.4 |
| 2026-10-18 | 决策 | **D49：F6 验收数据基线**——清理脚本只按测试前缀删除（`e2e_*`/`acc_*`/`race_*`/`dis_*`/`shots2_*`、`E2E-*`/`E2E_*`/`ACC_*`、`离线演练-*`、`冒烟：*`），demo01 保留 id ≤21 的 7 场基线；种子题 61 恢复 ENABLED；Redis 清 `rec:*` 与 `rl:login:*`；验收后 `GET /positions` 必须仅 2 个种子岗位、启用 2、demo01 历史 7 场。真实麦克风（P19）与 ECharts moderate 审计项作为已知残留，不阻塞课程交付 | F6-6 / 计划 §9.7/§12 |

| 2026-10-26 | 决策 | **D50：R1 交付边界**——上传同步完成"校验+落盘+抽取"后状态停留 `ANALYZING`，不接异步分析触发（`ResumeAnalysisService`、R-04/R-05、profile/digest 写入均为 R2-4/R2-5 交付）；R1 不伪造 ANALYZED，R-06 互斥规则在 IT 中直接置 ANALYZED 验证，ResumeUploadIT 的"轮询至 ANALYZED"断言随 R2 补入 | 简历计划 §6.1/§9-R1 |
| 2026-10-26 | 决策 | **D51：简历逻辑删除采用 MyBatis-Plus `@TableLogic`**（基线各表用 status 字段、首次引入 @TableLogic）：所有 BaseMapper 查询自动追加 `deleted=0`，`deleteById` 即 `UPDATE deleted=1`，避免某条查询漏加过滤导致已删简历泄漏；不提供物理删除接口，文件保留审计 | 简历方案 §3.1 / 简历计划 §6.9 |
| 2026-10-26 | 偏差 | **D52：魔数校验落位 `ResumeTextExtractor` 而非 `ResumeStorageService`**（计划 §7-2 写在存储、§4.1/§8.1 写在抽取器，二者不一致）。口径：存储只做"请求级"校验（扩展名/Content-Type/空文件/大小 → 400/40001）；抽取器做"内容级"校验（魔数不符/加密/损坏/扫描件/二进制伪装/编码 → `RESUME_PARSE_FAILED` → 落库 FAILED，HTTP 200 code=0），与协议 §2.2"仅请求本身不合法才 4xx"一致 | 简历计划 §6.1/§6.3/§7 |
| 2026-10-26 | 偏差 | **D53：`fail_reason` 以 `[PARSE] `/`[AI] ` 前缀落库并原样返回**（协议 R-01 示例无前缀）。前缀是计划 §6.2 约定的 R-04 错误码映射键（10008/10007），单一事实源不做二次拆分；前端如需可按前缀剥离渲染 | 简历协议 R-01/R-04 |
| 2026-10-26 | 决策 | **D54：简历列表分页越界 → 400/40002（size 上限 50）**，按简历协议 §1/§2.2 执行；与基线 history/管理端列表（FIX-11，@Min/@Max → 40001，上限 100）口径不同，实现为 Service 手工范围校验而非方法级校验注解 | 简历协议 §1 / FIX-11 |
| 2026-10-26 | 偏差 | **D55：V8 DDL 细节对齐 V1 风格**——`created_at/updated_at` 补 `DEFAULT CURRENT_TIMESTAMP [ON UPDATE]`（方案 DDL 省略）；`idx_resume_user` 改为复合索引 `(user_id, deleted)`；补外键 `fk_resume_user→sys_user`、`fk_analysis_resume→resume`（方案 DDL 无外键，基线表均有）；`resume.profile_json/digest_json` R1 先以 String 映射（类型化 `ResumeProfile/ResumeDigest` 随 R2-1 引入再切 JacksonTypeHandler），`resume_analysis` 三 JSON 列因协议已定型直接类型化（`Map<String,Integer>` / `List<String>` / `List<SuggestionDTO>`） | 简历方案 §5 / 简历计划 §3 |
| 2026-10-26 | 决策 | **D56：配置承载用 `ResumeProperties`（@ConfigurationProperties，同 AiProperties 模式）**而非分散 @Value，便于单测 `new ResumeProperties()` 直接设限额；依赖版本按计划锁定 `poi-ooxml 5.3.0` / `pdfbox 3.0.3`（阿里云镜像可解析，`mvn dependency` 无冲突） | 简历计划 §2.1/§2.2 |
| 2026-10-26 | 决策 | **D57：用户级 AI 配置即时生效采用 RoutingAiProvider 装配**——容器内 `aiProvider` Bean 换为路由实现：ctx.userId 命中 V9 配置 → `AiProviderFactory` 按「apiUrl+apiKey+model 组合」缓存 `OpenAiCompatibleProvider` 实例（LRU 上限 32）；无配置/解密失败 → 平台默认（原 §6.8 装配与 qwen 缺 key fail-fast 不变）。面试主链路（TurnEngine/ReportService/InterviewService/WS）零改动；熔断/失败计数是 Provider 实例级状态，按配置组合分桶后语义=「端点健康度×会话」，不同用户/端点互不影响 | V9 / 计划 §6.8 |
| 2026-10-26 | 决策 | **D58：API Key AES-256-GCM 密文落库**（`v1:base64(iv+ct)`，随机 12B IV）——密钥 `app.cipher-key` / `APP_CIPHER_KEY`（base64 32B；空=内置开发密钥+WARN，非 base64/长度不符启动即失败）；任何出参只回掩码（>8 位取前 4+`****`+后 4，否则全掩码）；密钥轮换后解密失败按「未配置」回退平台默认（WARN 日志），用户重新保存即可，不做密文迁移 | V9 / 计划 §7-7 |
| 2026-10-26 | 决策 | **D59：user_ai_config 不设逻辑删除与测试结果列**——DELETE 硬删（配置行无审计需求，参照 resume_analysis 无 deleted 先例）；连通性测试（POST /test，max_tokens=16 极小请求 + mono 8s 超时）结果不落库；更新时 apiKey 留空=保留旧密文，首次保存必填（否则 10011） | V9 |
| 2026-10-26 | 偏差 | **D60：Context 增 userId 由调用方注入**而非 Provider 内反查 interview_session——TurnEngine/ReportService 的 4 个构建点均已持有 InterviewSession，`.userId(s.getUserId())` 零额外查询，ai 包避免对 interview.mapper 的运行期依赖；releaseSession 经 RoutingAiProvider 的 sessionDelegates 记录并双透传（FIX-16 语义保持）+ 1h 定时淘汰。R2 简历分析的 ctx 带上 userId 即自动纳入用户级路由，无需再改装配层 | V9 / 计划 §6.6 |
| 2026-10-26 | 偏差 | **D61：ResumeProfileParser 技能识别不注入 KeywordExtractor**（计划 §6.4 写"KeywordExtractor 词典 ∪ 岗位技能名"）。KeywordExtractor 面向"回答文本 TopN 关键词 + FULLTEXT 查询串"，词典为惰性 DB 快照且无全量词典公开 API，注入会破坏解析器"纯函数可直测"约束；改为内置 46 词条典（带 7 类分类，digest.category 数据源）∪ 岗位 competency_model_json 技能名（解析器内 JsonUtils 解析），同源覆盖计划意图且零 Spring 依赖 | 简历计划 §6.4 / §8.1 |
| 2026-10-26 | 决策 | **D62：简历分析不参与会话熔断键空间**——resumeId 与 sessionId 同为自增 BIGINT，数值可能相同，直接复用 `locked/consecutiveFailures` 会跨域串台（简历分析连续失败 3 次会误锁同号面试会话为 mock）。OpenAiCompatibleProvider.analyzeResume 传 null 会话键（每次重试 1 次+降级即可，单用户动作无需熔断）；RoutingAiProvider 同理不记 sessionDelegates | 简历计划 §6.6 / FIX-16 |
| 2026-10-26 | 决策 | **D63：异步分析触发点在 Controller（事务提交后）**而非 Service 内 TransactionSynchronization.afterCommit——`@Async` 自调用绕过代理会退化为同步（上传请求阻塞至分析完成）；跨 Bean 调用（Controller → analysisService.analyze）天然走代理，且与 TurnEngine"Controller 在提交事务后调用"既有模式一致；`AiResumeAnalysis.provider` 由产出方自报（mock/qwen），真实 Provider 内部降级 Mock 时落库为 mock，`resume_analysis.provider`="实际产出结果的 Provider"语义准确（用户自配端点统一记 qwen，简化口径） | 简历计划 §6.1/§6.2 |
| 2026-10-26 | 决策 | **D64：ResumeUploadIT 适配异步分析的防抖改造**——mock 分析毫秒级完成使"上传响应 status=ANALYZING"不再稳定可断言：上传断言放宽为 `{ANALYZING, ANALYZED}` 二态，终态断言一律轮询 `awaitStatus`（15s 上限）后进行（四格式 → ANALYZED 含 analysis/digest、列表 overallScore）；"ANALYZING 期 10006/不可设默认 40001"瞬态分支改为 DB 状态固定注入（pinStatus）保证确定性，R1 的 markAnalyzed 手段随之移除 | 简历计划 §8.2 |
| 2026-10-26 | 决策 | **D65：personalizeQuestions 的降级链取总方案 §4.4 口径**——OpenAiCompatibleProvider 参与会话熔断（start 阶段调用，sessionId 即面试会话，与 analyzeResume 的 D62 键空间隔离不同）：重试 1 次 → 校验失败/异常降级 Mock 模板；开发计划 §6.6 的"不一致/异常→抛出由 start 降级整场原题干"落在 Service 层实现（personalizeQuietly 对 Provider 结果 isValidFor 复核 + try/catch 兜底，任何失败 WARN 后整场原题干），IT 以抛错桩验证降级分支；Mock 模板改写不抛错，正常链路两层降级均不可见 | 简历方案 §4.4 / 简历计划 §6.6/§6.7 |
| 2026-10-26 | 决策 | **D66：QUESTION 推送以落库文本为准**——start 首题与 TurnEngine 轮次推进原用 `composeAskText(question)` 现算，个性化会话第 2 轮起会把改写题干回退成题库原题干（WS 推送与消息表不一致）；改为推送 `interview_message.content_text`（`questionPayload` 增 content 重载），评分/隐藏未来题等语义不变 | 简历计划 §6.7 |
| 2026-10-26 | 决策 | **D67：技能匹配抽公共 ResumeSkillMatcher**——组卷带内优先级（tag↔digest.skills）、报告对比（digest 技能↔题目 skill_tags）、focus-skills（岗位技能名↔digest 技能名）三处匹配口径统一：tagMatches（下划线词干包含 + 英文主词前缀，redis_mq↔Redis、concurrency_jvm↔JVM）与 nameMatches（归一化互含 + 前缀，Java基础与面向对象↔Java、Spring生态↔Spring Boot）；nameMatches 两侧入参均归一化（修复首版只归一化一侧导致大写简历技能名匹配失败） | 简历计划 §6.5/§6.8 |
| 2026-10-26 | 决策 | **D68：报告对比条目每侧至多 2 条（最极端优先）**——digest 技能可达 14 项，逐技能追加会淹没 Mock 报告 2~3 条的主文案；按相关题目加权平均分升序取最低 2 条进 weaknesses（<60）、降序取最高 2 条进 strengths（≥80），无相关题目的技能不输出（本场未考察无从对比） | 简历方案 §3.6⑤ |
| 2026-10-26 | 决策 | **D69：R4-2 冒烟脚本采用本地五路 stub（D5 协议级口径）**——`verify_resume_feature.sh` 与 FIX-20 的 `verify_real_provider_auth.sh` 同模式：python stub 按 Prompt 关键字（简历评审专家/个性化题干改写/评分官/评估专家/默认追问）返回带【stub】标记的合法 JSON，personalize 应答从 Prompt 题目列表正则解析 questionId 保证 isValidFor 一致性校验通过；断言覆盖 JSON 契约（六维/总分/建议排序/provider 自报）+ PII 零残留 + 真实链路标记（非降级 mock）+ Bearer 精确鉴权；后端独立库 `ai_interview_resume_stub`/Redis db6/端口 18083，验后清理。脚本对 shell profile 的 JAVA_HOME 指向 JDK25 的情况做了强制 JDK17 处理（enforcer 门禁会拒绝 25）。真实千问 key 端到端取证另行人工执行（脚本换 AI_API_URL/KEY 即可复用） | 简历计划 §8.3 / §9-R4-2 |
| 2026-10-29 | 决策 | **D70：RF2 上传成功后停留简历列表并轮询，不跳转详情页**——RF2-3 允许“跳详情或刷新列表”；RF3 详情页尚未交付，此时跳 `/resumes/:id` 只会落在占位空态。实现为刷新到第 1 页 + 列表 2s 轮询，上传卡片下方常驻结果提示（ANALYZING 成功 / FAILED 带解析原因）；RF3 交付后如需改为跳详情，仅改 `handleUploadResult` 一处 | 简历前端计划 §4.1.3 / RF2-3 |
| 2026-10-29 | 决策 | **D71：列表 FAILED 卡同时提供“重新上传/重新分析”**——后端 `ResumeItemVO` 不含 `failReason`（仅详情 R-03 返回），列表无法可靠区分 `[PARSE]` 与 `[AI]`；按“列表不展示长失败原因、解析类优先重传”的意图，重传按钮排前、重分析作为次操作，详情页（RF3）再按前缀给主按钮。未在前端猜测失败类型 | 简历前端计划 §4.1.2/§4.1.3、后端 `ResumeItemVO` |
| 2026-10-29 | 决策 | **D72：轮询 composable 增加 `immediate`/`maxConsecutiveErrors` 选项**——`start()` 默认立即请求一次（详情页轮询语义）；列表页首屏已由 `listResumes` 拉取，传 `immediate:false` 仅按 2s 间隔刷新，避免同一页重复请求。连续可恢复错误默认 3 次后停止，40401/40101/40301 视为致命并立即停止；`visibilitychange` 恢复可见时主动补拉一次，60s 上限按墙钟截止时间判断 | 简历前端计划 §5.4 |
| 2026-11-05 | 决策 | **D73：RF3 保留 D70 的列表回跳，不改为上传后直跳详情**——RF2 已验收的“上传成功停留列表 + 列表 2s 轮询”链路保持不变；列表卡已有“查看详情”，详情页自身也提供返回列表入口。这样上传失败时仍能在列表就地重传，且不改变 RF2 的测试与用户路径；如后续产品要求直跳，只改 `handleUploadResult` 一处 | 简历前端计划 RF2-3/RF3 |
| 2026-11-05 | 决策 | **D74：无前缀 failReason 不伪装成 `[AI]`**——后端仅对解析/分析失败写 `[PARSE] `/`[AI] `；历史或异常数据可能无前缀。详情页保留原始原因、按 `UNKNOWN` 给“未知原因”徽标与通用重试引导，不猜测失败类型，也不触发解析类专属“重新上传”主按钮 | 简历前端计划 §4.2.4 |
| 2026-11-05 | 决策 | **D75：创建接口 40401 对“简历失效/岗位失效”共用错误码**——个性化路径按计划清空简历选择并刷新列表；若实际是岗位失效，用户会看到简历相关提示。岗位来自已加载列表、失效概率低；普通路径仍保留原岗位错误提示，不在前端猜测 message | 简历前端计划 §4.3.3 |
| 2026-11-05 | 决策 | **D76：R-08 预览失败、40401 自动恢复均不阻塞创建**——预览区固定提示“预览暂不可用，不影响创建面试”，提交按钮只依赖简历选择与表单；40401 清空失效选择并刷新，符合“失败可降级”原则 | 简历前端计划 §4.3.2/§6.5 |
| 2026-11-05 | 决策 | **D77：RF5 验证环境用本机 MySQL/Redis 二进制直跑**——本轮 Docker daemon 不可用，使用 MySQL 8.0.36（3306，root/root123456）与 Redis 7.2.5（6380）直跑，后端 dev 18080 + Vite 5173；端口/账号/配置与 `docker-compose.dev.yml` 一致，未改代码/配置。仓库规范启动方式仍为 compose | 简历前端计划 RF5-1~RF5-5 |
| 2026-11-05 | 决策 | **D78：可选 E2E-RF-04 不纳入 Playwright 正式套件**——为控制全量 E2E 时长，完整个性化报告流程由 `scripts/rf5-visual-check.mjs` 在真实后端验证（对比卡 1 强 1 弱、非空态），条目去重/空态由组件测试覆盖；符合计划“可选 P1”定位 | 简历前端计划 §7.3/§9.1 US-4 |
| 2026-11-05 | 决策 | **D79：附录 B 推荐 testid 与实现命名差异不重命名**——实际为 `setup-focus-preview`、`setup-resume-empty`、`room-personalized-tag`、`resume-comparison-card`；语义等价，重命名会破坏已交付组件测试与文档，故在验收记录 §7 登记映射，E2E 以实际 testid 为准 | 简历前端计划附录 B |
| 2026-11-30 | 决策 | **D80：按请求设置 responseTimeout 不可行，改用 Reactor deadline**——`ReactorClientHttpRequest` 在 Spring 6.1.20 为包私有，外部拿不到原生请求；在线与后台共用一个 WebClient（只设连接超时），由每次调用取「自身默认超时与剩余预算的较小值」施加 `Mono.timeout`，超时即取消订阅并关闭连接，不遗留后台请求 | 向量 RAG 改造 P1-01 / P1-03；EmbeddingProvider、QdrantVectorStore |
| 2026-11-30 | 决策 | **D81：Qdrant 固定 v1.20.2，健康检查用 bash `/dev/tcp` 探测 `/readyz` 并按「ready」子串匹配**——官方发布最新稳定版（2026-11-16），digest `sha256:d2775927…afbcac`；镜像内只有 bash、无 curl/wget/nc；v1.20.2 的 `/readyz` 返回「all shards are ready」，首版按旧文案匹配导致容器一直 starting，实测后修正；空 `QDRANT__SERVICE__API_KEY` 被视为未启用鉴权 | 三个 Compose；QdrantVectorStore 适配的 API 版本 |
| 2026-11-30 | 决策 | **D82：`deleteStaleVersions` 只删「版本更低」或「版本相同但 hash 不同」的 point，更高版本一律保留**——首版按「与保留版本不同即删」会误伤并发写入的更高版本，由适配器测试发现并修正 | QdrantVectorStore；KnowledgeIndexService 单来源索引 |
| 2026-11-30 | 偏差 | **D83：InnoDB FULLTEXT 的 MATCH 数值分数在任意 DDL 后变化，不是 V10 改变了数据**——dev 库迁移后 12 组查询命中与排序完全一致、分数普遍变大；在独立实验库用与 V10 无关的 ADD COLUMN 复现同样数值（6.507→10.8126），现有「重建全文索引」（OPTIMIZE TABLE）接口亦然。对账 / 评测若依赖分数绝对值需注意 | knowledge_chunk FULLTEXT；V10 迁移；后续评测设计 |
| 2026-11-30 | 决策 | **D84：索引命令增加「连错库」护栏**——请求运行环境中不存在对应配置的 profile 直接拒绝（exit 2），执行任何命令前打印实际生效的目标数据库（连接串，不含密码），用法错误在连接数据库之前拒绝；由 P25 事故驱动，`RagIndexCliTest` 固定 | RagIndexCli；qa/rag_index.sh；qa/rag/README 演练指引改为显式 `--spring.datasource.url` |
| 2026-11-30 | 决策 | **D85：报告口径分离**——BUILD 的来源总数 / 成功 / 失败 / 跳过为任务口径（job 中每个来源的最新 task），对账结果只在 `consistentSources` / 段数 / 缺失 / 过期 / 多余中给出（首版对账覆盖了任务计数）；job 因熔断或全局故障中止时报告携带 errorCode / errorSummary（首版缺失）；`IndexReport` 增 `embeddingProvider`（api-url host，区分真实服务与 stub） | KnowledgeIndexService；IndexReport；CLI 输出 |
| 2026-11-30 | 决策 | **D86：`--resume-job-id` 先重做「游标之前且未成功」的来源，再从游标续扫**——首版只续扫，上次已扫到末尾时失败来源不会被重试（集成测试发现）；随后收紧为仅游标之前，避免游标之后的来源被重复计次 | KnowledgeIndexService.runScan |
| 2026-11-30 | 决策 | **D87：熔断与全局故障中止**——连续 5 个来源失败，或遇全局性错误（Embedding NOT_CONFIGURED / AUTH / CONNECT / NOT_FOUND，Qdrant CONNECT / AUTH / INCOMPATIBLE / FINGERPRINT_MISMATCH）即中止 job、释放互斥键并保留 jobId；全局故障不落到 task 上，避免把所有来源标成失败 | KnowledgeIndexService；`KnowledgeBatchIndexFlowIT` |
| 2026-11-30 | 决策 | **D88：Embedding 响应「缺 embedding 字段」归 BAD_RESPONSE，维度不符才是 DIMENSION_MISMATCH**；source hash 中 null 与空串可区分（normalize 不作用于 null） | OpenAiCompatibleEmbeddingProvider；KnowledgeSegmenter |
| 2026-11-30 | 决策 | **D89：默认 `mvn test` 不依赖 Qdrant 也要覆盖核心流程**——真实 Qdrant 用例以 `RAG_QDRANT_IT=true` 显式开启（未开启整类跳过、不计通过）；另以内存 `FakeQdrant` 承载同一套批量索引断言（`KnowledgeBatchIndexFlowIT`）与适配器请求形态（`QdrantVectorStoreTest`），核心服务默认行覆盖由约 4% 提升到 90.4%；配置校验须对嵌套对象加 `@Valid` 才级联生效，拒绝类测试一律断言「因哪个字段被拒」 | 测试结构；RagProperties |
| 2026-12-01 | 决策 | **D90：查询模板升为 query-v2**——固定主问题/当前追问/回答摘要，按 600/300/800 code point 裁剪，实际展示题干优先；fingerprint 随之变化，旧 query-v1 collection 不复用，必须新建物理 collection 重建 | 阶段二；KnowledgeQueryBuilder、KnowledgeSegmenter、EmbeddingProfile、阶段三/四交接 |
| 2026-12-01 | 决策 | **D91：SQL 同步执行受真实剩余预算约束**——MySQL MAX_EXECUTION_TIME 使用经校验的毫秒整数 hint，其余参数绑定；JDBC networkTimeout 退出恢复；Hikari 获取连接 500ms，SQL 预算先预留取连接时间。实测 TLS 超时关闭会再耗一个 socket timeout，因此服务端/驱动上限取剩余预算一半，预留关闭时间；不用 Future 留后台查询 | RagSqlDeadline、OnlineKnowledgeSql、application.yml；RagSqlDeadlineIT |
| 2026-12-01 | 决策 | **D92：向量配置缺失走显式全文降级**——vector 缺端点/Key 时允许启动，在线返回 CONFIG_MISSING；min-score 为空也回退全文，不把默认返回的零相似度点当作合格命中。测试 0.5 只作联调，真实阈值仍由阶段四标定；默认始终 fulltext | RagProperties、KnowledgeSearchService；真实质量风险 P26 |
| 2026-12-01 | 决策 | **D93：在线词典只读缓存，日志只记检索元数据**——词典启动预热、保留既有管理端刷新及回答提词，避免在检索内无界全表读取；一次检索复用于评分与追问；MDC 传播 traceId，移除完整 Prompt 和远端错误体日志 | KeywordExtractor、TurnEngine、AsyncConfig、Embedding/Qdrant 日志 |


## 5. 问题与风险跟踪

| # | 日期 | 问题描述 | 状态 | 解决方式/备注 |
|---|---|---|---|---|
| R1 | 2026-10-13 | 本机仅 JDK 25，Spring Boot 3.3 的 CGLIB/ByteBuddy 可能不识别 class file 69 | ✅ 已解决 | 按 D8 安装 Temurin 17 tarball（`~/tools/jdk-17.0.20.1+1`），编译运行测试全流程用 JDK 17，未触发 ByteBuddy 兼容问题 |
| R2 | 2026-10-13 | colima 默认 2C/2G 对 MySQL 8 偏紧 | ⚠ 待观察 | M1 期间单 MySQL + Redis 运行正常；D9 决定集成测试不起第二个 MySQL，降低触发概率；若后续 OOM 再 `colima start --cpu 4 --memory 6` |
| P1 | 2026-10-13 | Docker Hub 直连超时，mysql/redis 镜像拉取失败 | ✅ 已解决 | 走 daocloud 加速源拉取并重打标签（D7） |
| P2 | 2026-10-13 | 本机 6379 端口已被其他项目 `interview-redis` 容器占用，计划默认端口冲突 | ✅ 已解决 | 开发期 Redis 固定映射宿主机 6380（D6），compose 与 application-dev.yml 保持一致 |
| P3 | 2026-10-13 | V3/V4 种子 SQL 的 JSON 字段内含未转义双引号，且批量修复脚本误伤 `","` 数组分隔符导致元素合并 | ✅ 已解决 | 内嵌引号统一改「」；还原被误替换分隔符后用 Python json.loads 全量校验 JSON 字面量，重建库重新迁移并断言（30 题/比例/字段完整性全过） |
| P4 | 2026-10-13 | MockMvc 读取响应默认 ISO-8859-1 导致中文断言乱码 | ✅ 已解决 | 测试 `body()` 统一 `getContentAsString(UTF_8)` |
| P5 | 2026-10-13 | M2 手工验证时登录返回 42901：集成测试大量登录把共享 Redis（6380）的限流键 `rl:login:127.0.0.1` 打满，dev 应用（限 5/分）沿用同一计数 | ✅ 已解决 | 限流键 TTL 60s，等窗口重置即可；非代码缺陷，联调时知悉此现象（测试与开发共用 Redis 时先跑测试会短暂触发限流） |
| P6 | 2026-10-14 | 本机 8080 端口被**其他项目**（`~/Desktop/Agent/AI-interview/self-interview-learning`，Gradle/Spring AI 应用，PID 随启动变化）占用，本项目 dev 后端无法按默认端口启动 | ⚠ 环境问题（非本项目缺陷） | 不动他人环境：冒烟/联调临时用 `mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=18080`；若该服务系本人可自行停用则恢复 8080。测试不受影响（RANDOM_PORT/MockMvc） |
| R3 | 2026-10-14 | 预置风险：ngram token=2，单字/单英文查询不命中 FULLTEXT | ✅ 已验证防护 | KeywordExtractor 过滤词长 <2 与停用词、查询词超 4 取前 4；V5 内容均为完整技术词。手验时另发现：docker exec mysql 客户端默认字符集非 utf8mb4 会把中文查询条件转码失配（M4 SQL 手验需加 `--default-character-set=utf8mb4`），应用侧 JDBC 无此问题 |
| P7 | 2026-10-15 | Docker `internal: true` 网络上的发布端口宿主机不可达（curl 000），纯 internal 网络方案无法从宿主机驱动离线演练 | ✅ 已解决 | nginx 双网络：`networks: [edge, svc]`（edge 普通网络在前，80 端口发布在边缘网；svc 为 internal 承载服务间通信），宿主机恢复 200 访问；核心服务仍只挂 svc 保持零外网出口（方案见 D30） |
| P8 | 2026-10-15 | bash 脚本中 `$VAR` 后紧跟全角字符（如 `$BASE）`）会把多字节字符并入变量名，`set -u` 下报 unbound variable | ✅ 已解决 | 变量与中文之间一律 `${VAR}` 显式定界（qa/m6_offline_drill.sh 三处）；教训随 6.4 交付记录 |
| P9 | 2026-10-17 | **frontend-dist 卷未接前端产物**：`frontend` 服务未挂载该卷，Dockerfile 只把占位 index.html 拷进镜像内；nginx 挂载空卷后被初始化成 nginx 默认欢迎页。M6-6.3 只验证 HTTP 200，未验证内容；本次复核 80 端口实际为 `Welcome to nginx!`，frontend 容器 `Exited (0)` | ✅ 已修复（FIX-02 + F6-4 真实 Vue 产物，2026-10-18 复验） | F6-4：frontend 改为 node:20 多阶段构建，产物写 `frontend-dist:/usr/share/nginx/html` 卷，nginx 等 `service_completed_successfully`；80 端口验证页面含产品名、assets 200、JS/CSS gzip、SPA fallback、/api code=0、/ws 101、frontend `Exited (0)`；离线叠加栈同样通过 |
| P10 | 2026-10-17 | `答辩演示脚本.md` §14 的评分权重请求体为 `{"weights":{"technical":...}}`，与后端 `WeightsUpdateRequest`（`{"scoreWeights":{content/expression/total}}`）不一致；照脚本执行会 40001 | ✅ 已修复（F6-5，2026-10-18） | 答辩脚本 §14 改为 UI 主路径 + API 兜底，curl 示例使用完整 `scoreWeights` 三组（content/expression/total，组内和=1）；前端 `adminUpdateWeights` 单测断言该 payload |
| P11 | 2026-10-17 | dev 库存在测试残留：`GET /api/positions` 返回第 3 个启用岗位 `ACC_c4b462`（defaultRounds=100）；管理端题库/资源/用户含 `acc_*` 数据。演示选择岗位页会出现异常项 | ✅ 已清理（F6-6，2026-10-18） | `qa/cleanup_e2e_data.sh` 清理 `e2e_*`/`acc_*`/`race_*`/`dis_*`/`shots2_*`、`E2E-*` 题目/资源/知识、`E2E_*`/`ACC_*` 岗位、demo01 基线后新增会话与关联数据；清理后 2 岗位/启用 2/demo01 历史 7 场/30 场总；恢复种子题 61 启用；Redis `rec:*`/`rl:login:*` 清理 |
| P12 | 2026-10-17 | 方案 §11 的 `/admin/evaluation` 无独立后端接口（只有岗位权重接口） | ✅ 已决策（D33） | 复用 `PUT /admin/positions/{id}/weights`，实现评分权重页；`/admin/evaluation` 重定向到岗位权重页 |
| P13 | 2026-10-17 | 方案 §10.5 只列 7 个管理接口，实际后端 18 个（新增岗位/权重/资源/用户/看板） | ✅ 已按实际契约记录（D31） | 前端按 39 REST 开发；管理端菜单覆盖 18 个接口对应能力；差异见前端计划 §2.5 |
| P14 | 2026-10-17 | jsdom 25 的 `Blob` 没有 `text()`，导致受保护音频的“HTTP 200 + JSON 业务错误”检测在单测中失效（真实 Chrome 具备该方法） | ✅ 已解决 | `fetchBlob` 增加 FileReader 兜底；单测覆盖成功 blob 与 40401 JSON 两条路径 |
| P15 | 2026-10-17 | F1 联调时登录限流（5 次/60s/IP）被密集 UI 用例触发；429 尝试同样计入 Redis INCR，但 TTL 只在首次计数设置，窗口结束后自动恢复 | ✅ 已确认（非缺陷） | 429 页面已实现 60s 倒计时并留证；联调脚本后续避免同一分钟密集登录，或等待窗口重置（同 P5） |
| P16 | 2026-10-17 | F1 的 `element-overrides.scss` 把 `.el-button--primary` 蓝色渐变无条件套到 `is-text/is-plain`，导致蓝字叠蓝底、按钮文字不可见（F2 首页/岗位/房间的“查看能力模型/查看全部历史/查看完整推荐”等按钮暴露） | ✅ 已修复（F2） | 增加 `.el-button--primary.is-plain/is-text/is-link` 的透明/浅色底与 hover 规则；F2 截图复验文字可见；后续 Element Plus 变体需同时检查 `element-overrides.scss` |
| P17 | 2026-10-17 | F2 E2E/手工验收在 demo01 名下累积 16+ 场测试会话，首页统计与截图出现 19 场、最近记录为 ABORTED，污染演示数据 | ✅ 已清理（F2） | 先 abort 活跃会话，再按 id 段删除 `interview_message/evaluation_report/ability_record/interview_session`；`demo01` 历史恢复 7 场；F6 交付 `qa/cleanup_e2e_data.sh` 并建议 E2E 使用独立测试用户 |
| P18 | 2026-10-17 | F3 E2E 首轮并发执行触发后端登录限流 429（5 次/分钟/IP，含 globalSetup 与独立学生登录） | ✅ 已解决（F3） | 报告用例改为串行 + 共享一个 E2E 用户，历史用例单独用户；全套 10 条 E2E 稳定通过；验收后删除 `e2e_*`/`shots2_*` 测试用户与会话，demo01 历史恢复 7 场；与 P5/P15 同源，F6 可在 E2E 环境放宽限流配置 |
| P19 | 2026-10-18 | 本机 macOS + 系统 Chrome（headless/headed）即使加 `--use-fake-device-for-media-stream --use-fake-ui-for-media-stream`，`getUserMedia` 仍 5s 超时，无法在 E2E 使用真实/假麦克风采集 | ⚠ 部分规避（真机待复验） | F4-7 按计划允许路径注入假 MediaStream + MediaRecorder（录音 UI/计时/提交/回放请求均覆盖）；真实麦克风权限与声音采集需答辩机 Chrome 手工复验一次（F6 手工验收项） |
| P20 | 2026-10-18 | F4 E2E 失败重跑与调试脚本在 dev 库留下 `e2e_*`/`shots_f4_*` 用户与 demo01 调试会话 | ✅ 已清理（F4） | SQL 删除全部关联 session 及 messages/reports/ability（最后一轮 20 场），清理全部 e2e/截图用户；demo01 历史恢复 7 场；Redis `rec:*` 清空；截图脚本保留 `scripts/f4-screenshots.mjs` 可复跑 |
| P21 | 2026-10-18 | F5 E2E 需要创建岗位/题目/资源/用户/知识片段，但后端无岗位与知识片段删除接口，E2E 无法完全自清理 | ✅ 已清理（F5） | 验收后 SQL 删除 `E2E_F5_*` 岗位、`E2E-F5%` 题目/资源/知识片段、`e2e_f5_*` 用户；同时清理 F3/F4 回归残留 `e2e_*` 用户与 demo01 本轮 4 场会话；Redis `rec:*` 清空；demo01 恢复 7 场、2 岗位/61 题/29 资源/45 知识/11 用户/30 场；F6-6 固化为 `qa/cleanup_e2e_data.sh` |
| P22 | 2026-10-18 | F6-4 首次起正式栈，80 端口返回 404：`location = /index.html` 只写 `add_header`，未继承 `root`；`try_files` 内部跳转 `/index.html` 时按默认路径查找 | ✅ 已修复（F6-4） | `root /usr/share/nginx/html` 提到 server 级，所有 location 继承；`nginx -t` + 80 页面/SPA fallback 复验通过 |
| P23 | 2026-10-18 | 正式栈 favicon 403：宿主机 `public/favicon.svg` 权限 0600，Docker `COPY` 保留权限，nginx worker（非 root）不可读 | ✅ 已修复（F6-4） | Dockerfile 产物层 `RUN chmod -R a+rX /opt/frontend-dist`；重建镜像并重新初始化卷后 favicon 200 |
| P24 | 2026-10-18 | Docker 构建内 `npm ci` 直连 registry.npmjs.org 长时间无进展（容器可 DNS/连通但卡在下载层） | ✅ 已规避（F6-4） | Dockerfile 暴露 `NPM_REGISTRY` build arg，compose 默认 `https://registry.npmmirror.com`；实测 414 packages/12s 完成；`.env.example` 可覆盖 |

| P25 | 2026-11-30 | **阶段一实施事故：stub 构建误打到 dev 实际库**。经 `qa/rag_index.sh` 演练时传入 `--spring.profiles.active=test`，但打包 jar 不含 `application-test.yml`，profile 无配置 → 数据源静默回落到 `application.yml` 默认库 `ai_interview`。两次 stub 构建（8 维占位向量）写入 1 个 job、44 个 task 行，44 条知识的 `content_hash` 被回填、`updated_at` 被更新，Qdrant 出现 `rag_cli_e2e` | ✅ 已恢复 | 由报告来源数（44 而非测试库的 76）发现并立即核对；删除该 collection 与 job / task，`content_hash` 恢复为全空；核对 44 行原文逐值不变、12 组召回与排序一致、V1~V9 checksum 未变。不可还原：dev 库 44 行 `updated_at`（迁移时刻 → 恢复时刻）。未调用真实 Embedding、未改任何知识原文。根因修复见 D84；其后在确认目标库为 `ai_interview_test` 的前提下重做演练 |
| P26 | 2026-11-30 | 本机无任何真实 Embedding Key（`.env` 中 `AI_API_KEY` 亦为空；且契约规定共享索引不得复用聊天 Key）：真实 Embedding 接口、真实查询 / 文档向量、实际库真实构建与对账均未验证 | ⚠ 环境待验证 | 阶段一状态保持「代码完成但环境待验证」。获得 Key 后按阶段一文档 §7 末尾命令补做：`build` → `verify` → `alias-inspect`，并回填 fingerprint（providerId 取 api-url host，会变化）、来源 / 段数与耗时；两项完成前不得改为「已验收」 |
| P27 | 2026-11-30 | dev 库迁移后 FULLTEXT 的 MATCH 数值分数变化（命中与排序不变），一度使迁移核对脚本报「召回不一致」 | ✅ 已定位 | 见 D83：独立实验库用无关 ADD COLUMN 复现，属 InnoDB 在 DDL 后刷新相关性统计的既有行为；核对口径改为比较命中集合与排序 |
| P28 | 2026-12-01 | 第二阶段 SQL 故障测试发现 JDBC TLS 读超时后的关闭额外耗时：800ms 预算实测 1710ms，未满足 1500ms 测试容差 | ✅ 已修复 | 保留 500ms 取连接预算，驱动与服务端上限取剩余预算一半，预留 TLS 关闭；真实 MySQL 复测阻塞读 948ms、CPU 查询 62ms/错误 3024、池耗尽 509ms，均回收连接且后续查询成功。完整回归首次 SQL 故障项失败，其余 33 项通过；修复后定向 4/4 通过 |
| P29 | 2026-12-01 | `mvn -B -o verify` 的 440 项测试无失败（14 项显式开关跳过），JaCoCo 报告却因旧 target/jacoco.exec 损坏（Unknown block type 63）失败；离线 clean 插件未缓存，clean 未执行 | ✅ 已解决 | 已确认没有其他测试 JVM，仅删除生成的 target/jacoco.exec 后完整重跑：440 项，426 通过/14 跳过/0 失败/0 错误，JaCoCo 总体行 90.49%、门禁通过；没有改测试断言、覆盖率阈值或 pom 配置 |


> 开发中新遇到的问题在此追加；已解决的把状态改为 ✅ 并填解决方式。计划 §11 的 R1~R12 作为预置风险清单，触发时在此登记。

## 6. 环境状态备忘

| 组件 | 状态（2026-10-18 F6 验收核对） | 备注 |
|---|---|---|
| JDK 17 | ✅ Temurin 17.0.20（`~/tools/jdk-17.0.20.1+1`，tarball 安装） | 运行/测试统一 `JAVA_HOME=~/tools/jdk-17.0.20.1+1/Contents/Home` |
| JDK 25 | 仍存在（系统默认） | 仅做兜底；编译由 `maven.compiler.release=17` 保证 |
| Maven | 3.9.16（~/tools/apache-maven-3.9.16） | settings.xml 已配阿里云镜像 |
| Docker | ✅ colima 运行中（4C/4G；2026-11-30 阶段一会话开始时未运行，`colima start` + `docker compose -f docker-compose.dev.yml up -d` 拉起；dev 栈现含 mysql / redis / qdrant 三容器 healthy） | 镜像经 daocloud 源拉取（D7）；node:20-alpine/nginx:1.27-alpine 已本地化；前端构建 npm 默认走 npmmirror（D48/P24） |
| aiinterview-mysql | ✅ healthy，端口 3306 | **2026-11-30：dev 库与测试库已迁 V10**（dev 迁移前备份 `~/backups/ai_interview_pre_v10_20261130_203804.sql`；44 条知识原文 / 召回 / checksum 不变，`content_hash` 待真实构建回填，索引 job / task 表为空）。历史：dev 库 **V8**（2026-10-26 R1：`resume`/`resume_analysis` 两表 + `interview_session.resume_id`，11 张业务表；迁移前备份 `~/backups/ai_interview_pre_v8_20261026_112706.sql`）+ 演示数据不变（2 岗位/demo01 历史 7 场/61 题/28 资源/43 知识）；冒烟产生的 resume 行与 `uploads/resume/` 已清理；测试库 ai_interview_test 同步 V8 |
| aiinterview-redis | ✅ healthy，宿主机端口 6380 | 6379 被其他项目占用（D6） |
| aiinterview-qdrant | ✅ healthy，仅绑定 `127.0.0.1:6333`（2026-11-30 新增，`qdrant/qdrant:v1.20.2`，卷 `ai-interview_qdrant-data`） | 向量索引副本；阶段一结束时无 collection、`knowledge_active` 别名未绑定。Qdrant 为可选依赖，`RAG_MODE=fulltext` 时不访问；健康检查用 bash `/dev/tcp` |
| 本机 8080 | ⚠ 2026-10-17 检测空闲；历史 P6 曾被其他项目占用 | 当前 dev 后端跑在 18080（health 200）；前端代理默认 8080，可用 `.env.development.local` 指 18080 |
| 本机 18080 | 当前空闲（2026-10-26 R1 用 `java -jar` 临时起 dev 后端做 V8 迁移与 R-01~R-07 curl 冒烟，验后已停；R4-2 冒烟用独立 18083 + 独立库，验后已清理） | 前端联调临时用；正式演示用 compose 80 |
| 本机 5173 | ✅ F1 起由 Vite dev 占用（`npm run dev`） | 固定端口 + `strictPort: true`；后端 18080 通过 `.env.development.local` 代理；F4 语音 E2E 使用注入假麦克风（P19） |
| 本机 80 | ✅ F6-4 已用正式 compose 栈验证真实 Vue 页面（nginx/1.27.5） | 验证后已撤栈，当前空闲；答辩时 `docker compose up -d` 重新占用，入口 `http://127.0.0.1` |
| frontend 工程 | ✅ Vue3 + Vite + TS 工程（F6 完成，2026-10-18；RF3 后 2026-11-05） | `npm ci && npm run dev`；学生端 12 页 + 管理端 7 页 + 简历管理/分析详情；E2E 21/21（RF3 未新增正式 E2E）、单测 **314/314**、覆盖率 **91.46%/84.6%**；Dockerfile 已替换为 node:20 多阶段并验证 `frontend-dist` 卷（P9 关闭） |
| Node / npm | v22.23.3 / npm 10.9.9（pnpm 12.11.2 可用） | F1 实测 412 packages 安装成功；计划按 Node 20 LTS 兼容写法，Docker 用 node:20-alpine |

> 2026-11-30 向量 RAG 改造阶段一环境：`colima start` + `docker compose -f docker-compose.dev.yml up -d`（MySQL 8 / Redis 7 / Qdrant v1.20.2）保持运行；临时冒烟后端（`:18080`，jar）与连接探针已停止；索引命令用 `bash ai-interview/qa/rag_index.sh …`（自动选 JDK 17 并打包）。对测试库演练必须显式 `--spring.datasource.url=…ai_interview_test…`，并用输出首行的「目标数据库」确认。

> 2026-11-05 RF3 验收环境：临时 `colima start` + `docker compose -f docker-compose.dev.yml up -d`（MySQL 8/Redis 7）+ 后端 dev `:18080`（mock、`java -jar`）+ Vite `:5173`；真实样例验收完成后已停止后端/Vite、`docker compose down` 与 `colima stop`，MySQL 数据卷保留；下次开发按下方命令重新拉起。

**日常启动（M1 之后继续开发时）：**

```bash
cd ai-interview
docker compose -f docker-compose.dev.yml up -d          # 容器已常驻可跳过
export JAVA_HOME=~/tools/jdk-17.0.20.1+1/Contents/Home
cd backend && mvn spring-boot:run                        # dev profile，Redis 连 6380
# 若 8080 被占（P6）：mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=18080
# 测试：mvn test（用 ai_interview_test 库 + 6380 Redis）；质量门禁：mvn verify（JaCoCo ≥60%）
# 账号：admin / Admin@123456；demo01 / 123456
# 前端（F1 已完成）：cd ../frontend && npm install && npm run dev   # http://127.0.0.1:5173
#   后端在 18080 时：echo 'VITE_PROXY_TARGET=http://127.0.0.1:18080' > .env.development.local
#   门禁：npm run lint && npm run type-check && npm run test:unit && npm run build
# 正式演示栈（M6-6.3）：先 docker compose -f docker-compose.dev.yml stop（防双 mysql 共卷），
#   再 docker compose up -d → Nginx http://127.0.0.1:80；用毕 docker compose down 后恢复 dev 栈
#   ✅ P9 已修复（FIX-02）：frontend 初始化容器启动时强制覆盖 frontend-dist 卷，80 端口页面正确
```

> 每次环境变化（装 JDK 17、起容器、改 colima 资源等）更新此表并注明日期。

---

## 7. 文档更新历史

| 日期 | 更新内容 | 更新人 |
|---|---|---|
| 2026-10-13 | 创建本文档；登记初始状态：计划阶段完成（产物 #1 #2），M1~M6 全部未开始，决策 5 条，环境检测 1 次 | ZCode |
| 2026-10-13 | **M1 完成**：任务 1.1~1.9 全部 ✅（产物 #4~#7 交付）；安装 Temurin 17；起 dev 容器；应用启动+Flyway V1~V4 迁移+9 表断言通过；附录 C 认证用例与安全边界 curl 全通过；`mvn test` 10 用例全绿；登记偏差 D6~D10、问题 P1~P4（均解决）、R1 解决 | ZCode（M1 开发会话） |
| 2026-10-13 | **M2 完成**：任务 2.1~2.7 全部 ✅（产物 #8 交付，api.http 增用例 12~18）；新增 interview（实体/状态机/TurnEngine/规则引擎/WS/定时器）与 ai（Mock/Prompt/解析容错）模块，无新增 Flyway 脚本；`mvn test` 38 用例全绿（M2 新增 28）；手工验证：curl 建会话→start 首题→文字回答追问落库→abort 终态、Node WS 实测 QUESTION/FOLLOW_UP/TIMER；登记决策 D11~D15、问题 P5 | ZCode（M2 开发会话） |
| 2026-10-14 | **M3 完成**：任务 3.1~3.5 全部 ✅（产物 #9 交付，api.http 增用例 19~21）；新增 assessment（ScoreCalculator/ReportService/EvaluationReport/TurnEvaluationStore/ReportVO）与 growth（history）模块，MockAiProvider 补全 evaluateTurn 规则评分引擎与 generateReport 报告拼装，TurnEngine 接入评分输入（D15 唤醒）、finish/轮次用尽/TIMEOUT 三处触发报告生成，无新增 Flyway 脚本；`mvn test` 56 用例全绿（M3 新增 18，测试类 14）；手工验证：curl（18080，P6）finish→report 完整 ReportVO（63.77 分）→history、启动恢复自动收卷昨日遗留会话并出报告；登记决策 D16~D18、问题 P6 | ZCode（M3 开发会话） |
| 2026-10-14 | **M4 完成**：任务 4.1~4.6 全部 ✅（产物 #10 交付，api.http 增用例 22~25）；新增 knowledge（实体/FULLTEXT Mapper/KeywordExtractor/KnowledgeSearchService/KnowledgeAdminService）与 interview.storage（AudioStorageService）模块、VoiceMetricsCalculator、OpenAiCompatibleProvider + WebClientConfig + AiChatResponse，Flyway V5 种子 42 条知识片段，TurnEngine/InterviewService/ReportService 接入关键词提取、知识检索注入 Prompt 与 AUDIO 场 voice 维度，MessageVO 补 audioPath（D21）；`mvn test` 85 用例全绿（M4 新增 29：VoiceMetricsCalculatorTest 8、KeywordExtractorTest 8、OpenAiCompatibleProviderTest 5、AudioAnswerIT 3、KnowledgeSearchIT 5，测试类 19）；手工验证：SQL 手验 FULLTEXT 召回（utf8mb4 客户端）、curl 音频全流程（落盘/回放/报告含 voice）、新增知识片段即被检索、qwen 缺 key fail-fast 与不可达端点自动回 mock；登记决策 D19~D21、风险 R3 验证 | ZCode（M4 开发会话） |
| 2026-10-15 | **M5 进行中（5.1/5.2 完成）**：任务 5.1、5.2 ✅（产物 #11 交付，api.http 增用例 26/27）；新增 growth 包 AbilityRecord/LearningResource 实体与 Mapper、MasteryUpdater（0.7/0.3 折算+难度加权+幂等）、RecommendationService、SkillGrowthVO/RecommendationVO，ReportService 挂接掌握度更新（报告事务后独立事务），GrowthService/GrowthController 补 growth 与 recommendations 接口，Flyway V6 种子学习资源 28 条（每岗 14）；`mvn test` 97 用例全绿（M5 新增 12：MasteryUpdaterTest 11、HistoryGrowthIT 增 1，测试类 20）；手工验证：curl（18080）两场面试→ability_record 两条（52.53→48.95 折算吻合）→growth 曲线/推荐 Top3 资源匹配；登记决策 D22~D24 | ZCode（M5 开发会话） |
| 2026-10-15 | **M5 完成**：任务 5.3、5.4 ✅（产物 #12 交付，api.http 增用例 28~32 并修订 27）；5.3 新增 growth/engine 双引擎（WeaknessDetector 四规则纯逻辑 + RecommendationEngine 优先级/错题重练/通用计划），RecommendationVO 增 retryQuestions，ReportService 增 evidenceOf 与 ReportGeneratedEvent、新增 RecommendationCacheWarmer（Redis TTL 10min 预生成），RecommendationService 重写接入双引擎+维度历史+最近一场证据+缓存；5.4 新增 admin 包 DashboardService/AdminPositionService/AdminResourceService/AdminUserService 与四个 Controller、DashboardVO/PositionAdminVO/PositionUpsertRequest/ResourceUpsertRequest/WeightsUpdateRequest；`mvn test` 114 用例全绿（5.3/5.4 新增 17：WeaknessDetectorTest 5、RecommendationEngineTest 3、RecommendationIT 2、SecurityIT 3、AdminExtendedIT 4，测试类 25）；手工验证：curl（18080）dashboard（4 用户/8 场/61 题/均分 59.07）、权重写入回读、资源建删、禁用登录 10003→恢复、Redis rec:* 缓存键；登记决策/偏差 D25~D26 及 SecurityIT 落位说明 | ZCode（M5 开发会话） |
| 2026-10-15 | **M6 进行中（6.1/6.2/6.3 完成）**：6.1 ✅ pom 接入 JaCoCo（≥60% 行覆盖门禁），`mvn verify` BUILD SUCCESS（114 用例 0 失败），覆盖率 89.0%、核心包全部 ≥60%；6.2 ✅ AI 质量抽测双岗各 20 条（好/中/差），**40/40 人工分差 ≤15（100%≥80% 达标）**，四项核对（分差/追问相关性/报告完整/建议对短板）全过，记录表产出《AI模拟面试与能力提升平台_验收与质量记录.md》，抽测脚本入库 qa/m6_ai_quality_sampling.py；6.3 ✅ backend/Dockerfile（多阶段+阿里云 settings）+ nginx/nginx.conf + frontend 占位页 + docker-compose.yml 五服务编排 + .env(.example)，`docker compose up -d` 一键起，Nginx 80 验证：静态页 200、/api 全链路（登录→岗位→会话→作答→finish→报告 64.46→推荐）、/ws 101 升级；验证后正式栈撤下、dev 栈已恢复（数据完好）；登记决策/偏差 D27~D29 | ZCode（M6 开发会话） |
| 2026-10-15 | **M6 完成（6.4/6.5/6.6 交付，开发计划全部完成）**：6.4 ✅ 离线演练套件（docker-compose.offline.yml + qa/m6_offline_drill.sh/.py），断网证明 5 项 + 业务演练 13/13 通过（文字 75.66 分/追问 15 次 + 语音含 voice → 报告 → 历史/成长/推荐 → 管理端 → WS），结果留存 qa/offline_drill_{env,result}.json，演练后 dev 栈自动恢复；6.5 ✅ 验收自检 15/15 全过并附实测证据，产出《AI模拟面试与能力提升平台_验收与质量记录.md》（本会话新证：SQL 题型比例/追问消息表/两场后成长曲线 5 条全 2 点/知识检索 DEBUG 日志/报告五要素实录）；6.6 ✅ backend/README.md（新人 30 分钟启动路径 + FAQ）+ ai-interview/答辩演示脚本.md（方案 §19 15 步逐条映射 + 故障预案）；登记决策 D30、问题 P7/P8（均解决）；产物清单补登 #13~#16 | ZCode（M6 开发会话） |
| 2026-10-17 | **前端开发计划交付（F1~F6 立项，未开工）**：产物 #17《AI模拟面试与能力提升平台_开发计划.md》（2700+ 行）；按后端实际 39 REST + 1 WS 重写契约基线，覆盖 19 个页面/路由、架构/类型/状态机/测试/部署/验收；预估 26.5 人日。**本次实测发现并登记**：P9 frontend-dist 卷未接产物（80 端口实际为 nginx 默认页，M6-6.3 只验证 200）、P10 答辩脚本 §14 权重 payload 与后端不一致、P11 dev 库 `ACC_*` 测试残留；新增 D31~D34（前端范围/异步对账模型/知识库与权重页降级/产物卷修复与离线构建），F1~F6 全部 ⬜ | ZCode（前端计划会话） |
| 2026-10-17 | **F1 完成（工程基座 + 认证 + 应用外壳）**：F1-1~F1-8 全部 ✅（产物 #18 交付）；Vite 5 + Vue 3 + TS + Element Plus + Pinia + Vue Router + Axios；设计令牌/三种布局/403/404、39 REST + 1 WS 类型与 API 骨架、auth store + 21 视图路由/3 重定向 + 角色守卫、登录注册（10001/10002/10003/42901 UI）、离线条/traceId/错误边界/懒加载兜底；`lint` 0/0、`type-check` 0 error、`test:unit` 34/34、`test:coverage` 通过、`vite build` 成功；5173 `/api` 登录与 `/ws` 101 代理实测通过；功能冒烟 16 项 + 4 档视口无横向滚动；证据留存 `frontend/docs/F1-验收记录.md` + 10 张截图；登记 D35/D36、P14/P15；F1 状态 ✅，下一里程碑 F2 | ZCode（F1 开发会话） |
| 2026-10-17 | **后端验收修复 Phase 0~2 完成（FIX-01~08，分支 fix/backend-acceptance-20261017）**：依据《后端验收检查报告_20261017》（P0×2/P1×6）与《后端修复计划_20261017》执行。**FIX-01**（0610eb1）真实 Provider 补发 Authorization Bearer 头 + stub 断言头/401 降级两用例；**FIX-02**（16b6c51）frontend 初始化容器强制覆盖 frontend-dist 卷（P9 关闭，新卷/旧卷双验证页面含产品名）；**FIX-03**（116a1a8）WS 心跳发 PingMessage、超时 4408 与鉴权 4401 区分、pong-timeout/heartbeat-interval 配置化（3 单测对旧码红灯 + WebSocketLifecycleIT 9s 存活）；**FIX-04**（0f32b24）WS/HTTP Origin 白名单配置化（prod 含 80 两源），并发现 HTTP CORS 全局拦截 WS 握手 → CORS 收窄 /api/**（WebSocketOriginIT 同源 101/5173 回归/外部 403）；**FIX-05**（bf616f2）TurnEngine applyFollowup/applyAdvance 先 CAS 后写入、失败回滚（TurnEngineTerminalRaceIT 4 用例对旧码红灯：finish/abort/timeout 交叉无终态后消息/轮次漂移/重复报告）；**FIX-06**（26ff069）Prompt 历史过滤未来主问题（PromptHistoryIT 红转绿）；**FIX-07**（e24caef）V7 迁移 + 报告逐题证据落库，getReport/evidenceOf 不再调 AI（ReportEvidenceIT 3 用例含旧报告回填一次）；**FIX-08**（1e9a9b8）时长落库 + recoverOnStartup 按真实时长 + InterviewRecoveryService 重投 PROCESSING_AI（SessionDurationRestartIT @DirtiesContext 真实重启 / ProcessingRecoveryIT 双投幂等）。V7（question_evidence_json、planned_duration_minutes、ability_record 去重+uk_ability_source_skill）先测试库后 dev 库，迁移前双库 mysqldump 备份至仓库外。Gate 2：JDK17 `mvn -B verify` **134/134 全绿**（基线 114 + 新增 20），JaCoCo 89.36%；compose 栈端到端：同源 WS 101 + 95.4s 存活（4×PING 回 PONG 不关闭）+ 外部 Origin 403 + 页面内容 + /api 401。登记 D37（难度口径 B 方案）；P9 关闭，P10/P11 转 Phase 3（FIX-19）；#6/#14 按 D5 改判"协议级通过、真实 key 待环境验证"（不宣称 15/15）。Phase 3/4（FIX-09~20）待确认后继续 | ZCode（后端验收修复会话） |
| 2026-10-17 | **F2 完成（面试主流程：文字 + WS + 倒计时）**：F2-1~F2-8 全部 ✅（产物 #19 交付）；新增首页/岗位列表/岗位详情/面试设置/面试房间 5 页，`stores/interview` + `useInterviewRoom` + 原生 `useWebSocket`（1/2/4/8/15s × 8 重连、4401 不重连、断线 2s 轮询）+ `useCountdown` + `useInterviewCapabilities` + `utils/round/draft` + 7 个 interview 组件；文字作答支持 IME、Ctrl/Cmd+Enter、乐观气泡、失败保留、10005 刷新、草稿恢复；finish/abort 二次确认与 FINISHED/TIMEOUT/ABORTED 终态；`lint/type-check` 0/0、单测 **91/91**（19 文件，F2 新增 57）、coverage 59.32%、build 成功、Playwright E2E **6/6**（首页导航/首页接口降级/文字闭环+刷新/中止+终态刷新/跨标签页结束/WS 断线轮询）；1440/1024/768/390 无横向滚动、0 pageerror；12 张截图；登记 D39/D40、P16（按钮样式修复）/P17（测试数据清理）；demo01 历史恢复 7 场；F2 ✅，下一里程碑 F3 报告+历史 | ZCode（F2 开发会话） |
| 2026-10-17 | **F1 视觉升级（计划 v1.1 液态玻璃）**：新增 `AppBackdrop`（渐变 + 4 光斑 + 网格 + 颗粒）与 `GlassPanel`（blur/saturate/高光/多层阴影）；改造认证页品牌区/表单卡片、Student/Admin Shell 侧栏顶栏、403/404、ErrorState/TraceIdText/LoadingSkeleton、Element Plus 输入/按钮/下拉/弹窗/MessageBox/离线提示条；新增玻璃设计令牌（§6.7）与视觉规范（§8.3.1）、F1-3 交付与验收项 26、R-F18、D38；提供 `@supports`/`prefers-reduced-transparency`/`prefers-reduced-motion`/打印白底降级，零新增依赖；11 张液态玻璃截图；`lint/type-check/test:unit/build` 复跑全绿 | ZCode（F1 视觉升级会话） |
| 2026-10-17 | **F3 完成（报告与历史）**：F3-1~F3-6 全部 ✅（产物 #20 交付）；新增报告页/历史页、`stores/report`（缓存 + 10004 轮询 1s→2s→3s/60s + finish 幂等重试 + 隐藏暂停/恢复 + 账号切换清空）、`useEchart`/`usePagination`/`useAudioReplay`、`utils/report`、ScoreRing/RadarScoreChart/DimensionBars/EvidenceAccordion/PaginationBar；历史服务端分页 10/20/50 + 当前页状态筛选 + page/size/status URL 同步；`lint/type-check` 0/0，单测 **133/133**（27 文件，F3 新增 42），coverage **68.31%**，build 成功（ReportView 懒加载 157.58KB gzip），Playwright E2E **10/10**（F2 6 + F3 4：完整报告/10004 自动恢复/clock 60s 重试/历史分页筛选）；16 张截图；测试数据清理后 demo01 历史 7 场；登记 D41/D42、P18；F3 ✅，下一里程碑 F4 | ZCode（F3 开发会话） |
| 2026-10-18 | **F4 完成（语音 + 成长 + 推荐 + 个人中心）**：F4-1~F4-7 全部 ✅（产物 #21 交付）；新增 `useAudioRecorder`/`useSpeechRecognition`、AudioRecorder/TranscriptPanel/AudioAnswerPanel、GrowthLineChart/GrowthView、RecommendationView、ProfileView、`utils/audio|growth|url`；房间支持录音/实时转写/手工降级/音频提交/受保护回放与录音离开确认；成长曲线 time 轴多技能 + 岗位切换；推荐 Top3/资源/错题/外链安全/下场建议；个人中心资料保存与退出；`lint/type-check` 0/0、单测 **176/176**（35 文件，F4 新增 43）、coverage **72.13%**、build 成功、Playwright E2E **15/15**（F2 6 + F3 4 + F4 5）；9 张截图、0 pageerror、1440/390 无横向滚动；测试数据清理（e2e/截图用户全部删除，最后一轮 20 场会话，demo01 历史 7 场）；登记 D43~D45、P19（真实麦克风待人工复验）/P20（测试数据清理）；F4 ✅，下一里程碑 F5 管理端 | ZCode（F4 开发会话） |
| 2026-10-18 | **F5 完成（管理端 7 页）**：F5-1~F5-8 全部 ✅（产物 #22 交付）；看板四卡 + 近 7 日柱线（null 断点/双轴）；题库 CRUD + 筛选分页 URL 同步 + 40003 冲突覆盖/放弃 + 逻辑删；岗位/技能权重动态行 + 三组评分权重实时校验/回读 + `?tab=weights` 与 `/admin/evaluation` 别名；资源 CRUD/下架；用户搜索/启停/自禁用保护；知识库新增/重建并明确无列表；`lint/type-check/format:check` 0/0、单测 **214/214**（40 文件，F5 新增 38）、coverage **76.54%**、build 成功、Playwright E2E **20/20**（F2 6 + F3 4 + F4 5 + F5 5）；10 张截图、0 pageerror、1440/390 无横向滚动；登记 D46、P21；测试数据清理后 demo01 历史 7 场；F5 ✅，下一里程碑 F6 | ZCode（F5 开发会话） |
| 2026-10-18 | **F6 完成（质量/部署/验收，F1~F6 全部交付）**：F6-1~F6-6 全部 ✅（产物 #23 交付）；新增 API 模块单测 17 用例（39 函数），单测 **231/231**（41 文件）、覆盖率行 **90.09%**/分支 **82.85%**（70/60 阈值固化）；E2E 新增 E2E-01 并全套 **21/21**（首轮 49.2s、verify 42.7s）；契约检查 **39/39 REST + 7/7 错误码**（`artifacts/contract-check.json`）；Dockerfile 多阶段 + 产物卷 + Nginx gzip/缓存：80 页面含产品名、JS/CSS 200+gzip、SPA fallback、favicon 200、`/api` code=0、`/ws` 101、frontend `Exited (0)`、离线叠加栈可启动；frontend README/根 README/答辩脚本（P10 修正）/f6 15 张截图；`qa/cleanup_e2e_data.sh` 后 2 岗位/启用 2/demo01 7 场/30 场；修复 P22/P23（nginx root、favicon 权限）、规避 P24（npm 源）；登记 D47~D49；`npm run verify` 全绿，`npm audit --omit=dev` 1 moderate ECharts（无修复，记录） | ZCode（F6 质量/部署/验收会话） |
| 2026-10-18 | **后端验收修复 Phase 3/4 完成（FIX-09~20）**：依据《后端修复计划_20261017》§3 执行。**FIX-09**（45f5b2f）登录限流只统计失败+成功清零（D2）、trust-proxy 只信 Nginx X-Real-IP、Lua 原子计数，Nginx 覆写 XFF；**FIX-10**（fc84f58）safe log_format 不记 query + /ws error_log crit 抑制 error log token 旁路（实测发现）；**FIX-11**（fa1a889）7+2 类协议异常映射（40400/40501/41501）+ 5 接口分页 @Min/@Max + StatusUpdateRequest；**FIX-12**（7601f2e）掌握度真幂等——并发实测为 InnoDB 死锁，改为事务外退避重试+逐条捕获+报告败者 waitForReport；**FIX-13**（66baaf0）D37 口径注解（追问难度/提示强度）；**FIX-14**（bad4365）match 三路命中（stem/技能名/种子词），全中文高分 ≥75；**FIX-15**（9d4c006）检索严格(2 词 AND)→宽松(4 词 OR)回退；**FIX-16**（ade58a6）评分暂存 2h 定时清理 + Provider 会话状态 release/1h 淘汰；**FIX-17**（2da070b）enforcer [17,25)+README JDK 检查；**FIX-18**（2f2b46b）管理端入参校验/positionId 存在性/并发注册 10001；**FIX-19**（bbdddce）cleanup --yes/离线演练内容断言/前端契约补协议码/P10 交叉验证；**FIX-20**（f8d4db0+）Gate 3 全绿 + verify_compose_acceptance.sh PASS 13/13 + verify_real_provider_auth.sh PASS + 离线演练复跑 13/13 + 《验收自检 v2》《修复验证记录》。用户决策：无真实 qwen key（D5，#6/#14 协议级通过不宣称 15/15）；离线演练确认执行。偏差与发现见修复验证记录 §7（error log 旁路、死锁收敛、bash3.2 全角变量名等 6 项） | ZCode（后端验收修复会话） |
| 2026-10-26 | **简历功能后端 R1 完成（R1-1~R1-5，产物 #25 规划三件套登记 + #26 R1 交付）**：pom 增 poi-ooxml 5.3.0/pdfbox 3.0.3，`app.resume.*` 五项配置绑定 `ResumeProperties`，ResultCode +10006~10010；Flyway **V8**（resume/resume_analysis 两表 + interview_session.resume_id 可空列）空库 V1→V8 与存量库 V7→V8 双路径验证通过，dev/测试库已迁 V8（dev 迁移前 mysqldump 备份）；新增 `resume` 包（Resume/ResumeAnalysis/ResumeStatus 实体、2 Mapper、ResumeStorageService、ResumeTextExtractor 四格式魔数+抽取+护栏、ResumeService 上传/列表/详情/默认/删除/配额/归属、ResumeController 5 端点、5 个 VO/DTO），InterviewSession +resumeId；测试新增 39 用例（ResumeTextExtractorTest 19、ResumeStorageServiceTest 7、ResumeQuotaTest 5、ResumeUploadIT 8，共享 ResumeFixtures 内存生成 PDF/DOCX 夹具），JDK17 `mvn verify` **205/205 全绿**、JaCoCo 行覆盖 89.94%；api.http 增 R-01/01b/01c/02/03/06/07 + `qa/samples/{resume_demo.md,resume_short.txt}`，curl 对 dev 后端冒烟全部符合协议；登记 D50~D56（R1 边界/@TableLogic/魔数落位/fail_reason 前缀/分页 40002/V8 DDL 细节/配置承载）；环境：colima 本次重新拉起，18080 冒烟后释放。下一步 R2 简历分析 | ZCode（简历功能 R1 开发会话） |
| 2026-10-26 | **用户级 AI 服务配置全栈完成（V9，个人中心子页面，产物 #27）**：Flyway **V9**（user_ai_config 单表，每人至多一条 uk_user_id，dev/测试库均已迁移）+ `aiconfig` 包（实体/Mapper/Service/Controller + 3 DTO：GET/PUT/DELETE `/api/users/me/ai-config` + POST `/test`，ResultCode +10011，apiKey 只回掩码）+ `common/util/SecretCipher`（AES-256-GCM，密钥 `APP_CIPHER_KEY` 空=开发密钥 WARN、非法/长度不符 fail-fast）；ai 包改造：`AiEndpoint` 值对象 + `OpenAiCompatibleProvider` 构造参数 AiProperties→AiEndpoint + `AiProviderFactory`（配置组合缓存 ≤32）+ `RoutingAiProvider`（ctx.userId 路由，sessionDelegates 双释放 + 1h 淘汰，FIX-16 语义保持）+ 三 Context 增 userId（TurnEngine×2/ReportService×2 注入）+ `AiConfig` 装配路由模式——**面试主链路零改动**；前端 `/profile/ai-config` 子页面（掩码回显/Key 留空保留/连通性测试/清除配置/密钥不可解提示）+ ProfileView 入口卡 + 路由与 guards 管理员豁免 + `api/aiConfig`/`types/aiConfig`/模块单测；JDK17 `mvn test` **226/226 全绿**（新增 21：UserAiConfigIT 4 / UserAiConfigServiceTest 10 / SecretCipherTest 3 / RoutingAiProviderTest 4，另 OpenAiCompatibleProviderTest 构造点适配 AiEndpoint）；`npm run check` 全绿；Playwright `ai-config.spec` **3/3**（修复一个前端缺陷：未配置态后端 data 缺省返回 undefined 被当作"已配置"，load 处归一 `?? null`；e2e 同时等 loading 结束再填写）；环境：后端 18080 本地起服冒烟，完毕即停。登记 D57~D60。下一步 R2 简历分析（ctx 带 userId 自动纳入用户级路由） | ZCode（用户级 AI 配置开发会话） |
| 2026-10-26 | **简历功能后端 R2 完成（R2-1~R2-5，产物 #28）：简历分析闭环**——上传即异步分析至 ANALYZED，R-04/R-05 接口交付。新增 `ResumeProfileParser`（PII 三类脱敏幂等 + 板块分段 + 技能识别（46 词条典∪岗位技能，最长匹配/分层词）+ 项目/教育/经历抽取 + toDigest 契约）、`ResumeScoreCalculator`（clamp/缺维补 40/加权总分/**建议 riskLevel 按分数重算**+HIGH→MEDIUM→LOW 排序+3~8 约束+不足补齐）、`ResumeAnalysisService`（`@Async("aiExecutor")` 编排，事务内 delete+insert 覆盖、条件更新并发兜底，`[PARSE]`/`[AI]` 失败前缀）；`AiProvider` +`analyzeResume`，Mock 六维规则引擎（§6.6 权重表逐行落地、确定性、issue 带可解释信号）、OpenAiCompatible（PromptBuilder 分析 Prompt + 缺维降级 + provider 自报 qwen/mock）、RoutingAiProvider 按用户路由；`ResumeController` +R-04（10006/10007/10008/40401 状态映射）/R-05（覆盖重分析+10006 挡并发），异步触发在 Controller 事务提交后（跨 Bean 代理）。测试新增 **37** 用例（ResumeProfileParserTest 14 / MockResumeAnalyzerTest 7 / ResumeScoreCalculatorTest 9 / OpenAiCompatibleProviderTest +3 / ResumeAnalysisFlowIT 4），ResumeUploadIT 防抖改造（二态断言+轮询终态+状态固定注入），4 个测试桩 Provider 补委托；修复一处正则缺陷（`专业?`→`(?:专业)?`）；JDK17 `mvn verify` **263/263 全绿**、JaCoCo 行覆盖 **91.03%**；api.http 增 R-04/R-05。登记 D61~D64（解析器词典内置化/熔断键空间隔离/异步触发点/IT 防抖）。下一步 R3 个性化面试 | ZCode（简历功能 R2 开发会话） |
| 2026-10-26 | **简历功能后端 R3 完成（R3-1~R3-6，产物 #29）：个性化面试闭环**——带 resumeId 创建 → 偏好组卷 → 题干改写（降级保底）→ 追问注入 → 报告对比。`CreateInterviewRequest`+resumeId（40401→10009 校验链）；`PaperAssembler` 四参重载（带内①命中∧未覆盖②命中③未覆盖④随机，PROJECT 命中保底，零命中回退，同种子与三参逐题一致）；`AiProvider`+personalizeQuestions（Mock 模板拼接/OpenAiCompatible 批量 JSON+isValidFor+三级降级/Routing 会话路由）；`InterviewService.start` 组卷→改写→复核→落库改写文本（question_id 不变），任何失败整场原题干；`TurnEngine` 注入 resumeDigest+questionType，Prompt 追加简历要点段（null 逐字节不变），Mock PROJECT 轮项目深挖池 3 模板；`ReportService` 简历 vs 实测对比条目（<60 弱项/≥80 强项，≤2 条/侧）；R-08 focus-skills（ResumeSkillMatcher 统一口径）+ R-09/R-10 增量字段。测试新增 **24** 用例（PersonalizedPaperAssemblerTest 9 / MockPersonalizeTest 7 / PromptBuilderResumeTest 3 / PersonalizedInterviewIT 5），JDK17 `mvn verify` **287/287 全绿**、JaCoCo 行覆盖 **90.36%**；api.http 增 R-08~R-10。登记 D65~D68。下一步 R4 测试与收口（qwen 冒烟脚本、文档/演示收口） | ZCode（简历功能 R3 开发会话） |
| 2026-10-26 | **简历功能后端 R4 完成（R4-1~R4-4，产物 #30，简历计划后端任务全部交付）**：R4-1 `mvn -B verify` **287/287 全绿**、JaCoCo 行覆盖 **90.36%**（≥60% 门禁通过）；R4-2 交付 `qa/verify_resume_feature.sh` 并 **PASS**——本地五路 stub（Bearer 精确鉴权 + 按 Prompt 类型应答带标记 JSON，personalize 从 Prompt 解析 questionId 保证一一对应）+ 独立库后端（AI_PROVIDER=qwen 指向 stub），18 项断言（上传→ANALYZED、六维/总分/建议风险降序契约、provider=qwen、PII 明文零残留、focus-skills 结构、R-09/R-10 个性化回显与首题真实改写且 questionId=22 保留、5 轮收卷、报告 stub 标记 +「简历中的 Spring Boot 经受住了追问验证」对比条目）+ stub 侧 43 次调用 Authorization 全部精确 Bearer；修复脚本对 profile JAVA_HOME=JDK25 的强制 JDK17 处理；R4-3 文档四处收口（backend/README 51 REST/11 表/287 用例/§3.1 简历演示/配置与 FAQ；根 README 简介/进度表 R1~R4+V9/技术栈/快速开始；进度记录本表；api.http 46 路径一致性复核全过）；R4-4 答辩演示脚本 +第 16 步简历环节（16.1~16.4 API 主路径 + PII 证明 + 故障预案，mock 离线可完整演示）。登记 D69（冒烟 stub 设计）。**简历分析与个性化面试后端 R1~R4 全部完成；前端页面另行排期** | ZCode（简历功能 R4 收口会话） |
| 2026-10-27 | **文档体系整合（13 → 4，纯文档操作，代码与数据零改动）**：将 `开发计划/` 下 13 份文档整合为 4 份——①《开发方案》（2087 行，**重写**：系统实现方案 + 简历总体方案 + 接口协议按基线 §1~§20 编号融为一体，简历分析=§6.8、个性化面试=§6.5、库表扩至 12 张、接口扩至 51 REST、新增 §10.7~§10.9 与 §20.2/§20.3，附原章节对照表附录 A）；②《开发计划》（4589 行，后端 M1~M6 / 前端 F1~F6 / 简历后端 R1~R4 三篇**原文保留**仅改篇标题）；③《验收与质量记录》（2125 行，AI 抽测/自检 v1/检查报告/修复计划/修复验证/自检 v2 六篇按时间线**原文保留**，头部置终态结论）；④本文档保持独立（唯一进度事实源）。原 12 份文档已删除（git 历史可溯）；全仓库指向旧文档名的链接同步更新（根 README 仓库结构树与进度节、答辩演示脚本、backend/frontend README、F1~F6 验收记录）；本文头部基线指向、产物 #1/#25 与简历里程碑引用同步修订 | ZCode（文档整合会话） |
| 2026-10-29 | **简历功能前端 RF1/RF2 完成（产物 #31/#32）**：RF1 契约基座——`types/resume.ts` 契约、`BUSINESS_CODE` 10006~10010、`CreateInterviewPayload.resumeId`/`InterviewDetailVO.resumeId/resumeFileName/personalized` 可选增量、8 个 `api/resume.ts` 函数（上传 FormData/超时/signal）、`utils/resume.ts`（4 格式与 10MB 校验、`.doc` 特判、失败前缀、风险分组、对比拆分、六维雷达）、`useResumePolling`（串行 2s、60s、Abort、隐藏暂停、连续错误上限、40401 致命）、`/resumes`+`/resumes/:id` 路由与“简历管理”菜单；RF2 简历管理页——`ResumeUploadPanel`（可选岗位/拖拽/点击/进度/提交锁/校验）、`ResumeStatusTag`、`ResumeCard`（状态/分数/默认/操作）、`ResumeListView`（服务端分页 10/20/50 + URL 同步与非法值回写、空/错/骨架/traceId、上传后第 1 页刷新 + 列表 2s 轮询、FAILED 不误报成功、10010 就地清理入口、设默认/删除二次确认与页边界回退/重新分析/可见性暂停）。测试：RF1 新增 29、RF2 新增 21，全量 **282/282** 全绿；覆盖率行 **91.41%** / 分支 **84.2%**（阈值 70/60）；`lint`/`type-check` 0/0、`build` 成功；Playwright 以 mock API 在 1440/1024/768/390 四档验证 0 横向滚动、0 pageerror，并核对 FAILED 分支，10010 由组件/视图测试覆盖。登记 D70~D72。RF3~RF5（详情/个性化/契约 E2E）仍待开工，README/E2E/契约脚本/testid 补全随 RF5 收口 | ZCode（简历功能前端 RF1/RF2 会话） |
| 2026-11-05 | **简历功能前端 RF5 完成（产物 #35，RF1~RF5 全部收口）**：RF5-1 新增 `e2e/resume.spec.ts` 3 条真实后端用例（E2E-RF-01 UI 上传→列表轮询→详情六维/建议→设默认→删除；E2E-RF-02 短文本 FAILED 可读原因/`[PARSE]`/重传入口；E2E-RF-03 API 准备 ANALYZED→设置页开关/focus-skills→创建→房间标签与来源），全量 Playwright **27/27**（38.3s）；本 spec 使用独立 `e2e_*` 学生、afterAll 删除全部简历，避免配额污染。RF5-2 `scripts/contract-check.mjs` 增加 RF01~RF15 共 **15** 条简历断言（R-01/R-02 Page 与 size=51→40002/R-03/R-04/R-05/R-06/R-07 删除后 40401/R-08/R-09 个性化与基线无 resumeId/R-10/FAILED→10008→创建 10009/PII），汇总 REST **39/39** + 简历 **15/15** + 错误码 **7/7**、失败 0，写 `artifacts/contract-check.json`；脚本自动清理临时简历/会话。RF5-3 新增 `scripts/rf5-visual-check.mjs`：1440/1024/768/390 四档、列表/详情/个性化设置 **16/16** 项无横向滚动；`.doc` 校验提示；个性化报告对比卡 1 强 1 弱非空态；普通房间 0 标签/0 来源、普通报告 0 对比卡；详情 DOM 与 API 无样例手机号/邮箱；0 pageerror；截图 **18** 张入库 `frontend/docs/screenshots/rf/`，结果写 `artifacts/rf5-visual-check.json`。RF5-4 更新 `docs/RF-验收记录.md`（新增 §6）、frontend/根 README、本文；RF5-5 `npm run check` 全绿（lint/type-check 0/0、57 文件 **333/333**、行 **91.84%**/分支 **84.66%**、build 成功）。登记 D77（本机 MySQL 8.0.36/Redis 7.2.5 直跑等价环境，Docker daemon 不可用）、D78（可选 E2E-RF-04 由真实后端视觉脚本+组件测试覆盖）、D79（附录 B testid 命名映射）。**简历功能前端 RF1~RF5 全部完成** | DeepSeek Harness（简历功能前端 RF5 会话） |
| 2026-11-05 | **简历功能前端 RF3 完成（产物 #33）**：`ResumeDetailView` 以 R-03 为唯一事实源，2s 串行轮询、ANALYZED/FAILED 停止、40401 空态、路由 ID 变化/卸载 abort；ANALYZED 缺 analysis 补 R-04（10006 继续轮询，非 10006 页面内 warning）；`ResumeScorePanel`（总分整数环/Provider/summary/六维条）、`ResumeRadarChart`（固定顺序、缺维不补 0、<3 维不画图）、`ResumeSuggestionGroup`（HIGH→MEDIUM→LOW、默认展开策略、空态）、`ResumeAnalysisProgress`（等待秒数/60s 超时）与摘要折叠；失败态区分 `[PARSE]`/`[AI]`/未知原因，R-05 后清空旧结果重新轮询、10006 提示、删除二次确认含历史报告说明；设默认仅 ANALYZED。测试：RF3 组件 13 + 详情 14 = 27 条，另 ScoreRing precision 1 条；全量 **314/314** 全绿，覆盖率行 **91.46%** / 分支 **84.6%**，`lint`/`type-check` 0/0、`build` 成功；真实后端（MySQL/Redis + dev 18080 mock）以 `qa/samples/resume_demo.md` 得 80 分/六维/4 条建议，`resume_short.txt` 得 FAILED `[PARSE]`，R-05 回 ANALYZED、设默认回显、40401 空态，1440/390 无横向滚动、0 pageerror，截图 4 张入库；本轮 2 份简历已删除（列表 0）。登记 D73/D74，D71 关闭、D70 维持；RF4~RF5 仍待开工 | DeepSeek Harness（简历功能前端 RF3 会话） |
| 2026-11-05 | **简历功能前端 RF4 完成（产物 #34）：个性化面试闭环**——RF4-1 设置页新增“个性化面试（可选）”区块：开关开启才 `listResumes({page:1,size:50})`、只列 ANALYZED、按 `isActive→第一份` 回选，关闭时清空选择且创建 payload **不含 `resumeId` 键**；无 ANALYZED 时内联空态 + “去上传简历” CTA 且禁用提交。RF4-2 `getFocusSkills(resumeId, positionId, signal)` 展示命中技能（名称+权重+matchedTerms）、缺口技能（“简历未体现”）与命中率；每次请求独立 AbortController + `focusSeq` 序号，简历/岗位变化即作废旧请求；40401 清空选择并刷新列表、40001 提示参数、其他错误固定“预览暂不可用，不影响创建面试”，均不阻塞提交。RF4-3 创建 10009 就地提示并刷新简历列表、40401 清空失效简历并刷新，成功沿用 `autoStart` 进入房间；普通面试 40401 仍走原岗位错误。RF4-4 房间头部 `personalized=true` 显示“个性化面试”标签与“来源：{resumeFileName}”，文件名缺失降级“来源简历已删除或不可用”，普通面试零新增 DOM。RF4-5 新增 `components/report/ResumeComparisonCard.vue`：仅 `detail.personalized===true` 时按 `简历中的 `/`简历中自述掌握 ` 前缀拆分报告 strengths/weaknesses，原亮点/不足卡只渲染剩余条目并同步计数，两类都为空时展示稳定空态；普通报告完全不拆分、不渲染卡片。RF4-6 新增 Setup 7 / Room 3 / Report 4 / 对比卡 5，共 **19** 条测试；全量 **333/333** 全绿，覆盖率行 **91.84%** / 分支 **84.66%**（阈值 70/60），`lint`/`type-check` 0/0、`build` 成功。视觉（mock API + 系统 Chrome）：设置页命中率 60.0%/Java 命中/Redis 缺口、房间标签与来源、报告对比卡 1 强 1 弱且原卡片无重复；1440/390 均无横向滚动、0 pageerror/0 console error，截图 6 张入库。登记 D75（创建 40401 简历/岗位共用错误码，个性化路径按计划清空简历选择）、D76（R-08 失败不阻塞创建）；RF5（正式 E2E/契约/README/最终视觉收口）仍待开工 | DeepSeek Harness（简历功能前端 RF4 会话） |
| 2026-11-30 | **向量 RAG 改造阶段一实施（产物 #36 规划登记 + #37 交付；代码完成但环境待验证）**：登记《开发计划/向量RAG改造/》公共契约与四份阶段文档；实施 P1-01~P1-06——`RagProperties`（28 键、分模式校验、嵌套级联）、独立 `ragEmbeddingWebClient` / `ragQdrantWebClient`、`OpenAiCompatibleEmbeddingProvider`（批次 / 顺序还原 / 校验 / 可分类异常 / 不含 Key 的 fingerprint / 不重试）、`KnowledgeSegmenter`（规范 hash、≤800 整段、700/800/80 切分、UUID v5 稳定 point ID）、`QdrantVectorStore`（collection + payload 索引、wait=true、按版本删除、过滤查询、分页 scroll、别名原子切换）、Flyway **V10**（knowledge_chunk 三列 + knowledge_index_job / knowledge_index_task；空库与存量双路径在独立临时库验证；dev / 测试库已迁，迁移前备份）、`KnowledgeIndexService`（游标扫描、hash 回填 / 修复、写入后复核、恢复、熔断、逐来源对账）、独立索引命令 `qa/rag_index.sh build/verify/alias-inspect`、Qdrant v1.20.2 进入三个 Compose、`.env.example` 28 键。JDK17 `mvn verify` **377/377 全绿**（基线 287 + 新增 90）、JaCoCo 行覆盖 **89.95%**（门禁通过）；显式开关下真实 Qdrant **13/13、0 跳过**（含容器重启）；三条 Compose 解析通过；全文模式在 Qdrant 停止、Embedding 为空时正常启动（探针 0 连接）；管理端新建知识的 hash 与 Python 独立实现复算一致。过程修复的真实缺陷：约束未级联、缺字段误分类、hash null 折叠、清理误删更高版本（D82）、恢复不重试失败来源（D86）、报告缺中止错误码与口径混写（D85）、CLI 非 Web 约束只在 main。**事故 P25**：stub 演练因 jar 无 test 配置误连 dev 库，已撤销副作用并核对，新增护栏 D84。**未验证**：真实 Embedding 与实际库真实构建（无 Key，P26）。登记 D80~D89、P25~P27；阶段一文档 §3 / §4 / §6 / §7、公共契约 README、阶段二入口提示、backend/README 与根 README 已同步；代码未提交 | ZCode（向量 RAG 改造阶段一会话） |
| 2026-12-01 | **向量 RAG 改造阶段二实施（产物 #38；代码完成但环境待验证）**：完成 P2-01～P2-06，新增结构化检索结果、题目主导 query-v2、向量/全文编排、alias/维度/成功构建 profile 校验、MySQL 原文与版本/hash/段落校验、来源去重和上下文预算；TEXT/AUDIO 复用同次检索供评分与追问，实际展示题干/当前追问/ASR 有测试；SQL MAX_EXECUTION_TIME 毫秒 hint + JDBC networkTimeout，取连接与 TLS 关闭有预算；日志只记检索元数据。新增 10 类/63 用例。JDK 17 `mvn -B -o verify` **BUILD SUCCESS：440 项测试，426 项通过、14 项按显式 Qdrant 开关跳过，0 失败/0 错误**；JaCoCo 报告总体行覆盖 **90.49%**，原有 ≥60% 门禁通过，后端 jar 打包成功。 显式真实 Qdrant + Stub 在线链路和 SQL 定向 **4/4、0 跳过**；临时来源/任务/collection/alias 已清理，实际库仍 44 行/hash 全空，未切业务别名。记录 D90～D93、P28/P29；真实 Embedding 缺 Key、实际 query-v2 索引与真实语义质量待验证，默认 fulltext、worker=false，阶段三未开始；代码未提交 | Codex（向量 RAG 改造阶段二会话） |


### 2026-12-01 向量 RAG 第三阶段实施与交接

完成 P3-01～P3-06（产物 #39），继续复用 V10，无历史迁移变更。原文与 job/task 同事务；提交后刷新词典；无配置 NOT_CONFIGURED，配置完整但 worker 关闭 PENDING。数据库唯一键控制全量构建；每页 100 来源事务落扫描任务/游标；独立 1 线程/有限队列领取任务，owner/递增 token/有效期控制续租与确认。持久化 5/30/120/600 秒退避、上限 5 次外部尝试、Retry-After 封顶 600 秒、永久错误失败；手工仅重排 FAILED tasks 并保留成功计数。内部版本同步支持 UPSERT/DELETE，旧删除不影响更高版本；CLI cleanup 默认只读预览，显式 apply 按 UUID 清理。

ADMIN 三接口与原 FULLTEXT 接口并存、10012 冲突/40401/40301 经过验证。管理端保存与索引分开展示、任务 ID 查询/重试、扫描期计数与扫描后百分比、2 秒起退避/60 秒可见时间预算/隐藏暂停/卸载取消。真实日志复核修复了认证对象进入新接口审计参数的问题，回归断言只记录操作元数据。

验证：默认 `mvn -B -o verify` 469 项（452 通过/17 按 Qdrant 开关跳过）；审计修复后最终 `RAG_QDRANT_IT=true RAG_P3_WRITE_REPORT=true mvn -B -o verify` BUILD SUCCESS，469 项（468 通过/1 未提供容器重启开关跳过），0 失败/错误，JaCoCo 行覆盖 90.53%、门禁通过。前端 `npm run check` 343/343、行覆盖 91.61%/分支 84.49%、构建通过；真实管理端 E2E 1/1；契约 39/39 REST + 15/15 简历 + 7/7 错误码 + 5/5 向量；CLI dry-run/apply 实跑通过。46 来源后台构建 RUNNING 期间，文字回答约 13.8ms 受理/50.1ms 完成 Mock 处理。所有 Embedding 为明确标注的本地 Stub，不代表真实语义评测。

环境：独立库 `ai_interview_p3_qa_20261201_1440`、独立 Qdrant 写目标与版本；正式 knowledge_active 未激活。清理和原全文 UI 最终回归见[阶段三 §7](向量RAG改造/阶段三_索引任务与管理端.md)。真实 Embedding URL/Key、query-v2 实际物理索引、阈值、质量评测/追平/冻结/切换与回滚留给阶段四；代码未提交。初次新增收尾命令曾因自动审批服务用量限制未执行，恢复后继续完成，不计为通过。


第三阶段收尾复核（2026-12-01）：原知识库新增/FULLTEXT 重建页面 E2E **1/1** 通过（最终 jar，worker=false，无 Embedding 配置）；前端最终 format:check 通过。本次 QA 库 10 个 job 全部 SUCCEEDED，6 个独占 Qdrant collection 与临时 QA 库已清理；临时后端/Stub 已停止。实际库仍 44 条知识、44 条 hash 为空，正式别名清单仍空。证据见 `ai-interview/qa/rag/p3-cleanup-environment.json`。阶段三真实环境验证与阶段四语义评测/激活仍待真实平台 Embedding 配置。

### 2026-12-01：向量 RAG 第四阶段实现与可运行验收

状态：**代码完成，真实语义与正式部署验收待配置**。用户选择先完成实现和可运行验收；没有真实平台 Embedding Key/URL，默认仍 fulltext、worker=false，正式 alias 未切换。

交付 154 条冻结合成数据（dev 105/test 49，14 项技能）、实际 Java 三模式评测、分层向量/降级/Recall/Hit/MRR 指标、开发分数分析与一次留出门禁；独立 Compose 离线脚本；带维护确认/排空/profile/expected-old/命名锁/逐来源对账的 activation-check/activate 和回滚手册。在线拒绝 alias/write-target 不一致，对账增加 payload 岗位/状态/段号/正文检查。legacy 与改造前提交核对，保留整段 answer-only 提词，未用当前截断路径压低旧基线。

最终 JDK17 + 真实 Qdrant `mvn -B -o verify`：483 项，482 通过、1 共享容器重启项跳过、0 失败/错误，行覆盖 88.61%，≥60% 门禁通过；前端 check 343 单测、完整 E2E 28/28、契约 REST39/简历15/向量5/错误码7 全通过；故障矩阵 121/121。隔离离线 13/13，Qdrant 停机时业务闭环可用，启动/业务向量调用均 0。CLI 44 来源/44 段构建、维护态首次激活和 query-v2 协议通过；切换后新知识写新目标、回滚补齐旧目标通过，均为本地 Stub + 真实 Qdrant 协议证据。

开发集最终 legacy Recall@5 0.273684，上下文全文 0.631579，负召回均 0/10；全文预热后 315 次 P95 5.336ms。没有真实向量提升数字，不把这些全文/Stub 数据当作真实语义或真实性能门禁。49 条留出未用于正式检索评测/调参。原幂等测试短时间账号后缀撞名已修为 UUID；新增 payload 测试夹具的版本/hash 映射错误已修正，最终全量重新通过。

测试后端/Stub、4 个精确独占 collection 和独立评测库已清理；离线项目停止且保留专属卷；原业务库仍 44 知识/44 空 hash，正式 knowledge_active 未绑定，dev 依赖持续运行。真实模型/阈值/正式留出、真实向量四场景性能与资源/30 秒索引时效、真实 JVM 强杀恢复及指定部署迁移仍待验收。代码未提交，保留此前阶段全部工作区修改。

入口：[第四阶段交接](向量RAG改造/阶段四_评测迁移与最终验收.md)、[完整结构化摘要](../ai-interview/qa/rag/reports/20261201-1903-verification.json)、[迁移与回滚手册](../ai-interview/qa/rag/迁移与回滚手册.md)。
