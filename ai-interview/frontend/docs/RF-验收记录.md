# 简历功能前端验收记录（RF）

> 依据《AI模拟面试与能力提升平台_简历功能前端开发计划.md》§8/§9。
> **当前状态（2026-11-05）**：RF1 ✅、RF2 ✅、RF3 ✅、RF4 ✅、RF5 ✅（简历功能前端全部交付）。
> 本文登记 RF1~RF5 的可复现证据；RF5 的正式 E2E、契约扩展、四档视觉收口与最终门禁见 §6。

---

## 1. 交付范围

| 里程碑 | 内容 | 状态 | 主要产物 |
|---|---|---|---|
| RF1 | 契约基座：类型/API/错误码/工具/轮询 composable/路由与导航骨架 | ✅ 2026-10-29 | `src/types/resume.ts`、`src/api/resume.ts`、`src/utils/resume.ts`、`src/composables/useResumePolling.ts`、路由/菜单（详情占位已由 RF3 替换） |
| RF2 | 简历管理页与上传闭环 | ✅ 2026-10-29 | `src/components/resume/{ResumeUploadPanel,ResumeStatusTag,ResumeCard}.vue`、`src/views/resume/ResumeListView.vue` |
| RF3 | 简历分析详情（轮询/六维/分级建议/重分析） | ✅ 2026-11-05 | `src/views/resume/ResumeDetailView.vue`、`src/components/resume/{ResumeAnalysisProgress,ResumeScorePanel,ResumeRadarChart,ResumeSuggestionGroup}.vue`、RF3 组件/页面测试、真实后端样例截图 |
| RF4 | 个性化设置、房间与报告增量（focus-skills/resumeId/对比卡） | ✅ 2026-11-05 | `SetupView.vue`、`RoomView.vue`、`ReportView.vue`、`components/report/ResumeComparisonCard.vue`、4 个组件/页面测试文件、RF4 截图 6 张 |
| RF5 | 契约/E2E/视觉/文档与最终验收 | ✅ 2026-11-05 | `e2e/resume.spec.ts`、`scripts/contract-check.mjs`（RF01~RF15）、`scripts/rf5-visual-check.mjs`、`artifacts/{contract-check,rf5-visual-check}.json`、`docs/screenshots/rf/rf5-*.png`（18 张） |

**边界**：未新增后端接口、未修改数据库/Provider；未引入新依赖；上传成功后按 D70 维持“列表第 1 页 + 2s 轮询”，用户从列表“查看详情”进入 `/resumes/:id`。

---

## 2. RF1 验收

### 2.1 任务勾选

| 任务 | 完成标准 | 结果 | 证据 |
|---|---|---|---|
| RF1-1 | type-check 通过；10006~10010 可用；resumeId/personalized 可选 | ✅ | `types/resume.ts` 全量契约；`BUSINESS_CODE` 10006~10010；`CreateInterviewPayload.resumeId?`、`InterviewDetailVO.{resumeId,resumeFileName,personalized}?` |
| RF1-2 | 8 个函数签名与附录 A 一致；无直接 axios；上传 FormData 正确 | ✅ | `api/resume.ts`；`api/__tests__/resume.spec.ts` 断言 URL/method/params/timeout/FormData/进度/错误透传 |
| RF1-3 | 文件校验、风险分组、前缀拆分、格式化用例全绿 | ✅ | `utils/resume.ts` + `utils/__tests__/resume.spec.ts`（16 用例） |
| RF1-4 | 2s 串行、终止、60s 超时、abort/隐藏暂停用例全绿 | ✅ | `useResumePolling.ts` + `composables/__tests__/useResumePolling.spec.ts`（10 用例，含 refreshNow/错误上限/40401/卸载） |
| RF1-5 | `/resumes`、`/resumes/1` 不白屏且受 STUDENT 守卫 | ✅ | `router/index.ts` 两条子路由继承 `/` 的 `requiresAuth + roles:['STUDENT']`；`StudentLayout` 新增“简历管理”；RF1 阶段的详情空态已由 RF3 真实详情页替换（见 §4） |

### 2.2 命令与结果

```bash
cd ai-interview/frontend
npx vitest run src/api/__tests__/resume.spec.ts \
  src/utils/__tests__/resume.spec.ts \
  src/composables/__tests__/useResumePolling.spec.ts
# 3 files / 32 tests passed

npm run lint        # 0 error / 0 warning
npm run type-check  # 0 error
```

