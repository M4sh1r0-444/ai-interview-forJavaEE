package com.example.interview.knowledge.service;

import com.example.interview.knowledge.entity.KnowledgeChunk;
import com.example.interview.knowledge.model.EmbeddingProfile;
import com.example.interview.knowledge.model.KnowledgeSegment;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 知识规范化、source hash、切分与稳定 point ID（向量 RAG 改造公共契约 §5.1 / §5.4）。
 * 纯函数、无外部依赖：同一输入重跑，切分、hash、point ID 完全一致。
 *
 * <p>规范化（norm-v1）：保留代码与文本的内部空白（不删除空格，避免 Java/SQL/代码示例粘连），
 * 只去除 BOM 并统一换行（CRLF / CR → LF）。</p>
 *
 * <p>切分（chunk-v1）：正文不超过 800 个 code point 时整段保留；长文目标每段 700、硬上限 800、
 * 重叠 80，优先段落边界（空行 &gt; 单换行），其次句边界，最后才硬切；按 code point 推进，
 * 不切断代理对，所有非空原文都被覆盖且循环必然推进。切分参数属于 fingerprint，
 * 调整时必须更新 CHUNKING_VERSION 并重建 collection。</p>
 *
 * <p>由 {@code RagClientConfig} 注册为 Bean，应用与 CLI 共用同一实例规范。</p>
 */
public class KnowledgeSegmenter {

    /** 短正文不拆分的上限，也是长文每段的硬上限（code point） */
    public static final int MAX_SEGMENT_CODE_POINTS = 800;
    /** 长文每段的目标长度 */
    public static final int TARGET_SEGMENT_CODE_POINTS = 700;
    /** 相邻段重叠长度 */
    public static final int OVERLAP_CODE_POINTS = 80;

    /** 以下版本号全部参与 Embedding fingerprint，修改模板或规则时必须升版本 */
    public static final String NORMALIZATION_VERSION = "norm-v1";
    public static final String CHUNKING_VERSION = "chunk-v1";
    public static final String QUERY_TEMPLATE_VERSION = "query-v2";
    public static final String DOCUMENT_TEMPLATE_VERSION = "doc-v1";
    /** source hash 的规范序列化版本（不参与 fingerprint） */
    public static final String HASH_SPEC_VERSION = "source-hash-v1";

    /** point ID 的固定命名空间：UUID v5 由 indexVersion|chunkId|sourceVersion|sourceHash|segmentNo 生成 */
    static final UUID POINT_NAMESPACE = UUID.fromString("2f7c4b1e-9a3d-5e6f-8b0c-1d2e3f4a5b6c");

    private static final String BOM = "\uFEFF";
    private static final char FIELD_SEP = '\u001F';
    private static final char RECORD_SEP = '\u001E';

    /** 句末标点（中文及全角，无需后继条件） */
    private static final String CJK_SENTENCE_END = "。！？；…．";
    /** ASCII 句末标点：后继须为空白或闭合符，避免 "JDK 8.0" 之类被误切 */
    private static final String ASCII_SENTENCE_END = ".!?;";
    /** 句末标点后可一并归入前段的闭合符 */
    private static final String CLOSERS = "」』”’\")）】》〉]";

    /** 去除 BOM 并统一换行为 LF；其余字符（含内部空白）原样保留。 */
    public String normalize(String text) {
        if (text == null) {
            return "";
        }
        if (text.indexOf('\r') < 0 && text.indexOf('\uFEFF') < 0) {
            return text;
        }
        return text.replace(BOM, "").replace("\r\n", "\n").replace('\r', '\n');
    }

    // ==================== source hash ====================

    /** 规范 source hash：覆盖 positionId、title、content、keywords、skillTags、status（固定字段顺序）。 */
    public String sourceHash(KnowledgeChunk chunk) {
        return sourceHash(chunk.getPositionId(), chunk.getTitle(), chunk.getContent(),
                chunk.getKeywords(), chunk.getSkillTags(), chunk.getStatus());
    }

    public String sourceHash(Long positionId, String title, String content,
                             String keywords, String skillTags, String status) {
        MessageDigest md = sha256();
        field(md, "positionId", positionId == null ? null : positionId.toString());
        // null 不经 normalize（normalize 把 null 视作空串），以便与空串区分
        field(md, "title", title == null ? null : normalize(title));
        field(md, "content", content == null ? null : normalize(content));
        field(md, "keywords", keywords == null ? null : normalize(keywords));
        field(md, "skillTags", skillTags == null ? null : normalize(skillTags));
        field(md, "status", status == null ? null : normalize(status));
        return hex(md.digest());
    }

    /** 字段以「名称 US 字节长度 US 值 RS」编码（UTF-8），长度前缀保证无歧义；null 与空串可区分。 */
    private static void field(MessageDigest md, String name, String value) {
        md.update(name.getBytes(StandardCharsets.UTF_8));
        md.update((byte) FIELD_SEP);
        if (value == null) {
            md.update("-1".getBytes(StandardCharsets.UTF_8));
        } else {
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            md.update(Integer.toString(bytes.length).getBytes(StandardCharsets.UTF_8));
            md.update((byte) FIELD_SEP);
            md.update(bytes);
        }
        md.update((byte) RECORD_SEP);
    }

