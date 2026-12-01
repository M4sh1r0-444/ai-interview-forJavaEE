package com.example.interview.interview;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.interview.ai.model.*;
import com.example.interview.ai.provider.*;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.interview.entity.InterviewMessage;
import com.example.interview.interview.mapper.InterviewMessageMapper;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.service.KnowledgeSearchService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.context.annotation.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.mock.web.MockMultipartFile;
import org.mockito.ArgumentCaptor;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.time.Duration;
import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties="app.upload-dir=./target/p2-test-uploads")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TurnKnowledgeInjectionIT {
    @Autowired MockMvc mvc;
    @Autowired InterviewMessageMapper messages;
    @SpyBean KnowledgeSearchService search;
    static final List<TurnEvaluationContext> evaluations=new CopyOnWriteArrayList<>();
    static final List<NextQuestionContext> nexts=new CopyOnWriteArrayList<>();
    @TestConfiguration static class Providers {
        @Bean @Primary AiProvider recordingProvider() { return new Recording(); }
    }
    static class Recording extends MockAiProvider {
        @Override public AiTurnEvaluation evaluateTurn(TurnEvaluationContext ctx) {
            evaluations.add(ctx); return super.evaluateTurn(ctx);
        }
        @Override public AiNextQuestionResult nextQuestion(NextQuestionContext ctx) {
            nexts.add(ctx);
            var result=new AiNextQuestionResult(); result.setAction("FOLLOW_UP"); result.setContent("本轮最新追问：锁如何续租？");
            return result;
        }
    }
    @SuppressWarnings("unchecked") Map<String,Object> data(MvcResult result) throws Exception {
        Map<String,Object> body=JsonUtils.parse(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8),Map.class);
        assertThat(((Number)body.get("code")).intValue()).isZero();
        return (Map<String,Object>)body.get("data");
    }
    MvcResult postJson(String path,String token,Object body) throws Exception {
        return mvc.perform(post(path).header("Authorization",token==null?"":"Bearer "+token)
                .contentType("application/json").content(body==null?"":JsonUtils.toJson(body))).andExpect(status().isOk()).andReturn();
    }
    @ParameterizedTest @ValueSource(strings={"TEXT","AUDIO"})
    void oncePerTurnUsesDisplayedStemLatestFollowupAndTranscript(String mode) throws Exception {
        evaluations.clear(); nexts.clear(); clearInvocations(search);
        String username="p2"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        postJson("/api/auth/register",null,Map.of("username",username,"password","123456"));
        String token=(String)data(postJson("/api/auth/login",null,Map.of("username",username,"password","123456"))).get("token");
        long id=((Number)data(postJson("/api/interviews",token,Map.of("positionId",1,"mode",mode,"difficulty",3,
                "rounds",5,"durationMinutes",15))).get("id")).longValue();
        postJson("/api/interviews/"+id+"/start",token,null);
        var main=messages.selectList(Wrappers.<InterviewMessage>lambdaQuery().eq(InterviewMessage::getSessionId,id)
                .eq(InterviewMessage::getRoundNo,0).eq(InterviewMessage::getSpeaker,"AI")).get(0);
        // 模拟个性化后实际展示的题干；未来预写题目用独立标记，必须不进入检索输入。
        String displayed="结合订单项目说明 Redis 缓存重建与互斥锁";
        main.setContentText(displayed); messages.updateById(main);
        messages.update(null,Wrappers.<InterviewMessage>lambdaUpdate().eq(InterviewMessage::getSessionId,id)
                .gt(InterviewMessage::getRoundNo,0).set(InterviewMessage::getContentText,"未来题目不得读取"));
        try {
            for (int turn=0;turn<2;turn++) {
                String answer=turn==0?"不会":"ASR转写：通过续租延长 Redis 互斥锁";
                if (mode.equals("TEXT")) data(postJson("/api/interviews/"+id+"/messages/text",token,Map.of("roundNo",0,"content",answer)));
                else data(mvc.perform(multipart("/api/interviews/"+id+"/messages/audio")
                        .file(new MockMultipartFile("file","answer.webm","audio/webm",new byte[]{1,2,3}))
                        .header("Authorization","Bearer "+token).param("roundNo","0").param("asrText",answer)
                        .param("durationMs","6000")).andExpect(status().isOk()).andReturn());
                int expected=turn+1;
                await().atMost(Duration.ofSeconds(10)).until(() -> nexts.size()==expected);
                await().atMost(Duration.ofSeconds(10)).until(() -> messages.selectCount(Wrappers.<InterviewMessage>lambdaQuery()
                        .eq(InterviewMessage::getSessionId,id).eq(InterviewMessage::getRoundNo,0).eq(InterviewMessage::getSpeaker,"AI"))==expected+1);
                var captor=ArgumentCaptor.forClass(KnowledgeSearchRequest.class);
                verify(search,times(expected)).retrieve(captor.capture());
                var req=captor.getAllValues().get(turn);
                assertThat(req.questionText()).isEqualTo(displayed);
                assertThat(req.answerText()).isEqualTo(answer);
                assertThat(req.currentFollowup()).isEqualTo(turn==0?null:"本轮最新追问：锁如何续租？");
                assertThat(req.toString()).doesNotContain("未来题目不得读取");
                assertThat(evaluations.get(turn).getKnowledgeChunks()).isSameAs(nexts.get(turn).getKnowledgeChunks()).isNotEmpty();
                assertThat(nexts.get(turn).getQuestionContent()).isEqualTo(displayed);
                var user=messages.selectList(Wrappers.<InterviewMessage>lambdaQuery().eq(InterviewMessage::getSessionId,id)
                        .eq(InterviewMessage::getSpeaker,"USER").orderByDesc(InterviewMessage::getId)).get(0);
                assertThat(user.getKeywords()).isNotNull();
                if(mode.equals("AUDIO")) assertThat(user.getAsrText()).isEqualTo(answer);
            }
        } finally { postJson("/api/interviews/"+id+"/abort",token,null); }
    }
}
