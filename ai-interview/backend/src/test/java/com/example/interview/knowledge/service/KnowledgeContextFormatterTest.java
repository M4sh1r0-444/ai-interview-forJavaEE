package com.example.interview.knowledge.service;

import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.model.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class KnowledgeContextFormatterTest {
    final RagProperties props=new RagProperties();
    final KnowledgeContextFormatter formatter=new KnowledgeContextFormatter(props);
    KnowledgeRetrievalHit hit(long id,int segment,String text) {
        return new KnowledgeRetrievalHit(id,2,segment,"标题😀",text,0.9,RetrievalType.VECTOR,"rag-v1");
    }
    @Test void preservesCodeWhitespaceAndMergesOverlap() {
        var result=formatter.format(List.of(hit(1,0,"public void go() {\n    return;\n}"),hit(1,1,"return;\n}\n下一段")));
        assertThat(result).containsExactly("[K:1:v2:s0]《标题😀》public void go() {\n    return;\n}\n下一段");
    }
    @Test void bestLaterSegmentIsKeptInsteadOfOriginalBeginning() {
        assertThat(formatter.format(List.of(hit(1,5,"长文末尾关键知识"),hit(1,0,"无关开头"))))
                .containsExactly("[K:1:v2:s5]《标题😀》长文末尾关键知识");
    }
    @Test void budgetsCountPrefixSeparatorsTitlesAndUnicode() {
        props.setContextMaxChars(101); props.setPerSourceMaxChars(60);
        var r=formatter.format(List.of(hit(1,0,"😀".repeat(100)),hit(2,0,"😀".repeat(100)),hit(3,0,"短")));
        assertThat(String.join("\n",r).codePointCount(0,String.join("\n",r).length())).isLessThanOrEqualTo(101);
        assertThat(r).allSatisfy(s -> assertThat(s.codePointCount(0,s.length())).isLessThanOrEqualTo(60));
        assertThat(r).allSatisfy(s -> assertThat(Character.isHighSurrogate(s.charAt(s.length()-1))).isFalse());
    }
    @Test void noRoomForBodyOrEmptyHitsDoesNotEmitFalseCitation() {
        props.setContextMaxChars(5); props.setPerSourceMaxChars(5);
        assertThat(formatter.format(List.of(hit(1,0,"正文")))).isEmpty();
        assertThat(formatter.format(List.of())).isEmpty();
    }
}
