package com.example.interview.knowledge.cli;

import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.model.IndexReport;
import com.example.interview.knowledge.service.KnowledgeIndexService.BuildCommand;
import com.example.interview.knowledge.vector.FakeQdrant;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 向量 RAG 改造 P1-06：批量索引流程在<b>默认 {@code mvn test}</b> 中的回归——向量库是内存
 * {@link FakeQdrant}、向量来自 STUB Embedding，不依赖 Qdrant 进程或任何 Key。
 * 继承 {@link KnowledgeBatchIndexSupport} 的全部断言，并补充命令入口、熔断与全局故障中止。
 * 真实 Qdrant 上的同一套断言见 {@link KnowledgeBatchIndexIT}。
 */
class KnowledgeBatchIndexFlowIT extends KnowledgeBatchIndexSupport {

    private FakeQdrant fakeQdrant;

    @Override
    protected String vectorStoreUrl() throws Exception {
        fakeQdrant = new FakeQdrant();
        fakeQdrant.start();
        return fakeQdrant.url();
    }

    @Override
    protected void closeVectorStore() {
        if (fakeQdrant != null) {
            fakeQdrant.close();
        }
    }

    // ==================== 命令入口（与脚本相同的代码路径）====================

    @Test
    void cliExecuteBuildsVerifiesWritesReportsAndReturnsExitCodes() throws Exception {
        long id = insertLegacyKnowledge("命令入口来源", content(900));
        Path buildReport = Files.createTempFile("rag-flow-build", ".json");
        Path verifyReport = Files.createTempFile("rag-flow-verify", ".json");
        Path aliasReport = Files.createTempFile("rag-flow-alias", ".json");

        // build：退出码 0，报告落盘且可解析
        int build = RagIndexCli.execute(context,
                RagIndexCli.Options.parse("build", "--collection", collection, "--report", buildReport.toString()));
        assertThat(build).isEqualTo(RagIndexCli.EXIT_OK);
        IndexReport built = JsonUtils.parse(Files.readString(buildReport), IndexReport.class);
        assertThat(built.getKind()).isEqualTo("BUILD");
        assertThat(built.getDatabase()).isEqualTo("ai_interview_test");
        assertThat(built.getJobStatus()).isEqualTo("SUCCEEDED");
        assertThat(built.isPassed()).isTrue();
        jobIds.add(built.getJobId());

        // verify：退出码 0
        int verify = RagIndexCli.execute(context,
                RagIndexCli.Options.parse("verify", "--collection", collection, "--report", verifyReport.toString()));
        assertThat(verify).isEqualTo(RagIndexCli.EXIT_OK);
        assertThat(JsonUtils.parse(Files.readString(verifyReport), IndexReport.class).getActualSegments())
                .isEqualTo(built.getExpectedSegments());

        // alias-inspect：别名未绑定 → 报告给出原因，退出码 1
        int alias = RagIndexCli.execute(context,
                RagIndexCli.Options.parse("alias-inspect", "--alias", "knowledge_active", "--report", aliasReport.toString()));
        assertThat(alias).isEqualTo(RagIndexCli.EXIT_FAILED);
        IndexReport inspected = JsonUtils.parse(Files.readString(aliasReport), IndexReport.class);
        assertThat(inspected.getAliasTarget()).isNull();
        assertThat(inspected.getErrorSummary()).contains("未绑定");

        // 透传 Spring 的参数不会被当成命令选项
        assertThat(RagIndexCli.Options.parse("verify", "--collection", "c", "--spring.datasource.url=jdbc:x").springArgs())
                .containsExactly("--spring.datasource.url=jdbc:x");
        assertThat(pointsOf(id)).hasSize(2);
    }

    // ==================== 中止与恢复 ====================

