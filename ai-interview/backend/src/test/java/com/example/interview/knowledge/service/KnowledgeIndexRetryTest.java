package com.example.interview.knowledge.service;

import com.example.interview.knowledge.embedding.*;
import com.example.interview.knowledge.vector.*;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.assertj.core.api.Assertions.*;

class KnowledgeIndexRetryTest {
    @Test void retryDelaysAreBoundedAndFifthAttemptIsFinal() {
        var error=new EmbeddingException(EmbeddingError.SERVER_ERROR,"stub");
        assertThat(KnowledgeIndexRetryPolicy.delay(error,1,5)).isEqualTo(5000L);
        assertThat(KnowledgeIndexRetryPolicy.delay(error,2,5)).isEqualTo(30000L);
        assertThat(KnowledgeIndexRetryPolicy.delay(error,3,5)).isEqualTo(120000L);
        assertThat(KnowledgeIndexRetryPolicy.delay(error,4,5)).isEqualTo(600000L);
        assertThat(KnowledgeIndexRetryPolicy.delay(error,5,5)).isNull();
        assertThat(KnowledgeIndexRetryPolicy.delay(error,2,2)).isNull();
    }
    @Test void permanentErrorsDoNotRetry() {
        for(var code: java.util.List.of(EmbeddingError.AUTH,EmbeddingError.DIMENSION_MISMATCH,EmbeddingError.NOT_CONFIGURED,EmbeddingError.INVALID_INPUT))
            assertThat(KnowledgeIndexRetryPolicy.delay(new EmbeddingException(code,"stub"),1,5)).isNull();
        assertThat(KnowledgeIndexRetryPolicy.delay(new VectorStoreException(VectorStoreError.BAD_REQUEST,"stub"),1,5)).isNull();
        assertThat(KnowledgeIndexRetryPolicy.delay(new IndexCommandException("PROFILE_MISMATCH","stub"),1,5)).isNull();
    }
    @Test void retryAfterSecondsAndDatesAreClampedWithoutSleeping() {
        Instant now=Instant.parse("2026-12-01T00:00:00Z");
        assertThat(KnowledgeIndexRetryPolicy.retryAfter("99999999999999",now)).isEqualTo(600000L);
        assertThat(KnowledgeIndexRetryPolicy.retryAfter("Tue, 1 Dec 2026 00:01:30 GMT",now)).isEqualTo(90000L);
        assertThat(KnowledgeIndexRetryPolicy.retryAfter("invalid",now)).isNull();
        var e=new EmbeddingException(EmbeddingError.RATE_LIMITED,"stub").withRetryAfter(90000L);
        assertThat(KnowledgeIndexRetryPolicy.delay(e,1,5)).isEqualTo(90000L);
        assertThat(KnowledgeIndexRetryPolicy.delay(new VectorStoreException(VectorStoreError.RATE_LIMITED,"stub").withRetryAfter(Long.MAX_VALUE),1,5)).isEqualTo(600000L);
    }
}
