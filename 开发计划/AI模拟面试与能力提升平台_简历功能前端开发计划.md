# AI模拟面试与能力提升平台 —— 简历功能前端增量开发计划

> **版本**：v1.0（2026-10-27 立项）
> **文档定位**：本文是既有《AI模拟面试与能力提升平台_开发计划》第二篇前端 F1~F6 与第三篇简历后端 R1~R4 之后的**前端增量计划**，只规划简历功能的前端消费与联调，不改变既有 F/R 任务编号。
> **事实源**：
> - 需求与页面约定：《AI模拟面试与能力提升平台_开发方案》§2 简历用户故事、§6.8、§10.7、§10.9、§11、§13.3~§13.4、§20.2。
> - 前端工程与测试规范：《AI模拟面试与能力提升平台_开发计划》第二篇 §3、§4、§6、§9、§11、§12。
> - 后端交付现状：《AI模拟面试与能力提升平台_进度记录》产物 #26~#30，R1~R4 已于 2026-10-26 全部 ✅；简历前端“另行排期”。
> - 接口最终契约以后端已实现代码为准：`ResumeController`、`ResumeDetailVO`、`ResumeAnalysisVO`、`FocusSkillsVO`、`CreateInterviewRequest`、`InterviewDetailVO`、`ReportService#appendResumeComparison`。
> **结论先行**：本次是**纯前端增量**，后端接口已就绪，预计 **6.5 人日**（1 人日按 6 小时有效开发计），拆为 **RF1~RF5** 五个里程碑；关键闭环为“简历上传与轮询 → 六维分析详情 → 设置页个性化预览 → 房间个性化标识 → 报告简历对比卡片”。

---

## 目录

