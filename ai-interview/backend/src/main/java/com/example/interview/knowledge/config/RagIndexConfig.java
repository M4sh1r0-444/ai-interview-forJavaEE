package com.example.interview.knowledge.config;

import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.embedding.EmbeddingProvider;
import com.example.interview.knowledge.mapper.KnowledgeChunkMapper;
import com.example.interview.knowledge.mapper.KnowledgeIndexJobMapper;
import com.example.interview.knowledge.mapper.KnowledgeIndexTaskMapper;
import com.example.interview.knowledge.service.KnowledgeIndexService;
import com.example.interview.knowledge.service.KnowledgeSegmenter;
import com.example.interview.knowledge.vector.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;

/**
 * 批量索引服务装配：应用与 CLI 共用（CLI 通过 {@code RagIndexCliConfig} 导入）。
 * 阶段一只被 CLI 调用；阶段三 worker 注入同一 Bean 处理增量任务。
 */
@Configuration
public class RagIndexConfig {

    @Bean
    public KnowledgeIndexService knowledgeIndexService(KnowledgeChunkMapper chunkMapper,
                                                       KnowledgeIndexJobMapper jobMapper,
                                                       KnowledgeIndexTaskMapper taskMapper,
                                                       KnowledgeSegmenter segmenter,
                                                       EmbeddingProvider embeddingProvider,
                                                       VectorStore vectorStore,
                                                       RagProperties properties,
                                                       TransactionTemplate transactionTemplate,
                                                       DataSource dataSource) {
        return new KnowledgeIndexService(chunkMapper, jobMapper, taskMapper, segmenter,
                embeddingProvider, vectorStore, properties, transactionTemplate, dataSource);
    }
}