### 2.3 路由守卫（RF1 阶段验证，RF3 已替换详情占位）

- 学生会话访问 `/resumes/123`：RF1 阶段渲染明确空态；RF3 后同一路由按真实详情页渲染，ANALYZED/FAILED/40401 分支见 §4.3。
- 未登录访问 `/resumes`：跳转 `/login?redirect=/resumes`。
- 管理员会话访问 `/resumes`：按既有规则重定向 `/admin/dashboard`，未暴露学生简历页。

---

## 3. RF2 验收

### 3.1 任务勾选

| 任务 | 完成标准 | 结果 | 证据 |
|---|---|---|---|
| RF2-1 | 可选岗位、拖拽/点击、扩展名/10MB/.doc 校验、进度与提交锁 | ✅ | `ResumeUploadPanel.vue`；组件测试覆盖 `.doc`/非白名单/空文件/10MB 边界/拖拽/移除/进度/配额 |
| RF2-2 | 服务端分页、状态/分数/默认展示、空态/错误态/traceId | ✅ | `ResumeListView.vue` + `ResumeCard.vue`；分页 10/20/50、empty/ErrorState、traceId 透传 |
| RF2-3 | status=FAILED 不被误报成功；10010 就地提示 | ✅ | `handleUploadResult` 分支；视图测试断言“文件已收到，但解析失败”且不含“正在分析”；10010 视图测试断言配额入口 |
| RF2-4 | 操作后刷新；删除页边界正确；列表轮询 2s/60s/卸载清理 | ✅ | 设默认/删除/重分析后刷新；删除最后一行回退上一页（视图测试）；`useResumePolling` 串行/60s/可见性/卸载用例 |
| RF2-5 | 上传校验、操作 emits、状态徽标、分页 URL 同步用例全绿 | ✅ | 21 个 RF2 测试；卡片 emits、状态徽标、分页 URL（含非法值回写） |

### 3.2 命令与结果

```bash
cd ai-interview/frontend
npx vitest run src/components/resume src/views/resume
# 9 files / 49 tests passed（RF2 阶段 21；RF3 新增 27 后 49）

npm run test:coverage
# 53 test files / 314 tests passed（RF2 阶段 48/282；当前含 RF3）
# Statements/Lines 91.46%，Branches 84.6%（阈值 70/60 通过）

npm run build
# vue-tsc + vite build 成功；ResumeListView chunk 23.79 KB（gzip 9.35 KB）
```

### 3.3 视觉/响应式检查（mock API）

- 方法：`npm run dev` + Playwright（系统 Chrome），以 `context.route` 拦截 `/api/**` 返回固定的 ANALYZED/ANALYZING/FAILED 列表与岗位；上传 POST 返回 `status=FAILED`。
- 视口：1440×900、1024×768、768×900、390×844；`documentElement.scrollWidth === innerWidth` 四档均成立，无横向滚动。
- 结果：页面标题“简历管理”、侧栏“简历管理”高亮；三种状态徽标与 86 分色带正常；上传 POST 返回 FAILED 后展示“文件已收到，但解析失败”+可读原因，未出现“简历已上传，正在分析”；0 个应用 `pageerror`、0 个 console error。
- 截图：本轮临时截图未入库（`/tmp/rf2-resumes-*.png`）；RF5 已补充 `docs/screenshots/rf/rf5-*.png` 正式截图索引（见 §6.5）。

---

## 4. RF3 验收

### 4.1 任务勾选

