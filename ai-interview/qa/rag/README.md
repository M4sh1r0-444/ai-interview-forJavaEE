# 向量 RAG 索引 —— 可复现验证入口与报告约定

对应《开发计划/向量RAG改造/阶段一_基础设施与存量索引.md》。本目录提供**没有真实 Embedding Key 时**也能端到端验证索引命令流程的入口，以及报告文件的命名约定。

## 1 索引命令（入口脚本）

均从仓库根目录运行。脚本自行定位 JDK 17 与构建产物（jar 不存在或源码更新时自动重新打包，跳过测试），不需要使用者拼 classpath：

```bash
bash ai-interview/qa/rag_index.sh build --collection knowledge_v1 --report /tmp/rag-p1-build.json
bash ai-interview/qa/rag_index.sh verify --collection knowledge_v1 --report /tmp/rag-p1-verify.json
bash ai-interview/qa/rag_index.sh alias-inspect --alias knowledge_active
bash ai-interview/qa/rag_index.sh build --collection knowledge_v1 --resume-job-id <jobId>   # 从失败 job 恢复
```

| 包装选项 | 说明 |
|---|---|
| `--build` | 强制重新打包 |
| `--env-file <文件>` | 加载含 `RAG_EMBEDDING_API_KEY` 等变量的 KEY=VALUE 文件；只检查存在性，不回显任何取值 |

退出码：`0` 全部通过；`1` 执行未通过（部分失败 / 缺配置 / 对账失败 / 别名未绑定）；`2` 用法错误（在连接数据库之前拒绝）。其它 `--key=value` 参数原样透传给 Spring（如 `--spring.datasource.url=…`）。

执行任何命令前，CLI 会先打印**实际生效的目标数据库**（连接串，不含密码）。每次运行都先核对这一行；请求了当前运行环境中不存在对应配置的 profile（例如打包 jar 里的 `test`）会被直接拒绝，因为那会让数据源静默回落到默认库。

命令实现是后端的独立 Spring 上下文 `knowledge.cli.RagIndexCli`：只装配数据源、Flyway、Mapper、RAG 配置与索引服务，不启动 Web、面试恢复、WebSocket 或业务调度；正常应用的打包 main class 仍为 `InterviewApplication`。

## 2 报告命名约定（务必区分）

| 类别 | 命名 / 位置 | 说明 |
|---|---|---|
| 真实构建 / 对账 | `/tmp/rag-p1-build.json`、`/tmp/rag-p1-verify.json` | 由真实 Embedding 产生，**不入库**（含实际库的来源清单）。报告的 `embeddingProvider` 为真实服务 host |
| stub 协议报告 | `qa/rag/stub-*.json` | 由本目录的 Stub Embedding 产生，`embeddingProvider` 为 `127.0.0.1`。只证明流程、状态与对账逻辑，**不得当作真实语义效果证据** |

两种报告结构相同（`kind`、`database`、`collection`、`jobId`、`jobStatus`、模型 / 维度 / fingerprint、源总数、预期与实际段数、成功 / 失败 / 跳过来源数、缺失 / 过期 / 多余清单、`needsCatchUp`、耗时、`passed`）。判断真实性看 `embeddingProvider` 与 `model`。

## 3 Stub Embedding（非真实语义向量）

`stub_embedding_server.py` 用标准库模拟 OpenAI 兼容的 `POST /embeddings`，按文本哈希返回确定性 one-hot 占位向量。只验证协议、批次、状态与对账，不是语义评测。

对**测试库**（不是 dev 库）演练完整流程：

> **务必用 `--spring.datasource.url` 显式指定目标库。** 打包 jar 只含 `application-dev/prod.yml`，没有 `application-test.yml`；
> `--spring.profiles.active=test` 在 jar 中没有任何配置，数据源会**静默回落到 `application.yml` 的默认库（dev 实际库）**。
> CLI 现已对「classPath 中不存在对应配置的 profile」直接拒绝（退出码 2），并在执行任何命令前打印实际生效的目标数据库——每次都先核对这一行。

