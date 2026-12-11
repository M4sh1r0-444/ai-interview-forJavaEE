package com.example.interview.knowledge.embedding;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.model.EmbeddingProfile;
import com.example.interview.knowledge.service.KnowledgeSegmenter;
import com.fasterxml.jackson.databind.JsonNode;
import io.netty.handler.timeout.ReadTimeoutException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * OpenAI 兼容 Embedding 客户端（公共契约 P1-03）。POST 到 {@code rag.embedding.api-url}
 * 指定的<b>完整</b> embeddings 端点，不从聊天端点推导，也不读取用户级配置。
 *
 * <p>请求体只含 {@code model / input / dimensions}（按百炼 text-embedding-v4 的 OpenAI 兼容
 * 接口适配；{@code text_type} 仅原生接口支持，这里不发送任何未经确认的扩展字段）。
 * 响应按 {@code data[].index} 还原顺序，并校验条数、index 完整性、维度、有限数值与非零；
 * 不满足即形成可分类异常，绝不返回随机或全零向量。</p>
 *
 * <p>超时：查询入口用在线超时，文档入口用后台超时，且都取「剩余预算」的较小值；
 * 单次调用不自动重试。日志不记录 Key、请求正文或向量内容。</p>
 */
@Slf4j
public class OpenAiCompatibleEmbeddingProvider implements EmbeddingProvider {

    private static final int ERROR_BODY_LOG_LIMIT = 200;

    private final RagProperties props;
    private final WebClient webClient;
    private final KnowledgeSegmenter segmenter;
    private final EmbeddingProfile profile;

    public OpenAiCompatibleEmbeddingProvider(RagProperties props, WebClient webClient,
                                             KnowledgeSegmenter segmenter) {
        this.props = props;
        this.webClient = webClient;
        this.segmenter = segmenter;
        this.profile = buildProfile(props.getEmbedding());
    }

    static EmbeddingProfile buildProfile(RagProperties.Embedding embedding) {
        return EmbeddingProfile.of(providerId(embedding.getApiUrl()), embedding.getModel(),
                embedding.getDimensions(), embedding.getBatchSize(),
                KnowledgeSegmenter.QUERY_TEMPLATE_VERSION, KnowledgeSegmenter.DOCUMENT_TEMPLATE_VERSION,
                KnowledgeSegmenter.NORMALIZATION_VERSION, KnowledgeSegmenter.CHUNKING_VERSION);
    }

    /** 提供方标识只取 host：不含路径与查询串，杜绝把 Key 带进 fingerprint 或日志。 */
    static String providerId(String apiUrl) {
        if (apiUrl == null || apiUrl.isBlank()) {
            return "unconfigured";
        }
        try {
            String host = URI.create(apiUrl.trim()).getHost();
            return host == null ? "custom" : host.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return "custom";
        }
    }

    @Override
    public EmbeddingProfile profile() {
        return profile;
    }

    @Override
    public boolean configured() {
        return props.hasEmbeddingConfig();
    }

    @Override
    public float[] embedQuery(String text, Deadline deadline) {
        String input = segmenter.buildQueryInput(text);
        if (input.isEmpty()) {
            throw new EmbeddingException(EmbeddingError.INVALID_INPUT, "查询文本为空");
        }
        requireConfigured();
        return call(List.of(input), props.getEmbedding().getTimeoutMs(), deadline).get(0);
    }

