package com.example.interview.knowledge.service;

import com.example.interview.knowledge.embedding.EmbeddingException;
import com.example.interview.knowledge.vector.VectorStoreException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Set;

public final class KnowledgeIndexRetryPolicy {
    private static final long[] DELAYS = {5_000, 30_000, 120_000, 600_000};
    private KnowledgeIndexRetryPolicy() {}
    public static String code(RuntimeException e) {
        if (e instanceof EmbeddingException em) return em.getError().name();
        if (e instanceof VectorStoreException v) return v.getError().name();
        if (e instanceof IndexCommandException i) return i.getCode();
        return "INTERNAL_ERROR";
    }
    public static Long delay(RuntimeException e, int attempts, int maxAttempts) {
        if (attempts >= Math.min(5,maxAttempts) || !Set.of("TIMEOUT","CONNECT","RATE_LIMITED","SERVER_ERROR").contains(code(e))) return null;
        Long retryAfter = e instanceof EmbeddingException em ? em.getRetryAfterMs()
                : e instanceof VectorStoreException v ? v.getRetryAfterMs() : null;
        return Math.max(DELAYS[Math.max(0,Math.min(attempts-1,3))], retryAfter == null ? 0 : Math.min(600_000,Math.max(0,retryAfter)));
    }
    public static Long retryAfter(String value, Instant now) {
        if (value == null) return null;
        try {
            long seconds = Long.parseLong(value.trim());
            return Math.min(600, Math.max(0,seconds))*1_000;
        } catch (RuntimeException ignored) {
            try { return Math.min(600_000, Math.max(0,Duration.between(now,
                    ZonedDateTime.parse(value,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()).toMillis())); }
            catch (RuntimeException invalid) { return null; }
        }
    }
}
