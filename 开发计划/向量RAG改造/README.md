# 向量 RAG 改造执行入口与公共契约

创建日期：2026-11-30。状态：**阶段一「代码完成但环境待验证」（2026-11-30 实施，交接见 [阶段一 §7](阶段一_基础设施与存量索引.md)）；阶段二「代码完成但环境待验证」（2026-12-01，交接见 [阶段二 §6](阶段二_面试检索接入与降级.md)）；阶段三「代码完成但环境待验证」（2026-12-01，交接见 [阶段三 §7](阶段三_索引任务与管理端.md)）；阶段四「代码完成，真实语义与正式部署验收待配置」（2026-12-01，见 [阶段四 §6](阶段四_评测迁移与最终验收.md)）**。本文与四份阶段文档共同构成 agent 的执行依据，复选框表示待验收项，不代表功能已经实现。

目标：将现有关键词全文检索升级为向量优先的知识检索，同时保持 MySQL 权威数据源、按岗位隔离、全文检索兜底，以及文字和语音面试的现有业务契约。

## 1 执行顺序

| 阶段 | 执行文档 | 完成后应具备的能力 |
|---|---|---|
| 一 | [基础设施与存量索引](阶段一_基础设施与存量索引.md) | 可独立生成、写入和校验存量向量，面试仍使用原检索 |
| 二 | [面试检索接入与降级](阶段二_面试检索接入与降级.md) | 评分和追问使用向量检索，故障回退 FULLTEXT |
| 三 | [索引任务与管理端](阶段三_索引任务与管理端.md) | 新增知识自动排队索引，失败可恢复，管理端可查看任务 |
| 四 | [评测迁移与最终验收](阶段四_评测迁移与最终验收.md) | 真实语义效果有证据，完成切换、回滚和离线验收 |

每次只执行用户指定阶段及必要的前置修复。上阶段有缺口时先修复和记录，不跳过门禁，也不把假数据、假向量或未运行的检查记为通过。

可直接交给 agent 的启动指令：

```text
请执行《开发计划/向量RAG改造/阶段X_对应文件.md》。先读同目录 README.md、目标阶段全文和前阶段交接，再核对当前代码。按照任务编号完成实现和验证，不只返回方案；保留已有用户修改，不顺带实现其他阶段。根据实际结果更新阶段交接与项目进度记录，明确通过、失败、跳过和环境待验证项，并给出下一阶段入口。
```

将 X 和文件名替换为执行顺序表中的实际阶段。接到“只执行阶段一”时，不因为后续文档存在就自动继续阶段二。

阶段 agent 启动时：先读本文、目标阶段全文、前阶段交接记录，再核对实际代码。完成后将命令、结果、偏差和后续入口写入本阶段的交接区，并在上级《AI模拟面试与能力提升平台_进度记录.md》追加真实记录。不覆盖历史记录。

## 2 仓库基线与范围

仓库根目录为 `/Users/Admin/Desktop/课程作业/javaEE/课程设计`。本文中反引号内以 `ai-interview/` 开头的路径均相对该根目录；迁移版本和类名是待新增约定，不代表文件已经存在。

基线来自 2026-11-30 的源码：Java 17、Spring Boot 3.3.12、MyBatis-Plus、MySQL 8、Redis 7、WebClient、Vue 3、TypeScript。Flyway 最新为 V9，V5 包含 42 条知识种子；实际库还可能存在管理员新增知识。

必须先读这些文件：

- `ai-interview/backend/src/main/java/com/example/interview/knowledge/` 下现有实体、Mapper、服务和 DTO。
- `ai-interview/backend/src/main/java/com/example/interview/interview/service/TurnEngine.java`。
- `ai-interview/backend/src/main/java/com/example/interview/ai/prompt/PromptBuilder.java`。
- `ai-interview/backend/src/main/java/com/example/interview/admin/controller/AdminKnowledgeController.java`。
- `ai-interview/backend/src/main/java/com/example/interview/common/result/Result.java`、`ResultCode.java`。
- `ai-interview/backend/src/test/java/com/example/interview/knowledge/` 下已有测试。
- `ai-interview/frontend/src/views/admin/KnowledgeAdminView.vue`、`src/api/admin.ts`、`src/types/admin.ts`。
- 主、开发和离线三个 Compose 文件，以及 `.env.example`、后端三个 application 配置和测试配置。