```bash
# 终端 1：起 stub（端口 18090，维度 8）
python3 ai-interview/qa/rag/stub_embedding_server.py --port 18090 --dims 8

# 终端 2：对测试库构建到一个一次性的 collection，并写 stub 报告
cd "$(git rev-parse --show-toplevel)"
TEST_DB='jdbc:mysql://127.0.0.1:3306/ai_interview_test?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai'
export RAG_EMBEDDING_API_URL=http://127.0.0.1:18090/embeddings RAG_EMBEDDING_API_KEY=stub-key RAG_EMBEDDING_DIMENSIONS=8 QDRANT_URL=http://127.0.0.1:6333

# 先用只读命令确认目标库：输出应为「目标数据库：…/ai_interview_test」
bash ai-interview/qa/rag_index.sh verify --collection rag_cli_e2e --spring.datasource.url="$TEST_DB"

bash ai-interview/qa/rag_index.sh build --collection rag_cli_e2e --report ai-interview/qa/rag/stub-build.json --spring.datasource.url="$TEST_DB"
bash ai-interview/qa/rag_index.sh verify --collection rag_cli_e2e --report ai-interview/qa/rag/stub-verify.json --spring.datasource.url="$TEST_DB"

# 清理一次性 collection（仅删除这个 collection）与测试库里本次演练写入的 job / task
curl -s -X DELETE http://127.0.0.1:6333/collections/rag_cli_e2e
docker exec aiinterview-mysql mysql -uroot -proot123456 -e "DELETE FROM ai_interview_test.knowledge_index_task WHERE job_id IN (SELECT id FROM ai_interview_test.knowledge_index_job WHERE target_collection='rag_cli_e2e'); DELETE FROM ai_interview_test.knowledge_index_job WHERE target_collection='rag_cli_e2e';"
```

对 dev 实际库的真实构建（需要真实 Key，命令即文档契约）：

```bash
RAG_EMBEDDING_API_URL=<完整 /embeddings 端点> RAG_EMBEDDING_API_KEY=<Key> \
bash ai-interview/qa/rag_index.sh build --collection knowledge_v1 --report /tmp/rag-p1-build.json   # 默认 dev profile → ai_interview
```

演练"部分失败 → 恢复"：stub 加 `--fail-marker 标记`，先在测试库放一条正文含该标记的知识，首次 `build` 会以非零退出并在报告里保留 `jobId`，停掉标记后用 `--resume-job-id` 续跑。

## 4 测试开关

| 环境变量 | 作用 |
|---|---|
| `RAG_QDRANT_IT=true` | 显式开启真实 Qdrant 集成测试（`QdrantVectorStoreIT`、`KnowledgeBatchIndexIT`）；未设置时整类**跳过**，不会记为已通过 |
| `RAG_QDRANT_IT_URL` | Qdrant 地址，默认 `http://127.0.0.1:6333` |
| `RAG_QDRANT_IT_CONTAINER` | 容器名（如 `aiinterview-qdrant`）；提供后 `QdrantVectorStoreIT` 会重启该容器验证持久化 |
| `rag.it.jdbc.base/user/password` | `KnowledgeVectorMigrationIT` 使用的 MySQL（系统属性），默认本机测试依赖 |

```bash
# 后端目录，JDK 17。默认 mvn test / mvn verify 即运行（不依赖 Qdrant 进程与任何 Key）
mvn -B -Dtest=RagPropertiesTest,EmbeddingProviderTest,KnowledgeSegmenterTest,QdrantVectorStoreTest,RagIndexCliTest test   # 单元：stub / fake
mvn -B -Dtest=KnowledgeVectorMigrationIT test                                                                             # 迁移：需 MySQL，独立临时库
mvn -B -Dtest=KnowledgeBatchIndexFlowIT test                                                                             # 批量索引流程：内存 FakeQdrant
# 真实 Qdrant（同一套批量索引断言 + 适配器语义，含容器重启）
RAG_QDRANT_IT=true RAG_QDRANT_IT_CONTAINER=aiinterview-qdrant mvn -B -Dtest=QdrantVectorStoreIT,KnowledgeBatchIndexIT test
```