    // ==================== 切分 ====================

    /**
     * 切分正文。空白原文返回空列表；否则段号从 0 连续递增，相邻段重叠 80 且并集覆盖全文。
     */
    public List<KnowledgeSegment> segment(String content) {
        String text = normalize(content);
        if (text.isBlank()) {
            return List.of();
        }
        int[] cps = text.codePoints().toArray();
        int total = cps.length;
        if (total <= MAX_SEGMENT_CODE_POINTS) {
            return List.of(new KnowledgeSegment(0, 0, total, text.strip()));
        }
        List<KnowledgeSegment> segments = new ArrayList<>();
        int start = 0;
        int segmentNo = 0;
        while (start < total) {
            int end = Math.min(start + MAX_SEGMENT_CODE_POINTS, total);
            int cut = end < total ? findCut(cps, start, end, total) : end;
            String piece = new String(cps, start, cut - start).strip();
            if (piece.isEmpty()) {
                if (cut >= total) {
                    if (!segments.isEmpty()) {
                        // 末尾只剩空白：把最后一段的结束偏移延伸到结尾，保证并集覆盖全文
                        KnowledgeSegment last = segments.get(segments.size() - 1);
                        segments.set(segments.size() - 1,
                                new KnowledgeSegment(last.segmentNo(), last.startCp(), total, last.text()));
                    }
                    break;
                }
                // 中间的纯空白段不产出内容，继续推进（不得丢失其后的正文）
                start = cut - OVERLAP_CODE_POINTS;
                continue;
            }
            segments.add(new KnowledgeSegment(segmentNo++, start, cut, piece));
            if (cut >= total) {
                break;
            }
            // 重叠起点回退 OVERLAP；cut ≥ start + TARGET > start + OVERLAP，必然推进
            start = cut - OVERLAP_CODE_POINTS;
        }
        return segments;
    }

    /** 在 [start + TARGET, end] 内寻找切点：空行段落 &gt; 单换行 &gt; 句边界 &gt; 硬切。 */
    private int findCut(int[] cps, int start, int end, int total) {
        int lowest = start + TARGET_SEGMENT_CODE_POINTS;
        for (int cut = lowest; cut <= end; cut++) {
            if (cps[cut - 1] == '\n' && cps[cut - 2] == '\n') {
                return skipNewlines(cps, cut, end);
            }
        }
        for (int cut = lowest; cut <= end; cut++) {
            if (cps[cut - 1] == '\n') {
                return skipNewlines(cps, cut, end);
            }
        }
        for (int c = lowest - 1; c < end; c++) {
            if (isSentenceEnd(cps, c, total)) {
                return skipClosers(cps, c + 1, end);
            }
        }
        return end;   // 硬切：位于 code point 边界，不会切断代理对
    }

    private static int skipNewlines(int[] cps, int cut, int end) {
        while (cut < end && cps[cut] == '\n') {
            cut++;
        }
        return cut;
    }

    private static int skipClosers(int[] cps, int cut, int end) {
        while (cut < end && CLOSERS.indexOf(cps[cut]) >= 0) {
            cut++;
        }
        return cut;
    }

    private static boolean isSentenceEnd(int[] cps, int c, int total) {
        int cp = cps[c];
        if (CJK_SENTENCE_END.indexOf(cp) >= 0) {
            return true;
        }
        if (ASCII_SENTENCE_END.indexOf(cp) >= 0) {
            if (c + 1 >= total) {
                return true;
            }
            int next = cps[c + 1];
            return Character.isWhitespace(next) || CLOSERS.indexOf(next) >= 0;
        }
        return false;
    }

    // ==================== Embedding 输入模板 ====================

    /**
     * 文档向量输入（doc-v1）：标题、技能标签、该段正文；不加入用户回答或简历。
     */
    public String buildDocumentInput(String title, String skillTags, String segmentText) {
        String t = normalize(title).strip();
        String tags = normalize(skillTags).strip();
        StringBuilder sb = new StringBuilder(t.length() + tags.length() + segmentText.length() + 24);
        sb.append("标题：").append(t).append('\n');
        if (!tags.isEmpty()) {
            sb.append("技能标签：").append(tags).append('\n');
        }
        sb.append("正文：\n").append(normalize(segmentText).strip());
        return sb.toString();
    }

    /**
     * 查询向量输入（query-v1）：规范化（BOM、换行）后去首尾空白，不加任何前缀。
     * 阶段二的在线检索必须使用同一规范，否则需升版本并重建 collection。
     */
    public String buildQueryInput(String text) {
        return normalize(text).strip();
    }

    // ==================== 稳定 point ID ====================

    /** 由 indexVersion|chunkId|sourceVersion|sourceHash|segmentNo 确定的 UUID；同一输入重跑一致。 */
    public UUID pointId(String indexVersion, long chunkId, long sourceVersion, String sourceHash, int segmentNo) {
        return EmbeddingProfile.nameBasedUuid(POINT_NAMESPACE,
                indexVersion + "|" + chunkId + "|" + sourceVersion + "|" + sourceHash + "|" + segmentNo);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JDK 缺少 SHA-256", e);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xf, 16)).append(Character.forDigit(b & 0xf, 16));
        }
        return sb.toString();
    }
}