| 任务 | 完成标准 | 结果 | 证据 |
|---|---|---|---|
| RF3-1 | 加载/404/轮询：ANALYZING 2s、ANALYZED/FAILED 停止、40401 空态 | ✅ | `ResumeDetailView.vue` 进入即 `GET R-03`，`useResumePolling` 2s 串行、60s 上限、页面隐藏暂停/恢复补拉；`resume-not-found` 空态不提供重试；路由 ID 变化/卸载时 abort 旧请求 |
| RF3-2 | 总分 + 六维雷达 + 维度条 + summary；Provider 显示；缺失维度不崩溃 | ✅ | `ResumeScorePanel.vue`（ScoreRing 整数总分、Provider 来源、summary、六维行）；`ResumeRadarChart.vue`（固定中文顺序、缺维不补 0、<3 维不初始化图表）；组件测试 6 条 |
| RF3-3 | HIGH/MEDIUM/LOW 分组；标题/issue/suggestion/evidence 完整；空数组空态 | ✅ | `ResumeSuggestionGroup.vue` 按风险分组、组内保序、HIGH/MEDIUM 默认展开/LOW 折叠、字段文本插值、空态；摘要折叠区只展示脱敏 skills/projects/education/experiences |
| RF3-4 | 区分 `[PARSE]`/`[AI]`；10006 处理；重分析后重新轮询；删除回列表 | ✅ | `failureKind` 去前缀展示；`[PARSE]` 主按钮“重新上传文本型文件”、`[AI]` 主按钮“重新分析”；R-05 后清空旧结果并重新轮询，10006 提示“正在分析”；删除二次确认含历史报告说明，成功后 `router.replace('/resumes')` |
| RF3-5 | ANALYZED 缺 analysis 补 R-04；60s 超时；重分析路径；建议组渲染 | ✅ | `ResumeDetailView.spec.ts` 14 条：2s 轮询/停止、R-04 补拉与 10006、60s 超时、PARSE/AI/未知失败、重分析、404、设默认、删除、网络同步失败保留进度；`ResumeSuggestionGroup.spec.ts` 4 条 |

### 4.2 命令与结果

```bash
cd ai-interview/frontend
npx vitest run \
  src/components/resume/__tests__/ResumeScorePanel.spec.ts \
  src/components/resume/__tests__/ResumeRadarChart.spec.ts \
  src/components/resume/__tests__/ResumeSuggestionGroup.spec.ts \
  src/components/resume/__tests__/ResumeAnalysisProgress.spec.ts \
  src/views/resume/__tests__/ResumeDetailView.spec.ts
# 5 files / 27 tests passed

npx vitest run src/components/resume src/views/resume
# 9 files / 49 tests passed（RF1~RF3 简历域）

npm run test:coverage
# 53 test files / 314 tests passed
# Statements/Lines 91.46%，Branches 84.6%（阈值 70/60 通过）

npm run build
# vue-tsc + vite build 成功；ResumeDetailView chunk 24.39 KB（gzip 9.37 KB）
```

`npm run lint` 与 `npm run type-check` 均为 0 error / 0 warning。

### 4.3 真实后端样例验收（qa/samples，2026-11-05）

环境：MySQL 8.0 + Redis 7（`docker-compose.dev.yml`）、后端 dev `:18080`（`AI_PROVIDER=mock`）、Vite `:5173` 代理到 18080。

- **ANALYZED**：上传 `qa/samples/resume_demo.md`（岗位 1）→ `ANALYZING` → `ANALYZED`；详情页展示总分 **80**、六维全部存在、Provider `mock（本地规则引擎）`、summary、**4 条**建议（HIGH/MEDIUM/LOW 分组）与脱敏摘要；0 pageerror / 0 console error。
- **FAILED**：上传 `qa/samples/resume_short.txt` → `FAILED`，后端原因 `[PARSE] 未检测到可分析文本（不支持扫描件）...`；页面去掉前缀展示可读原因，保留 `[PARSE]` 分类徽标，主按钮“重新上传文本型文件”、次按钮“仍要重新分析”。
- **R-05 重分析**：在 ANALYZED 详情点击“重新分析”，确认后进入 ANALYZING 进度并重新轮询，最终回到 `ANALYZED`（总分仍 80、summary 正常）；0 pageerror。
- **设默认**：详情点击“设为默认”后回显“当前默认”，后端详情 `isActive=true`。
- **40401**：访问 `/resumes/999999` 展示“简历不存在或已删除”空态，不出现重试入口。
- **响应式**：真实后端下 1440×900 与 390×844 均 `documentElement.scrollWidth === innerWidth`；另以 mock API 复验 1440/1024/768/390 四档均无横向滚动。
- **清理**：验收后删除本轮上传的 2 份简历，`GET /api/resumes` 总数为 0。
- **截图**（真实后端，已入库）：
  - [`docs/screenshots/rf/rf3-analyzed-desktop.png`](screenshots/rf/rf3-analyzed-desktop.png)
  - [`docs/screenshots/rf/rf3-analyzed-mobile.png`](screenshots/rf/rf3-analyzed-mobile.png)
  - [`docs/screenshots/rf/rf3-failed-desktop.png`](screenshots/rf/rf3-failed-desktop.png)
  - [`docs/screenshots/rf/rf3-not-found.png`](screenshots/rf/rf3-not-found.png)

