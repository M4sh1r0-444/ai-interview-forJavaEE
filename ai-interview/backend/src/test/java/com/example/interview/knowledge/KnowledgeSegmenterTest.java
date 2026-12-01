package com.example.interview.knowledge;

import com.example.interview.knowledge.entity.KnowledgeChunk;
import com.example.interview.knowledge.model.KnowledgeSegment;
import com.example.interview.knowledge.service.KnowledgeSegmenter;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 向量 RAG 改造 P1-04：规范化、source hash、切分与稳定 point ID。
 * 验证 800/801 边界、8000 字、代码空白、emoji、覆盖性与确定性；给定固定输入可重复。
 */
class KnowledgeSegmenterTest {

    private final KnowledgeSegmenter segmenter = new KnowledgeSegmenter();

    private static int cpLen(String s) {
        return s.codePointCount(0, s.length());
    }

    private static String repeat(String unit, int times) {
        return String.join("", java.util.Collections.nCopies(times, unit));
    }

    private KnowledgeChunk chunk() {
        KnowledgeChunk chunk = new KnowledgeChunk();
        chunk.setId(7L);
        chunk.setPositionId(1L);
        chunk.setTitle("HashMap 底层实现");
        chunk.setContent("数组加链表加红黑树。");
        chunk.setKeywords("HashMap,数组");
        chunk.setSkillTags("java_basics");
        chunk.setStatus("ENABLED");
        return chunk;
    }

    /** 断言段号连续、每段 ≤ 800 code point、相邻段无缝且重叠 ≤ 80、并集覆盖全文、文本与偏移一致。 */
    private void assertCovers(String content, List<KnowledgeSegment> segments) {
        String text = segmenter.normalize(content);
        int[] cps = text.codePoints().toArray();
        int total = cps.length;
        assertThat(segments).isNotEmpty();
        assertThat(segments.get(0).startCp()).isZero();
        for (int i = 0; i < segments.size(); i++) {
            KnowledgeSegment segment = segments.get(i);
            assertThat(segment.segmentNo()).isEqualTo(i);
            assertThat(segment.endCp() - segment.startCp()).isLessThanOrEqualTo(KnowledgeSegmenter.MAX_SEGMENT_CODE_POINTS);
            assertThat(segment.text()).isEqualTo(new String(cps, segment.startCp(), segment.endCp() - segment.startCp()).strip());
            assertThat(segment.text()).isNotBlank();
            if (i > 0) {
                KnowledgeSegment previous = segments.get(i - 1);
                // 无缝：相邻段之间的空隙（若有）只能是纯空白
                assertThat(segment.startCp() <= previous.endCp() || isAllWhitespace(cps, previous.endCp(), segment.startCp()))
                        .as("段 %d 与前一段之间不得丢失正文", i);
                if (segment.startCp() <= previous.endCp()) {
                    assertThat(previous.endCp() - segment.startCp()).isLessThanOrEqualTo(KnowledgeSegmenter.OVERLAP_CODE_POINTS);
                }
            }
        }
        assertThat(segments.get(segments.size() - 1).endCp()).isEqualTo(total);
    }

    private static boolean isAllWhitespace(int[] cps, int from, int to) {
        for (int i = from; i < to; i++) {
            if (!Character.isWhitespace(cps[i])) {
                return false;
            }
        }
        return true;
    }

    // ==================== 切分 ====================

    @Test
    void contentUpTo800CodePointsStaysSingleSegment() {
        assertThat(segmenter.segment(repeat("字", 799))).hasSize(1);
        List<KnowledgeSegment> exact = segmenter.segment(repeat("字", 800));
        assertThat(exact).hasSize(1);
        assertThat(exact.get(0).startCp()).isZero();
        assertThat(exact.get(0).endCp()).isEqualTo(800);
        assertThat(exact.get(0).text()).hasSize(800);
    }

    @Test
    void contentOver800CodePointsIsSplitWithOverlap() {
        List<KnowledgeSegment> segments = segmenter.segment(repeat("字", 801));
        assertThat(segments).hasSize(2);
        assertThat(segments.get(0).endCp()).isEqualTo(800);      // 无边界：硬切在上限
        assertThat(segments.get(1).startCp()).isEqualTo(720);    // 重叠 80
        assertThat(segments.get(1).endCp()).isEqualTo(801);
        assertCovers(repeat("字", 801), segments);
    }

