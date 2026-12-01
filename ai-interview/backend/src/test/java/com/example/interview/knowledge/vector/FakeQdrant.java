package com.example.interview.knowledge.vector;

import com.example.interview.common.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * <b>FAKE Qdrant</b>：用 JDK HttpServer 在内存里模拟 Qdrant REST 的最小子集，
 * 只用于验证适配器发出的<b>请求形态</b>与<b>响应解析 / 错误分类</b>。
 * 它不是真实 Qdrant，不验证索引、过滤与持久化语义——那些由 {@code QdrantVectorStoreIT}
 * 对真实 Qdrant（{@code RAG_QDRANT_IT=true}）验证。也被 {@code KnowledgeBatchIndexFlowIT} 用作
 * 默认 {@code mvn test} 中批量索引流程的向量库替身。
 *
 * <p>可编程项：强制应答（状态 + 正文）、延迟、写入应答状态（completed / acknowledged）。
 * 记录每个请求的方法、路径与请求体。</p>
 */
public class FakeQdrant implements AutoCloseable {

    public record Request(String method, String path, JsonNode body) {
    }

    public static final class Collection {
        public final int dimensions;
        public final String distance;
        public final Set<String> indexes = ConcurrentHashMap.newKeySet();
        /** 插入顺序保存，便于按 offset 分页 */
        public final Map<UUID, Map<String, Object>> points = java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>());
        public volatile long pointsOverride = -1;

