package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.entity.KnowledgeIndexJob;
import com.example.interview.knowledge.mapper.*;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.vector.VectorStore;
import lombok.RequiredArgsConstructor;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.*;

/** Migration only. Database advisory lock serializes cooperating migration processes. */
@RequiredArgsConstructor
public class KnowledgeActivationService {
    private final KnowledgeIndexService index;
    private final KnowledgeIndexJobMapper jobs;
    private final VectorStore vectors;
    private final RagProperties properties;
    private final DataSource dataSource;

    public Map<String, Object> activate(long jobId, String expectedOld, boolean firstActivation,
                                        boolean maintenanceConfirmed, boolean checkOnly) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("kind", checkOnly ? "ACTIVATION_CHECK" : "ACTIVATE");
        report.put("jobId", jobId);
        report.put("alias", properties.getQdrant().getReadAlias());
        report.put("backendEnvironmentUpdated", false);
        try {
            KnowledgeIndexService index = this.index.snapshot();
            require(maintenanceConfirmed, "MAINTENANCE_CONFIRMATION_REQUIRED");
            require(!properties.isVectorMode() && !properties.getIndex().isAdminWriteEnabled()
                    && !properties.getIndex().isWorkerEnabled(), "MAINTENANCE_CONFIG_REQUIRED");
            require(firstActivation != (expectedOld != null), "EXPECTED_OLD_OR_FIRST_ACTIVATION_REQUIRED");
            try (Connection connection = dataSource.getConnection()) {
                report.put("database", connection.getCatalog());
                try (var statement = connection.createStatement();
                     var result = statement.executeQuery("SELECT GET_LOCK('rag-alias-migration',0)")) {
                    require(result.next() && result.getInt(1) == 1, "MIGRATION_ALREADY_RUNNING");
                }
                try {
                    KnowledgeIndexJob job = jobs.selectById(jobId);
                    require(job != null && "SUCCEEDED".equals(job.getStatus()) && Integer.valueOf(1).equals(job.getScanCompleted())
                            && Set.of("BOOTSTRAP", "REBUILD").contains(job.getJobType()), "BUILD_NOT_COMPLETE");
                    String target = job.getTargetCollection();
                    report.put("target", target);
                    require(properties.getIndex().getVersion().equals(job.getIndexVersion())
                            && index.profile().fingerprint().equals(job.getEmbeddingFingerprint()), "PROFILE_MISMATCH");
                    var snapshot = JsonUtils.mapper().readTree(job.getEmbeddingProfileJson());
                    require(index.profile().toSnapshot().entrySet().stream().filter(e -> !e.getKey().equals("batchSize"))
                            .allMatch(e -> snapshot.has(e.getKey()) && String.valueOf(e.getValue()).equals(snapshot.get(e.getKey()).asText())),
                            "PROFILE_SNAPSHOT_MISMATCH");
                    require(vectors.resolveAlias(target, Deadline.unbounded()) == null, "TARGET_IS_ALIAS");
                    try (var statement = connection.createStatement();
                         var result = statement.executeQuery("SELECT (SELECT COUNT(*) FROM knowledge_index_job WHERE status IN ('QUEUED','RUNNING')) + (SELECT COUNT(*) FROM knowledge_index_task WHERE status IN ('PENDING','RUNNING','RETRY_WAIT'))")) {
                        require(result.next() && result.getLong(1) == 0, "INDEX_QUEUE_NOT_DRAINED");
                    }
                    String alias = properties.getQdrant().getReadAlias();
                    String before = vectors.resolveAlias(alias, Deadline.unbounded());
                    report.put("previousTarget", before);
                    require(Objects.equals(before, expectedOld), "EXPECTED_OLD_MISMATCH");
                    var verification = index.verify(target);
                    report.put("verification", verification);
                    require(verification.isPassed() && !verification.isNeedsCatchUp(), "RECONCILIATION_FAILED");
                    // The maintenance assertion includes every backend instance, not only this CLI.
                    require(Objects.equals(before, vectors.resolveAlias(alias, Deadline.unbounded())), "ALIAS_CHANGED_DURING_CHECK");
                    if (!checkOnly) vectors.switchAlias(alias, target, Deadline.unbounded());
                    String after = vectors.resolveAlias(alias, Deadline.unbounded());
                    require(checkOnly ? Objects.equals(before, after) : target.equals(after), "ALIAS_POSTCHECK_FAILED");
                    report.put("aliasTargetAfter", after);
                    report.put("embeddingProfile", index.profile().toSnapshot());
                    report.put("requiredDeploymentConfig", Map.of("RAG_WRITE_COLLECTION", target,
                            "RAG_READ_ALIAS", alias, "RAG_INDEX_VERSION", job.getIndexVersion(),
                            "RAG_EMBEDDING_MODEL", index.profile().model(),
                            "RAG_EMBEDDING_DIMENSIONS", index.profile().dimensions(), "RAG_MODE", "fulltext",
                            "RAG_INDEX_WORKER_ENABLED", false, "RAG_ADMIN_WRITE_ENABLED", false));
                    report.put("passed", true);
                } finally {
                    try (var statement = connection.createStatement()) { statement.execute("SELECT RELEASE_LOCK('rag-alias-migration')"); }
                }
            }
        } catch (Exception e) {
            report.put("passed", false);
            // Do not persist provider errors, URLs or driver exception messages.
            report.put("errorCode", e instanceof GateFailure ? e.getMessage() : "ACTIVATION_ERROR");
        }
        return report;
    }

    private static void require(boolean value, String code) { if (!value) throw new GateFailure(code); }
    private static final class GateFailure extends RuntimeException { GateFailure(String code) { super(code); } }
}
