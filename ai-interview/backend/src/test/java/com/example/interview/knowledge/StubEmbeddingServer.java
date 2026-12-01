package com.example.interview.knowledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.example.interview.common.util.JsonUtils;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * <b>STUB Embedding</b>：用 JDK HttpServer 模拟 OpenAI 兼容 /embeddings 接口。
 * 返回的向量是按文本哈希得到的确定性占位向量——<b>只用于验证协议、批次、顺序还原与
 * 错误分类，不是真实语义向量，不得据此称为语义评测</b>。真实 Embedding 需要显式注入 Key 后验证。
 *
 * <p>可编程项：固定应答（状态 + 正文，{@link #fixedStatus} 非 0 时生效，可用于错误码或 HTTP 200 的
 * 畸形正文）、延迟、乱序返回、是否强制 Bearer 鉴权、向量函数。记录每个请求的鉴权头与请求体。</p>
 */
public class StubEmbeddingServer implements AutoCloseable {

    public static final String API_KEY = "stub-key";

    private HttpServer server;

    /** 收到的请求体（JSON），按到达顺序 */
    public final List<JsonNode> requests = new CopyOnWriteArrayList<>();
    public final List<String> authHeaders = new CopyOnWriteArrayList<>();
    public final AtomicInteger calls = new AtomicInteger();

    /** 非 0 时不生成向量，直接以该状态 + {@link #fixedBody} 应答 */
    public volatile int fixedStatus;
    public volatile String fixedBody = "{}";
    /** 应答前的延迟（毫秒） */
    public volatile long delayMs;
    /** 为 true 时 data[] 按 index 降序返回（模拟乱序） */
    public volatile boolean reverseOrder;
    /** 为 true 时 Authorization 不是 "Bearer stub-key" 就返回 401 */
    public volatile boolean requireBearer;
    /** 由一批文本生成向量 */
    public volatile Function<List<String>, List<float[]>> vectorFn;
    /** 按一批输入决定是否以错误状态应答（返回非 0 即以该状态应答）；用于模拟"部分来源失败" */
    public volatile Function<List<String>, Integer> statusFn;

    /** 固定应答：状态 + 正文（status=200 可用于畸形响应）。 */
    public void respondWith(int status, String body) {
        fixedStatus = status;
        fixedBody = body;
    }

    /** 恢复按 {@link #vectorFn} 正常生成。 */
    public void respondNormally() {
        fixedStatus = 0;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/embeddings", exchange -> {
            calls.incrementAndGet();
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            authHeaders.add(auth);
            JsonNode body = JsonUtils.parse(new String(exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8), JsonNode.class);
            requests.add(body);
            if (delayMs > 0) {
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            if (requireBearer && !("Bearer " + API_KEY).equals(auth)) {
                respond(exchange, 401, "{\"error\":{\"message\":\"Invalid API-key provided.\"}}");
            } else if (fixedStatus != 0) {
                respond(exchange, fixedStatus, fixedBody);
            } else {
                List<String> inputs = new ArrayList<>();
                for (JsonNode item : body.get("input")) {
                    inputs.add(item.asText());
                }
                Integer status = statusFn == null ? null : statusFn.apply(inputs);
                if (status != null && status != 0) {
                    respond(exchange, status, "{\"error\":{\"message\":\"stub failure\"}}");
                } else {
                    respond(exchange, 200, successJson(vectorFn.apply(inputs)));
                }
            }
        });
        server.start();
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/embeddings";
    }

    @Override
    public void close() {
        if (server != null) {
            server.stop(0);
        }
    }

    private String successJson(List<float[]> vectors) {
        StringBuilder json = new StringBuilder("{\"data\":[");
        for (int i = 0; i < vectors.size(); i++) {
            int index = reverseOrder ? vectors.size() - 1 - i : i;
            if (i > 0) {
                json.append(',');
            }
            json.append("{\"embedding\":").append(vectorJson(vectors.get(index))).append(",\"index\":").append(index).append('}');
        }
        return json.append("],\"model\":\"stub\",\"usage\":{\"prompt_tokens\":1,\"total_tokens\":1}}").toString();
    }

    private static String vectorJson(float[] vector) {
        StringBuilder sb = new StringBuilder("[");
        for (int d = 0; d < vector.length; d++) {
            if (d > 0) {
                sb.append(',');
            }
            sb.append(vector[d]);
        }
        return sb.append(']').toString();
    }

    /** 默认 stub 向量：维度 dims，仅 text.hashCode() % dims 位置为 1，其余为 0（确定性、非全零）。 */
    public static Function<List<String>, List<float[]>> hashVectors(int dims) {
        return inputs -> {
            List<float[]> out = new ArrayList<>(inputs.size());
            for (String text : inputs) {
                float[] v = new float[dims];
                v[Math.floorMod(text.hashCode(), dims)] = 1f;
                out.add(v);
            }
            return out;
        };
    }

    public static float[] hashVector(String text, int dims) {
        return hashVectors(dims).apply(List.of(text)).get(0);
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
