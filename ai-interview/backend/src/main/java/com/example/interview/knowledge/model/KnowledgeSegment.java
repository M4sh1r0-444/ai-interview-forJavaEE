package com.example.interview.knowledge.model;

/**
 * 知识来源切分出的一个子片段。
 *
 * @param segmentNo 段号，从 0 起，由规范化文本确定（同一输入重跑一致）
 * @param startCp   在规范化原文中的起始 code point 偏移（含）
 * @param endCp     结束 code point 偏移（不含）；相邻段之间有重叠，并集覆盖全文
 * @param text      片段文本（首尾空白去除，内部空白原样保留）
 */
public record KnowledgeSegment(int segmentNo, int startCp, int endCp, String text) {
}
