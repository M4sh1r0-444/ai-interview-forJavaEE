package com.example.interview.aiconfig;

import com.example.interview.aiconfig.service.EmbeddingConfigService;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.StubEmbeddingServer;
import com.example.interview.knowledge.embedding.ConfiguredEmbeddingProvider;
import com.example.interview.knowledge.embedding.EmbeddingProvider;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.KnowledgeSearchRequest;
import com.example.interview.knowledge.model.RetrievalType;
import com.example.interview.knowledge.model.FallbackReason;
import com.example.interview.knowledge.entity.KnowledgeChunk;
import com.example.interview.knowledge.mapper.KnowledgeChunkMapper;
import com.example.interview.knowledge.mapper.KnowledgeIndexJobMapper;
import com.example.interview.knowledge.mapper.KnowledgeIndexTaskMapper;
import com.example.interview.knowledge.service.*;
import com.example.interview.knowledge.vector.VectorStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EmbeddingConfigIT {
    private static final String PATH = "/api/admin/ai-config/embedding";

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("rag.qdrant.url", () -> System.getenv().getOrDefault("RAG_QDRANT_IT_URL", "http://127.0.0.1:6333"));
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired EmbeddingProvider embedding;
    @Autowired EmbeddingConfigService configuration;
    @Autowired RagProperties properties;
    @Autowired KnowledgeIndexJobService indexJobs;
    @Autowired KnowledgeIndexService index;
    @Autowired KnowledgeSearchService search;
    @Autowired KnowledgeChunkMapper sources;
    @Autowired KnowledgeIndexJobMapper jobs;
    @Autowired KnowledgeIndexTaskMapper tasks;
    @Autowired KnowledgeSegmenter segmenter;
    @Autowired VectorStore vectors;

    @BeforeEach
    void resetConfig() {
        jdbc.update("UPDATE platform_embedding_config SET api_url=NULL,api_key_cipher=NULL,model=NULL,dimensions=NULL WHERE id=1");
    }

    @Test
    void anonymousCannotReadConfiguration() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCannotReadTestOrChangeSharedConfiguration() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isForbidden());
        mvc.perform(put(PATH).contentType("application/json").content(request("https://example.com/embeddings", "stub-key", 8)))
                .andExpect(status().isForbidden());
        mvc.perform(post(PATH + "/test").contentType("application/json").content(request("https://example.com/embeddings", "stub-key", 8)))
                .andExpect(status().isForbidden());
        mvc.perform(delete(PATH)).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void savesEncryptedKeyKeepsBlankKeyAndRestoresEnvironment() throws Exception {
        assertThat(data(mvc.perform(get(PATH)).andReturn()).get("source")).isEqualTo("ENVIRONMENT");
        var saved = save("https://example.com/v1/embeddings", "sk-secret12345678", 8);
        assertThat(saved.get("source")).isEqualTo("DATABASE");
        assertThat(saved.get("apiKeyMasked")).isEqualTo("sk-s****5678");
        String ciphertext = jdbc.queryForObject("SELECT api_key_cipher FROM platform_embedding_config WHERE id=1", String.class);
        assertThat(ciphertext).startsWith("v1:").doesNotContain("sk-secret12345678");
        var updated = save("https://example.com/v1/embeddings/", "", 16);
        assertThat(updated.get("apiKeyMasked")).isEqualTo(saved.get("apiKeyMasked"));
        assertThat(updated.get("apiUrl")).isEqualTo("https://example.com/v1/embeddings");
        assertThat(updated.get("fingerprint")).isNotEqualTo(saved.get("fingerprint"));
        mvc.perform(delete(PATH)).andExpect(status().isOk());
        assertThat(configuration.get().source()).isEqualTo("ENVIRONMENT");
        assertThat(jdbc.queryForObject("SELECT api_key_cipher FROM platform_embedding_config WHERE id=1", String.class)).isNull();
        mvc.perform(delete(PATH)).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void savedConfigurationDrivesClientAndSnapshotsKeepTheirOriginalProfile() throws Exception {
        try (var stub = new StubEmbeddingServer()) {
            stub.requireBearer = true;
            stub.vectorFn = inputs -> inputs.stream().map(input -> new float[]{1, 0, 0, 0, 0, 0, 0, 0}).toList();
            stub.start();
            save(stub.url(), StubEmbeddingServer.API_KEY, 8);
            EmbeddingProvider original = ConfiguredEmbeddingProvider.snapshot(embedding);
            String fingerprint = original.profile().fingerprint();
            save(stub.url(), "", 16);
            assertThat(embedding.profile().dimensions()).isEqualTo(16);
            assertThat(original.profile().fingerprint()).isEqualTo(fingerprint);
            assertThat(original.embedDocuments(List.of("合成知识"), Deadline.after(5000))).hasSize(1);
            assertThat(stub.requests.get(0).get("dimensions").asInt()).isEqualTo(8);
            assertThat(stub.authHeaders).containsExactly("Bearer " + StubEmbeddingServer.API_KEY);
        }
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void testsSavedKeyAndRejectsIncorrectDimensionsWithoutChangingConfiguration() throws Exception {
        try (var stub = new StubEmbeddingServer()) {
            stub.requireBearer = true;
            stub.vectorFn = inputs -> inputs.stream().map(input -> new float[]{1, 0, 0, 0, 0, 0, 0, 0}).toList();
            stub.start();
            save(stub.url(), StubEmbeddingServer.API_KEY, 8);
            var success = data(mvc.perform(post(PATH + "/test").contentType("application/json")
                    .content(request(stub.url(), "", 8))).andExpect(status().isOk()).andReturn());
            assertThat(success.get("ok")).isEqualTo(true);
            var failure = data(mvc.perform(post(PATH + "/test").contentType("application/json")
                    .content(request(stub.url(), "", 16))).andReturn());
            assertThat(failure.get("ok")).isEqualTo(false);
            assertThat(failure.get("message").toString()).contains("维度");
            assertThat(configuration.get().dimensions()).isEqualTo(8);
            stub.respondWith(401, "{\"secret\":\"sk-should-never-be-visible\"}");
            var denied = mvc.perform(post(PATH + "/test").contentType("application/json")
                    .content(request(stub.url(), "", 8))).andReturn();
            assertThat(data(denied).get("ok")).isEqualTo(false);
            assertThat(denied.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).doesNotContain("sk-should-never-be-visible");
        }
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rejectsMissingKeyInvalidEndpointsAndInvalidDimensions() throws Exception {
        var missingKey = mvc.perform(put(PATH).contentType("application/json")
                .content(request("https://example.com/embeddings", "", 8))).andReturn();
        assertThat(JsonUtils.mapper().readTree(missingKey.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).get("code").asInt()).isEqualTo(10011);
        var badUrl = mvc.perform(put(PATH).contentType("application/json")
                .content(request("https://example.com/v1", "key", 8))).andReturn();
        assertThat(JsonUtils.mapper().readTree(badUrl.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).get("code").asInt()).isEqualTo(10011);
        mvc.perform(put(PATH).contentType("application/json")
                .content(request("https://example.com/embeddings", "key", 0))).andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void databaseConfigurationDrivesRealIndexAndRetrievalAndRejectsOldProfile() throws Exception {
        assumeTrue("true".equals(System.getenv("RAG_QDRANT_IT")));
        String collection = "embedding_config_it_" + UUID.randomUUID().toString().replace("-", "");
        String alias = collection + "_active";
        String previousMode = properties.getMode();
        String previousUrl = properties.getQdrant().getUrl();
        String previousAlias = properties.getQdrant().getReadAlias();
        String previousTarget = properties.getQdrant().getWriteCollection();
        Double previousMinScore = properties.getMinScore();
        try (var stub = new StubEmbeddingServer()) {
            stub.requireBearer = true;
            stub.vectorFn = inputs -> inputs.stream().map(input -> new float[]{1, 0, 0, 0, 0, 0, 0, 0}).toList();
            stub.start();
            properties.getQdrant().setUrl(System.getenv().getOrDefault("RAG_QDRANT_IT_URL", "http://127.0.0.1:6333"));
            properties.getQdrant().setWriteCollection(collection);
            properties.getQdrant().setReadAlias(alias);
            properties.setMode("vector");
            properties.setMinScore(-1.0);
            save(stub.url(), StubEmbeddingServer.API_KEY, 8);
            var source = new KnowledgeChunk();
            source.setPositionId(1L);
            source.setTitle("Embedding 配置检索测试");
            source.setContent("Redis 热点缓存失效时使用互斥锁，避免大量请求同时查询数据库。");
            source.setKeywords("Redis,缓存,互斥锁");
            source.setSkillTags("redis_mq");
            source.setSourceType("MANUAL");
            source.setStatus("ENABLED");
            source.setContentVersion(1L);
            source.setContentHash(segmenter.sourceHash(source));
            sources.insert(source);
            Long jobId = indexJobs.enqueue(source, "embedding-config-test");
            assertThat(jobId).isNotNull();
            var job = jobs.selectById(jobId);
            job.setJobType("BOOTSTRAP");
            jobs.updateById(job);
            var task = tasks.selectForJob(jobId).get(0);
            assertThat(index.indexTask(job, task, () -> {}).success()).isTrue();
            jobs.markSucceeded(jobId);
            vectors.switchAlias(alias, collection, Deadline.unbounded());
            var request = new KnowledgeSearchRequest(1L, "Redis 缓存击穿如何解决？", "", "使用互斥锁", List.of("redis_mq"));
            var retrieved = search.retrieve(request);
            assertThat(retrieved.retrievalType()).isEqualTo(RetrievalType.VECTOR);
            assertThat(retrieved.hits()).extracting(hit -> hit.chunkId()).contains(source.getId());
            save(stub.url(), "", 16);
            assertThat(search.retrieve(request).fallbackReason()).isEqualTo(FallbackReason.PROFILE_MISMATCH);
            assertThatThrownBy(() -> index.indexTask(job, task, () -> {}))
                    .isInstanceOf(IndexCommandException.class).hasMessageContaining("配置已变化");
        } finally {
            try {
                vectors.deleteCollection(collection, Deadline.unbounded());
            } finally {
                properties.setMode(previousMode);
                properties.setMinScore(previousMinScore);
                properties.getQdrant().setUrl(previousUrl);
                properties.getQdrant().setReadAlias(previousAlias);
                properties.getQdrant().setWriteCollection(previousTarget);
            }
        }
    }

    private Map<String, Object> save(String url, String key, int dimensions) throws Exception {
        MvcResult result = mvc.perform(put(PATH).contentType("application/json").content(request(url, key, dimensions)))
                .andExpect(status().isOk()).andReturn();
        assertThat(JsonUtils.mapper().readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).get("code").asInt()).isZero();
        assertThat(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).doesNotContain("apiKeyCipher");
        return data(result);
    }

    private static String request(String url, String key, int dimensions) {
        return JsonUtils.toJson(Map.of("apiUrl", url, "apiKey", key, "model", "embedding-test", "dimensions", dimensions));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> data(MvcResult result) throws Exception {
        return (Map<String, Object>) JsonUtils.mapper().readValue(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8), Map.class).get("data");
    }
}
