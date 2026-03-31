package com.risk.detection.engine;

import lombok.Data;
import java.util.HashMap;
import java.util.Map;

/**
 * 风控上下文 - 贯穿整个风控流程的上下文对象
 * 包含用户请求的所有风控相关数据
 */
@Data
public class RiskContext {

    /** 用户ID */
    private String userId;

    /** 订单ID */
    private String orderId;

    /** 请求ID */
    private String requestId;

    /** IP地址 */
    private String ip;

    /** 设备ID */
    private String deviceId;

    /** 订单金额 */
    private Double amount;

    /** ============ 规则引擎执行时需要的数据 ============ */

    /** 1分钟内请求次数 */
    private Integer requestCount;

    /** 1分钟内下单次数 */
    private Integer orderCount;

    /** 1小时内取消订单次数 */
    private Integer cancelCount;

    /** 是否购买相同商品 */
    private Boolean orderSameGoods;

    /** IP是否在黑名单 */
    private Boolean ipBlacklist;

    /** IP段注册账号数 */
    private Integer ipSegmentCount;

    /** 同一账号登录设备数 */
    private Integer deviceCount;

    /** 1分钟内注册账号数 */
    private Integer registerCount;

    /** 用户是否在黑名单 */
    private Boolean userBlacklist;

    /** 设备是否在黑名单 */
    private Boolean deviceBlacklist;

    /** 用户账号天数 */
    private Integer userAge;

    /** 平均订单金额 */
    private Double avgAmount;

    /** ============ 执行结果 ============ */

    /** 总风险分数 */
    private Integer totalScore = 0;

    /** 触发的规则列表 */
    private final Map<String, Integer> hitRules = new HashMap<>();

    /** 风控结果：通过=true，拦截=false */
    private Boolean pass = true;

    /** 拦截原因 */
    private String rejectReason;

    /** 风险等级 */
    private String riskLevel;

    /** 风险类型 */
    private String riskType;

    /** 将所有param字段转为Map供规则引擎使用 */
    public Map<String, Object> toParamMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("userId", userId);
        map.put("orderId", orderId);
        map.put("ip", ip);
        map.put("deviceId", deviceId);
        map.put("amount", amount);
        map.put("requestCount", requestCount);
        map.put("orderCount", orderCount);
        map.put("cancelCount", cancelCount);
        map.put("orderSameGoods", orderSameGoods);
        map.put("ipBlacklist", ipBlacklist);
        map.put("ipSegmentCount", ipSegmentCount);
        map.put("deviceCount", deviceCount);
        map.put("registerCount", registerCount);
        map.put("userBlacklist", userBlacklist);
        map.put("deviceBlacklist", deviceBlacklist);
        map.put("userAge", userAge);
        map.put("avgAmount", avgAmount);
        return map;
    }

    /** 添加触发的规则 */
    public void addHitRule(String ruleCode, Integer score) {
        this.hitRules.put(ruleCode, score);
        this.totalScore += score;
    }
}
