package com.example.interview.knowledge.cli;

import com.example.interview.knowledge.config.RagSqlDeadline;
import com.example.interview.knowledge.service.*;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;

@Configuration
@ConditionalOnProperty(name = "rag.evaluation.enabled", havingValue = "true")
@Import({RagIndexCliConfig.class, RagSqlDeadline.class, KeywordExtractor.class, KnowledgeSearchService.class,
        KnowledgeQueryBuilder.class, FulltextKnowledgeRetriever.class, KnowledgeContextFormatter.class})
@MapperScan("com.example.interview.position.mapper")
class RagEvaluationConfig { }
