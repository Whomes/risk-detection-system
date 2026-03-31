package com.risk.detection.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Kafka 配置
 */
@Configuration
public class KafkaConfig {

    /**
     * 风险日志 Topic
     */
    @Bean
    public NewTopic riskLogTopic() {
        return TopicBuilder.name("risk-log-topic")
                .partitions(3)
                .replicas(1)
                .build();
    }
}
