package com.example.interview.knowledge.model;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 索引构建 / 对账报告（公共契约 P1-06）。字段覆盖：时间、数据库名（不含密码）、collection、
 * jobId、模型、维度、fingerprint、源总数、预期段数、实际段数、成功/失败/跳过来源数、
 * 缺失和过期来源、耗时。{@code embeddingProvider} 取 api-url 的 host，
 * 据此可区分真实服务与本地 stub（stub 报告不得当作真实语义证据）。
 */
@Data
public class IndexReport {

    private String generatedAt;
    /** BUILD / VERIFY */
    private String kind;
    private String database;
    private String collection;
    private Long jobId;
    private String jobStatus;
    private boolean resumed;
    /** 仅 alias-inspect：别名当前指向的物理 collection；未绑定时为 null */
    private String aliasTarget;
    private String embeddingProvider;
    private String model;
    private int dimensions;
    private String embeddingFingerprint;
    private String indexVersion;
    private long scanUpperId;
    private boolean scanCompleted;
    /** 来源数与成功 / 失败 / 跳过：BUILD 为任务口径（job 中每个来源的最新 task），VERIFY 为对账口径 */
    private int sourceTotal;
    private int successSources;
    private int failedSources;
    private int skippedSources;
    /** 对账口径：Qdrant 中版本 / hash / fingerprint / 段数与 MySQL 完全一致的来源数 */
    private int consistentSources;
    private int expectedSegments;
    private int actualSegments;
    private List<SourceIssue> failed = new ArrayList<>();
    private List<SourceIssue> skipped = new ArrayList<>();
    /** 有期望 point 不存在的来源数（清单见 missing） */
    private int missingSources;
    private List<SourceIssue> missing = new ArrayList<>();
    /** Qdrant 中版本 / hash / fingerprint 与 MySQL 不一致的来源数（清单见 stale） */
    private int staleSources;
    private List<SourceIssue> stale = new ArrayList<>();
    /** Qdrant 中存在、MySQL 已不存在或已禁用的来源数（清单见 extra） */
    private int extraSources;
    private List<SourceIssue> extra = new ArrayList<>();
    /** 构建期间数据发生变更（上界之后新增来源或来源版本变化）：需要补齐后再切换 */
    private boolean needsCatchUp;
    private int newSourcesSinceScan;
    private long durationMs;
    /** job 成功且对账无缺失、无过期、无多余 */
    private boolean passed;
    private String errorCode;
    private String errorSummary;

    /** 清单可能很长，报告里每类最多保留的条目数（计数字段仍为全量） */
    public static final int ISSUE_LIMIT = 200;

    public static IndexReport now(String kind) {
        IndexReport report = new IndexReport();
        report.setGeneratedAt(LocalDateTime.now().withNano(0).toString());
        report.setKind(kind);
        return report;
    }

    @Data
    public static class SourceIssue {
        private long chunkId;
        private String title;
        private String detail;

        public SourceIssue(long chunkId, String title, String detail) {
            this.chunkId = chunkId;
            this.title = title;
            this.detail = detail;
        }
    }

    public void addFailed(long chunkId, String title, String detail) {
        failedSources++;
        if (failed.size() < ISSUE_LIMIT) {
            failed.add(new SourceIssue(chunkId, title, detail));
        }
    }

    public void addSkipped(long chunkId, String title, String detail) {
        skippedSources++;
        if (skipped.size() < ISSUE_LIMIT) {
            skipped.add(new SourceIssue(chunkId, title, detail));
        }
    }

    public void addMissing(long chunkId, String title, String detail) {
        missingSources++;
        if (missing.size() < ISSUE_LIMIT) {
            missing.add(new SourceIssue(chunkId, title, detail));
        }
    }

    public void addStale(long chunkId, String title, String detail) {
        staleSources++;
        if (stale.size() < ISSUE_LIMIT) {
            stale.add(new SourceIssue(chunkId, title, detail));
        }
    }

    public void addExtra(long chunkId, String title, String detail) {
        extraSources++;
        if (extra.size() < ISSUE_LIMIT) {
            extra.add(new SourceIssue(chunkId, title, detail));
        }
    }
}