> 说明：mock 下分析通常在 1~3 秒完成；真实 Provider（qwen）需自备 key，本轮 RF5 未执行真实 key 冒烟，不作为前端验收前提（后端 R4 的 `qa/verify_resume_feature.sh` 为本地 stub 契约验证）。

---

## 5. RF4 验收

### 5.1 任务勾选

| 任务 | 完成标准 | 结果 | 证据 |
|---|---|---|---|
| RF4-1 | 只列 ANALYZED；默认选中 isActive；无可用简历禁止提交；关闭时 payload 不含 resumeId | ✅ | `SetupView.vue` 开关开启才调用 `listResumes({page:1,size:50})`，`analyzedResumes` 过滤 ANALYZED，按 `isActive → 第一份` 回选；`canStart` 与 `normalizeForm` 双重兜底；关闭开关清空残留选择，提交对象不写入 `resumeId` 键。`SetupView.spec.ts` 断言关闭时 `not.toHaveProperty('resumeId')`、默认选中 `resume-active.md`、无 ANALYZED 时提交按钮 disabled |
| RF4-2 | matched/gaps/hitRatio（0~1）正确展示；旧请求作废；失败不阻塞创建 | ✅ | `getFocusSkills(resumeId, positionId, signal)`；每次请求独立 `AbortController` + `focusSeq` 序号双保险，简历/岗位变化即 abort；命中 chips 显示技能名与权重、`title` 展示 matchedTerms，缺口 chips 标注“简历未体现”，命中率 `formatPercent(hitRatio)`；40401 清空选择并刷新列表，40001 提示检查参数，其他错误固定“预览暂不可用，不影响创建面试”。测试断言旧 signal `aborted=true`、失败后仍可创建 |
| RF4-3 | 10009/40401 就地处理并刷新简历列表；成功进入房间 | ✅ | 创建 10009 → “该简历尚未完成分析，请重新选择或关闭个性化面试” + 刷新列表并保留其余表单；40401（个性化路径）→ “所选简历不存在或无权访问” + 清空选择并刷新；普通面试 40401 仍走原岗位错误；成功沿用 `router.push({name:'interview-room', state:{autoStart:true}})` |
| RF4-4 | personalized=true 显示标签；文件名缺失降级；普通面试 UI 不变 | ✅ | `RoomView.vue` 头部新增 `el-tag` “个性化面试”与“来源：{resumeFileName}”；文件名缺失显示“来源简历已删除或不可用”；`personalized≠true` 时两个节点都不渲染。`RoomView.spec.ts` 3 条覆盖个性化/降级/普通基线 |
| RF4-5 | detail.personalized 判定；前缀拆分；普通卡片不重复；空态稳定 | ✅ | 新增 `ResumeComparisonCard.vue`，复用 `splitResumeComparisons`（`简历中的 ` / `简历中自述掌握 `）；`ReportView` 仅在 `personalized===true` 时拆分，原“亮点/不足”只渲染剩余条目并同步计数；两类对比条目都为空时展示“本场未考察到可与简历技能对比的题目”；普通报告完全不拆分、不渲染对比卡 |
| RF4-6 | 请求 payload、标签、报告拆分断言全绿 | ✅ | 新增 `src/views/interview/__tests__/{SetupView,RoomView,ReportView}.spec.ts` 与 `src/components/report/__tests__/ResumeComparisonCard.spec.ts`，共 19 条 |

**RF4 验收**：设置页可基于 ANALYZED 简历创建个性化面试；房间显示来源；报告对个性化会话展示对比卡，普通报告完全保持原样（由组件测试与 mock 视觉检查共同验证）。

### 5.2 命令与结果

```bash
cd ai-interview/frontend
npx vitest run src/views/interview/__tests__ \
  src/components/report/__tests__/ResumeComparisonCard.spec.ts
# 4 files / 19 tests passed（Setup 7、Room 3、Report 4、对比卡 5）

npm run test:unit
# 57 files / 333 tests passed（RF3 基线 314 + RF4 新增 19）

npm run test:coverage
# 57 files / 333 tests passed；Statements/Lines 91.84%，Branches 84.66%（阈值 70/60 通过）

npm run lint        # 0 error / 0 warning
npm run type-check  # 0 error
npm run build       # vue-tsc + vite build 成功
# SetupView 34.70 KB（gzip 13.05）、RoomView 52.70 KB（gzip 19.21）、ReportView 25.83 KB（gzip 9.55）
```

