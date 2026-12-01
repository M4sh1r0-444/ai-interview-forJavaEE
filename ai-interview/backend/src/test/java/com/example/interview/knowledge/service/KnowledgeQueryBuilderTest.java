package com.example.interview.knowledge.service;

import com.example.interview.knowledge.model.KnowledgeSearchRequest;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class KnowledgeQueryBuilderTest {
    final KnowledgeQueryBuilder builder = new KnowledgeQueryBuilder(new KnowledgeSegmenter());
    String build(String q,String f,String a) { return builder.build(new KnowledgeSearchRequest(1L,q,f,a,List.of())); }
    @Test void emptyInputHasNoSyntheticLabels() { assertThat(build(null,"  ",null)).isEmpty(); }
    @Test void emptyOrUnknownAnswerStillUsesQuestion() {
        for (String answer : new String[]{null,"","不会","不知道","我今天吃了面条"}) {
            assertThat(build("Redis 缓存重建？",null,answer)).startsWith("主问题：Redis 缓存重建？\n当前追问：");
        }
    }
    @Test void personalizedStemAndFollowupArePreserved() {
        assertThat(build("结合订单项目解释 Redis", "锁过期怎么办？", "使用续租"))
                .isEqualTo("主问题：结合订单项目解释 Redis\n当前追问：锁过期怎么办？\n候选人回答摘要：使用续租");
    }
    @Test void independentCodePointBudgetsAndNormalization() {
        String query = build("\uFEFF"+"😀".repeat(700),"追".repeat(400),"答".repeat(1000));
        assertThat(query).isEqualTo("主问题："+"😀".repeat(600)+"\n当前追问："+"追".repeat(300)+"\n候选人回答摘要："+"答".repeat(800));
        assertThat(build("  主\r\n问题  ",null,null)).startsWith("主问题：主\n问题\n");
    }
}