| 测试类 | 向量库 | 默认运行 | 用例 | 验证内容 |
|---|---|---|---|---|
| `RagPropertiesTest` | — | 是 | 8 | 分模式校验；拒绝时断言「因哪个字段被拒」 |
| `EmbeddingProviderTest` | Stub Embedding | 是 | 16 | 批次与顺序还原、鉴权、在线/后台超时、错误分类、fingerprint |
| `KnowledgeSegmenterTest` | — | 是 | 19 | 800/801 边界、8000 字、代码空白、emoji、覆盖、稳定 ID、hash |
| `QdrantVectorStoreTest` | FakeQdrant | 是 | 19 | 请求形态（过滤 / wait / 批次 / 索引）与响应解析、错误分类 |
| `KnowledgeBatchIndexFlowIT` | FakeQdrant + 测试库 | 是 | 7 | 命令入口、熔断、全局故障中止、中断恢复 + 继承的批量索引全流程 |
| `RagIndexCliTest` | — | 是 | 5 | 参数解析、连错库护栏（缺失 profile 拒绝） |
| `KnowledgeVectorMigrationIT` | 独立临时库 | 是 | 3 | 空库 V1→V10、存量 V9→V10、互斥键唯一约束 |
| `KnowledgeBatchIndexIT` | **真实 Qdrant** + 测试库 | 需 `RAG_QDRANT_IT=true` | 3 | 与 FlowIT 相同的批量索引断言 |
| `QdrantVectorStoreIT` | **真实 Qdrant** | 需 `RAG_QDRANT_IT=true` | 10 | 幂等、岗位 / 状态 / fingerprint 过滤、版本删除、分页、别名、重启持久化 |

未开启 `RAG_QDRANT_IT` 时，最后两个类**整类跳过**（JUnit 显示 Skipped），不会被记为通过。

真实 Qdrant 用例只使用带随机后缀的唯一 collection / alias，并在结束时仅清理它们；迁移用例使用随机命名的临时数据库并在结束时 DROP。


## 5 阶段二在线检索验证（2026-12-01）

在后端目录、JDK 17、本地 MySQL/Redis 就绪时运行：

```bash
mvn -B -o verify
RAG_QDRANT_IT=true RAG_P2_WRITE_REPORT=true mvn -B -o -Dtest=RagSqlDeadlineIT,P2VectorRetrievalIT test
```

第二条命令显式启用真实 Qdrant（默认 localhost:6333，可用 `RAG_QDRANT_IT_URL` 覆盖）；使用真实 V10 测试库 `ai_interview_test`，由 `KnowledgeIndexService.build` 构建随机命名 collection/alias，再通过实际在线入口查询。Embedding 为本地 8 维 **Stub**，测试阈值 0.5 不代表质量标定。它不会切换 `knowledge_active`，结束时只清理本次唯一标记的来源、job/task、collection/alias。

`p2-integration.json` 是该显式协议验证的非敏感结果，`semanticQualityVerified=false`；包含 query-v2 fingerprint、命中来源 ID、实测耗时、岗位隔离、陈旧/禁用来源拒绝与清理结果。设置 `RAG_P2_WRITE_REPORT=true` 才更新仓库内报告，普通测试不覆写历史报告。

`RetrievalCancellationTest` 使用挂起的本地 HTTP 服务观察客户端超时后的服务端连接关闭；`RagSqlDeadlineIT` 在真实 MySQL 验证 3024 执行超时、JDBC 网络限时与连接池耗尽后的恢复。默认 verify 包含这两类协议测试，只有真实 Qdrant 用例需要显式开关。

