package com.example.interview.knowledge.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.time.Clock;

@Configuration
public class KnowledgeIndexWorkerConfig {
    @Bean
    public Clock knowledgeIndexClock() { return Clock.systemUTC(); }

    @Bean("knowledgeIndexExecutor")
    public ThreadPoolTaskExecutor knowledgeIndexExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1); executor.setMaxPoolSize(1); executor.setQueueCapacity(1);
        executor.setThreadNamePrefix("knowledge-index-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(50);
        return executor;
    }
}