### 5.3 视觉/交互检查（mock API，2026-11-05）

- 方法：`npm run dev`（127.0.0.1:5173）+ Playwright（系统 Chrome）；以 `page.route` 仅拦截 `pathname` 以 `/api/` 开头的请求（避免误伤 `/src/api/*.ts` 模块），注入 STUDENT 会话与固定 fixture；WebSocket 以 `routeWebSocket` 挂起。
- 视口：1440×900、390×844；设置页、报告页 `documentElement.scrollWidth === innerWidth` 均成立，无横向滚动；0 pageerror、0 console error。
- 设置页：开关开启后展示 `resume_demo.md · 82 分 · 默认`，重点技能“Java 60.0%”“Redis 简历未体现”，命中率 **60.0%**；概览同步显示来源简历与命中率；创建按钮可用。
- 房间：头部显示“个性化面试”与“来源：resume_demo.md”，消息、轮次、计时、作答区布局未变化。
- 报告：对比卡展示“经受住追问验证 1 条”“表现偏弱 / 建议巩固 1 条”；原亮点卡仅剩“表达清晰”（计数 1），原不足卡仅剩“深度不足”（计数 1），无重复条目；普通报告不渲染对比卡由自动化测试覆盖。
- 截图（mock API，已入库）：
  - [`docs/screenshots/rf/rf4-setup-personalized-desktop.png`](screenshots/rf/rf4-setup-personalized-desktop.png)
  - [`docs/screenshots/rf/rf4-setup-personalized-mobile.png`](screenshots/rf/rf4-setup-personalized-mobile.png)
  - [`docs/screenshots/rf/rf4-room-personalized-desktop.png`](screenshots/rf/rf4-room-personalized-desktop.png)
  - [`docs/screenshots/rf/rf4-report-resume-comparison-desktop.png`](screenshots/rf/rf4-report-resume-comparison-desktop.png)
  - [`docs/screenshots/rf/rf4-report-resume-comparison-mobile.png`](screenshots/rf/rf4-report-resume-comparison-mobile.png)
  - [`docs/screenshots/rf/rf4-report-resume-comparison-card.png`](screenshots/rf/rf4-report-resume-comparison-card.png)

> 说明：本轮视觉检查使用 mock API 锁定个性化/普通两类渲染。RF5 已在真实后端完成 E2E-RF-03（设置页→focus-skills→创建→房间标签与来源），并通过 `scripts/rf5-visual-check.mjs` 验证报告对比卡 1 强 1 弱与普通报告零增量（见 §6）；RF4 组件测试覆盖真实 DTO 形状与固定前缀。

### 5.4 RF4 已知差量

| 编号 | 内容 | 影响 | 处理 |
|---|---|---|---|
| D75 | 创建接口 40401 对“简历失效/岗位失效”共用同一错误码与通用文案，后端未区分 | 个性化路径下 40401 按计划清空简历选择并刷新；若实际是岗位失效，用户会看到简历相关提示 | 岗位来自已加载列表、失效概率低；普通路径仍保留原岗位错误提示。后续如后端拆分错误码再精确映射，不在前端猜测 message |
| D76 | R-08 预览失败、40401 自动恢复均不阻塞创建 | 用户可能在没有预览的情况下完成个性化创建 | 符合计划“R-08 失败不阻塞”；预览区固定提示“不影响创建面试” |

---

## 6. RF5 验收（质量、联调与最终收口，2026-11-05）

### 6.1 任务勾选

