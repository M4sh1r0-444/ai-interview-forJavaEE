package com.example.interview.knowledge.model;

import java.util.List;

/** 仅当前轮、已经展示给候选人的内容；语音使用已有 ASR 转写。 */
public record KnowledgeSearchRequest(Long positionId, String questionText, String currentFollowup,
                                     String answerText, List<String> skillTags) {
}
