package com.example.interview.knowledge.cli;

import com.example.interview.knowledge.entity.KnowledgeChunk;
import com.example.interview.knowledge.service.KnowledgeSegmenter;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class RagEvaluateCliTest {
    @Test void recallHitAndMrrHaveDifferentDenominatorsAndNegativesAreSeparate() {
        var positive=new RagEvaluateCli.Sample("p","g","dev","synonym",1L,"q","","",List.of(new RagEvaluateCli.Source("a","h")),false,"mysql");
        var negative=new RagEvaluateCli.Sample("n","n","dev","empty",1L,"","","",List.of(),true,"mysql");
        var p=new RagEvaluateCli.Observation(positive,List.of(2L,3L),List.of(9L,2L),List.of(3L),List.of(3L),"VECTOR","NONE",1,Map.of(),List.of(),0);
        var n=new RagEvaluateCli.Observation(negative,List.of(),List.of(8L),List.of(),List.of(),"FULLTEXT","NO_QUALIFIED_HITS",1,Map.of(),List.of(),0);
        var m=RagEvaluateCli.metrics(List.of(p,n));
        var f=(Map<?,?>)m.get("final");
        assertThat(f.get("recallAt5")).isEqualTo(0.5);
        assertThat(f.get("hitAt5")).isEqualTo(1.0);
        assertThat(f.get("mrr")).isEqualTo(0.5);
        assertThat(f.get("negativeErrorRate")).isEqualTo(1.0);
        assertThat(((Map<?,?>)m.get("rawVector")).get("negativeErrorRate")).isEqualTo(0.0);
    }
    @Test void goldRequiresUniqueTitleAndExactSourceHash() {
        var segmenter=new KnowledgeSegmenter(); var c=new KnowledgeChunk();
        c.setId(17L);c.setPositionId(1L);c.setTitle("test");c.setContent("knowledge");c.setStatus("ENABLED");
        var s=new RagEvaluateCli.Sample("p","g","dev","keyword",1L,"q","","",List.of(new RagEvaluateCli.Source("test",segmenter.sourceHash(c))),false,"mysql");
        assertThat(RagEvaluateCli.resolve(s,List.of(c),segmenter)).containsExactly(17L);
        assertThatThrownBy(()->RagEvaluateCli.resolve(s,List.of(c,c),segmenter)).isInstanceOf(IllegalArgumentException.class);
        c.setContent("changed");
        assertThatThrownBy(()->RagEvaluateCli.resolve(s,List.of(c),segmenter)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void frozenDatasetHasNoTopicLeakageAndCoversAllSkills() throws Exception {
        var mapper=com.example.interview.common.util.JsonUtils.mapper();
        var rows=new ArrayList<RagEvaluateCli.Sample>();
        for(var line:Files.readAllLines(Path.of("../qa/rag/dataset.jsonl"))) rows.add(mapper.readValue(line,RagEvaluateCli.Sample.class));
        RagEvaluateCli.validate(rows);
        assertThat(rows).hasSizeGreaterThanOrEqualTo(84);
        assertThat(rows.stream().map(s->s.positionId()+":"+s.skillCode()).distinct()).hasSize(14);
        var copy=new ArrayList<>(rows); var s=rows.get(0);
        copy.add(new RagEvaluateCli.Sample("leak",s.groupId(),"test",s.category(),s.positionId(),s.questionText(),s.currentFollowup(),s.answerText(),s.expectedSources(),s.expectedEmpty(),s.skillCode()));
        assertThatThrownBy(()->RagEvaluateCli.validate(copy)).hasMessageContaining("GROUP_SPLIT_LEAKAGE");
    }
}