| 任务 | 完成标准 | 结果 | 证据 |
|---|---|---|---|
| RF5-1 | `e2e/resume.spec.ts`；上传/分析/个性化设置/房间标识 E2E 全绿；临时简历清理 | ✅ | 新增 3 条真实后端 E2E（E2E-RF-01/02/03）；`npm run test:e2e` **27/27**；本 spec 使用独立 `e2e_*` 学生，`afterAll` 通过 R-07 删除本账号全部简历，避免保留 20 份/每日 10 次配额污染 |
| RF5-2 | 契约脚本扩展；新增简历接口与扩展字段断言；结果写入 artifacts | ✅ | `scripts/contract-check.mjs` 新增 RF01~RF15 共 **15** 条断言；汇总为 REST **39/39**、简历契约 **15/15**、错误码 **7/7**、失败 **0**；结果写 `artifacts/contract-check.json`（含 `resumeChecks` 与临时 resume/session id） |
| RF5-3 | 4 档视口无横向滚动；非个性化链路零回归；无 PII 泄露 | ✅ | `scripts/rf5-visual-check.mjs`：1440/1024/768/390 四档、列表/详情/个性化设置共 16 项视口检查全部 `scrollWidth <= innerWidth`；普通房间无个性化标签/来源、普通报告无对比卡；详情页与接口均无样例手机号/邮箱；0 pageerror |
| RF5-4 | `docs/RF-验收记录.md`、截图、README 更新 | ✅ | 本文 §6；`frontend/README.md`、根 `README.md`、`开发计划/AI模拟面试与能力提升平台_进度记录.md` 已更新；`docs/screenshots/rf/rf5-*.png` **18 张**入库并在 §6.5 建立索引 |
| RF5-5 | lint/type-check/test:coverage/build/E2E/契约全绿或明确标注环境阻塞 | ✅ | `npm run check` 全绿（lint/type-check 0/0、333 单测、91.84% 行/84.66% 分支、build 成功）；E2E **27/27**、契约 **61/61**（39 + 15 + 7）全绿，无环境阻塞项（本机依赖启动方式见 D77） |

### 6.2 命令与结果

```bash
cd ai-interview/frontend

npm run check
# eslint 0 error / 0 warning；vue-tsc 0 error
# Test Files 57 passed (57)；Tests 333 passed (333)
# Statements/Lines 91.84%，Branches 84.66%，Functions 91.98%（阈值 70/60 通过）
# vue-tsc + vite build 成功

npm run test:e2e
# 27 passed (38.3s)，含 e2e/resume.spec.ts 3 条

npx playwright test e2e/resume.spec.ts
# 3 passed (7.8s)

npm run test:contract
# REST 39/39；简历契约 15/15；错误码 7/7；失败 0
# 报告：artifacts/contract-check.json

node scripts/rf5-visual-check.mjs
# 23 项检查，16 项视口检查全部无横向滚动，18 张截图
# noScrollFailures=0，pageErrors=0
# 报告：artifacts/rf5-visual-check.json
```

环境：MySQL 8.0.36（3306）、Redis 7.2.5（6380）、后端 dev `:18080`（`AI_PROVIDER=mock`）、Vite `:5173` 代理到 18080；浏览器为系统 Chrome 1440×900 / 1024×768 / 768×1024 / 390×844。

### 6.3 E2E 说明（`e2e/resume.spec.ts`）

| 用例 | 覆盖路径 | 关键断言 |
|---|---|---|
| E2E-RF-01 | `/resumes` UI 上传 demo 简历 → 列表轮询 → 详情 → 设默认 → 删除 | 上传提示“正在分析”；卡片状态轮询到“已分析”并显示分数；详情总分整数环、六维雷达 canvas、6 个维度条、≥3 条建议与“原文证据”；设默认后详情/列表回显“默认”；二次确认删除后列表不可见，API 列表同步为空 |
| E2E-RF-02 | 短文本上传 → FAILED → 详情失败态 → 重新上传入口 | 上传接口 `code=0 + status=FAILED` 时提示“文件已收到，但解析失败”，不出现“正在分析”；详情展示可读原因（去 `[PARSE]` 前缀）+ `[PARSE]` 徽标 + “重新上传文本型文件”；跳回列表并聚焦上传区 |
| E2E-RF-03 | API 准备 ANALYZED 简历 → 设置页开关 → focus-skills 预览 → 创建 → 房间 | 开关开启后只出现 ANALYZED 简历；`setup-focus-preview` 展示命中率与命中/缺口技能；创建后房间显示“个性化面试”标签与“来源：{fileName}”；会话通过 API 中止、简历删除 |

> **E2E-RF-04（可选）**：未纳入 Playwright 正式套件以控制全量时长；个性化报告对比卡由 `scripts/rf5-visual-check.mjs` 在真实后端验证（1 条“经受住追问验证”+1 条“表现偏弱/建议巩固”，非空态），普通报告 0 张对比卡；条目去重与空态由 `ResumeComparisonCard.spec.ts` / `ReportView.spec.ts` 覆盖（见 §5）。