本次允许增加向量索引所需的表和接口。旧计划中的原始九表数量是历史范围，不限制这次新增索引任务表。保留既有数据库迁移，不修改 V1 至 V9 的内容或 checksum；如果实施时已有 V10，使用下一个未占用版本并同步四份文档。

不在本次范围内：重写聊天 Provider、切换 ORM、改评分公式、改题库组卷规则、改简历分析或成长推荐、引入微服务、实现知识文档上传或完整知识 CRUD。混合召回融合、重排模型和本地 Embedding 部署作为后续独立改进。

## 3 固定架构与不变量

1. MySQL 的 `knowledge_chunk` 是权威原文。Qdrant 是可重建的索引副本。
2. 首期模式只有 `fulltext` 与 `vector`。`vector` 表示向量优先、失败或无合格命中后回退全文检索，不能因为配置名为 vector 就跳过降级。
3. `KeywordExtractor` 保留，回答的 `keywords_json` 保留；`search(positionId, booleanQuery)` 继续作为明确的全文检索兼容入口。
4. `fulltext` 的在线检索和启动校验路径不发起 Embedding、Qdrant 或别名检查网络请求，缺少向量配置仍能启动。后台索引由显式 worker-enabled 独立控制；离线必须同时设为 false。
5. 共享索引使用平台统一 Embedding 配置，不读取用户级聊天模型或 Key。聊天仍沿用 `RoutingAiProvider`。
6. 所有向量查询必须包含岗位和启用状态过滤，返回后批量回查 MySQL 校验岗位、状态、源版本及源 hash。缺少岗位参数时返回空，禁止无过滤查询。
7. 知识只提供参考信息。评分证据来自候选人实际回答，题目得分点与扣分点继续生效，知识文本不能覆盖系统指令。
8. 查询热路径不重试外部服务；后台索引负责重试。面试检索不能复用聊天的 30 秒超时，也不能与后台批量索引争用 `aiExecutor`。
9. 默认配置保持 `fulltext`，阶段二至三用显式测试配置验证向量模式；阶段四有真实效果证据后再决定部署默认值。

## 4 配置契约

统一在 `RagProperties` 中绑定 `rag.*`，Compose 必须将相应环境变量传入 backend。以下为初始实施值，调优后要更新实际配置和交接记录，不能只改本文。

