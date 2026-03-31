package com.risk.detection.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Kafka 消息生产者 - 异步发送风险日志
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RiskRecordProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    /** 风险日志Topic */
    private static final String TOPIC_RISK_LOG = "risk-log-topic";

    /**
     * 异步发送风险记录到Kafka
     */
    @Async
    public void sendRiskRecord(Object record) {
        try {
            String message = cn.hutool.json.JSONUtil.toJsonStr(record);

            CompletableFuture<SendResult<String, String>> future =
                    kafkaTemplate.send(TOPIC_RISK_LOG, message);

            future.whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Kafka发送失败: topic={}, error={}", TOPIC_RISK_LOG, ex.getMessage());
                } else {
                    log.debug("Kafka发送成功: topic={}, partition={}, offset={}",
                            result.getRecordMetadata().topic(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset());
                }
            });

        } catch (Exception e) {
            log.error("序列化风险记录失败", e);
        }
    }

    /**
     * 发送原始消息
     */
    @Async
    public void sendMessage(String topic, String message) {
        try {
            kafkaTemplate.send(topic, message)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Kafka发送失败: topic={}, error={}", topic, ex.getMessage());
                        }
                    });
        } catch (Exception e) {
            log.error("Kafka发送异常: topic={}", topic, e);
        }
    }
}