### 6.4 契约检查（RF01~RF15）

| 断言 | 覆盖点 |
|---|---|
| RF01 | R-01 multipart 上传 + 可选 positionId；返回 id/fileName/fileType/fileSize/status |
| RF02 | R-03 轮询到 ANALYZED；`analysis/digest/profile` 存在；详情 JSON 无完整手机号/邮箱 |
| RF03 | R-04 返回 `resumeId/provider/overallScore/dimensionScores(6)/strengths/suggestions(3~8)/summary`；建议 riskLevel 合法；PII 脱敏 |
| RF04 | R-02 Page 结构、来源简历在列表、字段类型（含 `isActive: boolean`） |
| RF05 | R-02 `size=51` → HTTP 400 / code 40002 |
| RF06 | R-08 `matched/gaps/hitRatio(0~1)`、matched 权重字段 |
| RF07 | R-06 设默认返回 `isActive=true`，R-03 详情回显 |
| RF08 | R-09 带 ANALYZED `resumeId` 创建 → `personalized=true`、`resumeId/resumeFileName` 回显 |
| RF09 | R-10 详情含个性化三字段 |
| RF10 | 不带 `resumeId` 创建 → `personalized=false`，响应无 `resumeId/resumeFileName` 键 |
| RF11 | R-05 重新分析受理为 ANALYZING/ANALYZED，轮询回 ANALYZED 且 analysis 存在 |
| RF12 | R-01 短文本 → `code=0 + status=FAILED`，failReason 以 `[PARSE]` 开头 |
| RF13 | R-04 对 FAILED 简历 → 10008 |
| RF14 | R-09 用 FAILED 简历创建 → 10009 |
| RF15 | R-07 删除后列表不可见；用已删除 resumeId 创建 → 40401 |

### 6.5 视觉/响应式/异常回归（`scripts/rf5-visual-check.mjs`）

- **视口**：1440×900、1024×768、768×1024、390×844；`/resumes`、`/resumes/:id`、`/interview/setup?positionId=1` 共 **16/16** 项 `documentElement.scrollWidth <= innerWidth + 1`，无横向滚动。
- **上传校验**：`.doc` 选择后就地提示“暂不支持 .doc 格式，请另存为 .docx 后上传”，未发起请求。
- **个性化链路**：设置页命中率、命中/缺口技能可见；房间“个性化面试”+来源文件名；报告对比卡存在且 **1 强 1 弱**（`resume-comparison-strength` / `resume-comparison-weakness`），非空态。
- **普通链路零回归**：普通房间 `room-personalized-tag=0`、`room-resume-source=0`；普通报告 `report-personalized-tag=0`、`resume-comparison-card=0`。
- **PII**：详情页 DOM 与 R-03/R-04 响应均不包含 `13812345678` / `zhangsan@example.com`；只渲染脱敏后的 summary/digest。
- **稳定性**：0 个应用 `pageerror`、0 个未处理异常；上传/设默认/删除/重分析均有提交锁；离开页面轮询 abort。

**截图索引（18 张，真实后端 + mock Provider）**：

- 列表/上传： [`rf5-upload-validation-1440.png`](screenshots/rf/rf5-upload-validation-1440.png)、[`rf5-list-1440.png`](screenshots/rf/rf5-list-1440.png)、[`rf5-list-1024.png`](screenshots/rf/rf5-list-1024.png)、[`rf5-list-768.png`](screenshots/rf/rf5-list-768.png)、[`rf5-list-390.png`](screenshots/rf/rf5-list-390.png)
- 分析详情： [`rf5-detail-1440.png`](screenshots/rf/rf5-detail-1440.png)、[`rf5-detail-1024.png`](screenshots/rf/rf5-detail-1024.png)、[`rf5-detail-768.png`](screenshots/rf/rf5-detail-768.png)、[`rf5-detail-390.png`](screenshots/rf/rf5-detail-390.png)
- 个性化设置： [`rf5-setup-personalized-1440.png`](screenshots/rf/rf5-setup-personalized-1440.png)、[`rf5-setup-personalized-1024.png`](screenshots/rf/rf5-setup-personalized-1024.png)、[`rf5-setup-personalized-768.png`](screenshots/rf/rf5-setup-personalized-768.png)、[`rf5-setup-personalized-390.png`](screenshots/rf/rf5-setup-personalized-390.png)
- 个性化房间： [`rf5-room-personalized-1440.png`](screenshots/rf/rf5-room-personalized-1440.png)、[`rf5-room-personalized-390.png`](screenshots/rf/rf5-room-personalized-390.png)
- 个性化报告： [`rf5-report-personalized-1440.png`](screenshots/rf/rf5-report-personalized-1440.png)、[`rf5-report-personalized-390.png`](screenshots/rf/rf5-report-personalized-390.png)、[`rf5-report-comparison-card-1440.png`](screenshots/rf/rf5-report-comparison-card-1440.png)