阶段二查询模板为 **query-v2**，fingerprint 已变化。此前的 query-v1 真实或 stub collection 不能直接用于新在线查询；需使用新 collection 重建。真实 Embedding 缺配置时继续全文模式，不能把本目录的 Stub 报告当成语义改造已验收。

本次最终验证（2026-12-01）：JDK 17 `mvn -B -o verify` **BUILD SUCCESS：440 项测试，426 项通过、14 项按显式 Qdrant 开关跳过，0 失败/0 错误**；JaCoCo 报告总体行覆盖 **90.49%**，原有 ≥60% 门禁通过，后端 jar 打包成功。 显式 `RagSqlDeadlineIT,P2VectorRetrievalIT` 另为 4/4 通过，0 跳过。

## 6 阶段三：任务、清理与管理端复跑

后端主线（MySQL/Redis 可达，JDK 17）：

```bash
cd ai-interview/backend
mvn -B -o verify
# 真实 Qdrant；LOCAL STUB Embedding，只证明协议/幂等/恢复，不证明语义效果。
RAG_QDRANT_IT=true RAG_P3_WRITE_REPORT=true mvn -B -o -Dtest=KnowledgeIndexLifecycleIT,KnowledgeIndexRetryTest,KnowledgeIndexQdrantIT test
```

主线不依赖 Qdrant，`KnowledgeIndexQdrantIT` 缺开关时跳过。`p3-integration.json` 记录写后中断恢复、稳定 point 数与旧租约确认被拒；3 个真实 Qdrant 用例还覆盖半批失败重试、重新启用后迟到 DELETE 与 dry-run/apply 清理。

CLI 默认只读预览，应用需显式 `--apply`，两个选项不能同时使用。目标只能是指定物理 collection，禁止将 alias 作为清理目标；保留比 MySQL 更新的向量版本。发现原文 hash 不一致时先修复来源，避免错误清理：

```bash
bash ai-interview/qa/rag_index.sh cleanup --collection <物理目标> --dry-run --report /tmp/rag-cleanup-dry.json
bash ai-interview/qa/rag_index.sh cleanup --collection <物理目标> --apply --report /tmp/rag-cleanup-apply.json
```

真实页面与契约使用独立临时库及 Qdrant collection，避免 Stub 污染实际业务库：

```bash
# 终端 1：仅 127.0.0.1；/control 只给 E2E 注入 AUTH 故障，勿部署到真实环境。
python3 ai-interview/qa/rag/p3_stub_server.py --port 19093

# 终端 2（backend 目录，JDK17）：显式指定一个本次运行独占的新库名与索引版本。
# 先 mvn -B -o package -DskipTests，随后运行 jar；application-test.yml 不在 jar 内。
java -jar target/interview-0.0.1-SNAPSHOT.jar --server.port=18083 \
  '--spring.datasource.url=jdbc:mysql://127.0.0.1:3306/ai_interview_p3_qa_<本次标记>?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai' \
  --spring.data.redis.port=6380 --spring.data.redis.database=3 \
  --rag.mode=fulltext --rag.index.worker-enabled=true --rag.index.poll-interval-ms=1000 \
  --rag.embedding.api-url=http://127.0.0.1:19093/embeddings --rag.embedding.api-key=stub-key \
  --rag.embedding.model=p3-local-stub --rag.embedding.dimensions=8 \
  --rag.qdrant.url=http://127.0.0.1:6333 --rag.qdrant.write-collection=p3_qa_write_<本次标记> \
  --rag.qdrant.read-alias=p3_qa_alias_<本次标记> --rag.index.version=p3-qa-<本次标记> \
  --app.security.login-rate-limit-per-minute=1000

# 终端 3（frontend 目录）：Vite 代理与后台地址必须一致。
VITE_PROXY_TARGET=http://127.0.0.1:18083 E2E_BACKEND_URL=http://127.0.0.1:18083 \
  E2E_RAG_CHECKS=true E2E_RAG_STUB_CONTROL_URL=http://127.0.0.1:19093/control \
  npm run test:e2e -- e2e/knowledge-vector.spec.ts
CONTRACT_BASE_URL=http://127.0.0.1:18083 CONTRACT_RAG_CHECKS=true npm run test:contract
```

