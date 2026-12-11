package com.example.interview.aiconfig.service;

import com.example.interview.aiconfig.dto.*;
import com.example.interview.aiconfig.entity.PlatformEmbeddingConfig;
import com.example.interview.aiconfig.mapper.PlatformEmbeddingConfigMapper;
import com.example.interview.common.config.RagProperties;
import com.example.interview.common.exception.BizException;
import com.example.interview.common.result.ResultCode;
import com.example.interview.common.util.SecretCipher;
import com.example.interview.knowledge.embedding.EmbeddingException;
import com.example.interview.knowledge.embedding.EmbeddingProvider;
import com.example.interview.knowledge.embedding.OpenAiCompatibleEmbeddingProvider;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.service.KnowledgeSegmenter;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;

import java.net.URI;

/** Admin-maintained platform profile. Each operation resolves one immutable client snapshot. */
@Service
public class EmbeddingConfigService {
    private final PlatformEmbeddingConfigMapper mapper;
    private final SecretCipher cipher;
    private final RagProperties defaults;
    private final WebClient webClient;
    private final KnowledgeSegmenter segmenter;

    public EmbeddingConfigService(PlatformEmbeddingConfigMapper mapper, SecretCipher cipher,
            RagProperties defaults, @Qualifier("ragEmbeddingWebClient") WebClient webClient,
            KnowledgeSegmenter segmenter) {
        this.mapper = mapper;
        this.cipher = cipher;
        this.defaults = defaults;
        this.webClient = webClient;
        this.segmenter = segmenter;
    }

    public EmbeddingConfigVO get() {
        PlatformEmbeddingConfig row = mapper.selectById(1L);
        RagProperties properties = properties(row);
        var config = properties.getEmbedding();
        return new EmbeddingConfigVO(config.getApiUrl(), config.getModel(), config.getDimensions(),
                saved(row) || text(config.getApiKey()), AiConfigVO.mask(config.getApiKey()),
                saved(row) ? "DATABASE" : "ENVIRONMENT", provider(properties).profile().fingerprint());
    }

    @Transactional
    public EmbeddingConfigVO save(SaveEmbeddingConfigRequest request) {
        String url = normalizeUrl(request.getApiUrl());
        PlatformEmbeddingConfig row = mapper.lockConfig();
        String key = request.getApiKey();
        if (!text(key)) {
            key = properties(row).getEmbedding().getApiKey();
        }
        if (!text(key)) {
            throw invalid("请填写可用的 Embedding API Key");
        }
        row.setApiUrl(url);
        row.setModel(request.getModel().trim());
        row.setDimensions(request.getDimensions());
        row.setApiKeyCipher(cipher.encrypt(key.trim()));
        mapper.updateById(row);
        return get();
    }

    @Transactional
    public void delete() {
        mapper.lockConfig();
        mapper.clearConfig();
    }

    /** Uses the same response and dimension validation as retrieval and indexing. Never persists the form. */
    public AiConfigTestVO test(SaveEmbeddingConfigRequest request) {
        RagProperties properties = properties(mapper.selectById(1L));
        String url = normalizeUrl(request.getApiUrl());
        var config = properties.getEmbedding();
        config.setApiUrl(url);
        config.setModel(request.getModel().trim());
        config.setDimensions(request.getDimensions());
        if (text(request.getApiKey())) config.setApiKey(request.getApiKey().trim());
        if (!text(config.getApiKey())) throw invalid("请填写可用的 Embedding API Key");
        long started = System.nanoTime();
        try {
            provider(properties).embedDocuments(java.util.List.of("知识库向量服务连通性测试"), Deadline.after(8000));
            return AiConfigTestVO.builder().ok(true)
                    .message("连通正常，向量维度 " + config.getDimensions())
                    .latencyMs((System.nanoTime() - started) / 1_000_000).build();
        } catch (EmbeddingException exception) {
            String message = switch (exception.getError()) {
                case AUTH -> "API Key 无效或无权限";
                case NOT_FOUND -> "接口地址不正确，请填写完整的 /embeddings 地址";
                case TIMEOUT -> "请求超时，请检查网络或服务状态";
                case DIMENSION_MISMATCH -> "服务返回维度与配置不一致，请检查模型和向量维度";
                case RATE_LIMITED -> "服务限流，请稍后重试";
                default -> "Embedding 测试失败（" + exception.getError().name() + "）";
            };
            return AiConfigTestVO.builder().ok(false).message(message).build();
        }
    }

    public EmbeddingProvider snapshot() {
        return provider(properties(mapper.selectById(1L)));
    }

    private EmbeddingProvider provider(RagProperties properties) {
        return new OpenAiCompatibleEmbeddingProvider(properties, webClient, segmenter);
    }

    private RagProperties properties(PlatformEmbeddingConfig row) {
        RagProperties properties = new RagProperties();
        BeanUtils.copyProperties(defaults.getEmbedding(), properties.getEmbedding());
        properties.getIndex().setEmbeddingTimeoutMs(defaults.getIndex().getEmbeddingTimeoutMs());
        if (saved(row)) {
            var config = properties.getEmbedding();
            config.setApiUrl(row.getApiUrl());
            config.setApiKey(cipher.decrypt(row.getApiKeyCipher()));
            config.setModel(row.getModel());
            config.setDimensions(row.getDimensions());
        }
        return properties;
    }

    private static String normalizeUrl(String raw) {
        try {
            String url = raw.trim().replaceAll("/+$", "");
            URI uri = URI.create(url);
            if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    || uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null
                    || uri.getFragment() != null || !uri.getPath().endsWith("/embeddings")) {
                throw invalid("请填写 http(s):// 开头、以 /embeddings 结尾的完整接口地址");
            }
            return url;
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw invalid("Embedding 接口地址格式不正确");
        }
    }

    private static boolean saved(PlatformEmbeddingConfig row) {
        return row != null && row.getApiUrl() != null;
    }

    private static boolean text(String value) { return value != null && !value.isBlank(); }
    private static BizException invalid(String message) { return new BizException(ResultCode.AI_CONFIG_INVALID, message); }
}
