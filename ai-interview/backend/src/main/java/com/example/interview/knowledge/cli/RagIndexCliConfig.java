package com.example.interview.knowledge.cli;

import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import com.example.interview.common.config.RagProperties;
import com.example.interview.knowledge.config.RagClientConfig;
import com.example.interview.knowledge.config.RagIndexConfig;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 独立索引命令的 Spring 上下文（公共契约 P1-06）：仅装配数据源、Flyway、Mapper、
 * RAG 配置与索引服务。不启用 Web、Security、Redis、WebSocket、面试恢复或业务调度。
 *
 * <p>本类位于主应用的组件扫描范围内，因此用 {@code rag.cli.enabled=true} 门控：
 * 正常应用启动时条件不成立、不注册任何 Bean；只有 {@link RagIndexCli} 以本类为配置源启动时生效。</p>
 */
@Configuration
@ConditionalOnProperty(prefix = "rag.cli", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(RagProperties.class)
@ImportAutoConfiguration({
        PropertyPlaceholderAutoConfiguration.class,
        DataSourceAutoConfiguration.class,
        DataSourceTransactionManagerAutoConfiguration.class,
        JdbcTemplateAutoConfiguration.class,
        TransactionAutoConfiguration.class,
        FlywayAutoConfiguration.class,
        MybatisPlusAutoConfiguration.class})
@Import({RagClientConfig.class, RagIndexConfig.class,
        com.example.interview.aiconfig.service.EmbeddingConfigService.class,
        com.example.interview.common.util.SecretCipher.class})
@MapperScan({"com.example.interview.knowledge.mapper", "com.example.interview.aiconfig.mapper"})
class RagIndexCliConfig {
}
