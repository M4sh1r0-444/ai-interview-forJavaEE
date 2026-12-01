package com.example.interview.knowledge.service;

import com.example.interview.knowledge.model.KnowledgeSearchRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** query-v2：确定性裁剪，按 code point 计数，题目优先，不调用聊天模型。 */
@Component
@RequiredArgsConstructor
public class KnowledgeQueryBuilder {
    private final KnowledgeSegmenter segmenter;

    public String build(KnowledgeSearchRequest request) {
        String question = clip(segmenter.normalize(request.questionText()).strip(), 600);
        String followup = clip(segmenter.normalize(request.currentFollowup()).strip(), 300);
        String answer = clip(segmenter.normalize(request.answerText()).strip(), 800);
        if (question.isEmpty() && followup.isEmpty() && answer.isEmpty()) return "";
        return "主问题：" + question + "\n当前追问：" + followup + "\n候选人回答摘要：" + answer;
    }

    public static String clip(String text, int max) {
        if (text == null || max <= 0) return "";
        int length = text.codePointCount(0, text.length());
        return length <= max ? text : text.substring(0, text.offsetByCodePoints(0, max));
    }
}