| 配置 | 环境变量 | 初始值或规则 |
|---|---|---|
| `rag.mode` | `RAG_MODE` | `fulltext` |
| `rag.total-timeout-ms` | `RAG_TOTAL_TIMEOUT_MS` | 2500，总检索预算 |
| `rag.vector-budget-ms` | `RAG_VECTOR_BUDGET_MS` | 1800，预留全文回退预算 |
| `rag.candidate-limit` | `RAG_CANDIDATE_LIMIT` | 20 |
| `rag.top-k` | `RAG_TOP_K` | 5 个不同知识来源 |
| `rag.min-score` | `RAG_MIN_SCORE` | 可空；阶段四使用开发集标定，未标定不能通过质量门禁 |
| `rag.context-max-chars` | `RAG_CONTEXT_MAX_CHARS` | 3000，格式化后知识区总字符预算 |
| `rag.per-source-max-chars` | `RAG_PER_SOURCE_MAX_CHARS` | 900，包含标题与来源标识 |
| `rag.embedding.api-url` | `RAG_EMBEDDING_API_URL` | 完整 `/embeddings` 端点，按账户地域配置 |
| `rag.embedding.api-key` | `RAG_EMBEDDING_API_KEY` | 空；运行环境注入，不落日志或仓库 |
| `rag.embedding.model` | `RAG_EMBEDDING_MODEL` | `text-embedding-v4` |
| `rag.embedding.dimensions` | `RAG_EMBEDDING_DIMENSIONS` | 1024 |
| `rag.embedding.batch-size` | `RAG_EMBEDDING_BATCH_SIZE` | 10；还需服从服务端 token 与请求限制 |
| `rag.embedding.timeout-ms` | `RAG_EMBEDDING_TIMEOUT_MS` | 1200，在线单次请求上限 |
| `rag.qdrant.url` | `QDRANT_URL` | dev 为 `http://127.0.0.1:6333`，容器内为 `http://qdrant:6333` |
| `rag.qdrant.api-key` | `QDRANT_API_KEY` | 可空；按部署配置启用 |
| `rag.qdrant.read-alias` | `RAG_READ_ALIAS` | `knowledge_active` |
| `rag.qdrant.write-collection` | `RAG_WRITE_COLLECTION` | 初始 `knowledge_v1`，必须与当前别名目标一致 |
| `rag.qdrant.timeout-ms` | `QDRANT_TIMEOUT_MS` | 400，在线单次请求上限 |
| `rag.index.version` | `RAG_INDEX_VERSION` | `rag-v1`；见下方 fingerprint 规则 |
| `rag.index.worker-enabled` | `RAG_INDEX_WORKER_ENABLED` | `false`，阶段三交付后在向量部署开启 |
| `rag.index.admin-write-enabled` | `RAG_ADMIN_WRITE_ENABLED` | `true`；迁移窗口置 false，冻结知识创建与新重建请求 |
| `rag.index.poll-interval-ms` | `RAG_INDEX_POLL_INTERVAL_MS` | 5000 |
| `rag.index.lease-ms` | `RAG_INDEX_LEASE_MS` | 60000，可续租；不是网络请求超时 |
| `rag.index.max-attempts` | `RAG_INDEX_MAX_ATTEMPTS` | 5，包含第一次执行 |
| `rag.index.embedding-timeout-ms` | `RAG_INDEX_EMBEDDING_TIMEOUT_MS` | 30000，后台单批次上限，不用于在线检索 |
| `rag.index.qdrant-timeout-ms` | `RAG_INDEX_QDRANT_TIMEOUT_MS` | 10000，后台单次写入上限 |
| `rag.index.task-timeout-ms` | `RAG_INDEX_TASK_TIMEOUT_MS` | 45000，单来源本次执行上限，小于租约时间 |

Qdrant 使用单节点 Docker、REST 6333、Cosine。阶段一从官方发布中选择支持 Query API 的明确版本（至少 1.10），固定镜像 tag 或 digest 并记录，不写 `latest`。开发仅绑定 localhost；正式栈通过内部网络访问，不新增公共代理路径。Qdrant 为可选增强依赖，backend 不应因其不健康而无法启动全文模式。

> **阶段一实施结果（2026-11-30）**：28 个配置键全部实现并进入 `.env.example` 与 Compose 透传，未新增配置键。Qdrant 实际固定为 `qdrant/qdrant:v1.20.2`（digest `sha256:d2775927…afbcac`，API 文档同版本 1.20.x）；v1.20.2 的 `/readyz` 返回「all shards are ready」、镜像内无 curl/wget/nc，健康检查用 bash `/dev/tcp` 探测并按「ready」子串匹配。实测空 `QDRANT__SERVICE__API_KEY` 被视为未启用鉴权。dev 库 `ai_interview` 已迁至 V10（迁移前备份见阶段一 §7）。

单次调用上限还必须取“当前剩余预算”的较小值。阶段二实现共享 deadline，并对 SQL 使用真实查询超时或驱动支持的取消机制；仅 `Future.get(timeout)` 后遗留后台请求不算完成。2500ms 是目标预算，阶段四单独验证实际耗时和取消行为。

Embedding fingerprint 为不含密钥的规范 JSON 的 SHA-256：服务提供方标识、模型名、维度、查询模板版本、文档模板版本、规范化规则版本、切分规则版本。`index_version` 是可读发布名，fingerprint 是严格兼容标识。模型或模板发生变化必须使用新 fingerprint 和新 collection；不能仅因维度相同就混用向量。

## 5 数据模型契约

阶段一新增迁移 `V10__knowledge_vector_index.sql`，为阶段三预建任务存储，不在阶段三临时另造状态结构。

### 5.1 原文表增量

`knowledge_chunk` 增加 `content_version BIGINT NOT NULL DEFAULT 1`、`content_hash CHAR(64) NULL`、`updated_at DATETIME(3)`。原 `status` 的业务状态和索引状态分离。迁移 SQL 不调用外部服务。

