package com.example.interview.knowledge.model;

import java.time.Duration;

/**
 * 单次检索/索引的时间预算（公共契约 §4：单次调用上限取「当前剩余预算」的较小值）。
 * 基于 {@link System#nanoTime()} 的单调时钟；各调用方用它把自身默认超时压到剩余预算内。
 * 阶段一供后台批量索引使用，阶段二的在线检索共享同一 deadline 规范。
 */
public final class Deadline {

    private final long startNanos;
    private final long budgetNanos;

    private Deadline(long startNanos, long budgetNanos) {
        this.startNanos = startNanos;
        this.budgetNanos = budgetNanos;
    }

    /** 从当前时刻起的预算（毫秒）。 */
    public static Deadline after(long millis) {
        return new Deadline(System.nanoTime(), Duration.ofMillis(Math.max(0, millis)).toNanos());
    }

    /** 不限预算（仅离线维护场景使用；在线检索必须给出明确预算）。 */
    public static Deadline unbounded() {
        return new Deadline(System.nanoTime(), Long.MAX_VALUE / 4);
    }

    /** 剩余毫秒，不小于 0。 */
    public long remainingMs() {
        return Math.max(0, Duration.ofNanos(budgetNanos - (System.nanoTime() - startNanos)).toMillis());
    }

    public boolean isExpired() {
        return remainingNanos() <= 0;
    }

    /** 子步骤预算不能延长父 deadline。 */
    public Deadline limit(long millis) {
        long now = System.nanoTime();
        return new Deadline(now, Math.min(Math.max(0, Duration.ofMillis(millis).toNanos()),
                Math.max(0, budgetNanos - (now - startNanos))));
    }

    /** 取「调用方默认超时」与「剩余预算」的较小值；已过期则返回 0 毫秒。 */
    public Duration clamp(Duration preferred) {
        long remaining = remainingNanos();
        return preferred.toNanos() < remaining ? preferred : Duration.ofNanos(Math.max(0, remaining));
    }

    private long remainingNanos() {
        return budgetNanos - (System.nanoTime() - startNanos);
    }
}