E2E 从“原文已保存”走到真实 FAILED → 重试 → SUCCEEDED，再创建全量构建并验证三条新增接口学生 403。验收产物在 `frontend/artifacts/p3-knowledge-{desktop,mobile}.png` 与契约 JSON。未设置 `E2E_RAG_CHECKS` 时新增 E2E 显式跳过；默认契约报告 `ragChecks.status=SKIPPED`，不算通过。

结束后先停止本次后端和 Stub，再按本次临时库 `knowledge_index_job.target_collection` 清单删除这些隔离 collection，最后仅移除本次临时库。不得使用全库清理、模糊匹配删除实际数据或 `down -v`。故障时保留本次报告与诊断，不把失败改写成通过。


2026-12-01 收尾：`p3-cleanup-environment.json` 记录已按精确目标清理 6 个本次独占 collection 与临时 QA 库，正式库知识数量/hash 基线、正式别名均未改变。`p3-latency.json` 记录后台 RUNNING 构建与 Mock 文字面试并行耗时。最终全量（含 Qdrant）468 通过/1 容器重启项跳过；真实 Embedding 仍未验证。

## 阶段四：数据集、评测与最终门禁

`dataset.jsonl` 有 154 条人工按实际来源语义标注的合成样本：两个岗位、14 项技能，140 条正样本（keyword/synonym/spoken/dontknow/long 各 28）、14 条负样本。实际库核对了 44 条 ENABLED 知识。金标准以岗位内唯一 title + `KnowledgeSegmenter.sourceHash` 解析；MVCC 同时标注完整来源与速记来源。未使用向量输出生成标签。完整来源目录、冻结 SHA-256、通过条件在 `dataset-manifest.json`。

按整主题 groupId 分 split：dev 105 / test 49（约 2:1），同一来源的五种表达不跨 split；两个岗位在两组均出现。hash 或唯一标题不符会在发出 Embedding 请求前失败。新库仅有 V5 的 42 条种子时，需要从已审核知识快照导入 manifest 中额外的速记来源；不要删掉标签以迁就缺来源环境。

评测器 `RagEvaluateCli` 使用独立 Spring CLI 上下文，不启 Web/Redis/面试恢复/业务调度。fulltext-legacy 调用实际全文 retriever 的旧 answer-only 路径（核对改造前提交：整段回答提词，前 2 词 AND、0 命中后前 4 词 OR；Top5 来源直接计入，旧格式化每条 200 字不会受新 3000 字预算削减），fulltext-context 与 vector 调用实际 `KnowledgeSearchService`。vector 同时保存 Qdrant 返回候选、MySQL 校验后向量来源、格式化后最终知识来源，不能把 FULLTEXT 的命中记为向量命中。默认不重建索引，运行前显示样本量和 Embedding 请求上界。

```bash
# 显式连接已核对的隔离库；环境文件不进仓库。
bash ai-interview/qa/rag_evaluate.sh --env-file /tmp/rag-eval.env \
  --dataset ai-interview/qa/rag/dataset.jsonl --split dev --mode fulltext-legacy \
  --report /tmp/本次ID-dev-legacy.json
# 同样运行 fulltext-context 与 vector，分别写文件。
```

退出码 0 表示评测执行完成、无来源违规和外部错误，不表示质量达标；1 是缺配置/环境未验证/执行失败，2 是参数或数据错误。缺 Key/阈值时 vector 输出 NOT_VERIFIED，不用全文或 Stub 生成语义结果。本地 provider/Stub 需要 `--protocol-only`，此模式禁止正式留出评测，semanticQualityVerified=false。

