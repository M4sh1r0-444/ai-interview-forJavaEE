package com.example.interview.knowledge.service;

import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.config.RagClientConfig;
import com.example.interview.knowledge.embedding.*;
import com.example.interview.knowledge.model.*;
import com.example.interview.knowledge.vector.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import reactor.core.publisher.Mono;
import reactor.netty.http.server.HttpServer;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import java.time.Duration;

/** 挂起的真实 HTTP 连接：超时后观察服务端连接关闭，不能只验证 Java 外层返回。 */
class RetrievalCancellationTest extends RetrievalTestSupport {
    @ParameterizedTest @ValueSource(strings={"embedding","qdrant"})
    void hangingRequestIsCancelledAndFulltextStillCompletes(String target) {
        AtomicInteger requests=new AtomicInteger();
        AtomicInteger active=new AtomicInteger();
        var server=HttpServer.create().host("127.0.0.1").port(0)
                .doOnConnection(c -> { active.incrementAndGet(); c.onDispose(() -> active.decrementAndGet()); })
                .handle((req,res) -> { requests.incrementAndGet(); return Mono.never(); }).bindNow();
        try {
            var clients=new RagClientConfig();
            if (target.equals("embedding")) {
                props.getEmbedding().setApiUrl("http://127.0.0.1:"+server.port()+"/embeddings");
                props.getEmbedding().setDimensions(3);
                props.getEmbedding().setTimeoutMs(150);
                var real=new OpenAiCompatibleEmbeddingProvider(props,clients.ragEmbeddingWebClient(),segmenter);
                // manifest 使用真实客户端的 query-v2 profile，避免在网络请求前被不兼容检查截断。
                var build=jobs.selectReadManifest("x",1000);
                build.setEmbeddingFingerprint(real.profile().fingerprint());
                build.setEmbeddingProfileJson(JsonUtils.toJson(real.profile().toSnapshot()));
                service=new KnowledgeSearchService(chunks,jobs,real,vectors,segmenter,new KnowledgeQueryBuilder(segmenter),
                        new FulltextKnowledgeRetriever(chunks,keywords,props),new KnowledgeContextFormatter(props),props);
            } else {
                props.getQdrant().setUrl("http://127.0.0.1:"+server.port());
                props.getQdrant().setTimeoutMs(150);
                var real=new QdrantVectorStore(props,clients.ragQdrantWebClient());
                // 保留真实 query 实现，manifest 使用协议固定值。
                doAnswer(call -> real.query(call.getArgument(0),call.getArgument(1),call.getArgument(2),
                        call.getArgument(3),call.getArgument(4),call.getArgument(5),call.getArgument(6)))
                        .when(vectors).query(anyString(),any(),anyInt(),anyLong(),anyString(),any(),any());
            }
            // 先热身 Reactor 资源；每次测量只计算完整 retrieve 的预算。
            for(int i=0;i<3;i++) {
                var result=service.retrieve(request);
                assertThat(result.retrievalType()).isEqualTo(RetrievalType.FULLTEXT);
                assertThat(result.fallbackReason()).isEqualTo(target.equals("embedding")?
                        FallbackReason.EMBEDDING_TIMEOUT:FallbackReason.QDRANT_TIMEOUT);
                assertThat(result.elapsedMs()).isLessThan(2800);
                await().atMost(Duration.ofSeconds(2)).until(() -> active.get()==0);
                System.out.println("P2 cancellation target="+target+" elapsedMs="+result.elapsedMs()+" activeConnections="+active.get());
            }
            assertThat(requests.get()).isBetween(2,3); // 首次连接建立也可能耗尽 150ms，无重试。
        } finally { server.disposeNow(); }
    }
}