hash 使用固定字段顺序的规范序列化，覆盖 positionId、title、content、keywords、skillTags、status；保留代码与文本的内部空白，只统一 BOM 和换行。旧记录 hash 由 Java 批量程序回填，带版本条件更新。后续任何检索相关字段变更都必须经过服务层、递增 `content_version` 并重新生成 hash。发现原文与已存 hash 不一致时，拒绝把旧索引视为有效并安排修复。

### 5.2 `knowledge_index_job`

一行表示一次 BOOTSTRAP、REBUILD、INCREMENTAL 或 DELETE 操作。字段至少包含：

`id`、`job_type`、`requested_by`（CLI 可空）、`target_collection`、`index_version`、`embedding_fingerprint`、`embedding_profile_json`（不含凭据）、`status`、`scan_cursor`、`scan_upper_id`、`scan_completed`、`active_rebuild_key`（可空唯一列）、`manual_retry_count`、`created_at`、`started_at`、`finished_at`、`error_code`、`error_summary`。

状态：`QUEUED → RUNNING → SUCCEEDED / FAILED / CANCELLED`。计数从 task 聚合，避免重试使计数重复累加；成功要求扫描完成且所有任务成功或有明确的过期跳过原因。`SUCCEEDED` 仅表示索引构建完成，不表示别名已经切换。全局重建存活期间 `active_rebuild_key=ALL`，终态清空，数据库唯一约束阻止并发重复重建；手工重试失败 job 前重新竞争该键。为状态与创建时间建立必要索引。

### 5.3 `knowledge_index_task`

一行处理某知识来源的一个版本，负责该版本的全部子片段。字段至少包含：

`id`、`job_id`、`chunk_id`、`source_version`、`source_hash`、`operation`（UPSERT/DELETE）、`status`、`attempts`、`next_retry_at`、`lease_owner`、`lease_token`、`lease_until`、`segment_count`、`last_error_code`、`last_error`、`created_at`、`updated_at`。

状态：`PENDING / RUNNING / RETRY_WAIT / SUCCEEDED / FAILED / SKIPPED`。唯一约束 `(job_id, chunk_id, source_version, operation)`；按状态、下次重试时间及租约到期时间建领取索引。任务与原文更新必须在同一个 MySQL 事务写入。

### 5.4 Qdrant point

point ID 为固定 namespace 下由 `indexVersion|chunkId|sourceVersion|sourceHash|segmentNo` 确定生成的 UUID。payload 包含 `chunk_id`、`source_version`、`source_hash`、`segment_no`、`segment_text`、`title`、`position_id`、`skill_tags`（数组）、`status`、`index_version`、`embedding_fingerprint`。

创建 collection 后、导入前，为 `position_id`（integer）、`status`（keyword）、`chunk_id`（integer）、`source_version`（integer）、`embedding_fingerprint`（keyword）创建 payload 索引。查询必须验证 payload 字段与 MySQL；不能直接信任 Qdrant 中的启用状态。

短文正文不超过 800 个 Unicode code point 时不拆分；长文目标每段 700、硬上限 800、重叠 80，优先段落和句边界，保证推进与文本覆盖，不切断代理对。文档向量输入为标题、技能标签、该段正文；不加入用户回答或简历。所有切分参数属于 fingerprint。

## 6 跨阶段接口约定

内部对象统一放在 knowledge 包下，由阶段一建立基础对象、阶段二扩展检索对象：

- `EmbeddingProvider`：`embedQuery(text, deadline)`、`embedDocuments(texts, deadline)`、`profile()`。查询和文档入口分开；按所选服务能力适配参数，不假设所有兼容接口都支持相同扩展字段。
- `VectorStore`：显式物理 collection 的初始化、写入、按源版本删除、计数、查询、别名解析和原子切换。在线查询接受 alias；后台写入只接受物理 collection，禁止任务执行时重新解析 alias。
- `KnowledgeSegmenter`：规范化、切分、文档输入构造、稳定 point ID。
- `KnowledgeIndexService`：单来源索引及批量构建共用实现；阶段一 CLI 调用，阶段三 worker 调用。
- `KnowledgeSearchRequest`：positionId、questionText、currentFollowup、answerText、skillTags。
- `KnowledgeRetrievalHit`：chunkId、sourceVersion、segmentNo、title、text、score（可空）、retrievalType、indexVersion。全文结果的 score 不能伪造为 cosine。
- `KnowledgeSearchResult`：hits、formattedChunks、retrievalType、fallbackReason、elapsedMs、indexVersion。用于测试与可观测性，仍由 formattedChunks 适配既有 Prompt 上下文。

