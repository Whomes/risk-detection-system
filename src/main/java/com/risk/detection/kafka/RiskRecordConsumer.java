package com.risk.detection.kafka;

import cn.hutool.json.JSONUtil;
import com.risk.detection.entity.RiskRecord;
import com.risk.detection.service.RiskRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Kafka 消息消费者 - 异步处理风险记录落库
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RiskRecordConsumer {

    private final RiskRecordService riskRecordService;

    /**
     * 消费风险日志，异步落库
     */
    @KafkaListener(topics = "risk-log-topic", groupId = "risk-detection-group")
    public void consume(String message) {
        try {
            RiskRecord record = JSONUtil.toBean(message, RiskRecord.class);
            riskRecordService.saveAsync(record);
            log.debug("风险记录落库成功: userId={}, score={}", record.getUserId(), record.getRiskScore());
        } catch (Exception e) {
            log.error("消费风险记录失败: message={}", message, e);
        }
    }
}