    @Test
    void eightThousandCharAdminInputIsSegmentedAndFullyCovered() {
        // 管理端最长输入（KnowledgeUpsertRequest @Size(max = 8000)）按 UTF-16 计；含 emoji 时 code point 更少
        String mixed = repeat("这是一段讲解缓存击穿与互斥锁的回答要点。", 400);      // 20 字 × 400 = 8000
        List<KnowledgeSegment> segments = segmenter.segment(mixed);
        assertThat(cpLen(mixed)).isEqualTo(8000);
        assertThat(segments.size()).isEqualTo(13);              // 句号位于 719 → 切点 720，每次推进 640
        assertCovers(mixed, segments);
        // 每段都不超过硬上限
        for (KnowledgeSegment segment : segments) {
            assertThat(cpLen(segment.text())).isLessThanOrEqualTo(800);
        }
    }

    @Test
    void prefersParagraphThenSentenceBoundariesBeforeHardCut() {
        String fill = repeat("字", 800);

        // 空行段落边界优先于更靠后的句边界：第 705、706 位是连续换行
        String withBlankLine = fill.substring(0, 705) + "\n\n" + fill.substring(705) + repeat("尾", 200);
        List<KnowledgeSegment> segments = segmenter.segment(withBlankLine);
        assertThat(segments.get(0).endCp()).isEqualTo(707);      // 跳过两个换行之后
        assertCovers(withBlankLine, segments);

        // 没有段落边界时取句边界：第二个句号位于索引 721（第一个在 650，早于 700 的窗口下限，不参与）
        String withSentence = fill.substring(0, 650) + "。" + fill.substring(650, 720) + "。" + fill.substring(720) + repeat("尾", 200);
        List<KnowledgeSegment> bySentence = segmenter.segment(withSentence);
        assertThat(bySentence.get(0).endCp()).isEqualTo(722);
        assertCovers(withSentence, bySentence);

        // 两者都没有才硬切在 800
        List<KnowledgeSegment> hardCut = segmenter.segment(fill + repeat("尾", 200));
        assertThat(hardCut.get(0).endCp()).isEqualTo(800);
    }

    @Test
    void asciiPeriodOnlyCountsAsBoundaryBeforeWhitespaceOrCloser() {
        // "8.0" 中间的小数点（后继是数字）不是句边界；"v3." 的句点后接空格才是句边界
        String text = repeat("字", 700) + "JDK 8.0 与 Spring v3. 的区别" + repeat("字", 200);
        List<KnowledgeSegment> segments = segmenter.segment(text);
        int periodEnd = text.indexOf("v3.") + 3;               // "v3." 的句点之后（索引 720）
        assertThat(segments.get(0).endCp()).isEqualTo(periodEnd);   // 句点归前段，其后的空格归后段
        assertCovers(text, segments);
    }

    @Test
    void closingQuoteAfterSentenceEndBelongsToPreviousSegment() {
        String text = repeat("字", 710) + "。」" + repeat("字", 300);
        List<KnowledgeSegment> segments = segmenter.segment(text);
        assertThat(segments.get(0).endCp()).isEqualTo(712);      // 句号（710）与右引号（711）都归前段
        assertCovers(text, segments);
    }

    @Test
    void chinesePunctuationIsSentenceBoundaryWithoutLookingAhead() {
        for (String mark : List.of("。", "！", "？", "；", "…")) {
            String text = repeat("字", 730) + mark + repeat("字", 300);
            List<KnowledgeSegment> segments = segmenter.segment(text);
            assertThat(segments.get(0).endCp()).as("句末标点 %s", mark).isEqualTo(731);
            assertCovers(text, segments);
        }
    }

    @Test
    void unpunctuatedLongLineIsHardCutAndAlwaysAdvances() {
        String text = repeat("a", 5000);                        // 无任何边界：只能硬切
        List<KnowledgeSegment> segments = segmenter.segment(text);
        assertThat(segments).hasSize(7);                         // 0-800, 720-1520, … 覆盖 5000
        assertThat(segments.get(1).startCp()).isEqualTo(720);
        assertThat(segments.get(1).endCp()).isEqualTo(1520);
        assertCovers(text, segments);
    }

