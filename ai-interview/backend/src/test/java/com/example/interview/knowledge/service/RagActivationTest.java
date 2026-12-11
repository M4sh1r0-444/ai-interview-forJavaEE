package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.entity.KnowledgeIndexJob;
import com.example.interview.knowledge.mapper.KnowledgeIndexJobMapper;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.vector.VectorStore;
import org.junit.jupiter.api.*;
import javax.sql.DataSource;
import java.sql.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class RagActivationTest {
    final KnowledgeIndexService index=mock(KnowledgeIndexService.class);
    final KnowledgeIndexJobMapper jobs=mock(KnowledgeIndexJobMapper.class);
    final VectorStore vectors=mock(VectorStore.class);
    final DataSource data=mock(DataSource.class);
    final RagProperties props=new RagProperties();
    final KnowledgeIndexJob job=new KnowledgeIndexJob();
    final ResultSet rows=mock(ResultSet.class);
    KnowledgeActivationService service;
    @BeforeEach void setup() throws Exception {
        when(index.snapshot()).thenReturn(index);
        props.getIndex().setAdminWriteEnabled(false);
        var connection=mock(Connection.class);var statement=mock(Statement.class);
        when(data.getConnection()).thenReturn(connection);when(connection.createStatement()).thenReturn(statement);
        when(connection.getCatalog()).thenReturn("isolated");when(statement.executeQuery(anyString())).thenReturn(rows);
        when(rows.next()).thenReturn(true);when(rows.getInt(1)).thenReturn(1);when(rows.getLong(1)).thenReturn(0L);
        var profile=EmbeddingProfile.of("example.org","real-model",8,10,"query-v2","doc-v1","norm-v1","chunk-v1");
        when(index.profile()).thenReturn(profile);
        job.setJobType("BOOTSTRAP");job.setStatus("SUCCEEDED");job.setScanCompleted(1);job.setTargetCollection("new");
        job.setIndexVersion("rag-v1");job.setEmbeddingFingerprint(profile.fingerprint());job.setEmbeddingProfileJson(JsonUtils.toJson(profile.toSnapshot()));
        when(jobs.selectById(1L)).thenReturn(job);
        when(vectors.resolveAlias(eq("knowledge_active"),any())).thenReturn("old");
        var report=IndexReport.now("VERIFY");report.setPassed(true);when(index.verify("new")).thenReturn(report);
        service=new KnowledgeActivationService(index,jobs,vectors,props,data);
    }
    @Test void checkOnlyNeverChangesAliasAndReturnsDeploymentConfig() {
        var result=service.activate(1,"old",false,true,true);
        assertThat(result.get("passed")).isEqualTo(true);assertThat(result.get("backendEnvironmentUpdated")).isEqualTo(false);
        verify(vectors,never()).switchAlias(anyString(),anyString(),any());
    }
    @Test void unsafeMaintenanceAndWrongExpectedOldAreRejectedBeforeSwitch() {
        assertThat(service.activate(1,"old",false,false,false).get("errorCode")).isEqualTo("MAINTENANCE_CONFIRMATION_REQUIRED");
        props.setMode("vector");
        assertThat(service.activate(1,"old",false,true,false).get("errorCode")).isEqualTo("MAINTENANCE_CONFIG_REQUIRED");
        props.setMode("fulltext");
        assertThat(service.activate(1,"wrong",false,true,false).get("errorCode")).isEqualTo("EXPECTED_OLD_MISMATCH");
        verify(vectors,never()).switchAlias(anyString(),anyString(),any());
    }
    @Test void queueAndAdvisoryLockPreventConcurrentMigration() throws Exception {
        when(rows.getLong(1)).thenReturn(1L);
        assertThat(service.activate(1,"old",false,true,false).get("errorCode")).isEqualTo("INDEX_QUEUE_NOT_DRAINED");
        when(rows.getInt(1)).thenReturn(0);
        assertThat(service.activate(1,"old",false,true,false).get("errorCode")).isEqualTo("MIGRATION_ALREADY_RUNNING");
        verify(vectors,never()).switchAlias(anyString(),anyString(),any());
    }
    @Test void profileAndIncompleteReconciliationCannotBeBypassed() {
        job.setEmbeddingFingerprint("different");
        assertThat(service.activate(1,"old",false,true,false).get("errorCode")).isEqualTo("PROFILE_MISMATCH");
        job.setEmbeddingFingerprint(index.profile().fingerprint());
        var failed=IndexReport.now("VERIFY");when(index.verify("new")).thenReturn(failed);
        assertThat(service.activate(1,"old",false,true,false).get("errorCode")).isEqualTo("RECONCILIATION_FAILED");
        verify(vectors,never()).switchAlias(anyString(),anyString(),any());
    }
    @Test void firstActivationIsExplicitAndPostcheckMustMatch() {
        when(vectors.resolveAlias(eq("knowledge_active"),any())).thenReturn(null,null,"new");
        assertThat(service.activate(1,null,true,true,false).get("passed")).isEqualTo(true);
        verify(vectors).switchAlias(eq("knowledge_active"),eq("new"),any());
    }
}
