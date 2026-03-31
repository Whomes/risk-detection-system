package com.risk.detection.service;

import com.risk.detection.engine.RiskContext;
import com.risk.detection.engine.RiskResult;
import com.risk.detection.engine.ratelimit.SlidingWindowRateLimiter;
import com.risk.detection.engine.rule.RuleEngine;
import com.risk.detection.engine.alarm.AlarmService;
import com.risk.detection.kafka.RiskRecordProducer;
import com.risk.detection.entity.RiskRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 风控核心服务 - 整合限流、规则引擎、告警全链路
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskCheckService {

    private final SlidingWindowRateLimiter rateLimiter;
    private final RuleEngine ruleEngine;
    private final AlarmService alarmService;
    private final RiskRecordProducer riskRecordProducer;

    @Value("${risk.ratelimit.user-request.window-seconds:60}")
    private int requestWindow;

    @Value("${risk.ratelimit.user-request.max-count:60}")
    private int requestMaxCount;

    @Value("${risk.ratelimit.user-order.window-seconds:60}")
    private int orderWindow;

    @Value("${risk.ratelimit.user-order.max-count:10}")
    private int orderMaxCount;

    /**
     * 订单风控校验 - 主入口
     */
    public RiskResult checkOrder(String userId, String orderId, Double amount,
                                  String ip, String deviceId) {
        long startTime = System.currentTimeMillis();

        // 1. 构建风控上下文
        RiskContext context = buildContext(userId, orderId, amount, ip, deviceId);

        // 2. 前置限流检查
        if (!preCheck(context)) {
            // 限流拦截
            context.setPass(false);
            context.setTotalScore(context.getTotalScore() + 20);
            context.setRejectReason("请求过于频繁，触发限流");
            context.setRiskLevel("HIGH");
            context.setRiskType("HIGH_FREQ");
            return RiskResult.block(context, "请求过于频繁，请稍后再试");
        }

        // 3. 规则引擎执行
        ruleEngine.execute(context);

        // 4. 构建结果
        RiskResult result;
        if (context.getPass()) {
            result = RiskResult.pass(context);
        } else {
            result = RiskResult.block(context, context.getRejectReason());
        }

        // 5. 发送Kafka异步记录
        saveRiskRecord(result);

        // 6. 触发告警（异步）
        if (!context.getPass() && context.getTotalScore() >= 60) {
            alarmService.alarm(context);
        }

        long cost = System.currentTimeMillis() - startTime;
        log.info("风控校验完成: userId={}, orderId={}, pass={}, score={}, cost={}ms",
                userId, orderId, result.getPass(), result.getScore(), cost);

        return result;
    }

    /**
     * 前置限流检查（Redis + Lua滑动窗口）
     */
    private boolean preCheck(RiskContext context) {
        // 用户维度请求限流
        boolean requestAllowed = rateLimiter.checkUserRequestLimit(
                context.getUserId(), requestWindow, requestMaxCount);
        if (!requestAllowed) {
            log.warn("触发请求限流: userId={}", context.getUserId());
            return false;
        }

        // 如果有订单ID，执行订单限流
        if (context.getOrderId() != null) {
            boolean orderAllowed = rateLimiter.checkUserOrderLimit(
                    context.getUserId(), orderWindow, orderMaxCount);
            if (!orderAllowed) {
                log.warn("触发订单限流: userId={}", context.getUserId());
                return false;
            }
        }

        // IP维度限流
        if (context.getIp() != null) {
            boolean ipAllowed = rateLimiter.checkIpLimit(context.getIp(), 60, 100);
            if (!ipAllowed) {
                log.warn("触发IP限流: ip={}", context.getIp());
                return false;
            }
        }

        // 设备维度限流
        if (context.getDeviceId() != null) {
            boolean deviceAllowed = rateLimiter.checkDeviceLimit(context.getDeviceId(), 60, 50);
            if (!deviceAllowed) {
                log.warn("触发设备限流: deviceId={}", context.getDeviceId());
                return false;
            }
        }

        return true;
    }

    /**
     * 构建风控上下文
     */
    private RiskContext buildContext(String userId, String orderId, Double amount,
                                      String ip, String deviceId) {
        RiskContext context = new RiskContext();
        context.setUserId(userId);
        context.setOrderId(orderId);
        context.setAmount(amount);
        context.setIp(ip);
        context.setDeviceId(deviceId);
        context.setRequestId(java.util.UUID.randomUUID().toString());

        // 填充统计指标（可从Redis实时查询）
        fillStatistics(context);

        return context;
    }

    /**
     * 填充统计指标（从Redis获取实时数据）
     */
    private void fillStatistics(RiskContext context) {
        try {
            // 获取用户1分钟内请求数
            int requestCount = (int) rateLimiter.getCurrentCount(
                    "risk:req:", context.getUserId(), requestWindow * 1000L);
            context.setRequestCount(requestCount);

            // 获取用户1分钟内下单数
            int orderCount = (int) rateLimiter.getCurrentCount(
                    "risk:order:", context.getUserId(), orderWindow * 1000L);
            context.setOrderCount(orderCount);

            // 获取用户1小时内取消订单数（需要额外实现，这里简化处理）
            context.setCancelCount(0);
            context.setOrderSameGoods(false);

            // IP相关
            context.setIpBlacklist(false);
            context.setIpSegmentCount(0);

            // 设备相关
            context.setDeviceCount(0);

            // 注册相关
            context.setRegisterCount(0);

            // 黑名单检查（可从Redis获取）
            context.setUserBlacklist(false);
            context.setDeviceBlacklist(false);

            // 用户信息
            context.setUserAge(0);
            context.setAvgAmount(0.0);

        } catch (Exception e) {
            log.error("填充统计数据异常: userId={}", context.getUserId(), e);
        }
    }

    /**
     * 发送风险记录到Kafka异步落库
     */
    private void saveRiskRecord(RiskResult result) {
        try {
            RiskRecord record = new RiskRecord();
            record.setUserId(result.getContext().getUserId());
            record.setOrderId(result.getContext().getOrderId());
            record.setRequestId(result.getContext().getRequestId());
            record.setIp(result.getContext().getIp());
            record.setDeviceId(result.getContext().getDeviceId());
            record.setRiskScore(result.getScore());
            record.setTriggerRules(result.getTriggerRules());
            record.setRiskLevel(result.getLevel());
            record.setRiskType(result.getRiskType());
            record.setOperateResult(result.getPass() ? 0 : 1);
            record.setRejectReason(result.getPass() ? null : result.getMessage());
            record.setExtraData(cn.hutool.json.JSONUtil.toJsonStr(result.getContext().getHitRules()));
            record.setCreateTime(LocalDateTime.now());

            riskRecordProducer.sendRiskRecord(record);
        } catch (Exception e) {
            log.error("发送风险记录失败", e);
        }
    }

    /**
     * 通用风控校验接口
     */
    public RiskResult check(String userId, String businessId, String businessType,
                             String ip, String deviceId, java.util.Map<String, Object> extraData) {
        return checkOrder(userId, businessId,
                extraData.get("amount") != null ? Double.parseDouble(extraData.get("amount").toString()) : 0.0,
                ip, deviceId);
    }
}
