package com.risk.detection.engine.alarm;

import com.risk.detection.engine.RiskContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * 风控告警服务 - 支持企业微信机器人 + 邮件双通道
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlarmService {

    private final JavaMailSender mailSender;

    @Value("${risk.alarm.enabled:true}")
    private boolean alarmEnabled;

    @Value("${risk.alarm.webhook-url:}")
    private String webhookUrl;

    @Value("${risk.alarm.email-to:}")
    private String[] emailTos;

    /** 告警阈值：分数超过此值才告警 */
    private static final int ALARM_THRESHOLD = 60;

    /** 告警限流：同一用户5分钟内不重复告警 */
    private static final long ALARM_COOL_DOWN_MS = 5 * 60 * 1000;

    private final Map<String, Long> alarmHistory = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 触发告警（异步执行）
     */
    @Async
    public void alarm(RiskContext context) {
        if (!alarmEnabled) {
            return;
        }

        // 告警限流
        String alarmKey = context.getUserId() + ":" + context.getRiskType();
        long now = System.currentTimeMillis();
        Long lastAlarm = alarmHistory.get(alarmKey);

        if (lastAlarm != null && (now - lastAlarm) < ALARM_COOL_DOWN_MS) {
            log.debug("告警冷却中，跳过: userId={}", context.getUserId());
            return;
        }

        alarmHistory.put(alarmKey, now);

        // 分数超过阈值才告警
        if (context.getTotalScore() < ALARM_THRESHOLD) {
            return;
        }

        // 企业微信告警
        if (webhookUrl != null && !webhookUrl.isEmpty()) {
            sendWeChatAlarm(context);
        }

        // 邮件告警
        if (emailTos != null && emailTos.length > 0) {
            sendEmailAlarm(context);
        }
    }

    /**
     * 发送企业微信机器人告警
     */
    private void sendWeChatAlarm(RiskContext context) {
        try {
            RestTemplate restTemplate = new RestTemplate();

            Map<String, Object> payload = new HashMap<>();
            payload.put("msgtype", "markdown");

            Map<String, Object> content = new HashMap<>();
            content.put("content", buildWeChatMessage(context));
            payload.put("markdown", content);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);
            restTemplate.postForEntity(webhookUrl, request, String.class);

            log.info("企业微信告警发送成功: userId={}", context.getUserId());

        } catch (Exception e) {
            log.error("企业微信告警发送失败: userId={}", context.getUserId(), e);
        }
    }

    /**
     * 构建企业微信消息内容
     */
    private String buildWeChatMessage(RiskContext context) {
        StringBuilder sb = new StringBuilder();
        sb.append("🚨 **交易风控告警**\n\n");
        sb.append("**风险等级**: ").append(getLevelEmoji(context.getRiskLevel()))
                .append(" ").append(context.getRiskLevel()).append("\n");
        sb.append("**风险分数**: ").append(context.getTotalScore()).append(" 分\n");
        sb.append("**用户ID**: ").append(context.getUserId()).append("\n");

        if (context.getOrderId() != null) {
            sb.append("**订单ID**: ").append(context.getOrderId()).append("\n");
        }
        if (context.getIp() != null) {
            sb.append("**IP地址**: ").append(context.getIp()).append("\n");
        }
        if (context.getDeviceId() != null) {
            sb.append("**设备ID**: ").append(context.getDeviceId()).append("\n");
        }

        sb.append("**风险类型**: ").append(context.getRiskType()).append("\n");
        sb.append("**触发规则**: ").append(String.join(", ", context.getHitRules().keySet())).append("\n");
        sb.append("**处理结果**: ").append(context.getPass() ? "✅ 放行" : "❌ 拦截").append("\n");
        sb.append("**处置建议**: ").append(getSuggestion(context)).append("\n");
        sb.append("\n> 时间: ").append(java.time.LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        return sb.toString();
    }

    /**
     * 发送邮件告警
     */
    private void sendEmailAlarm(RiskContext context) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(emailTos[0]);
            message.setTo(emailTos);
            message.setSubject(buildEmailSubject(context));
            message.setText(buildEmailBody(context));

            mailSender.send(message);
            log.info("邮件告警发送成功: userId={}", context.getUserId());

        } catch (Exception e) {
            log.error("邮件告警发送失败: userId={}", context.getUserId(), e);
        }
    }

    private String buildEmailSubject(RiskContext context) {
        return String.format("【风控告警】%s - 用户 %s 风险分数 %d",
                context.getRiskLevel(), context.getUserId(), context.getTotalScore());
    }

    private String buildEmailBody(RiskContext context) {
        StringBuilder sb = new StringBuilder();
        sb.append("交易风控告警\n\n");
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
        sb.append("风险等级: ").append(getLevelEmoji(context.getRiskLevel()))
                .append(" ").append(context.getRiskLevel()).append("\n");
        sb.append("风险分数: ").append(context.getTotalScore()).append(" 分\n");
        sb.append("用户ID: ").append(context.getUserId()).append("\n");
        if (context.getOrderId() != null) {
            sb.append("订单ID: ").append(context.getOrderId()).append("\n");
        }
        if (context.getIp() != null) {
            sb.append("IP地址: ").append(context.getIp()).append("\n");
        }
        sb.append("风险类型: ").append(context.getRiskType()).append("\n");
        sb.append("触发规则: ").append(String.join(", ", context.getHitRules().keySet())).append("\n");
        sb.append("处理结果: ").append(context.getPass() ? "放行" : "拦截").append("\n");
        sb.append("处置建议: ").append(getSuggestion(context)).append("\n\n");
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━\n");
        sb.append("发送时间: ").append(java.time.LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        return sb.toString();
    }

    private String getLevelEmoji(String level) {
        return switch (level) {
            case "HIGH" -> "🔴";
            case "MEDIUM" -> "🟡";
            case "LOW" -> "🟢";
            default -> "⚪";
        };
    }

    private String getSuggestion(RiskContext context) {
        return switch (context.getRiskLevel()) {
            case "HIGH" -> "建议立即封禁账号，排查订单，联系用户核实";
            case "MEDIUM" -> "建议加入监控名单，人工复核大额订单";
            case "LOW" -> "持续观察，必要时升级处置";
            default -> "按常规流程处理";
        };
    }
}