    @Override
    public List<float[]> embedDocuments(List<String> texts, Deadline deadline) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        requireConfigured();
        int batchSize = Math.max(1, props.getEmbedding().getBatchSize());
        List<float[]> result = new ArrayList<>(texts.size());
        for (int from = 0; from < texts.size(); from += batchSize) {
            List<String> batch = texts.subList(from, Math.min(from + batchSize, texts.size()));
            for (String text : batch) {
                if (text == null || text.isBlank()) {
                    throw new EmbeddingException(EmbeddingError.INVALID_INPUT, "文档输入含空文本（第 " + (from + batch.indexOf(text) + 1) + " 条）");
                }
            }
            result.addAll(call(batch, props.getIndex().getEmbeddingTimeoutMs(), deadline));
        }
        return result;
    }

    private void requireConfigured() {
        if (!configured()) {
            throw new EmbeddingException(EmbeddingError.NOT_CONFIGURED,
                    "Embedding 未配置：需要 rag.embedding.api-url / api-key / model");
        }
    }

    /** 一次请求：超时 = min(入口默认超时, 剩余预算)；不重试。 */
    private List<float[]> call(List<String> batch, long defaultTimeoutMs, Deadline deadline) {
        Duration timeout = deadline.clamp(Duration.ofMillis(defaultTimeoutMs));
        if (deadline.isExpired() || timeout.isZero()) {
            throw new EmbeddingException(EmbeddingError.TIMEOUT, "Embedding 调用前预算已耗尽");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", props.getEmbedding().getModel());
        body.put("input", batch);
        body.put("dimensions", props.getEmbedding().getDimensions());

        long started = System.nanoTime();
        String raw;
        try {
            raw = webClient.post()
                    .uri(URI.create(props.getEmbedding().getApiUrl().trim()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.getEmbedding().getApiKey())
                    .accept(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                            .defaultIfEmpty("")
                            .map(b -> new WebClientResponseException(response.statusCode().value(),
                                    "Embedding 服务 HTTP " + response.statusCode().value(), response.headers().asHttpHeaders(),
                                    b.getBytes(java.nio.charset.StandardCharsets.UTF_8), null)))
                    .bodyToMono(String.class)
                    .timeout(timeout)
                    .block();
        } catch (RuntimeException e) {
            EmbeddingException classified = classify(e, timeout);
            log.warn("Embedding 调用失败 kind={} batch={} ms={}",
                    classified.getError(), batch.size(), elapsedMs(started));
            throw classified;
        }
        List<float[]> vectors = parse(raw, batch.size());
        log.debug("Embedding 成功 batch={} dims={} ms={}", batch.size(), vectors.get(0).length, elapsedMs(started));
        return vectors;
    }

    private List<float[]> parse(String raw, int expectedCount) {
        JsonNode root;
        try {
            root = raw == null ? null : JsonUtils.mapper().readTree(raw);
        } catch (Exception e) {
            throw bad("响应不是合法 JSON");
        }
        JsonNode data = root == null ? null : root.get("data");
        if (data == null || !data.isArray() || data.size() != expectedCount) {
            throw bad("响应 data 缺失或条数不符（期望 " + expectedCount + "）");
        }
        int dimensions = props.getEmbedding().getDimensions();
        float[][] slots = new float[expectedCount][];
        for (JsonNode item : data) {
            JsonNode indexNode = item.get("index");
            if (indexNode == null || !indexNode.isIntegralNumber()) {
                throw bad("响应条目缺少 index");
            }
            int index = indexNode.asInt();
            if (index < 0 || index >= expectedCount) {
                throw bad("响应 index 越界：" + index);
            }
            if (slots[index] != null) {
                throw bad("响应 index 重复：" + index);
            }
            slots[index] = vectorOf(item, dimensions, index);
        }
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == null) {
                throw bad("响应缺项：index " + i);
            }
        }
        return List.of(slots);
    }

    private static float[] vectorOf(JsonNode item, int dimensions, int index) {
        JsonNode embedding = item.get("embedding");
        if (embedding == null || !embedding.isArray()) {
            // 字段缺失 / 非数组是响应结构缺项，不是维度错误
            throw bad("响应条目缺少 embedding 数组：index " + index);
        }
        if (embedding.size() != dimensions) {
            throw new EmbeddingException(EmbeddingError.DIMENSION_MISMATCH,
                    "向量维度错误：index " + index + " 期望 " + dimensions + " 实际 " + embedding.size());
        }
        float[] vector = new float[dimensions];
        boolean nonZero = false;
        for (int i = 0; i < dimensions; i++) {
            JsonNode node = embedding.get(i);
            if (node == null || !node.isNumber()) {
                throw new EmbeddingException(EmbeddingError.INVALID_VECTOR, "向量含非数值：index " + index);
            }
            float value = (float) node.asDouble();
            if (!Float.isFinite(value)) {
                throw new EmbeddingException(EmbeddingError.INVALID_VECTOR, "向量含 NaN/Infinity：index " + index);
            }
            if (value != 0f) {
                nonZero = true;
            }
            vector[i] = value;
        }
        if (!nonZero) {
            throw new EmbeddingException(EmbeddingError.INVALID_VECTOR, "向量为全零：index " + index);
        }
        return vector;
    }

    private EmbeddingException classify(Throwable thrown, Duration timeout) {
        for (Throwable t = thrown; t != null; t = t.getCause()) {
            if (t instanceof WebClientResponseException w) {
                return classifyHttp(w);
            }
            if (t instanceof TimeoutException || t instanceof ReadTimeoutException) {
                return new EmbeddingException(EmbeddingError.TIMEOUT,
                        "Embedding 请求超时（" + timeout.toMillis() + "ms）");
            }
            if (t instanceof WebClientRequestException w) {
                return new EmbeddingException(EmbeddingError.CONNECT,
                        "Embedding 服务不可达：" + rootMessage(w), w);
            }
            if ("PrematureCloseException".equals(t.getClass().getSimpleName())) {
                return new EmbeddingException(EmbeddingError.CONNECT, "Embedding 连接被提前关闭");
            }
        }
        return new EmbeddingException(EmbeddingError.BAD_RESPONSE,
                "Embedding 调用异常：" + thrown.getClass().getSimpleName(), thrown);
    }

    private static EmbeddingException classifyHttp(WebClientResponseException e) {
        int status = e.getStatusCode().value();
        String detail = "（HTTP " + status + "）" + brief(e.getResponseBodyAsString());
        if (status == 401 || status == 403) {
            return new EmbeddingException(EmbeddingError.AUTH, "Embedding 鉴权失败 " + detail);
        }
        if (status == 429) {
            return new EmbeddingException(EmbeddingError.RATE_LIMITED, "Embedding 限流 " + detail)
                    .withRetryAfter(com.example.interview.knowledge.service.KnowledgeIndexRetryPolicy.retryAfter(
                        e.getHeaders() == null ? null : e.getHeaders().getFirst("Retry-After"), java.time.Instant.now()));
        }
        if (status == 400) {
            // 输入过长 / 含非法内容：明确失败并记录来源，不静默截断
            return new EmbeddingException(EmbeddingError.INVALID_INPUT, "Embedding 输入被拒绝 " + detail);
        }
        if (status == 404) {
            return new EmbeddingException(EmbeddingError.NOT_FOUND, "Embedding 端点或模型不存在 " + detail);
        }
        if (status >= 500) {
            return new EmbeddingException(EmbeddingError.SERVER_ERROR, "Embedding 服务错误 " + detail)
                    .withRetryAfter(com.example.interview.knowledge.service.KnowledgeIndexRetryPolicy.retryAfter(
                        e.getHeaders() == null ? null : e.getHeaders().getFirst("Retry-After"), java.time.Instant.now()));
        }
        return new EmbeddingException(EmbeddingError.BAD_REQUEST, "Embedding 请求被拒绝 " + detail);
    }

    private static EmbeddingException bad(String message) {
        return new EmbeddingException(EmbeddingError.BAD_RESPONSE, message);
    }

    /** 错误响应体只保留简短片段用于定位（如 token 超限原因），不含 Key。 */
    private static String brief(String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        String oneLine = body.replaceAll("\\s+", " ").trim();
        return oneLine.length() > ERROR_BODY_LOG_LIMIT ? oneLine.substring(0, ERROR_BODY_LOG_LIMIT) + "…" : oneLine;
    }

    private static String rootMessage(Throwable t) {
        String message = t.getMessage();
        if (message == null) {
            return t.getClass().getSimpleName();
        }
        return message.length() > ERROR_BODY_LOG_LIMIT ? message.substring(0, ERROR_BODY_LOG_LIMIT) : message;
    }

    private static long elapsedMs(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000;
    }

}