- [1. 背景、目标与范围](#1-背景目标与范围)
- [2. 设计原则与契约基线](#2-设计原则与契约基线)
- [3. 信息架构与路由](#3-信息架构与路由)
- [4. 页面与交互规格](#4-页面与交互规格)
- [5. 工程改动与实现设计](#5-工程改动与实现设计)
- [6. 关键流程、状态机与异常](#6-关键流程状态机与异常)
- [7. 测试计划](#7-测试计划)
- [8. 里程碑与任务分解](#8-里程碑与任务分解)
- [9. 验收标准与完成定义](#9-验收标准与完成定义)
- [10. 风险与应对](#10-风险与应对)
- [11. 交付物与文档更新](#11-交付物与文档更新)
- [12. 开工、完成条件与后续事项](#12-开工完成条件与后续事项)
- [附录 A 类型契约草案](#附录-a-类型契约草案)
- [附录 B 推荐 data-testid](#附录-b-推荐-data-testid)
- [附录 C 契约检查清单](#附录-c-契约检查清单)

---

## 1. 背景、目标与范围

### 1.1 背景与现状

| 项 | 现状 | 对前端增量计划的影响 |
|---|---|---|
| 基线前端 | F1~F6 全部 ✅：Vue3 + TS + Vite + Element Plus + Pinia + ECharts，已有液态玻璃基座、路由守卫、统一 Axios、错误态组件、E2E 与契约脚本 | 不新建工程、不替换技术栈；直接复用现有分层、样式和测试门禁 |
| 简历后端 | R1~R4 全部 ✅：8 个 `/api/resumes` 端点；创建面试支持可选 `resumeId`；面试详情扩展 `resumeId/resumeFileName/personalized`；报告把简历对比条目写入既有 `strengths/weaknesses` | 前端没有新后端依赖，只需消费已冻结契约；不修改后端与数据库 |
| 前端缺口 | 当前 `src/api`、`types`、`router`、`views`、导航中均无简历功能；`CreateInterviewPayload` 无 `resumeId`；`InterviewDetailVO` 无个性化字段 | 新增 API/类型/页面/组件，并对设置、房间、报告三处做小范围加法改动 |
| 演示约束 | `ai.provider=mock` 时全链路可离线运行；仓库自带 `qa/samples/resume_demo.md` 与 `resume_short.txt` | E2E 与答辩演示不得依赖真实模型或网络 |

### 1.2 用户故事映射

| 用户故事 | 前端落点 | 里程碑 |
|---|---|---|
| US-1 上传简历，查看多维评分与分级建议 | `/resumes` 上传与列表、`/resumes/:id` 分析详情、轮询与重分析 | RF2、RF3 |
| US-2 让面试围绕简历技能与项目出题 | 设置页“个性化面试”开关与简历选择；创建请求携带 `resumeId`；房间显示个性化标识 | RF4 |
| US-3 面试前查看本场重点考察技能 | 设置页调用 R-08 展示命中技能、缺口技能与命中权重占比 | RF4 |
| US-4 报告说明简历技能是否经得起追问 | 报告页“简历自述 vs 本场实测”卡片，按后端字符串前缀识别并独立渲染 | RF4 |

### 1.3 本期范围（In Scope）

1. **简历管理页** `/resumes`：上传（PDF/DOCX/MD/TXT，≤10MB）、可选目标岗位、卡片列表、服务端分页、状态展示、默认简历、删除、失败重试入口、分析中轮询。
2. **简历分析详情页** `/resumes/:id`：轮询状态、总分与六维雷达/维度条、亮点/总评、3~8 条建议按 HIGH/MEDIUM/LOW 分组、失败原因与重新分析、解析摘要展示、设默认/删除。
3. **面试设置页增量**：个性化面试开关、ANALYZED 简历选择、R-08 重点技能预览、`resumeId` 入参、10009/40401 错误处理。
4. **面试房间增量**：个性化标识、来源简历文件名展示、历史会话在简历删除后的降级文案。
5. **面试报告增量**：个性化标识、简历对比卡片；对比条目从既有 `strengths/weaknesses` 前缀中分离，原亮点/不足卡片不重复展示。
6. **工程增量**：API 封装、类型、错误码、工具函数、轮询 composable、路由/菜单、单元/组件/E2E/契约测试、README 与验收记录。

### 1.4 不做范围（Out of Scope）

- 不新增或修改后端接口、数据库迁移、AI Prompt 或 Provider。
- 不做简历在线编辑、模板生成、投递/HR 端、管理端简历审核或简历统计。
- 不做 OCR；图片型/扫描件 PDF 由后端判 FAILED，前端只提示重传文本型文件。
- 不支持 `.doc` 老格式；前端直接提示“请另存为 .docx”。
- 不在浏览器持久化简历文件、解析文本、完整联系方式或 AI 原始响应。
- 不改变非个性化面试的既有行为；不带 `resumeId` 时请求体字段必须完全省略。
- 不引入新 UI 框架、图表库或 Pinia store（简历页面状态为页面局部状态）。

### 1.5 成功标准

- 学生可在 3 分钟内离线完成“上传样例简历 → 分析完成 → 个性化设置 → 进入房间”的主路径。
- 四格式上传的请求级错误、后端解析失败状态、分析失败状态、分析中状态均有明确且不误导的 UI。
- 分析详情完整展示总分、六维分、亮点、3~8 条风险分级建议及证据句。
- 设置页可选择 ANALYZED 简历并展示重点/缺口技能；AI/预览接口失败时不阻塞普通面试创建。
- 房间和报告能正确区分个性化/普通面试；报告对比卡片不与其他亮点/不足重复。
- `npm run check`、简历相关 E2E、契约脚本全绿；既有 F1~F6 用例零回归。
- 新增页面/组件沿用现有液态玻璃视觉体系与设计令牌，与首页、岗位页、报告页保持同一视觉语言，不引入独立配色或替代布局。

---

## 2. 设计原则与契约基线

### 2.1 六条工程原则

1. **纯增量、零侵入**：普通面试未传 `resumeId` 时行为与 F6 完全一致；所有新字段在类型与模板中按可选处理。
2. **接口实现即契约**：以后端 R1~R4 实际代码为准，不以早期方案示意字段为准；所有可空字段用 `?: T | null`，页面做空值兜底。
3. **服务端状态唯一事实源**：简历状态、分数、建议、面试个性化标识均以后端返回为准；前端不推断“应该已分析完成”。
4. **失败可降级**：R-08 预览失败、报告对比条目缺失不阻塞主流程；只有上传/详情/重分析等用户主动操作才就地报错。
5. **PII 最小暴露**：只渲染后端脱敏后的 `profile/digest`；不展示完整手机号、邮箱、身份证；不把简历内容写 localStorage、日志或 URL。
6. **复用优先**：复用 GlassPanel、ScoreRing、PaginationBar、EmptyState/ErrorState、LoadingSkeleton、useEchart、现有 Axios 与 E2E helpers；新组件只解决简历域特有展示。

### 2.2 实际接口清单（8 个简历端点 + 2 处既有接口扩展）

| 编号 | 方法与路径 | 前端函数 | 用途与关键响应 |
|---|---|---|---|
| R-01 | `POST /api/resumes` | `uploadResume(file, positionId?, onProgress?)` | multipart：`file` 必填，`positionId` 可选；返回 `UploadResumeVO`，解析失败时仍为 `code=0` + `data.status=FAILED` |
| R-02 | `GET /api/resumes?page=&size=` | `listResumes({ page, size })` | `PageResult<ResumeItemVO>`；size 1~50；按创建时间倒序 |
| R-03 | `GET /api/resumes/{id}` | `getResume(id, signal?)` | 轮询主端点；ANALYZED 时内嵌 `analysis/profile/digest`，否则字段缺席 |
| R-04 | `GET /api/resumes/{id}/analysis` | `getResumeAnalysis(id)` | 分析结果；分析中 10006、解析失败 10008、分析失败 10007 |
| R-05 | `POST /api/resumes/{id}/reanalyze` | `reanalyzeResume(id)` | 返回 `UploadResumeVO(status=ANALYZING)`；分析中重复调用 10006 |
| R-06 | `PUT /api/resumes/{id}/active` | `setActiveResume(id)` | 仅 ANALYZED 可设默认；返回 `{id,isActive:true}` |
| R-07 | `DELETE /api/resumes/{id}` | `deleteResume(id)` | 逻辑删除；返回 `{id,deleted:true}`；历史面试不受影响 |
| R-08 | `GET /api/resumes/{id}/focus-skills?positionId=` | `getFocusSkills(id, positionId?)` | 纯规则预览；`matched[] / gaps[] / hitRatio(0~1)` |
| R-09 | `POST /api/interviews`（扩展） | `createInterview(payload)` | `CreateInterviewPayload` 增加可选 `resumeId`；响应详情含 `resumeId/personalized` |
| R-10 | `GET /api/interviews/{id}`（扩展） | `getInterview(id)` | 详情增加 `resumeId? / resumeFileName? / personalized` |

### 2.3 必须写进代码注释与 README 的契约差异

| # | 契约事实 | 前端对策 |
|---|---|---|
| 1 | 上传接口在“文件已受理但文本抽取失败”时返回 **HTTP 200 + code=0 + `status=FAILED`** | 不能只看 `catch`；成功后必须检查 `data.status`，FAILED 时展示 `failReason`，不得提示“上传成功并分析中” |
| 2 | `positionId`、`positionName`、`overallScore`、`profile`、`digest`、`analysis`、`failReason` 均可能缺省 | 类型统一可选；模板使用 `??` / `v-if`，不写非空断言 |
| 3 | 列表 `size` 上限 **50**，越界 40002；与基线 history 的 100 不同 | 简历列表只能提供 10/20/50 选项；分页参数做前端 clamp |
| 4 | 上传同步完成抽取，返回 `ANALYZING`；异步分析完成后才出现 `analysis` | 详情页以 R-03 状态为轮询依据；ANALYZED 时若 `analysis` 仍缺席，补调一次 R-04 |
| 5 | R-04 的 10006/10007/10008 是**正常业务状态**，不是全局异常 | 页面内映射为“继续轮询/展示 failReason/引导重传”；不弹全局红色 toast |
| 6 | R-05 后旧分析可能立即不可见，详情回到 ANALYZING | 重分析成功后清空当前分析视图、停止旧定时器、立即开始新一轮轮询 |
| 7 | R-08 `hitRatio` 为 0~1 的小数；`matchedTerms` 可能为空；无岗位时 40001 | 用 `formatPercent` 展示；0 时显示“将按通用策略组卷”；40001 非阻塞提示 |
| 8 | `resumeId` 可为空；失败简历创建面试返回 10009 | 开启个性化时只提供 ANALYZED 简历；10009 就地提示并刷新简历列表，保留表单 |
| 9 | `InterviewDetailVO.personalized` 恒出现；`resumeFileName` 在简历被删除后缺席 | 房间页只依赖 `personalized` 判断标识；文件名缺席时显示“来源简历已删除或不可用” |
| 10 | 报告接口本身没有个性化/简历字段；`GET /interviews/{id}` 才有 `personalized` | 报告页继续并行加载 detail，用 `detail.personalized` 决定是否展示对比卡 |
| 11 | 报告对比条目只写入既有字符串数组：`strengths` 以“简历中的 ”开头，`weaknesses` 以“简历中自述掌握 ”开头 | 仅在报告页用集中常量+工具函数识别；不猜测其他字段，不改变后端返回文案 |
| 12 | `Result` 与 VO 使用 `NON_NULL`；成功删除/设置默认可能只有最小字段 | 删除/设默认后以后续列表/详情刷新为准，不依赖响应数据 |

### 2.4 错误码与前端动作

需在 `src/types/api.ts` 补充常量，在 `src/utils/constants.ts` 补充兜底文案。

| code | 含义 | 简历前端动作 |
|---:|---|---|
| 10006 | 简历解析/分析进行中 | 继续轮询；重分析按钮禁用并提示“正在分析” |
| 10007 | 简历分析失败，可重试 | 展示失败态与原因；主按钮“重新分析” |
| 10008 | 简历解析失败 | 展示失败态与原因；主按钮“重新上传文本型文件”，次按钮“重新分析” |
| 10009 | 简历未完成分析，不能用于个性化面试 | 设置页就地提示；刷新列表、取消选择或引导去简历页 |
| 10010 | 简历保留数量/每日上传次数超限 | 上传区就地提示；引导删除旧简历或明日再试 |
| 40001 | 参数/格式/岗位非法 | 上传区或表单就地错误；.doc 提示另存为 .docx |
| 40002 | 分页越界等 | 列表页码回退并刷新 |
| 40401 | 不存在/非本人/已删除 | 详情页 404 空态；列表刷新；设置页清除失效选择 |
| 50001/-1 | 服务异常/网络异常 | ErrorState + traceId；提供重试，不吞掉用户已选文件/表单 |


### 2.5 与已完成后端计划 R1~R4 的逐项对照

> **结论**：可以对照，而且本计划已经把后端已交付能力全部落到前端可观测点、RF 任务与验证证据。后端内部实现（配置、DDL、存储、Prompt、异步编排）不直接暴露给前端，前端通过**接口返回、状态字段、错误码和页面交互**进行对照。

#### 2.5.1 里程碑级对照

| 后端里程碑 | 后端已完成能力（事实） | 前端可观测点 | 前端任务 | 验证证据 |
|---|---|---|---|---|
| R1 简历上传与解析闭环 | 四格式上传、白名单/魔数/大小校验、配额、逻辑删除、默认简历、R-01~R-03/R-06/R-07 | 上传区、文件校验提示、列表分页、状态徽标、失败原因、默认标记、删除/重传 | RF2-1~RF2-5 | 单元/组件测试、E2E-RF-01/02、契约脚本 |
| R2 简历分析闭环 | PII 脱敏解析、Mock/真实 Provider、异步状态机、六维聚合、建议分级、R-04/R-05 | 2s 轮询、ANALYZING/ANALYZED/FAILED、总分卡、六维雷达、风险分组建议、重新分析 | RF3-1~RF3-5 | E2E-RF-01/02、组件测试、后端 PII IT 证据 |
| R3 个性化面试 | `resumeId` 校验链、组卷偏好、题干改写与降级、追问注入、报告对比、R-08/R-09/R-10 | 设置页开关/简历选择/focus-skills、房间个性化标识、报告来源标识与对比卡 | RF4-1~RF4-6 | E2E-RF-03、payload/组件测试、契约脚本、后端 R3 IT |
| R4 测试与收口 | `mvn verify` 287/287、JaCoCo 90.36%、qwen stub 冒烟、文档/演示 | 前端复用同一套 mock/真实 Provider 契约；不重复实现后端规则；在验收记录中对齐证据 | RF5-1~RF5-5 | 前端 E2E/契约结果与后端测试结果互相引用 |

#### 2.5.2 后端任务级对照

| 后端任务 | 后端交付/契约 | 前端落点 | 是否直接可见 | 前端任务 |
|---|---|---|---|---|
| R1-1 配置/错误码 | 4 种格式、配额、10006~10010 | 上传提示、错误码文案、10010 上传限制提示 | 部分可见 | RF1-1、RF2-1、RF2-4 |
| R1-2 V8/实体/Mapper | resume/resume_analysis 表、状态字段 | 无直接 UI；前端只认 DTO 状态与可选字段 | 否 | RF1-1（契约类型） |
| R1-3 存储与文本抽取 | 魔数/加密/扫描件/短文本护栏 | 上传后 `status=FAILED`、failReason、重传引导 | 是 | RF2-3、RF3-4 |
| R1-4 上传/列表/详情/默认/删除 | R-01/R-02/R-03/R-06/R-07 | 上传面板、列表卡片、详情页、设默认、删除确认 | 是 | RF2-1~RF2-5、RF3-1 |
| R1-5 配额校验 | 保留 20/每日 10，10010 | 上传区错误提示；不暴露前端猜测的剩余额度 | 是（错误时） | RF2-1、RF2-4 |
| R2-1 结构化解析与 PII | 脱敏 profile/digest，无联系方式字段 | 摘要卡片仅展示脱敏后的技能/项目/经历；不展示完整 PII | 是 | RF3-3 |
| R2-2 Mock 六维分析 | Mock 规则、`provider=mock` | 总分/六维/建议/Provider 标签；不自行推导分数 | 是 | RF3-2、RF3-3 |
| R2-3 真实 Provider + Prompt | qwen/降级链、实际产出 Provider | 只消费 provider 字段；前端不关心内部降级 | 部分可见 | RF3-2 |
| R2-4 异步状态机 | PENDING→ANALYZING→ANALYZED/FAILED；10006 | 2s 轮询、60s 超时、ANALYZED 补拉 R-04、重分析后重新轮询 | 是 | RF1-4、RF3-1、RF3-4 |
| R2-5 评分聚合 + R-04/R-05 | 六维分、3~8 条建议、riskLevel 重算 | 六维雷达/维度条、风险分组、证据句、重新分析 | 是 | RF3-2~RF3-4 |
| R3-1 resumeId 校验链 | 40401/10009；会话落库 resume_id | 设置页只列 ANALYZED；10009/40401 就地错误并刷新 | 是 | RF4-1、RF4-3 |
| R3-2 组卷偏好 | 带内命中简历技能优先、PROJECT 保底、零命中回退 | 前端不能直接观测组卷内部；通过 focus-skills 预览、首题题干和个性化标识提供用户可见证据 | 间接 | RF4-2、RF4-4；后端 R3-2 IT 为规则证据 |
| R3-3 题干改写与降级 | 改写失败整场原题干，questionId 保留 | 消息渲染逻辑不变；个性化房间显示来源标识；不假设题干一定被改写 | 间接 | RF4-4 |
| R3-4 追问注入 | Prompt 增加简历要点，无 digest 逐字节不变 | 消息/追问 UI 不需要改动；仅保持既有聊天渲染 | 否（后端内部） | 无新增 UI；回归测试验证普通会话不变 |
| R3-5 报告对比 + R-08 | strengths/weaknesses 前缀条目、focus-skills | 设置页重点技能预览；报告对比卡按固定前缀拆分 | 是 | RF4-2、RF4-5 |
| R3-6 面试详情三字段 | resumeId/resumeFileName/personalized | 房间/报告标签与来源文件名降级 | 是 | RF4-4、RF4-5 |
| R4-1/R4-2 测试与冒烟 | 287/287、JaCoCo、qwen stub 18 断言 | 前端不重复断言后端实现，只在契约检查中验证前端消费的 shape/错误码 | 否 | RF5-2 |
| R4-3/R4-4 文档与演示 | README、api.http、答辩第 16 步 | frontend README、RF 验收记录、前端演示路径 | 文档 | RF5-4 |

#### 2.5.3 对照结论与边界

- **可直接对照的部分**：R-01~R-10 接口、4 种简历状态、10006~10010 错误码、六维评分字段、建议结构、focus-skills 结构、个性化面试详情的 3 个增量字段、报告对比文案前缀。
- **不能由前端单独证明的部分**：组卷优先级、题干改写降级、追问 Prompt 注入。它们由后端 R3 IT/日志证明；前端只负责把接口返回如实渲染，并在验收记录中引用后端证据，避免“前端看起来对 = 后端规则一定对”的误判。
- **不得前端重算的部分**：总分、六维分、riskLevel、hitRatio、provider、是否个性化。前端一律使用后端值；缺失时展示空值/降级，不自行补分或推断。

### 2.6 接口 → 页面 → 测试覆盖矩阵

| 接口 | 页面/函数入口 | 主要交互 | 自动化落点 |
|---|---|---|---|
| R-01 上传 | `/resumes` → `uploadResume` | 选文件、可选岗位、进度、FAILED 提示 | API 单测、上传组件测试、E2E-RF-01/02 |
| R-02 列表 | `/resumes` → `listResumes` | 分页、状态、默认、删除后刷新 | API 单测、列表组件测试、E2E-RF-01 |
| R-03 详情 | `/resumes/:id` → `getResume` | 轮询、ANALYZED 渲染、FAILED 渲染 | 轮询单测、详情组件测试、E2E-RF-01 |
| R-04 分析结果 | `/resumes/:id` → `getResumeAnalysis` | 详情缺 analysis 时补拉；10006 继续轮询 | 轮询/详情组件测试、契约检查 |
| R-05 重分析 | `/resumes/:id` → `reanalyzeResume` | 失败重试/覆盖重评、10006 提示 | 详情组件测试、契约检查 |
| R-06 设默认 | `/resumes`、`/resumes/:id` → `setActiveResume` | 仅 ANALYZED 可点；刷新回显 | 列表/详情组件测试、E2E-RF-01 |
| R-07 删除 | `/resumes`、`/resumes/:id` → `deleteResume` | 二次确认、页边界回退、历史报告不受影响 | 列表组件测试、E2E-RF-01、契约检查 |
| R-08 重点技能 | `/interview/setup` → `getFocusSkills` | 命中/缺口/命中率、失败不阻塞 | 设置页组件测试、E2E-RF-03 |
| R-09 创建面试 | `/interview/setup` → `createInterview` | 个性化开关、只传 ANALYZED resumeId、10009/40401 | payload 单测、设置页组件测试、E2E-RF-03 |
| R-10 面试详情 | `/interview/:id`、报告页 → `getInterview` | 个性化标签、来源文件名、报告对比卡判定 | 房间/报告组件测试、E2E-RF-03、契约检查 |

---

## 3. 信息架构与路由

### 3.1 新增路由

均挂在现有 `StudentLayout` 的 `/` 父路由下，继承 `requiresAuth: true, roles: ['STUDENT']`。

| 路径 | name | 视图 | 权限 | 说明 |
|---|---|---|---|---|
| `/resumes` | `resumes` | `ResumeListView` | STUDENT | 简历管理：上传、列表、分页、默认/删除/重试 |
| `/resumes/:id(\\d+)` | `resume-detail` | `ResumeDetailView` | STUDENT | 轮询详情、六维分析、建议、重分析 |

页面全部使用 `() => import('@/views/resume/...')` 懒加载；详情页 `meta.activeMenu='/resumes'`，保证面包屑/侧栏高亮。

### 3.2 导航

- `StudentLayout` 菜单新增：`{ path:'/resumes', label:'简历管理', icon: Document }`。
- 放置顺序建议：首页、岗位选择、**简历管理**、面试历史、能力成长、学习推荐、个人中心。
- 导航在移动端沿用现有折叠行为；不新增独立布局。
- 首页是否增加简历快捷卡作为可选项（P1，不纳入核心验收），避免本期扩大首页改动面。

### 3.3 权限与守卫

- 管理员访问 `/resumes` 时沿用现有规则：重定向 `/admin/dashboard`。
- 后端简历接口只要求登录，但前端按产品语义只给学生入口。
- 不修改全局守卫；新增路由 child meta 即可。
- 直接刷新 `/resumes/:id` 必须能按登录态恢复，40401 显示“简历不存在或已删除”。

### 3.4 URL 状态约定

| 页面 | 查询参数 | 约定 |
|---|---|---|
| `/resumes` | `page`, `size` | 与服务端分页同步；默认 `page=1,size=10`；size 仅 10/20/50；非法值回退 |
| `/resumes/:id` | 无 | 简历 ID 走 path；轮询进度不写 URL |
| `/interview/setup` | 保持既有 `positionId`；本期不新增 `resumeId` 查询参数 | 刷新设置页后个性化开关恢复为关闭，避免旧简历 ID 造成不可解释的脏状态；如需深链另立任务 |

---

## 4. 页面与交互规格

### 4.1 简历管理页 `/resumes`

#### 4.1.1 目标与数据源

- 目标：一站式上传简历、查看处理状态、进入分析详情、管理默认简历。
- 数据源：`GET /api/positions`（可选岗位下拉）、`POST /api/resumes`、`GET /api/resumes`、`PUT /api/resumes/{id}/active`、`DELETE /api/resumes/{id}`、`POST /api/resumes/{id}/reanalyze`。

#### 4.1.2 结构

1. 页头：标题“简历管理”、简短说明“上传后自动进行脱敏与六维分析”、刷新按钮。
2. 上传卡（响应式左栏/顶部）：
   - 可选“分析对照岗位”下拉；不选表示通用分析。
   - 拖拽/点击选择单文件；`accept=".pdf,.docx,.md,.txt"`。
   - 固定提示：支持 PDF/DOCX/MD/TXT；≤10MB；扫描件不支持；.doc 请另存为 .docx。
   - 已选文件 chip（文件名、大小、移除）；校验失败就地提示。
   - “上传并开始分析”按钮，上传中显示进度或 loading，防重复提交。
3. 列表卡（主栏）：
   - 每项显示：文件类型图标、文件名、绑定岗位/“通用分析”、创建时间、状态徽标、总分（仅 ANALYZED）、默认标记。
   - 操作：查看详情；ANALYZED 可“设为默认”；ANALYZED/FAILED 可“重新分析”（FAILED 解析类优先引导重新上传）；删除（二次确认）。
   - ANALYZING/PENDING：展示轻量进度条/动画和“分析中”；不允许设为默认；不提供重分析。
   - 空态：引导上传第一份简历；错误态：ErrorState + traceId + 重试。
   - 分页：服务端分页，size 10/20/50，页面同步 URL；total 显示。

#### 4.1.3 交互规则

- 客户端预校验：扩展名、空文件、≤10MB、`.doc` 特殊提示；**不把浏览器 MIME 当唯一依据**，最终由后端复核。
- 上传使用 `FormData`，不手动设置 `Content-Type`；超时 60s。
- 上传返回后：
  - `status=FAILED`：提示“文件已收到但解析失败”，刷新列表，并导航/提供“查看失败原因”；
  - `status=ANALYZING`：关闭上传中状态；可立即跳转 `/resumes/:id` 展示分析进度，或停留列表并触发列表轮询。推荐**跳转详情页**，让用户看到明确进度。
- 设默认：按钮 loading 锁；成功刷新列表（原默认自动取消）；40001/40401 就地提示并刷新。
- 删除：`ElMessageBox.confirm`，说明“删除后历史面试报告仍保留，但列表和新面试不可再引用”；成功后刷新当前页；若当前页删除后为空且 page>1，回退一页。
- 10010：上传卡显示后端 message，并提供“去删除旧简历”的滚动/聚焦列表动作；不展示前端臆测的剩余配额。
- 10007/10008：列表不直接展示长 failReason，仅显示“失败”；详情页展示原因。

#### 4.1.4 列表轮询

- 仅当当前页存在 `ANALYZING`/`PENDING` 项时启动。
- 每 2s 刷新当前列表页；当前页无分析中项后停止。
- 上限 60s；超时后停止轮询，显示“分析仍在进行，可稍后刷新”，保留手动刷新按钮。
- 页面隐藏时暂停发请求；恢复可见后立即刷新一次；卸载时清理定时器与未完成请求。
- 轮询失败一次静默重试；连续/40401 错误转 ErrorState，不无限 toast。

### 4.2 简历分析详情页 `/resumes/:id`

#### 4.2.1 数据加载与轮询

1. 进入页面立即 `GET /api/resumes/{id}`。
2. 40401 → 404 空态“简历不存在或已删除”，返回列表。
3. `PENDING`/`ANALYZING` → 渲染分析进度面板，启动 2s 轮询；上限 60s。
4. 轮询终止条件：
   - `ANALYZED`：停止轮询；若 `detail.analysis` 存在直接渲染；若缺席则调用一次 R-04，仍 10006 则继续轮询（最多一次补拉）。
   - `FAILED`：停止轮询，进入失败态。
   - 40401：停止并显示 404。
   - 网络错误：保留当前状态，页面内提示“同步失败，正在重试”；不要清空已有内容。
5. 组件卸载、路由 ID 变化、重新分析时：Abort 旧请求、清空旧定时器、递增请求序号，丢弃过期响应。
6. 页面隐藏时暂停轮询；恢复可见后立即刷新一次；60s 上限按实际等待截止时间判断。

#### 4.2.2 ANALYZING/PENDING 状态

- 展示：文件信息、状态徽标、动画进度、“正在解析并分析简历”、已等待秒数。
- 文案：mock 下通常几秒；“超过 60 秒仍未完成时可稍后刷新”。
- 操作：刷新、返回列表；禁用“重新分析”。
- 不显示旧分数/建议（R-05 后详情不返回旧 analysis）。

#### 4.2.3 ANALYZED 状态

页面自上而下：

1. **头部概览**：文件名、状态、岗位/通用分析、上传时间、字符数、默认标记。
2. **总分卡**：总分（ScoreRing，0~100，复用现有组件）、Provider 标签（mock/qwen，仅作来源说明）、`summary` 总评。
3. **六维分析**：
   - 雷达图：basic/education/skill/project/experience/expression，固定中文标签与顺序。
   - 维度条：分数、色带沿用现有报告规范（<60 红、60~74 橙、75~84 蓝、≥85 绿）。
   - 缺失维度显示“—”，不伪造 0 分；不因单个维度缺失使整页崩溃。
4. **亮点**：`strengths[]`，空则显示“暂无亮点记录”。
5. **改进建议**：
   - 按 `riskLevel` 分为高/中/低三组，组内保持后端返回顺序。
   - 每组使用折叠面板并显示条数；HIGH 默认展开，MEDIUM 默认展开，LOW 建议折叠。
   - 每条展示：标题、维度标签、`issue`、`suggestion`、`evidence`（无证据显示“未提供原文证据”）；所有字段用文本插值，禁止 `v-html`。
   - `suggestions` 为空时显示空态而不是渲染空白面板。
6. **解析摘要（可折叠）**：展示 `digest.skills` 的名称/层级、`digest.projects` 的项目名/技术栈/亮点、教育/经历摘要；只使用已脱敏数据，不展示联系方式。若 digest 缺席，显示“摘要暂不可用”。
7. **页面操作**：设为默认、重新分析、删除、返回列表。
8. **底部**：`建议按本简历准备个性化面试` 的提示；不直接自动创建面试（避免无岗位上下文），用户经设置页开启个性化。

#### 4.2.4 FAILED 状态

- 展示 `failReason`，去掉 `[PARSE] ` / `[AI] ` 前缀后给用户看，同时保留供分类判断的原始值。
- `[PARSE]`：解析失败，主按钮“重新上传”（返回列表并聚焦上传卡）；次按钮“重新分析”（R-05，说明可能仍失败）。
- `[AI]`：分析失败，主按钮“重新分析”（R-05）；次按钮“重新上传”。
- R-05 期间：按钮 loading；返回 10006 时提示“分析进行中”并开始轮询；成功后清空失败态、进入 ANALYZING 进度。
- 40401：空态，不显示重试。

#### 4.2.5 设默认与删除

- 仅 `ANALYZED` 显示“设为默认”；已是默认时显示禁用状态或“当前默认”。
- 删除二次确认；成功后 `router.replace('/resumes')` 并提示；历史面试报告仍可查看的说明必须出现在确认文案中。

### 4.3 面试设置页 `/interview/setup` 增量

#### 4.3.1 新增区块

在“选择岗位”与“作答方式”之间新增“个性化面试（可选）”区块；原有区块序号顺延。区块包含：

- `el-switch`：默认关闭，文案“基于简历个性化出题”。
- 开关关闭：不展示简历下拉；不发送 `resumeId`。
- 开关打开：
  - 加载简历列表 `listResumes({ page:1, size:50 })`（后端每用户最多保留 20 份，单页足够；仍按 Page 返回处理）。
  - 下拉只列出 `status=ANALYZED` 的简历；优先选中 `isActive=true`，否则第一份。
  - 选项展示文件名、总分（如有）、默认标记；ANALYZING/FAILED 不进入可选列表，可另给“去简历管理页查看/重试”的文字链接。
  - 无 ANALYZED 简历：内联空态“还没有可用的已分析简历”，按钮“去上传简历”跳 `/resumes`；此时可关闭开关继续普通面试。
  - 加载失败：内联错误 + 重试；允许关闭开关继续普通面试。
- 选中简历后，展示“简历绑定岗位与当前面试岗位可不同；匹配按当前岗位计算”的提示。

#### 4.3.2 R-08 重点考察预览

- 触发条件：开关打开 + 选中 ANALYZED 简历 + 当前岗位已加载。
- 请求：`getFocusSkills(resumeId, { positionId: form.positionId })`。
- 请求控制：简历/岗位变化时 Abort 或忽略旧响应；单独 `focusLoading/focusError`，不阻塞岗位加载与创建。
- 渲染：
  - 命中技能 chips：`skillName` + `weight`；tooltip/小字展示 `matchedTerms`。
  - 缺口技能 chips：使用弱化样式，文案“简历未体现”。
  - 命中率：`hitRatio` 用百分比；0 时展示“简历与岗位技能暂无交集，将按通用策略组卷”。
  - 若 `matched/gaps` 均为空：显示“暂无预览结果”，仍允许创建。
- 错误：
  - 40401：失效简历，清除选择、刷新列表并提示；
  - 40001：提示检查岗位/简历；
  - 网络错误：显示“预览暂不可用，不影响创建面试”，允许继续。

#### 4.3.3 创建请求与提交

- 表单校验新增：
  - 开关打开但无可用简历/未选择 → `formError='请选择一份已完成分析的简历，或关闭个性化面试'`，禁止提交。
  - 开关关闭 → 忽略任何残留选择。
- 请求体：
  - 开启且有选择：`{ ...原有字段, resumeId: selectedResumeId }`；
  - 关闭：与基线逐字段一致，**不出现 `resumeId` 键**。
- 错误处理：
  - 10009：提示“该简历尚未完成分析”，刷新简历列表，保留其余表单；
  - 40401：提示“简历不存在或无权访问”，清除选择并刷新；
  - 40001/40002/50001：沿用现有表单错误与 traceId 展示；
  - 成功：沿用现有 `router.push({ name:'interview-room', state:{ autoStart:true } })`。
- 提交锁与防重复点击沿用现有逻辑；R-08 未完成不应阻止提交。

### 4.4 面试房间 `/interview/:id` 增量

- `InterviewDetailVO` 类型增加：
  - `personalized?: boolean`
  - `resumeId?: number | null`
  - `resumeFileName?: string | null`
- 头部标签区：
  - `personalized === true` 时展示 `el-tag`“个性化面试”；
  - 有 `resumeFileName` 时展示“来源：{文件名}”；
  - 个性化但文件名为空时展示“来源简历已删除或不可用”，不报错。
- 不改变消息、WS、计时、作答、结束/中止逻辑；普通面试 DOM 与交互保持基线。
- 刷新恢复时仍能从 R-10 获取上述字段；简历删除不影响进行中的会话。

### 4.5 面试报告 `/interview/:id/report` 增量

- 报告页已并行调用 `GET /interviews/{id}`；用 `detail.personalized` 与 `detail.resumeFileName` 渲染：
  - 头部新增“个性化面试”标签和来源简历文件名（可为空降级）。
  - 新增 `ResumeComparisonCard`，位于“亮点/不足/改进建议”之后或独立一行；标题“简历自述 vs 本场实测”。
- 数据拆分：
  - 使用 `src/utils/resume.ts` 的集中常量与函数：
    - strength 前缀：`"简历中的 "`
    - weakness 前缀：`"简历中自述掌握 "`
  - 从 `report.strengths/weaknesses` 中分离出对比条目；原“亮点/不足”卡片只渲染剩余条目，避免同一条出现两次。
  - 卡片分两列：绿色“经受住追问验证”、红色“表现偏弱/建议巩固”；原文文案直接展示，前端不重新拼接分数。
  - 个性化会话但无匹配条目时，卡片显示空态“本场未考察到可与简历技能对比的题目”；普通面试不显示该卡片。
- 打印样式：对比卡片随报告打印；空态在打印时隐藏或保留简短说明，按现有 print.scss 规则统一处理。
- 推荐、逐题证据、音频回放、10004 轮询与重试逻辑不改动。

### 4.6 响应式、可访问性与视觉规范

- 复用液态玻璃设计令牌与 GlassPanel；不引入新的视觉体系。
- 断点检查：1440 / 1024 / 768 / 390，无横向滚动。
- 上传区支持键盘操作；选择文件、提交、重试按钮有明确可读标签。
- 状态不只靠颜色表达：徽标同时包含文字；分数保留数字。
- 轮询状态使用 `aria-live="polite"`，不要每秒强制读屏。
- 长文件名、长证据句、最多 8 条建议均需换行/折叠，不撑破卡片。
- 所有 AI/后端文本用 `{{ }}` 插值，禁止 `v-html`；外链策略本期不新增。


### 4.7 与主体视觉设计的一致性

> **结论**：本计划不是重新设计一套“简历风格”，而是沿用 F1~F6 已落地的 **Liquid Glass 液态玻璃视觉体系**。新增页面/组件只组合现有令牌和公共组件，不引入新字体、新主色、独立背景或第三方 UI 依赖。

#### 4.7.1 基线视觉资产复用表

| 视觉层 | 主体已有资产 | 简历页面/组件用法 |
|---|---|---|
| 页面背景 | `AppBackdrop` + `--color-bg` + 全局渐变/装饰 | 简历列表、详情直接由 `StudentLayout` 提供背景，不在页面内另画底色 |
| 卡片材质 | `GlassPanel` 的 `default/strong/subtle`、`--glass-bg/--glass-border/--glass-shadow` | 上传卡、列表项、分析详情各区块统一使用；主信息卡用 `strong`，辅助说明用 `subtle` |
| 设计令牌 | `src/styles/tokens.css` 中的品牌色、语义色、间距、圆角、阴影、字体、图表色板 | 只引用变量；禁止在简历页面硬编码新的 hex 色值（状态色和图表色除外，且必须取 `--chart-*`/语义 token） |
| 页面标题 | 现有大字标题 + 小号 eyebrow + 副标题模式（Setup/Home/Report 均采用） | `/resumes`、`/resumes/:id` 沿用同一字号层级 `--font-size-2xl/--font-size-sm`，不另设超大 hero |
| 主按钮 | `el-button type="primary" size="large"` + Element Plus 主题覆盖 | “上传并开始分析”“重新分析”“创建并进入房间”沿用现有主操作样式 |
| 状态徽标 | 既有 `el-tag effect="light" round` / `StatusTag` 的圆点和语义色 | 新增 `ResumeStatusTag` 复用圆点+文字结构：ANALYZING warning、ANALYZED success、FAILED danger、PENDING info |
| 分数表达 | 报告页 `ScoreRing`、`DimensionBars`、`scoreTone` 色带与 `--chart-*` | 简历总分环、六维维度条沿用同一色带规则（<60 红、60~74 橙、75~84 蓝、≥85 绿） |
| 空/错/加载态 | `EmptyState`、`ErrorState`、`LoadingSkeleton`、`AppErrorBoundary` | 简历页不手写另一套空态；40401、网络失败、分析中等统一复用 |
| Element Plus 主题 | `src/styles/element-overrides.scss` 的玻璃弹窗/卡片/表单覆盖 | 上传下拉、确认框、折叠面板自动继承；不新增 `el-card` 自定义皮肤 |
| 动效 | `--transition-fast/base`；全局 `prefers-reduced-motion` | 列表 hover 上浮 2px；分析中可以已有 loading 动效；禁止长时装饰动画 |
| 响应式 | 现有 1440/1024/768/390 安全断点与移动端单列规则 | 上传区+列表桌面双栏、≤1024 单列；详情雷达/建议在窄屏纵向堆叠 |

#### 4.7.2 页面级视觉落位

- **`/resumes`**：顶部标题区保持与 `/home`、`/positions` 相同的前后间距；上方/左栏为上传 `GlassPanel`，右栏为列表 `GlassPanel`。上传区用玻璃内层虚线 drop zone，颜色只取 `--glass-border-strong`、`--color-primary-soft`；文件状态和操作按钮使用现有 tag/button 语义。桌面双栏比例建议 `minmax(0, 1.4fr) / minmax(320px, 0.8fr)` 或与现有 Setup 的 1.55/0.75 栅格一致。
- **`/resumes/:id`**：使用与 `ReportView` 相同的信息节奏——`GlassPanel tone="strong"` 做分数/文件概览 hero，下面两列雷达 + 维度条，再是建议折叠区；颜色、卡片间距、panel head 文案层级与报告页一致。失败态直接复用 `ErrorState`/空态排版，不另做红色大背景。
- **`/interview/setup` 个性化区块**：沿用 Setup 现有 `.section` 的序号、标题、副标题、字段和提示样式；开关与简历下拉使用现有 `el-switch/el-select` 尺寸；focus-skills chips 复用岗位页现有 skill-chips 视觉。
- **房间/报告增量**：只插入现有 `el-tag` 与 `GlassPanel` 卡片，不改变房间两栏布局、报告 hero 结构或打印版式；报告对比卡片复用报告 panel 的头部/间距/打印规则。
- **移动端**：所有新卡片保持 `--glass-radius` 和 `--space-4` 内边距；长文件名与建议正文 `overflow-wrap:anywhere`，不产生横向滚动；操作按钮允许换行。

#### 4.7.3 视觉验收判定

- 新增页面与 `HomeView`、`PositionListView`、`ReportView` 并排截图时，背景、玻璃材质、圆角、阴影、字号层级、主按钮颜色一致。
- 任何新增 SCSS 不得出现新的主色十六进制值；新增图表颜色必须使用 `--chart-*` 或现有 `scoreTone`。
- 在浏览器不支持 `backdrop-filter` 或系统开启“减少透明度”时，简历卡片与主体一样走 `--glass-bg-fallback` 实色降级，文字仍可读。
- 1440/1024/768/390 四档均无横向滚动；移动端上传区、列表操作、建议折叠不会挤压或溢出。
- 打印报告中简历对比卡沿用报告打印样式，不被分页截断。

---

## 5. 工程改动与实现设计

### 5.1 文件改动清单

**新增**

```text
ai-interview/frontend/src/
├── api/resume.ts
├── types/resume.ts
├── utils/resume.ts
├── composables/useResumePolling.ts
├── components/resume/
│   ├── ResumeUploadPanel.vue
│   ├── ResumeCard.vue
│   ├── ResumeStatusTag.vue
│   ├── ResumeAnalysisProgress.vue
│   ├── ResumeScorePanel.vue
│   ├── ResumeRadarChart.vue
│   └── ResumeSuggestionGroup.vue
├── components/report/ResumeComparisonCard.vue
└── views/resume/
    ├── ResumeListView.vue
    └── ResumeDetailView.vue

ai-interview/frontend/
├── e2e/resume.spec.ts
└── docs/RF-验收记录.md
```

**修改**

```text
src/api/index.ts                 # export * from '@/api/resume'
src/router/index.ts              # 2 条新路由
src/layouts/StudentLayout.vue    # 增加“简历管理”菜单
src/types/api.ts                 # BUSINESS_CODE 增加 10006~10010
src/types/interview.ts           # CreateInterviewPayload.resumeId；InterviewDetailVO 三个增量字段
src/utils/constants.ts           # 错误码兜底文案
src/views/interview/SetupView.vue
src/views/interview/RoomView.vue
src/views/interview/ReportView.vue
scripts/contract-check.mjs       # 简历端点与既有扩展字段断言
README / frontend/README.md      # 功能、接口、测试、演示路径
```

不修改 `vite.config.ts` 的覆盖率阈值，不引入新依赖（ECharts 已存在且 RadarChart 已注册）。

### 5.2 类型契约草案

完整草案见[附录 A](#附录-a-类型契约草案)。要点：

- `ResumeStatus = 'PENDING' | 'ANALYZING' | 'ANALYZED' | 'FAILED'`
- `ResumeRiskLevel = 'HIGH' | 'MEDIUM' | 'LOW'`
- `ResumeDimension = 'basic' | 'education' | 'skill' | 'project' | 'experience' | 'expression'`
- `dimensionScores` 用 `Partial<Record<ResumeDimension, number>>`，允许缺维。
- `InterviewDetailVO` 的 `personalized` 虽由后端恒返回，前端仍声明为可选布尔值以兼容旧响应/测试桩。
- 所有分页统一复用 `PageResult<T>`。

### 5.3 API 层

新增 `src/api/resume.ts`，全部通过现有 `request<T>()` 入口，不直接 import axios：

```ts
export function uploadResume(
  file: File,
  positionId?: number,
  onProgress?: (percent: number) => void,
): Promise<UploadResumeVO>

export function listResumes(params: {
  page: number
  size: number
  signal?: AbortSignal
}): Promise<PageResult<ResumeItemVO>>

export function getResume(id: number, signal?: AbortSignal): Promise<ResumeDetailVO>
export function getResumeAnalysis(id: number, signal?: AbortSignal): Promise<ResumeAnalysisVO>
export function reanalyzeResume(id: number): Promise<UploadResumeVO>
export function setActiveResume(id: number): Promise<{ id: number; isActive: boolean }>
export function deleteResume(id: number): Promise<{ id: number; deleted: boolean }>
export function getFocusSkills(
  id: number,
  positionId?: number,
  signal?: AbortSignal,
): Promise<FocusSkillsVO>
```

约束：

- 上传 `FormData.append('file', file)`；`positionId` 有值才 append，并转字符串；禁止手动设置 multipart boundary。
- 上传超时 60s；其他简历 GET 20s；POST R-05 30s。
- 不在 API 层自动重试；轮询/重试由页面控制。
- 查询参数用现有 `cleanParams` 或条件对象，避免空串/undefined。
- 删除和设默认的响应可能是最小对象，调用方以刷新后的数据为准。

### 5.4 轮询 composable

新增 `src/composables/useResumePolling.ts`，统一实现详情页与列表页轮询：

```ts
export interface ResumePollingOptions<T> {
  fetcher: (signal: AbortSignal) => Promise<T>
  shouldContinue: (value: T) => boolean
  onData: (value: T) => void
  onError?: (error: unknown) => void
  onTimeout?: () => void
  intervalMs?: number       // 默认 2000
  maxDurationMs?: number    // 默认 60000
}

export function useResumePolling<T>(options: ResumePollingOptions<T>): {
  isPolling: Ref<boolean>
  elapsedMs: Ref<number>
  start: () => void
  stop: () => void
  refreshNow: () => Promise<void>
}
```

实现要求：

- 使用“一次请求完成后再 setTimeout”的串行模式，禁止 `setInterval` 造成请求堆叠。
- 每次请求带独立 `AbortController`；`stop()`/`onBeforeUnmount` 时 abort。
- `start()` 后立即请求一次，之后每 2s；终止条件按 `shouldContinue(最新值)`。
- 60s 到期调用 `onTimeout` 并停止；页面上显示“仍在分析，可稍后刷新”。
- 页面隐藏时暂停发请求；`visibilitychange` 恢复时立即 `refreshNow()`。
- 对 40401 一类不可恢复错误停止轮询并交给页面错误态；普通网络错误可记录后继续，避免瞬时抖动中断。
- 列表页在 `fetcher` 中刷新当前页；`shouldContinue` 判断 `records.some(r => r.status === 'PENDING' || r.status === 'ANALYZING')`。
- 不新增 Pinia store；轮询状态与数据均由页面持有。

### 5.5 工具函数

新增 `src/utils/resume.ts`，集中：

- `RESUME_ACCEPT_EXTENSIONS`、`RESUME_MAX_FILE_SIZE`、`RESUME_STATUS_META`、`RESUME_DIMENSION_META`、`RISK_LEVEL_META`、`RESUME_COMPARISON_PREFIXES`。
- `validateResumeFile(file): { ok: true } | { ok: false; message: string }`
- `formatFileSize(bytes?: number | null): string`
- `resumeFailureKind(reason?: string | null): 'PARSE' | 'AI' | 'UNKNOWN'`
- `stripResumeFailPrefix(reason?: string | null): string`
- `groupResumeSuggestions(suggestions): Array<{ riskLevel; items }>`
- `isResumeComparisonItem(text: string): boolean`
- `splitResumeComparisons(strengths, weaknesses): { resumeStrengths; resumeWeaknesses; otherStrengths; otherWeaknesses }`
- `buildResumeRadarOption(dimensionScores)`：仅使用已有维度，不伪造缺失项。

### 5.6 组件职责

| 组件 | 关键 props/emits | 职责 |
|---|---|---|
| `ResumeUploadPanel` | `positions`, `submitting`, `progress`, emits `submit(file, positionId?)` | 文件选择、拖拽、客户端校验、上传提示；不直接调 API |
| `ResumeStatusTag` | `status` | 统一状态徽标与文字/颜色 |
| `ResumeCard` | `resume`, `actionLoading`, emits `detail/active/reanalyze/delete` | 列表项展示与操作分发 |
| `ResumeAnalysisProgress` | `status`, `elapsedMs`, `timeout`, `loading` | 分析中/超时提示与刷新按钮 |
| `ResumeScorePanel` | `analysis` | 总分环、Provider、六维维度条、总评 |
| `ResumeRadarChart` | `scores` | ECharts 六维雷达，复用 `useEchart`，卸载 dispose |
| `ResumeSuggestionGroup` | `suggestions` | 风险分组、折叠面板、证据句 |
| `ResumeComparisonCard` | `personalized`, `resumeFileName?`, `strengths`, `weaknesses` | 报告中的简历对比卡；空态与来源标识 |
| `ResumeDetailView` | 路由参数 | 数据加载、轮询、重分析、默认/删除编排 |
| `ResumeListView` | URL 分页 | 上传、列表、列表轮询、操作编排 |

组件不得直接调用 Axios；页面不直接操作 localStorage。

### 5.7 状态与数据流

```text
ResumeListView
  ├─ onMounted -> listResumes(page,size)
  ├─ upload success -> router.push(/resumes/:id)（解析失败则提示并刷新）
  ├─ active/delete -> API -> 刷新当前页
  └─ useResumePolling(listResumes) 仅当当前页有 ANALYZING/PENDING

ResumeDetailView
  ├─ onMounted -> getResume(id)
  ├─ status ANALYZING -> useResumePolling(getResume)
  ├─ status ANALYZED  -> analysis 缺失时补一次 getResumeAnalysis
  ├─ reanalyze -> 清状态 -> getResume 轮询
  └─ delete -> router.replace(/resumes)

SetupView
  ├─ 开关开启 -> listResumes(size=50) -> 过滤 ANALYZED -> 选 isActive/第一份
  ├─ 选择变化 -> getFocusSkills(resumeId, positionId)（旧请求作废）
  └─ 提交 -> createInterview({ ..., resumeId? })

RoomView / ReportView
  └─ 仅消费 InterviewDetailVO 增量字段；不改变既有主流程状态机
```

---

## 6. 关键流程、状态机与异常

### 6.1 上传 → 分析 → 详情轮询

```text
选择文件
  → 客户端扩展名/大小预校验（失败：就地提示，不发请求）
  → POST /api/resumes（multipart）
      → HTTP/业务错误：显示 message/traceId，保留文件
      → code=0 且 status=FAILED：提示解析失败，展示 failReason 入口
      → code=0 且 status=ANALYZING：进入 /resumes/:id 或刷新列表并轮询
  → GET /api/resumes/{id} 每 2s
      → ANALYZING/PENDING：继续，≤60s
      → ANALYZED：停止，渲染 analysis（缺失补 R-04 一次）
      → FAILED：停止，渲染失败态与重分析/重传
      → 40401：停止，404 空态
      → 60s 超时：停止，提示可稍后手动刷新
```

### 6.2 重新分析

```text
FAILED / ANALYZED
  → 点击“重新分析” → 二次确认（说明覆盖旧结果）
  → POST /api/resumes/{id}/reanalyze
      → code=0：清空当前分析视图，进入 ANALYZING，立即重新轮询
      → 10006：提示“正在分析”，保持/启动轮询
      → 40401：清空选择/回列表
  → 轮询至 ANALYZED 或 FAILED
```

### 6.3 创建设置页个性化面试

```text
个性化开关关闭
  → payload 不含 resumeId（普通面试基线）

个性化开关开启
  → 加载 ANALYZED 简历
  → 无可用简历：禁止提交，提供“去上传简历”
  → 选择简历 + 当前岗位
  → getFocusSkills（可失败，不阻塞）
  → POST /api/interviews { positionId, mode, difficulty, rounds, durationMinutes, resumeId }
      → 10009：提示未完成分析，刷新简历列表，保留表单
      → 40401：清除失效简历，刷新列表
      → 成功：进入房间，detail.personalized 应为 true
```

### 6.4 报告对比条目渲染

```text
GET /api/interviews/{id}/report + GET /api/interviews/{id}
  → detail.personalized=false：不渲染简历对比卡
  → detail.personalized=true：
       strengths 中匹配 "简历中的 " → resumeStrengths
       weaknesses 中匹配 "简历中自述掌握 " → resumeWeaknesses
       剩余 strengths/weaknesses → 原“亮点/不足”卡片
       渲染 ResumeComparisonCard（有来源文件名则展示，缺失则降级）
       若两类对比条目都为空：展示卡片空态，不误报
```

### 6.5 异常矩阵

| 场景 | 页面表现 | 是否阻塞主流程 |
|---|---|---|
| 上传格式/大小不合法 | 上传区就地错误、保留/清除文件按情况 | 是（本次上传） |
| 上传配额 10010 | 上传区提示 + 去删除旧简历 | 是（本次上传） |
| 上传后解析 FAILED | 详情失败态 + failReason；解析类主推重传 | 是（该简历分析） |
| 分析中 10006 | 分析进度 / 继续轮询 | 否 |
| 分析失败 10007 | 失败态 + 重新分析 | 是（该简历分析） |
| 列表/详情 40401 | 空态、返回列表 | 是（当前资源） |
| 设置页无 ANALYZED 简历 | 内联空态 + 上传 CTA；可关闭开关 | 否（可转普通面试） |
| R-08 失败 | 内联 warning；提交仍可用 | 否 |
| 创建面试 10009 | 表单错误 + 刷新简历列表 | 是（本次创建） |
| 报告对比条目缺失 | 对比卡空态；其余报告正常 | 否 |
| 网络失败 | ErrorState/页面内重试，保留表单与已加载数据 | 视场景 |

---

## 7. 测试计划

### 7.1 单元测试（Vitest）

新增/扩展：

| 对象 | 必测用例 |
|---|---|
| `api/resume.ts` | 8 个函数的 URL、method、参数、FormData 字段、超时；上传不手设 Content-Type；列表分页参数；R-08 positionId 可选；错误抛 BizError |
| `utils/resume.ts` | 扩展名白名单；`.doc` 特判；空文件；10MB 边界；`formatFileSize`；失败前缀分类/剥离；风险分组顺序；对比条目前缀拆分保持原数组顺序；雷达 option 缺失维度处理 |
| `useResumePolling` | 2s 间隔；无请求重叠；ANALYZED/FAILED 停止；60s 超时；stop/unmount abort；页面隐藏暂停/恢复刷新；瞬时错误继续 |
| 卡片/组件 | 状态徽标文案；ResumeCard 操作 emits；上传区校验提示；建议分组渲染与折叠；对比卡片普通/个性化/空态；房间个性化标签与文件名降级 |
| 设置页逻辑 | 只列出 ANALYZED；优先 isActive；无可用简历禁止提交；关闭开关时 payload 无 resumeId；10009 就地错误；R-08 失败不阻塞 |
| 报告拆分 | 对比条目从普通亮点/不足中移除，计数正确；普通面试不渲染对比卡 |

注意：现有覆盖率 include 为 `src/api/**/*.ts、src/stores/**/*.ts、src/utils/**/*.ts`；新增 `src/api/resume.ts`、`src/utils/resume.ts` 必须被覆盖。`useResumePolling` 虽不在覆盖率 include 内，也必须有单测，防止轮询回归。

### 7.2 组件/页面测试建议

- 使用 Vue Test Utils + `vi.mock` API 模块，不访问真实网络。
- 固定响应 fixture 覆盖：ANALYZING、ANALYZED 六维完整、ANALYZED 缺 analysis、FAILED `[PARSE]`、FAILED `[AI]`、分页空、40401。
- 轮询相关测试使用 `vi.useFakeTimers()` 与 Promise flush，避免真实等待 60s。
- 设置页测试验证：`resumeId` 只在开关开启且有选择时出现在 payload；关闭时对象不应有该键（用 `expect(payload).not.toHaveProperty('resumeId')`）。

### 7.3 E2E（Playwright）

新增 `e2e/resume.spec.ts`，使用后端 mock `ai.provider=mock`、demo01 或独立临时学生账号；测试数据必须在 finally/afterAll 中清理，避免触发 20 份保留配额。

建议用例：

1. **E2E-RF-01 上传→分析→详情**：
   - 进入 `/resumes`；
   - 用内存 buffer 上传唯一命名的 `qa/samples/resume_demo.md` 副本（不依赖固定文件名）；
   - 轮询到 `ANALYZED`；
   - 断言总分、六维雷达、建议 HIGH/MEDIUM/LOW 组、证据句至少一条；
   - 设为默认并在列表看到“默认”标记；删除后列表不可见。
2. **E2E-RF-02 解析失败→重新上传/重分析入口**：
   - 上传 `resume_short.txt` 副本；
   - 断言 FAILED、展示可读 failReason、主按钮“重新上传”；
   - 清理该简历。
3. **E2E-RF-03 个性化设置→房间标识**：
   - 先准备一份 ANALYZED 简历；
   - 进 `/interview/setup?positionId=...`，开启个性化、选择简历；
   - 断言命中/缺口技能与命中率可见；
   - 创建并进入房间，断言“个性化面试”标签与来源文件名；
   - 保存会话 ID 供清理或中止；不要求跑完整场以控制 E2E 时长。
4. **E2E-RF-04（可选）完整个性化报告对比**：
   - 完成 5 轮短回答→finish→轮询报告；
   - 若本场存在简历命中技能，断言“简历自述 vs 本场实测”卡片与至少一条对比文案；否则断言对比卡空态且普通亮点/不足不重复。
   - 该用例标记为 P1；若 E2E 时长超预算，可将报告对比项交由组件测试 + 后端 R3 IT 断言覆盖，并在验收记录中注明证据来源。

E2E 选择器使用 `data-testid`（见附录 B），不依赖易变 CSS 类名。测试结束后通过 API 删除临时简历；若接口失败，记录 cleanup 警告但不掩盖测试主断言。

### 7.4 契约检查（扩展现有脚本）

在现有 `scripts/contract-check.mjs` 基础上追加，至少覆盖：

- R-01 上传 demo 简历，code=0，status 为 ANALYZING/ANALYZED；
- 轮询 R-03 至 ANALYZED，断言 `analysis` 与 `digest` 存在；
- R-04 返回 `resumeId/provider/overallScore/dimensionScores/strengths/suggestions/summary`；
- R-02 返回 Page 结构且当前用户只看到自己的数据；
- R-05 重新分析受理（返回 ANALYZING）；
- R-06 设默认返回 `isActive=true`；
- R-08 返回 matched/gaps/hitRatio；
- R-09 用 ANALYZED resumeId 创建面试，断言 `personalized=true`；
- R-10 详情含 `personalized`，并按需含 `resumeId/resumeFileName`；
- R-07 删除后列表不可见，再用该 resumeId 创建面试为 40401（或对应契约错误）；
- 上传 `resume_short.txt` → R-03 FAILED → R-04 返回 10008；用该简历创建面试返回 10009；
- 断言详情/analysis 字符串中不出现样例的完整手机号与邮箱（PII 脱敏接口事实）。

验收时以脚本实际输出为准，不硬编码旧的“39/39”；新增至少 10 条简历相关契约/错误断言，全部通过后更新 `artifacts/contract-check.json` 与 README 数量说明。

### 7.5 手工验收与视觉检查

- 视口：1440×900、1024×768、768×1024、390×844；页面无横向滚动。
- 检查长文件名（80+ 字符）、8 条建议、长证据句、匹配技能 0/1/多条、空列表、错误态。
- 检查浏览器前进/后退、直接刷新详情页、网络断开/恢复、页面隐藏/恢复。
- 检查非个性化面试：设置页无 resumeId、房间无个性化标签、报告无对比卡且既有三栏内容不变。
- 截图留存至 `frontend/docs/screenshots/rf/`，并写入 `docs/RF-验收记录.md`。

### 7.6 质量门禁

沿用项目现有命令：

```bash
cd ai-interview/frontend
npm run lint
npm run type-check
npm run test:coverage
npm run build
npm run test:e2e
# 如后端可用，再执行：
npm run test:contract
```

门禁要求：

- lint 0 error / 0 warning；type-check 0 error；build 成功。
- 覆盖率保持现有阈值不回退：行/语句/函数 ≥70%、分支 ≥60%。
- E2E 既有 F1~F6 用例全绿 + 新增简历用例全绿。
- 契约脚本通过；无法启动后端时必须在验收记录中标注为待联调，不得口头宣称通过。
- 无 `pageerror`、无未处理 Promise rejection、无泄露的简历 PII。

---

## 8. 里程碑与任务分解

> 估算口径：1 人日 = 6 小时有效编码/调试；不含等待后端环境与答辩排练。单人建议顺序 RF1→RF2→RF3→RF4→RF5；RF4 在 RF1 完成后可与 RF2/RF3 部分并行（若有多人）。

### 总体排期

| 里程碑 | 内容 | 估算 | 依赖 |
|---|---|---:|---|
| RF1 | 契约基座：API/类型/错误码/工具/轮询 composable/路由骨架 | 0.5 人日 | 后端 R1~R4 已就绪 |
| RF2 | 简历管理页与上传闭环 | 1.5 人日 | RF1 |
| RF3 | 简历分析详情与轮询闭环 | 1.75 人日 | RF1、RF2（可复用上传后跳转） |
| RF4 | 个性化面试设置、房间与报告增量 | 1.5 人日 | RF1；后端 R3 已就绪 |
| RF5 | 契约/E2E/视觉/文档与最终验收 | 1.25 人日 | RF1~RF4 |
| **合计** |  | **6.5 人日** |  |

### RF1 契约基座（0.5 人日）

| 任务 | 产出 | 完成标准 |
|---|---|---|
| RF1-1 | `types/resume.ts`、`types/api.ts`/`types/interview.ts` 增量、`utils/constants.ts` 错误码 | type-check 通过；10006~10010 可用；resumeId/personalized 类型可选 |
| RF1-2 | `api/resume.ts`、`api/index.ts` 导出 | 8 个函数签名与附录 A 一致；无直接 axios；上传 FormData 正确 |
| RF1-3 | `utils/resume.ts` + 单测 | 文件校验、风险分组、前缀拆分、格式化用例全绿 |
| RF1-4 | `composables/useResumePolling.ts` + 单测 | 2s 串行轮询、终止、60s 超时、abort/隐藏暂停用例全绿 |
| RF1-5 | 路由与导航占位（可先渲染 EmptyState） | 直接访问 `/resumes`、`/resumes/1` 不白屏且受 STUDENT 守卫 |

**RF1 验收**：新增基础设施类型/API 单测通过；`npm run type-check`、`npm run lint` 通过；未修改后端。

### RF2 简历管理页与上传（1.5 人日）

| 任务 | 产出 | 完成标准 |
|---|---|---|
| RF2-1 | `ResumeUploadPanel.vue`、`ResumeStatusTag.vue` | 可选岗位、拖拽/点击、扩展名/10MB/.doc 校验、上传进度/提交锁 |
| RF2-2 | `ResumeListView.vue` + `ResumeCard.vue` | 服务端分页、状态/分数/默认展示、空态/错误态/traceId |
| RF2-3 | 上传后跳详情或刷新列表、FAILED 分支 | status=FAILED 不被误报成功；10010 就地提示 |
| RF2-4 | 设默认/删除/列表轮询 | 操作后刷新；删除当前页边界正确；列表轮询 2s/60s/卸载清理 |
| RF2-5 | 组件测试 | 上传校验、操作 emits、状态徽标、分页 URL 同步用例全绿 |

**RF2 验收**：学生可完成“选择文件 + 岗位 → 上传 → 在列表看到 ANALYZING/ANALYZED/FAILED”；普通接口回归不受影响。

### RF3 简历分析详情（1.75 人日）

| 任务 | 产出 | 完成标准 |
|---|---|---|
| RF3-1 | `ResumeDetailView.vue` 加载/404/轮询 | ANALYZING 2s 轮询；ANALYZED 停止；FAILED 停止；40401 空态 |
| RF3-2 | `ResumeScorePanel.vue`、`ResumeRadarChart.vue` | 总分 + 六维雷达 + 维度条 + summary；Provider 显示；缺失维度不崩溃 |
| RF3-3 | `ResumeSuggestionGroup.vue` + 摘要折叠区 | HIGH/MEDIUM/LOW 分组；标题/issue/suggestion/evidence 完整；空数组空态 |
| RF3-4 | 失败态 + R-05 重分析 | 区分 `[PARSE]`/`[AI]`；10006 处理；重分析后重新轮询；删除回列表 |
| RF3-5 | 组件/页面测试 | ANALYZED 缺 analysis 补 R-04；60s 超时；重分析路径；建议组渲染 |

**RF3 验收**：使用 `qa/samples/resume_demo.md` 可看到总分、六维分、3~8 条建议；使用 `resume_short.txt` 可看到 FAILED 原因与重传/重分析入口。

### RF4 个性化面试闭环（1.5 人日）

| 任务 | 产出 | 完成标准 |
|---|---|---|
| RF4-1 | SetupView 个性化开关/简历选择/状态加载 | 只列 ANALYZED；默认选中 isActive；无可用简历禁止提交；关闭时 payload 不含 resumeId |
| RF4-2 | focus-skills 预览 | matched/gaps/hitRatio（0~1）正确展示；旧请求作废；失败不阻塞创建 |
| RF4-3 | 创建错误映射 | 10009/40401 就地处理并刷新简历列表；成功进入房间 |
| RF4-4 | RoomView 个性化标识 | personalized=true 显示标签；文件名缺失降级；普通面试 UI 不变 |
| RF4-5 | ReportView + `ResumeComparisonCard.vue` | detail.personalized 判定；前缀拆分；普通卡片不重复；空态稳定 |
| RF4-6 | 针对 Setup/Room/Report 的组件测试 | 请求 payload、标签、报告拆分断言全绿 |

**RF4 验收**：设置页可基于 ANALYZED 简历创建个性化面试；房间显示来源；报告对个性化会话展示对比卡，普通报告完全保持原样。

### RF5 质量、联调与验收（1.25 人日）

| 任务 | 产出 | 完成标准 |
|---|---|---|
| RF5-1 | `e2e/resume.spec.ts` + 测试数据清理 | 上传/分析/个性化设置/房间标识 E2E 全绿；临时简历清理 |
| RF5-2 | `scripts/contract-check.mjs` 扩展 | 新增简历接口与扩展字段断言通过，结果写入 artifacts |
| RF5-3 | 手工视觉/响应式/异常回归 | 4 档视口无横向滚动；非个性化链路零回归；无 PII 泄露 |
| RF5-4 | `docs/RF-验收记录.md`、截图、README 更新 | 记录命令、证据、已知差量；截图路径可访问 |
| RF5-5 | 最终门禁 | lint/type-check/test:coverage/build/E2E/契约全绿或明确标注环境阻塞 |

**RF5 验收**：完成第 9 节全部验收项，交付记录可复现。

### 任务依赖图

```text
RF1 ──> RF2 ──> RF3 ──┐
  │                    ├──> RF5
  └────> RF4 ──────────┘
```

---

## 9. 验收标准与完成定义

### 9.1 用户故事验收

| 编号 | 验收内容 | 证据 |
|---|---|---|
| US-1 | 可上传 PDF/DOCX/MD/TXT；非法格式/超限/扫描件有明确反馈；可查看总分、六维分、3~8 条分级建议与证据 | E2E-RF-01/02、详情页截图、后端 IT |
| US-2 | 设置页可选 ANALYZED 简历并创建个性化面试；房间显示个性化标识；失败简历不能选中 | E2E-RF-03、请求 payload 测试、10009 组件测试 |
| US-3 | 设置页显示命中技能、缺口技能、命中率；0 命中显示通用组卷提示；预览失败不阻塞 | E2E-RF-03、focus-skills 组件测试 |
| US-4 | 报告个性化会话展示简历对比卡；普通报告不出现；条目不在亮点/不足中重复 | 报告组件测试、E2E-RF-04（可选）、后端 R3 IT 证据 |

### 9.2 功能验收清单

- [ ] `/resumes` 可直接访问；未登录跳登录；管理员不进入学生简历页。
- [ ] 上传组件限制 4 种扩展名与 10MB；`.doc` 有“另存为 .docx”提示；无文件不能提交。
- [ ] 上传成功但解析失败时（status=FAILED）展示失败反馈，不显示“分析中”。
- [ ] 列表分页 page/size 与 URL 同步；size 仅 10/20/50；空态/错误态完整。
- [ ] ANALYZING 项每 2s 更新，60s 后停止并提示；离开页面无定时器/请求泄漏。
- [ ] 详情页展示总分、六维雷达、维度条、summary、strengths、suggestions 分组及证据。
- [ ] 建议按 HIGH→MEDIUM→LOW 分组，组内顺序稳定；空建议有空态。
- [ ] FAILED 页显示去掉前缀的可读原因；`[PARSE]` 主推重传，`[AI]` 主推重分析。
- [ ] R-05 成功后可重新轮询到终态；10006 不弹全局错误。
- [ ] 设为默认后列表/详情立即回显，其他简历默认标记取消（刷新后）。
- [ ] 删除需二次确认；删除后列表不可见；历史面试报告仍可打开。
- [ ] 设置页开关默认关闭；关闭时创建请求完全没有 `resumeId` 字段。
- [ ] 开关开启时只允许 ANALYZED 简历；无可用简历有上传 CTA 且禁止提交。
- [ ] focus-skills 正确展示 matched/gaps/hitRatio；失败不影响创建。
- [ ] 创建面试 10009/40401 就地提示并刷新列表，不丢失其他表单字段。
- [ ] 个性化房间显示“个性化面试”和来源文件名；文件名缺失有降级文案。
- [ ] 个性化报告显示“简历自述 vs 本场实测”卡片；普通报告不显示。
- [ ] 报告对比条目不在原亮点/不足列表中重复。
- [ ] 所有后端文本用纯文本渲染，无 `v-html`，无完整 PII 展示。
- [ ] 4 档视口无横向滚动，长文本/长文件名不破版。
- [ ] `npm run check`、简历 E2E、契约脚本通过；既有 F1~F6 E2E 零回归。

### 9.3 非功能验收

- 视觉一致性：新页面与主体共用同一背景、GlassPanel、设计令牌、字号层级、主按钮、状态徽标、空/错/加载态与图表色板；详见 §4.7。
- 性能：上传面板与列表首屏不引入 ECharts；雷达图只在详情/报告页加载；简历详情异步 chunk 不显著影响首页。
- 稳定性：轮询无重叠请求；路由切换 abort；重复点击上传/重分析/设默认/删除有锁。
- 隐私：浏览器不持久化简历内容；API 错误日志不打印文件内容；UI 不显示原始联系方式。
- 可维护性：接口/类型/工具函数单一定义；错误码集中；报告前缀常量集中；无新增第三方依赖。

### 9.4 Definition of Done

每个任务完成必须同时满足：

1. 代码通过 lint、type-check、相关单元/组件测试；
2. 有明确可复现的验证命令或测试路径；
3. 不破坏既有 F1~F6 用例；
4. 新增公共行为有注释或 README 说明；
5. RF5 完成前，所有里程碑验收项均有证据（测试输出、截图、契约 JSON 或手工记录）。

---

## 10. 风险与应对

| # | 风险 | 影响 | 应对 |
|---:|---|---|---|
| 1 | 轮询请求重叠/路由切换后旧响应覆盖新状态 | 详情显示错乱、内存泄漏 | `useResumePolling` 串行请求 + AbortController + 请求序号；卸载 stop |
| 2 | 上传解析失败被误判为成功 | 用户以为进入分析却永远等不到结果 | 显式检查 `data.status === 'FAILED'`；接入 E2E-RF-02 |
| 3 | 浏览器 MIME 与扩展名不一致导致误拦截 | 合法 md/txt 上传失败 | 前端只做扩展名/大小预校验，MIME 以后端为准，不强制 MIME 白名单 |
| 4 | ANALYZED 后 analysis 短暂缺席 | 详情空白 | 详情状态为主；缺席时补调一次 R-04；10006 则继续轮询 |
| 5 | R-08 失败被错误地阻塞创建 | 用户无法开始面试 | focus 预览局部 warning；提交按钮只依赖简历选择与表单，不依赖预览成功 |
| 6 | 报告对比条目前缀变化 | 卡片识别失败或重复展示 | 前缀集中到 `utils/resume.ts`；单测锁定；普通卡片默认不重复；无匹配时显示空态 |
| 7 | 简历被删除后历史面试详情缺失文件名 | 房间/报告异常 | `resumeFileName` 可选；显示降级文案，不抛错 |
| 8 | 10009/40401 与表单错误混杂 | 用户不知道选哪份简历 | 设置页选择时预过滤 ANALYZED；错误后刷新简历列表并保留表单 |
| 9 | E2E 累积简历触发 20 份配额 | 后续用例上传 10010 失败 | 唯一文件名 + finally/afterAll API 删除；测试前清理本测试前缀数据 |
| 10 | 长文本/大文件阻塞移动端 | 体验下降 | 10MB 前端提示；长文件名、证据、建议换行/折叠；移动端单列布局 |
| 11 | 新增 API/utils 拉低覆盖率门禁 | CI 失败 | RF1 同步编写单测；RF5 以 `test:coverage` 验收 |
| 12 | 修改 Setup/Room/Report 引入既有链路回归 | F2~F6 验收失败 | 只在可选字段与新增区块上做加法；普通面试显式断言无 resumeId/无对比卡；保留既有 E2E |

---

## 11. 交付物与文档更新

### 11.1 代码交付物

- 新增/修改文件见 §5.1。
- 新增 E2E：`e2e/resume.spec.ts`。
- 扩展契约：`scripts/contract-check.mjs` + `artifacts/contract-check.json`。
- 新增验收记录：`frontend/docs/RF-验收记录.md`。
- 新增截图：`frontend/docs/screenshots/rf/`（至少 6 张：简历列表、上传校验、分析中、分析详情、设置页个性化、房间/报告标识）。

### 11.2 文档更新

| 文档 | 更新内容 |
|---|---|
| `ai-interview/frontend/README.md` | 功能清单加简历模块；接口清单加 8 个端点；本地演示路径；错误码 10006~10010；测试命令与 E2E 说明 |
| `README.md` | 已交付功能补“简历前端”；演示路径补“简历上传→分析→个性化设置” |
| `开发计划/AI模拟面试与能力提升平台_进度记录.md` | RF1~RF5 完成后登记状态、产物与决策；在此之前不提前宣称完成 |
| `frontend/docs/RF-验收记录.md` | 任务勾选、测试命令/结果、截图索引、已知问题与偏差 |
| `开发计划/AI模拟面试与能力提升平台_开发计划.md` | 本期完成后将本计划与 F/R 计划关联索引（若采用合并文档策略）；或保留本文独立引用 |

### 11.3 进度记录建议

- 开工时在进度记录登记新里程碑 `RF1~RF5` 与计划文档路径。
- 每个 RF 完成后更新任务表与验证记录。
- 若实际实现与本文冲突，按项目既有规则**不修改本计划**，在进度记录“变更与决策记录”登记偏差与原因，后续以进度记录为事实源。

---

## 12. 开工、完成条件与后续事项

### 12.1 开工条件

- 后端 R1~R4 已部署，`GET /api/resumes` 可返回当前用户简历（空数组也可）。
- 前端 F1~F6 `npm run check` 基线全绿。
- 可用测试账号（如 demo01）和后端 mock provider；`qa/samples/resume_demo.md`、`resume_short.txt` 存在。
- 已确认后端实际契约为本文 §2.2；若契约变更，先更新本文/进度记录再开工。

### 12.2 完成条件

- RF1~RF5 全部任务 ✅。
- §9.2 功能清单全部勾选；§9.4 DoD 满足。
- `npm run check`、简历 E2E、契约脚本和既有回归 E2E 通过，或对无法执行项有明确环境说明与替代证据。
- 交付物与文档更新完成。

### 12.3 后续可选事项（不纳入本期）

- 首页增加“简历诊断”快捷入口与最近一份分析摘要。
- 简历分析结果导出 PDF / 打印。
- 设置页支持从简历详情直接深链并预选 `resumeId`。
- 报告对比条目结构化字段（需后端接口变更，现阶段不假设）。
- 管理端简历统计看板（当前方案明确不做）。
- 简历样例集的 OCR/图片型处理（方案明确不做）。

---

## 附录 A 类型契约草案

> 以后端实际 JSON 为准；可选字段使用 `?: T | null`。以下作为实现起点，提交前与 `ResumeController`/DTO 对照一次。

```ts
import type { InterviewMode, InterviewStatus } from '@/types/interview'
import type { PageResult } from '@/types/api'

export type ResumeStatus = 'PENDING' | 'ANALYZING' | 'ANALYZED' | 'FAILED'
export type ResumeFileType = 'PDF' | 'DOCX' | 'MD' | 'TXT'
export type ResumeRiskLevel = 'HIGH' | 'MEDIUM' | 'LOW'
export type ResumeDimension =
  | 'basic'
  | 'education'
  | 'skill'
  | 'project'
  | 'experience'
  | 'expression'

export interface ResumeSuggestionVO {
  riskLevel: ResumeRiskLevel
  dimension: ResumeDimension
  title: string
  issue: string
  suggestion: string
  evidence?: string | null
}

export interface ResumeAnalysisVO {
  resumeId: number
  provider?: string | null
  overallScore: number
  dimensionScores: Partial<Record<ResumeDimension, number>>
  strengths: string[]
  suggestions: ResumeSuggestionVO[]
  summary?: string | null
  createdAt?: string | null
}

export interface ResumeItemVO {
  id: number
  fileName: string
  fileType: ResumeFileType
  positionId?: number | null
  positionName?: string | null
  status: ResumeStatus
  overallScore?: number | null
  isActive: boolean
  createdAt?: string | null
}

export interface UploadResumeVO {
  id: number
  fileName: string
  fileType: ResumeFileType
  fileSize: number
  positionId?: number | null
  status: ResumeStatus
  failReason?: string | null
  charCount?: number | null
  createdAt?: string | null
}

export interface ResumeDigestVO {
  skills?: Array<{ name: string; category?: string | null; level?: string | null }>
  projects?: Array<{ name?: string | null; techStack?: string[]; highlights?: string[] }>
  experiences?: Array<{ org?: string | null; role?: string | null; months?: number | null }>
  education?: { degree?: string | null; major?: string | null } | null
}

export interface ResumeProfileVO {
  basicInfo?: Record<string, string>
  education?: { degree?: string | null; major?: string | null; school?: string | null } | null
  skills?: Array<{ name: string; level?: string | null }>
  projects?: Array<{ name?: string | null; techStack?: string[]; highlights?: string[] }>
  experiences?: Array<{ org?: string | null; role?: string | null; months?: number | null }>
  honors?: string[]
}

export interface ResumeDetailVO {
  id: number
  fileName: string
  fileType: ResumeFileType
  fileSize: number
  positionId?: number | null
  positionName?: string | null
  status: ResumeStatus
  failReason?: string | null
  charCount?: number | null
  isActive?: boolean | null
  createdAt?: string | null
  updatedAt?: string | null
  profile?: ResumeProfileVO | null
  digest?: ResumeDigestVO | null
  analysis?: ResumeAnalysisVO | null
}

export interface MatchedSkillVO {
  skillCode: string
  skillName: string
  weight?: number | null
  matchedTerms?: string[]
}

export interface GapSkillVO {
  skillCode: string
  skillName: string
}

export interface FocusSkillsVO {
  resumeId: number
  positionId?: number | null
  positionName?: string | null
  matched: MatchedSkillVO[]
  gaps: GapSkillVO[]
  hitRatio: number
}

// interview.ts 增量
export interface CreateInterviewPayload {
  positionId: number
  mode: InterviewMode
  difficulty: number
  rounds: number
  durationMinutes: number
  /** 可选；关闭个性化时必须不传/省略 */
  resumeId?: number
}

export interface InterviewDetailVO {
  // ...既有字段保持不变
  resumeId?: number | null
  resumeFileName?: string | null
  personalized?: boolean
}
```

`PageResult<T>` 直接复用 `src/types/api.ts`，不重复定义。`ResumeFileType` 若后端未来扩展，需先改契约与类型，不在前端私自放开白名单。

---

## 附录 B 推荐 data-testid

| 页面/组件 | testid |
|---|---|
| 简历管理页 | `resume-page`, `resume-upload`, `resume-upload-input`, `resume-upload-submit`, `resume-list`, `resume-card`, `resume-empty`, `resume-pagination` |
| 简历卡片 | `resume-status`, `resume-score`, `resume-active`, `resume-action-detail`, `resume-action-active`, `resume-action-delete` |
| 上传校验 | `resume-file-error`, `resume-quota-error` |
| 分析详情 | `resume-detail`, `resume-detail-status`, `resume-analysis-progress`, `resume-score-panel`, `resume-radar`, `resume-suggestions`, `resume-risk-HIGH/MEDIUM/LOW`, `resume-fail-reason`, `resume-reanalyze` |
| 设置页个性化 | `setup-personalized-switch`, `setup-resume-select`, `setup-focus-skills`, `setup-focus-loading`, `setup-personalized-empty` |
| 房间 | `room-personalized`, `room-resume-source` |
| 报告 | `report-personalized`, `report-resume-comparison` |

选择器用于 E2E 与组件测试，不替代语义化文本断言。

---

## 附录 C 契约检查清单

> RF5 执行时逐项勾选；所有请求以后端实际响应为准。

- [ ] `POST /api/resumes`（multipart file + optional positionId）返回 `id/fileName/fileType/fileSize/status`；解析失败时 `code=0 && status=FAILED`。
- [ ] `GET /api/resumes?page=1&size=10` 返回 `records/total/size/current/pages`；`size>50` 返回 40002。
- [ ] `GET /api/resumes/{id}` 在 ANALYZING 时无 analysis；ANALYZED 时含 `analysis/digest/profile`；FAILED 时含 `failReason`。
- [ ] `GET /api/resumes/{id}/analysis` 在 ANALYZED 返回 `resumeId/provider/overallScore/dimensionScores/strengths/suggestions/summary`。
- [ ] `POST /api/resumes/{id}/reanalyze` 对 FAILED/ANALYZED 返回 ANALYZING；分析中重复调用可被 10006 拒绝（如时序可控）。
- [ ] `PUT /api/resumes/{id}/active` 仅 ANALYZED 返回 `isActive=true`；非 ANALYZED 返回 40001。
- [ ] `GET /api/resumes/{id}/focus-skills?positionId=` 返回 matched/gaps/hitRatio；无可用岗位返回 40001。
- [ ] `DELETE /api/resumes/{id}` 后列表不可见；该 resumeId 创建面试返回 40401。
- [ ] `POST /api/interviews` 带 ANALYZED `resumeId` 时返回 `personalized=true`；详情含来源简历字段。
- [ ] 不带 `resumeId` 的创建请求保持基线行为，详情 `personalized=false` 且无来源字段。
- [ ] 用 FAILED 简历创建面试返回 10009。
- [ ] 简历详情/分析返回中不包含样例完整手机号与邮箱（PII 脱敏事实）。
- [ ] 契约脚本产出的临时简历与会话在 finally/cleanup 中删除或中止，避免污染配额与历史数据。