正样本的 Recall@5 是前五个不同来源与金标准交集大小除以金标准集合大小，再按样本宏平均。Hit@5 是至少命中一个正确来源；MRR 是首个正确来源的倒数排名。负样本错误召回率按最终非空样本数/负样本数，同时报告 raw-vector 与校验后向量分支。空组指标用 null。报告按岗位/类别/split 分组，列出逐样本期望/实际来源、得分、降级原因、阶段耗时、查询配置 hash 和违规数，不保存回答正文/Key/向量。`fallbackReasons`、`externalFaultFallbackRate` 和 `noQualifiedFallbackRate` 分别披露外部故障与无合格候选降级；EMPTY_QUERY 不算外部故障。

只用 dev 标定。先用真实 profile 和 `RAG_MIN_SCORE=-1` 收集候选分数，再运行：

```bash
python3 ai-interview/qa/rag/calibrate.py --dev-report /tmp/本次ID-dev-scores.json --report /tmp/本次ID-calibration.json
```

该工具拒绝 test/Stub/未验证报告，只列开发分布与候选阈值，不自动宣称完成标定。选择后重新运行真实 dev 三种行为，记录阈值/候选数/topK/上下文变更。改切分/模板必须新 fingerprint 与新物理 collection。冻结最终报告的 `config` 对象到 `/tmp/rag-frozen-config.json`，其中 datasetSha256、profile、indexVersion、alias/write-target 和查询参数必须精确一致。

```bash
# 冻结后，三种 mode 各运行一次正式 test。示例以 vector 为例。
bash ai-interview/qa/rag_evaluate.sh --env-file /tmp/rag-eval.env \
  --dataset ai-interview/qa/rag/dataset.jsonl --split test --mode vector \
  --frozen-config /tmp/rag-frozen-config.json --report /tmp/本次ID-test-vector.json
python3 ai-interview/qa/rag/quality_gate.py --legacy /tmp/本次ID-test-legacy.json \
  --context /tmp/本次ID-test-context.json --vector /tmp/本次ID-test-vector.json \
  --report /tmp/本次ID-quality-gate.json
```

CLI 在首次 test 前以 CREATE_NEW 写入 `<frozen-config>.<mode>.exposed`，防止同一冻结配置意外重复正式测试。失败后的留出样本已经被查看；继续开发须记录曝光并补充新留出主题，不能删除标记、反复调参。quality_gate 检查冻结数据、真实向量、留出 split、配置一致、Recall≥.85、同义/口语原始向量 Hit≥.90、相对 legacy 提升≥10 个百分点（legacy≥.90 时不下降）、负样本错误≤.05 和零来源违规，并披露正确结果的全文贡献；它仅是语义质量门禁，不替代性能/迁移验收。

冷启动与预热后测量分开。稳定测量使用 `--scenario stable --warmup 10 --repetitions 3`，本数据 dev 产生 315 次计量请求，CLI 强制稳定样本至少 300 次。报告 P50/P95/P99/max、失败数、并发=1、实际 Embedding 尝试数、来源量、JVM/系统信息以及 query/manifest/Embedding/Qdrant/MySQL/全文/format 阶段耗时。`--scenario fault` 与 `--scenario indexing` 单独保存报告；后台真实构建并发时还需独立采集 backend/Qdrant CPU/内存、连接池和队列峰值，实际记录新知识提交到首次真实向量命中的时间。当前没有真实 Embedding，这些真实性能与索引时效门禁保留未验证，不能拿 Stub 性能或全文延迟代替。

`verify_rag_faults.sh` 输出选定 JUnit 故障检查、HTTP 取消/SQL 超时、真实 Qdrant 恢复与迁移协议报告；缺少必测报告、失败或跳过时非零。`verify_rag_offline.sh` 启动独立项目/卷/internal 网络，使用客户端 HTTP 计数器证明启动和文字/音频/完整业务零向量调用，业务期间停止本轮 Qdrant；trap 停服务、保留卷，不切 dev。详细步骤及门禁见 [迁移与回滚手册](迁移与回滚手册.md)。