    @Test
    void emojiSurrogatePairsAreNeverSplit() {
        String text = repeat("😀", 2000);                        // 每个 emoji 是一个代理对（2 个 char）
        List<KnowledgeSegment> segments = segmenter.segment(text);
        assertThat(segments).hasSize(3);
        assertCovers(text, segments);
        for (KnowledgeSegment segment : segments) {
            // 每段首尾都不是半个代理对，且段内每个 code point 都是完整的 emoji
            assertThat(Character.isHighSurrogate(segment.text().charAt(segment.text().length() - 1))).isFalse();
            assertThat(Character.isLowSurrogate(segment.text().charAt(0))).isFalse();
            assertThat(segment.text().codePoints().allMatch(cp -> cp == 0x1F600)).isTrue();
            assertThat(segment.text().length()).isEqualTo(2 * cpLen(segment.text()));
        }
    }

    @Test
    void longWhitespaceRunDoesNotLoseFollowingContentOrLoopForever() {
        String text = repeat("头", 100) + repeat(" ", 2000) + repeat("尾", 500);
        List<KnowledgeSegment> segments = segmenter.segment(text);
        assertCovers(text, segments);
        assertThat(String.join("", segments.stream().map(KnowledgeSegment::text).toList())).contains("头").contains("尾");
    }

    @Test
    void trailingWhitespaceIsStillCovered() {
        String text = repeat("字", 900) + repeat(" ", 300);
        List<KnowledgeSegment> segments = segmenter.segment(text);
        assertThat(segments).hasSize(2);
        assertCovers(text, segments);                           // 末段结束偏移延伸到结尾
        assertThat(Character.isWhitespace(segments.get(1).text().charAt(segments.get(1).text().length() - 1))).isFalse();
    }

    @Test
    void blankContentYieldsNoSegments() {
        assertThat(segmenter.segment(null)).isEmpty();
        assertThat(segmenter.segment("")).isEmpty();
        assertThat(segmenter.segment("   \n\t ")).isEmpty();
        assertThat(segmenter.segment(repeat(" ", 5000))).isEmpty();
    }

    @Test
    void segmentationIsDeterministic() {
        String text = repeat("回答要点。", 400) + "\n\n" + repeat("另一段，没有句号", 300);
        assertThat(segmenter.segment(text)).isEqualTo(segmenter.segment(text));
    }

    // ==================== 规范化 ====================

    @Test
    void normalizationKeepsCodeWhitespaceButUnifiesBomAndLineBreaks() {
        String code = "public void run() {\r\n    int a = 1;  \r\n\r\n\treturn;\r\n}\r\n\uFEFF";
        String normalized = segmenter.normalize(code);
        assertThat(normalized).isEqualTo("public void run() {\n    int a = 1;  \n\n\treturn;\n}\n");
        assertThat(normalized).contains("    int a = 1;  ")    // 缩进与行内连续空格原样保留
                .contains("\n\n\treturn;");                    // 空行与制表符保留
        assertThat(segmenter.normalize(null)).isEmpty();
        assertThat(segmenter.normalize("无变化")).isEqualTo("无变化");
    }

    // ==================== source hash ====================

    @Test
    void sourceHashIsDeterministicAndCoversEveryIndexedField() {
        String hash = segmenter.sourceHash(chunk());
        assertThat(hash).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(segmenter.sourceHash(chunk())).isEqualTo(hash);

        for (KnowledgeChunk variant : List.of(
                mutated(c -> c.setPositionId(2L)),
                mutated(c -> c.setTitle("另一个标题")),
                mutated(c -> c.setContent("数组加链表。")),
                mutated(c -> c.setKeywords("HashMap,数组,红黑树")),
                mutated(c -> c.setSkillTags("concurrency_jvm")),
                mutated(c -> c.setStatus("DISABLED")))) {
            assertThat(segmenter.sourceHash(variant)).as(variant.toString()).isNotEqualTo(hash);
        }
        // 主键与创建时间不参与：同一内容的不同记录 hash 相同
        assertThat(segmenter.sourceHash(mutated(c -> c.setId(99L)))).isEqualTo(hash);
    }