**阶段一实施补充（2026-11-30，细节与偏差见 [阶段一 §7](阶段一_基础设施与存量索引.md)）**：

- `EmbeddingProvider` 增 `configured()`；未配置时调用抛 `EmbeddingException(NOT_CONFIGURED)` 而不发出请求。在线与后台共用一个 WebClient，由每次调用取「自身默认超时与剩余预算的较小值」施加 Reactor deadline（超时即取消并关闭连接）。
- `VectorStore` 增 `scrollAll(collection, deadline)`（分页对账用）与 `deleteCollection(collection, deadline)`（仅隔离测试与清理用）；`deleteStaleVersions` 只删「版本更低」或「版本相同但 hash 不同」的 point，更高版本一律保留；`query` 固定带岗位、`ENABLED`、fingerprint 三个过滤，缺少岗位参数直接返回空且不发请求，`minScore` 为空时不发送 `score_threshold`。
- 实测 Qdrant 在没有 `score_threshold` 时，相似度为 0 的点也会返回（最多 limit 个）：未标定 `rag.min-score` 前，向量路径必然「有返回」，阶段二必须在应用层判定合格命中，否则不会触发全文回退。
- 命令报告 `IndexReport` 另含 `embeddingProvider`（api-url 的 host，用于区分真实服务与 stub）与 `consistentSources`；BUILD 的来源总数 / 成功 / 失败 / 跳过为任务口径，对账结果只在 `consistentSources`、段数与缺失 / 过期 / 多余清单中给出。
- 索引命令对「运行环境中不存在对应配置的 profile」直接拒绝，并在执行任何命令前打印实际生效的目标数据库——打包 jar 不含测试配置，`--spring.profiles.active=test` 会让数据源静默回落到默认库。

现有两个接口保留：`POST /api/admin/knowledge` 和 `POST /api/admin/knowledge/rebuild`。第二个仍只维护 FULLTEXT，返回原来的 `{rebuilt:true}`。

阶段三新增：`POST /api/admin/knowledge/vector/rebuild`、`GET /api/admin/knowledge/index-jobs/{jobId}`、`POST /api/admin/knowledge/index-jobs/{jobId}/retry`。全部沿用 `Result<T>` 和 ADMIN 权限。新增 `KNOWLEDGE_INDEX_BUSY(10012, HTTP 200)`，用于任务状态冲突、运行中重复重建或知识维护窗口；若编号实施时占用，选择下一个编号并同步前端和所有契约。

创建知识的响应保留现有知识字段，增补 `indexStatus` 和 `indexJobId`；不把索引失败返回为原文保存失败。无向量写目标或完整配置时为 `NOT_CONFIGURED`，不创建无法执行的任务；已有知识通过后续全量构建补齐。worker 关闭但目标配置完整时可以返回 `PENDING`。

## 7 测试与交接规则

默认 `mvn test` / `mvn verify` 使用 mock 聊天、全文模式，不能依赖外网或真实 Key。单元测试使用明确标注的 Stub Embedding，仅验证协议、排序、状态和降级，不得称为真实语义评测。真实 Qdrant 集成和真实 Embedding 验证使用显式开关或独立测试 profile，缺少前提时应报告跳过或未验证。

主线测试只增加能验证实际行为的用例。新增 E2E 清理仅处理本次运行的测试标记；不得删除真实用户知识，也不得执行 `docker compose down -v` 或改写历史迁移以“重来”。现有 dev 与主 Compose 可能共享 MySQL 卷，切栈前先检查并避免同时启动两个 MySQL 使用同一卷。

每阶段交接至少包含：变更文件、实际配置、迁移版本、测试命令与结果、真实服务验证情况、未完成项、下一阶段入口。状态统一使用 `未开始 / 进行中 / 代码完成但环境待验证 / 已验收`。只填写实际执行结果，不能从历史 README 的用例数推断本次通过数量。