        public Collection(int dimensions, String distance) {
            this.dimensions = dimensions;
            this.distance = distance;
        }
    }

    private static final Pattern POINTS = Pattern.compile("^/collections/([A-Za-z0-9_-]+)/points/(upsert|query|scroll|count|delete)$");

    public final Map<String, Collection> collections = new ConcurrentHashMap<>();
    public final Map<String, String> aliases = new ConcurrentHashMap<>();
    public final List<Request> requests = new CopyOnWriteArrayList<>();
    public final List<String> authHeaders = new CopyOnWriteArrayList<>();
    /** 非 0 时所有请求直接以该状态 + {@link #overrideBody} 应答 */
    public volatile int overrideStatus;
    public volatile String overrideBody = "{\"status\":{\"error\":\"boom\"}}";
    public volatile long delayMs;
    /** 写入类应答的 result.status */
    public volatile String writeStatus = "completed";

    private HttpServer server;

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    @Override
    public void close() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String query = exchange.getRequestURI().getQuery();
        String raw = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        JsonNode body = raw.isBlank() ? null : JsonUtils.parse(raw, JsonNode.class);
        requests.add(new Request(method, path + (query == null ? "" : "?" + query), body));
        authHeaders.add(exchange.getRequestHeaders().getFirst("api-key"));
        if (delayMs > 0) {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (overrideStatus != 0) {
            reply(exchange, overrideStatus, overrideBody);
            return;
        }
        String response = route(method, path, query, body);
        // 与 Qdrant 一致：错误 envelope（{"status":{"error":...}}）带 404 / 400 状态码
        if (response.startsWith("{\"status\":{\"error\"")) {
            reply(exchange, response.contains("Not found") ? 404 : 400, response);
        } else {
            reply(exchange, 200, response);
        }
    }

    private String route(String method, String path, String query, JsonNode body) {
        if ("GET".equals(method) && "/aliases".equals(path)) {
            List<Map<String, String>> list = new ArrayList<>();
            aliases.forEach((alias, target) -> list.add(Map.of("alias_name", alias, "collection_name", target)));
            return JsonUtils.toJson(Map.of("result", Map.of("aliases", list), "status", "ok"));
        }
        if ("POST".equals(method) && "/collections/aliases".equals(path)) {
            for (JsonNode action : body.get("actions")) {
                if (action.has("delete_alias")) {
                    aliases.remove(action.get("delete_alias").get("alias_name").asText());
                }
                if (action.has("create_alias")) {
                    JsonNode create = action.get("create_alias");
                    aliases.put(create.get("alias_name").asText(), create.get("collection_name").asText());
                }
            }
            return JsonUtils.toJson(Map.of("result", true, "status", "ok"));
        }
        if ("GET".equals(method) && "/collections".equals(path)) {
            return JsonUtils.toJson(Map.of("result", Map.of("collections", List.of()), "status", "ok"));
        }
        String name = nameOf(path);
        if (name == null) {
            return error("Not Found: " + path);
        }
        String physical = aliases.getOrDefault(name, name);
        Collection collection = collections.get(physical);
        if ("PUT".equals(method) && path.equals("/collections/" + name) && (body == null || body.has("vectors"))) {
            if (collection != null) {
                return error("Wrong input: Collection `" + name + "` already exists!");
            }
            collections.put(name, new Collection(body.get("vectors").get("size").asInt(),
                    body.get("vectors").get("distance").asText()));
            return JsonUtils.toJson(Map.of("result", true, "status", "ok"));
        }
        if ("DELETE".equals(method) && path.equals("/collections/" + name)) {
            if (collection == null) {
                return error("Not found: Collection `" + name + "` doesn't exist!");
            }
            collections.remove(physical);
            aliases.values().removeIf(physical::equals);
            return JsonUtils.toJson(Map.of("result", true, "status", "ok"));
        }
        if (collection == null) {
            return error("Not found: Collection `" + name + "` doesn't exist!");
        }
        if ("GET".equals(method) && path.equals("/collections/" + name)) {
            return JsonUtils.toJson(Map.of("result", Map.of(
                    "status", "green",
                    "points_count", collection.pointsOverride >= 0 ? collection.pointsOverride : collection.points.size(),
                    "payload_schema", collection.indexes.stream().collect(java.util.stream.Collectors.toMap(
                            f -> f, f -> Map.of("data_type", "keyword"))),
                    "config", Map.of("params", Map.of("vectors", Map.of(
                            "size", collection.dimensions, "distance", collection.distance)))), "status", "ok"));
        }
        if ("PUT".equals(method) && path.equals("/collections/" + name + "/index")) {
            collection.indexes.add(body.get("field_name").asText());
            return writeResult();
        }
        if ("PUT".equals(method) && path.equals("/collections/" + name + "/points")) {
            for (JsonNode point : body.get("points")) {
                collection.points.put(UUID.fromString(point.get("id").asText()), JsonUtils.mapper().convertValue(
                        point.get("payload"), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {
                        }));
            }
            return writeResult();
        }
        Matcher matcher = POINTS.matcher(path);
        if ("POST".equals(method) && matcher.matches()) {
            switch (matcher.group(2)) {
                case "query" -> {
                    List<Map<String, Object>> hits = new ArrayList<>();
                    for (Map.Entry<UUID, Map<String, Object>> e : collection.points.entrySet()) {
                        if (matches(e.getValue(), body.get("filter"))) {
                            hits.add(Map.of("id", e.getKey().toString(), "score", 0.5, "payload", e.getValue()));
                        }
                    }
                    return JsonUtils.toJson(Map.of("result", Map.of("points", hits), "status", "ok"));
                }
                case "scroll" -> {
                    List<Map.Entry<UUID, Map<String, Object>>> all = new ArrayList<>();
                    for (Map.Entry<UUID, Map<String, Object>> e : collection.points.entrySet()) {
                        if (!body.has("filter") || matches(e.getValue(), body.get("filter"))) {
                            all.add(e);
                        }
                    }
                    int from = 0;
                    if (body.has("offset") && !body.get("offset").isNull()) {
                        // offset 是上一页最后一个 point：从它之后开始
                        UUID offset = UUID.fromString(body.get("offset").asText());
                        for (int i = 0; i < all.size(); i++) {
                            if (all.get(i).getKey().equals(offset)) {
                                from = i + 1;
                                break;
                            }
                        }
                    }
                    int limit = body.get("limit").asInt();
                    List<Map<String, Object>> points = new ArrayList<>();
                    int to = Math.min(from + limit, all.size());
                    for (int i = from; i < to; i++) {
                        points.add(Map.of("id", all.get(i).getKey().toString(), "payload", all.get(i).getValue()));
                    }
                    // 与 Qdrant 一致：next_page_offset 为本页最后一个 point 的 id，末页为 null
                    Map<String, Object> result = new java.util.HashMap<>();
                    result.put("points", points);
                    result.put("next_page_offset", to < all.size() ? all.get(to - 1).getKey().toString() : null);
                    return JsonUtils.toJson(Map.of("result", result, "status", "ok"));
                }
                case "count" -> {
                    long count = body.has("filter") ? collection.points.values().stream()
                            .filter(p -> matches(p, body.get("filter"))).count() : collection.points.size();
                    return JsonUtils.toJson(Map.of("result", Map.of("count", count), "status", "ok"));
                }
                case "delete" -> {
                    if (body.has("filter")) {
                        collection.points.values().removeIf(p -> matches(p, body.get("filter")));
                    } else {
                        for (JsonNode id : body.get("points")) {
                            collection.points.remove(UUID.fromString(id.asText()));
                        }
                    }
                    return writeResult();
                }
                default -> { }
            }
        }
        return error("Not Found: " + method + " " + path);
    }

    /** 只支持本适配器使用的 must（等值匹配）过滤：数字按整数值比较，文本按字面值比较。 */
    private static boolean matches(Map<String, Object> payload, JsonNode filter) {
        if (filter == null) {
            return true;
        }
        for (JsonNode cond : filter.get("must")) {
            JsonNode expected = cond.get("match").get("value");
            Object actual = payload.get(cond.get("key").asText());
            boolean ok;
            if (expected.isNumber()) {
                ok = actual instanceof Number n && n.longValue() == expected.asLong();
            } else if (expected.isTextual()) {
                ok = actual instanceof String str && str.equals(expected.asText());
            } else {
                ok = actual != null && String.valueOf(actual).equals(expected.asText());
            }
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private String writeResult() {
        return JsonUtils.toJson(Map.of("result", Map.of("operation_id", 1, "status", writeStatus), "status", "ok"));
    }

    private static String nameOf(String path) {
        Matcher m = Pattern.compile("^/collections/([A-Za-z0-9_-]+)(/.*)?$").matcher(path);
        return m.matches() ? m.group(1) : null;
    }

    private static String error(String message) {
        return JsonUtils.toJson(Map.of("status", Map.of("error", message)));
    }

    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