    @Test
    void consecutiveFailuresAbortTheJobAndResumeFinishesIt() {
        int enabledTotal = countEnabled();
        stub.respondWith(500, "{\"error\":{\"message\":\"stub outage\"}}");

        IndexReport aborted = service.build(new BuildCommand(collection, null));
        jobIds.add(aborted.getJobId());
        // 连续 5 个来源失败即中止：扫描未完成，job 进入 FAILED 并保留游标与 jobId
        assertThat(aborted.getJobStatus()).isEqualTo("FAILED");
        assertThat(aborted.getErrorCode()).isEqualTo("TOO_MANY_FAILURES");
        assertThat(aborted.isScanCompleted()).isFalse();
        assertThat(aborted.isPassed()).isFalse();
        assertThat(aborted.getFailedSources()).isEqualTo(5);
        assertThat(aborted.getSuccessSources()).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_index_task WHERE job_id = ?", Integer.class,
                aborted.getJobId())).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT scan_cursor FROM knowledge_index_job WHERE id = ?", Long.class,
                aborted.getJobId())).isZero();   // 首批未完成，游标未推进
        assertThat(fakeQdrant.collections.get(collection).points).isEmpty();   // 没有写入任何 point

        // 服务恢复后从同一 jobId 续跑：游标仍在首批之前，扫描重新经过这 5 个来源并完成其余来源
        stub.respondNormally();
        IndexReport resumed = service.build(new BuildCommand(collection, aborted.getJobId()));
        assertThat(resumed.isResumed()).isTrue();
        assertThat(resumed.getJobStatus()).isEqualTo("SUCCEEDED");
        assertThat(resumed.isScanCompleted()).isTrue();
        assertThat(resumed.isPassed()).isTrue();
        assertThat(resumed.getSuccessSources()).isEqualTo(enabledTotal);
        assertThat(resumed.getFailedSources()).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_index_task WHERE job_id = ? AND attempts = 2",
                Integer.class, aborted.getJobId())).isEqualTo(5);
        assertThat(jobField(aborted.getJobId(), "status")).isEqualTo("SUCCEEDED");
    }

    @Test
    void globalOutageAbortsTheJobWithoutFailingIndividualSources() {
        // 401 是全局性错误：继续执行只会让每个来源都失败，应直接中止 job
        stub.respondWith(401, "{\"error\":{\"message\":\"invalid key\"}}");

        IndexReport aborted = service.build(new BuildCommand(collection, null));
        jobIds.add(aborted.getJobId());

        assertThat(aborted.getJobStatus()).isEqualTo("FAILED");
        assertThat(aborted.getErrorCode()).isEqualTo("AUTH");
        assertThat(aborted.getErrorSummary()).contains("401");
        assertThat(aborted.isScanCompleted()).isFalse();
        // 来源级失败 0 个：全局故障不落到 task 上，避免把所有来源都标成失败
        assertThat(aborted.getFailedSources()).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_index_task WHERE job_id = ?", Integer.class,
                aborted.getJobId())).isZero();
        assertThat(jobField(aborted.getJobId(), "error_code")).isEqualTo("AUTH");
        assertThat(jobField(aborted.getJobId(), "active_rebuild_key")).isNull();
    }

    @Test
    void interruptedJobIsResumedFromItsCursorAndUnfinishedSources() {
        // 模拟首批处理到一半被中断：job 停在 RUNNING、游标仍为 0，有一个来源的 task 停在 RUNNING
        long unfinished = insertLegacyKnowledge("中断时未完成的来源", content(900));
        jdbc.update("INSERT INTO knowledge_index_job (job_type, target_collection, index_version, embedding_fingerprint, "
                        + "status, scan_cursor, scan_upper_id, active_rebuild_key) VALUES "
                        + "('BOOTSTRAP', ?, ?, ?, 'RUNNING', 0, ?, 'ALL')",
                collection, indexVersion, service.profile().fingerprint(), maxEnabledId());
        long jobId = jdbc.queryForObject("SELECT id FROM knowledge_index_job WHERE target_collection = ?", Long.class,
                collection);
        jobIds.add(jobId);
        // 中断瞬间：task 已按当时的版本与 hash 建行并领取过一次（attempts=1），但没走到终态
        jdbc.update("INSERT INTO knowledge_index_task (job_id, chunk_id, source_version, source_hash, operation, "
                        + "status, attempts) VALUES (?, ?, ?, ?, 'UPSERT', 'RUNNING', 1)", jobId, unfinished,
                versionOf(unfinished), segmenter.sourceHash(chunk(unfinished)));
        assertThat(fakeQdrant.collections.get(collection)).isNull();   // 中断前什么都没写进去

        IndexReport resumed = service.build(new BuildCommand(collection, jobId));

        assertThat(resumed.isResumed()).isTrue();
        assertThat(resumed.getJobStatus()).isEqualTo("SUCCEEDED");
        assertThat(resumed.isPassed()).isTrue();
        // 停在运行态的来源被扫描重新处理（task 记录真实的版本与 hash），全库扫描完成，对账通过
        assertThat(pointsOf(unfinished)).hasSize(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_index_task WHERE job_id = ? AND status = 'RUNNING'",
                Integer.class, jobId)).isZero();
        // 复用同一行（不新增重复行），attempts 递增
        assertThat(taskRow(jobId, unfinished)).containsEntry("status", "SUCCEEDED").containsEntry("attempts", 2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_index_task WHERE job_id = ?", Integer.class, jobId))
                .isEqualTo(countEnabled());
        assertThat(service.verify(collection).isPassed()).isTrue();
    }
}
