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
