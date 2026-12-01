package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.model.KnowledgeRetrievalHit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class KnowledgeContextFormatter {
    private final RagProperties properties;

    /** 来源按最佳命中排名；先保留最佳段，再在预算内添加相邻段。分隔符也计入总预算。 */
    public List<String> format(List<KnowledgeRetrievalHit> hits) {
        Map<Long, List<KnowledgeRetrievalHit>> sources = new LinkedHashMap<>();
        hits.forEach(h -> sources.computeIfAbsent(h.chunkId(), key -> new ArrayList<>()).add(h));
        List<String> result = new ArrayList<>();
        int remaining = properties.getContextMaxChars();
        for (List<KnowledgeRetrievalHit> source : sources.values()) {
            if (result.size() >= properties.getTopK()) break;
            KnowledgeRetrievalHit best = source.get(0);
            String prefix = "[K:" + best.chunkId() + ":v" + best.sourceVersion() + ":s" + best.segmentNo()
                    + "]《" + (best.title() == null ? "" : best.title()) + "》";
            int separator = result.isEmpty() ? 0 : 1;
            int limit = Math.min(properties.getPerSourceMaxChars(), remaining - separator);
            int prefixSize = size(prefix);
            if (limit <= prefixSize || best.text() == null || best.text().isBlank()) continue;
            String text = KnowledgeQueryBuilder.clip(best.text(), limit - prefixSize);
            int nextNo = best.segmentNo() + 1;
            for (KnowledgeRetrievalHit next : source.stream()
                    .sorted(Comparator.comparingInt(KnowledgeRetrievalHit::segmentNo)).toList()) {
                if (next.segmentNo() < nextNo) continue;
                if (next.segmentNo() != nextNo || next.text() == null) break;
                text = KnowledgeQueryBuilder.clip(merge(text, next.text()), limit - prefixSize);
                nextNo++;
                if (size(text) >= limit - prefixSize) break;
            }
            String chunk = prefix + text;
            result.add(chunk);
            remaining -= separator + size(chunk);
        }
        return List.copyOf(result);
    }

    static String merge(String first, String second) {
        int[] left = first.codePoints().toArray();
        int[] right = second.codePoints().toArray();
        for (int overlap = Math.min(left.length, right.length); overlap > 0; overlap--) {
            boolean same = true;
            for (int i = 0; i < overlap; i++) {
                if (left[left.length - overlap + i] != right[i]) { same = false; break; }
            }
            if (same) return first + second.substring(second.offsetByCodePoints(0, overlap));
        }
        return first + "\n" + second;
    }

    private static int size(String text) { return text.codePointCount(0, text.length()); }
}
