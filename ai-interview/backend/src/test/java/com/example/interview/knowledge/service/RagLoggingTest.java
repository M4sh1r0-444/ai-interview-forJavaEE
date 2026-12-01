package com.example.interview.knowledge.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.embedding.OpenAiCompatibleEmbeddingProvider;
import com.example.interview.knowledge.model.Deadline;
import com.example.interview.knowledge.vector.QdrantVectorStore;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.*;
import reactor.core.publisher.Mono;
import static org.assertj.core.api.Assertions.*;

class RagLoggingTest {
    @Test void remoteErrorBodiesAndSensitiveUrlAreNotLogged() {
        var props=new RagProperties();
        props.getEmbedding().setApiUrl("https://example.invalid/embeddings?secret-query=hidden");
        props.getEmbedding().setApiKey("private-key");
        props.getQdrant().setUrl("https://example.invalid");
        var client=WebClient.builder().exchangeFunction(req -> Mono.just(ClientResponse.create(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("{\"error\":{\"message\":\"candidate-private-answer private-key secret-query\"},"
                        +"\"status\":{\"error\":\"candidate-private-answer private-key secret-query\"}}").build())).build();
        var appender=new ListAppender<ILoggingEvent>(); appender.start();
        Logger emb=(Logger)LoggerFactory.getLogger(OpenAiCompatibleEmbeddingProvider.class);
        Logger vec=(Logger)LoggerFactory.getLogger(QdrantVectorStore.class);
        emb.addAppender(appender); vec.addAppender(appender);
        try {
            assertThatThrownBy(()->new OpenAiCompatibleEmbeddingProvider(props,client,new KnowledgeSegmenter())
                    .embedQuery("candidate-private-answer",Deadline.after(2000))).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(()->new QdrantVectorStore(props,client).resolveAlias("safe_alias",Deadline.after(2000)))
                    .isInstanceOf(RuntimeException.class);
            assertThat(appender.list).hasSize(2);
            assertThat(appender.list).allSatisfy(event -> assertThat(event.getFormattedMessage())
                    .doesNotContain("candidate-private-answer","private-key","secret-query","https://"));
        } finally { emb.detachAppender(appender); vec.detachAppender(appender); appender.stop(); }
    }
}