## 8 官方参考

- [Qdrant 本地部署与 REST 端口](https://qdrant.tech/documentation/quickstart/)。
- [Qdrant 过滤与 payload 索引](https://qdrant.tech/documentation/search/filtering/)。
- [Qdrant point 与重复写入](https://qdrant.tech/documentation/manage-data/points/)。
- [Qdrant collection 与原子别名切换](https://qdrant.tech/documentation/manage-data/collections/)。
- [Qdrant Query API](https://api.qdrant.tech/api-reference/search/query-points)。
- [百炼文本 Embedding 同步接口](https://www.alibabacloud.com/help/en/model-studio/text-embedding-synchronous-api)。

外部 API 的当前地域端点、请求限制与版本在实施时以官方文档为准；将验证后的非敏感参数记入交接记录，不能直接复制示例 Key 或猜测账户端点。


## 9 阶段二实施补充（2026-12-01）

- 在线入口为 `retrieve(KnowledgeSearchRequest)`；旧 `search` 与 `searchForAnswer` 均保持显式全文兼容入口。TurnEngine 每次 processTurn 只检索一次，复用到评分与追问。
- 查询模板升为 **query-v2**（题干 600/当前追问 300/回答摘要 800 code point）。fingerprint 随之改变，旧 profile/collection 必须重建；阶段一 §7 的 query-v1 fingerprint 仅为历史记录。
- `vector` 配置不完整时应用可启动，在线返回 CONFIG_MISSING 并回退全文；所有数值与结构配置约束仍有效。`min-score` 为空也回退全文，避免接受无质量门槛的点。真实质量仍待阶段四标定。
- 在线校验 alias、collection 维度/Cosine、成功且扫描完成的 BOOTSTRAP/REBUILD job profile 快照；每次查询继续带岗位/ENABLED/fingerprint 过滤，命中后回查并重新计算 MySQL 原文 hash，校验版本、段号、稳定 point ID 与段正文。
- SQL 限时为 MySQL MAX_EXECUTION_TIME 毫秒 hint + JDBC networkTimeout；Hikari connection-timeout=500ms、validation-timeout=250ms。SQL deadline 为取连接及 Connector/J TLS 关闭预留时间。详见阶段二交接及 `RagSqlDeadlineIT`。
- 真实 Qdrant + 本地 Stub 的隔离在线验证见 `ai-interview/qa/rag/p2-integration.json`；真实 Embedding 未配置，生产默认继续 fulltext，worker 仍关闭。阶段三尚未开始。

最终验收：JDK 17 `mvn -B -o verify` **BUILD SUCCESS：440 项测试，426 项通过、14 项按显式 Qdrant 开关跳过，0 失败/0 错误**；JaCoCo 报告总体行覆盖 **90.49%**，原有 ≥60% 门禁通过，后端 jar 打包成功。 真实 Qdrant + Stub 的 P2 在线用例另已显式执行通过；真实 Embedding/语义质量继续待验证。


**阶段三实施补充（2026-12-01）**：V10 job/task 已接入原文事务、分批扫描、独立 worker、租约/fencing token、持久化退避、内部版本同步与管理端 rebuild/get/retry。新增 10012，create 增 indexStatus/indexJobId。CLI 增 cleanup --dry-run/--apply；部署仍默认 fulltext、worker=false，构建不自动切 alias。代码/隔离 MySQL+Qdrant+Stub/前端与契约验收见[阶段三交接](阶段三_索引任务与管理端.md#7-阶段交接记录)。真实 Embedding 与正式切换仍待阶段四。


**阶段四实施补充（2026-12-01）**：已交付 154 条冻结数据、实际 Java 三模式评测、开发分数/留出门禁、独立离线脚本、带维护/对账/expected-old/命名锁的激活与回滚，以及实际报告/手册。离线 13/13、零向量调用；真实 Qdrant + Stub 的迁移与故障仅为协议证据。用户选择先实现与可运行验收，真实 Embedding 待配置；默认继续 fulltext/worker=false，整个改造尚未最终验收，详见阶段四交接。