    @Test
    void sourceHashIgnoresOnlyBomAndLineBreakStyleNotSpaces() {
        // 基准：LF 换行、行首缩进
        String hash = segmenter.sourceHash(mutated(c -> c.setContent("数组加链表。\n    红黑树在链表过长时出现。")));
        assertThat(hash).hasSize(64).matches("[0-9a-f]{64}");
        // 只统一 BOM 与换行风格：CRLF、CR、BOM 前缀都不改变 hash
        assertThat(segmenter.sourceHash(mutated(c -> c.setContent("数组加链表。\r\n    红黑树在链表过长时出现。"))))
                .isEqualTo(hash);
        assertThat(segmenter.sourceHash(mutated(c -> c.setContent("数组加链表。\r    红黑树在链表过长时出现。"))))
                .isEqualTo(hash);
        assertThat(segmenter.sourceHash(mutated(c -> c.setContent("\uFEFF数组加链表。\n    红黑树在链表过长时出现。"))))
                .isEqualTo(hash);
        // 空格、缩进属于代码与文本内容：不删除，任何空白增减都会改变 hash
        assertThat(segmenter.sourceHash(mutated(c -> c.setContent("数组加链表。\n红黑树在链表过长时出现。"))))
                .as("缩进被删除").isNotEqualTo(hash);
        assertThat(segmenter.sourceHash(mutated(c -> c.setContent("数组 加链表。\n    红黑树在链表过长时出现。"))))
                .as("词间多一个空格").isNotEqualTo(hash);
        assertThat(segmenter.sourceHash(mutated(c -> c.setContent("数组加链表。\n    红黑树在链表过长时出现。 \n"))))
                .as("尾部多出空格与换行").isNotEqualTo(hash);
        // null 与空串可区分
        assertThat(segmenter.sourceHash(1L, null, "c", "k", "s", "ENABLED"))
                .isNotEqualTo(segmenter.sourceHash(1L, "", "c", "k", "s", "ENABLED"));
    }

    private KnowledgeChunk mutated(java.util.function.Consumer<KnowledgeChunk> change) {
        KnowledgeChunk copy = chunk();
        change.accept(copy);
        return copy;
    }

    // ==================== 稳定 point ID ====================

    @Test
    void pointIdIsStableNameBasedAndScopedToSourceVersion() {
        UUID id = segmenter.pointId("rag-v1", 7L, 3L, "abc", 2);
        assertThat(segmenter.pointId("rag-v1", 7L, 3L, "abc", 2)).isEqualTo(id);
        assertThat(id.version()).isEqualTo(5);                 // RFC 4122 name-based (SHA-1)
        assertThat(id.variant()).isEqualTo(UUID.nameUUIDFromBytes(new byte[]{1}).variant());
        // 任一维度不同即不同：来源版本、hash、段号、index 版本、来源 id
        for (UUID other : List.of(
                segmenter.pointId("rag-v1", 7L, 4L, "abc", 2),
                segmenter.pointId("rag-v1", 7L, 3L, "abd", 2),
                segmenter.pointId("rag-v1", 7L, 3L, "abc", 3),
                segmenter.pointId("rag-v2", 7L, 3L, "abc", 2),
                segmenter.pointId("rag-v1", 8L, 3L, "abc", 2))) {
            assertThat(other).isNotEqualTo(id);
        }
    }

    // ==================== Embedding 输入模板 ====================

    @Test
    void documentTemplateContainsTitleSkillTagsAndSegmentTextOnly() {
        String input = segmenter.buildDocumentInput("HashMap 底层实现", "java_basics,collections", " 数组加链表。\n红黑树。 ");
        assertThat(input).isEqualTo("标题：HashMap 底层实现\n技能标签：java_basics,collections\n正文：\n数组加链表。\n红黑树。");
        // 没有技能标签时不输出空标签行
        assertThat(segmenter.buildDocumentInput("T", null, "正文")).isEqualTo("标题：T\n正文：\n正文");
        assertThat(segmenter.buildDocumentInput("T", "  ", "正文")).isEqualTo("标题：T\n正文：\n正文");
    }

    @Test
    void queryTemplateNormalizesAndTrimsWithoutPrefix() {
        assertThat(segmenter.buildQueryInput("  缓存击穿\r\n怎么处理 \uFEFF")).isEqualTo("缓存击穿\n怎么处理");
        assertThat(segmenter.buildQueryInput(null)).isEmpty();
    }
}
