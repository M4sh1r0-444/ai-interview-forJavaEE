package com.example.interview.knowledge.config;

import com.example.interview.common.config.RagProperties;
import com.example.interview.aiconfig.service.EmbeddingConfigService;
import com.example.interview.knowledge.embedding.ConfiguredEmbeddingProvider;
import com.example.interview.knowledge.embedding.OpenAiCompatibleEmbeddingProvider;
import com.example.interview.knowledge.embedding.EmbeddingProvider;
import com.example.interview.knowledge.service.KnowledgeSegmenter;
import com.example.interview.knowledge.vector.QdrantVectorStore;
import com.example.interview.knowledge.vector.VectorStore;
import io.netty.channel.ChannelOption;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;

/**
 * 向量 RAG 的独立 WebClient 与适配器装配（公共契约 P1-01 / §6）。与聊天的
 * {@code aiWebClient} 完全分离：不共用超时，也不共用线程池。
 *
 * <p>连接器只设置连接超时，不设置连接级响应超时——在线（查询，短）与后台（批量，长）
 * 共用同一个 WebClient，由每次调用按「自身默认超时」与「剩余预算」的较小值施加 Reactor
 * 截止时间（{@code Mono.timeout}）：超时即取消订阅并关闭连接，不遗留后台请求。
 * 日志过滤器只记方法与路径，Authorization / api-key 头与请求正文不落日志。</p>
 *
 * <p>本配置在 {@code fulltext} 模式下同样生效，但只创建对象、不发起任何网络请求，
 * 因此缺少向量端点或 Key 时应用仍可启动。</p>
 */
@Configuration
public class RagClientConfig {

    private static final Duration EMBEDDING_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration QDRANT_CONNECT_TIMEOUT = Duration.ofSeconds(2);

    @Bean("ragEmbeddingWebClient")
    public WebClient ragEmbeddingWebClient() {
        return build(EMBEDDING_CONNECT_TIMEOUT, "rag.embedding.webclient");
    }

    @Bean("ragQdrantWebClient")
    public WebClient ragQdrantWebClient() {
        return build(QDRANT_CONNECT_TIMEOUT, "rag.qdrant.webclient");
    }

    @Bean
    public KnowledgeSegmenter knowledgeSegmenter() {
        return new KnowledgeSegmenter();
    }

    @Bean
    public EmbeddingProvider embeddingProvider(RagProperties properties,
            @Qualifier("ragEmbeddingWebClient") WebClient webClient, KnowledgeSegmenter segmenter,
            ObjectProvider<EmbeddingConfigService> configuration) {
        EmbeddingConfigService savedConfiguration = configuration.getIfAvailable();
        return savedConfiguration == null
                ? new OpenAiCompatibleEmbeddingProvider(properties, webClient, segmenter)
                : new ConfiguredEmbeddingProvider(savedConfiguration);
    }

    @Bean
    public VectorStore vectorStore(RagProperties properties,
                                   @Qualifier("ragQdrantWebClient") WebClient webClient) {
        return new QdrantVectorStore(properties, webClient);
    }

    private static WebClient build(Duration connectTimeout, String loggerName) {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, (int) connectTimeout.toMillis());
        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .filter((request, next) -> {
                    org.slf4j.LoggerFactory.getLogger(loggerName)
                            .debug("RAG 请求 {} {}", request.method(), request.url().getPath());
                    return next.exchange(request);
                })
                .build();
    }
}