### 6.6 完成定义对照

- §9.1 US-1/2/3/4 均有 E2E、组件或契约证据；§9.2 功能清单已在 RF1~RF4 逐项覆盖，RF5 补足“4 档视口/既有链路零回归/E2E/契约”三项。
- §9.4 DoD：代码通过 lint/type-check/单测/覆盖率/build；验证命令可复现；F1~F6 E2E 零回归（27/27）；新增公共行为已写 README/验收记录。
- 未修改后端、数据库或 Provider；未新增依赖；未引入 `v-html`；浏览器不持久化简历内容。

---

## 7. 已知偏差与待办

| 编号 | 内容 | 影响 | 处理 |
|---|---|---|---|
| D70 | RF2 上传成功后停留列表并轮询，不跳详情 | 符合 RF2-3 的“或刷新列表”；RF3 已交付，用户从列表“查看详情”进入 | 维持；仅改 `handleUploadResult` 一处即可切换为跳详情 |
| D71 | 列表 DTO 无 `failReason`，FAILED 卡同时给重传/重分析 | 列表无法区分解析/分析失败 | RF3 详情页已按前缀给主按钮，D71 关闭 |
| D72 | 轮询 composable 增加 `immediate`/`maxConsecutiveErrors` | 列表页避免首屏重复请求；语义与计划 §5.4 兼容 | 维持；详情页使用默认立即请求 |
| D77 | RF5 验证环境的 MySQL/Redis 以本机二进制启动（Docker daemon 本轮不可用） | 不影响仓库标准路径；端口/账号/配置与 `docker-compose.dev.yml` 一致 | 维持 compose 为规范启动方式；本机直跑仅作为等价复现路径，见 §8 |
| D78 | 可选 E2E-RF-04（完整个性化报告）未纳入 Playwright 正式套件 | 控制全量 E2E 时长；对比卡证据来自真实后端视觉脚本 | `scripts/rf5-visual-check.mjs` 已验证 1 强 1 弱非空态；去重/空态由组件测试覆盖；符合计划“可选 P1”定位 |
| D79 | 附录 B 推荐 testid 与实现命名存在差异 | 不影响功能；E2E 必须以实际 testid 为准 | 映射：`setup-focus-skills`→`setup-focus-preview`、`setup-personalized-empty`→`setup-resume-empty`、`room-personalized`→`room-personalized-tag`、`report-resume-comparison`→`resume-comparison-card`；不重命名已交付节点 |

---

## 8. 复现提示

- 单测/覆盖率/构建无需后端；`npm run test:coverage` 会强制 70/60 阈值。
- RF5 全量联调：起 MySQL/Redis（规范路径 `docker compose -f docker-compose.dev.yml up -d`；本机无 Docker 时见 D77）→ 后端 dev `:18080`（`AI_PROVIDER=mock`）→ Vite `:5173` 代理到 18080 → 依次执行 `npm run test:e2e`、`npm run test:contract`、`node scripts/rf5-visual-check.mjs`。
- `npm run test:e2e` 的 `global-setup` 会校验后端 health 并登录 demo01/admin；登录限流默认 5 次/分钟，批量执行建议用 `APP_SECURITY_LOGIN_RATE_LIMIT_PER_MINUTE=1000` 启动后端（成功登录会清零失败计数）。
- `scripts/rf5-visual-check.mjs` 需要 Vite 5173 + 后端 18080；脚本自行注册独立 `shots_rf5_*` 账号、上传样例、四档视口截图并清理简历/会话，不依赖 demo01 数据。
- 契约脚本会创建 `e2e_contract_*` / `E2E_CONTRACT_*` 临时数据；结束后可执行 `bash ai-interview/qa/cleanup_e2e_data.sh` 统一清理。
