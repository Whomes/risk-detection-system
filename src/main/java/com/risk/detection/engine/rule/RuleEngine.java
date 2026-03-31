package com.risk.detection.engine.rule;

import com.alibaba.druid.util.StringUtils;
import com.risk.detection.dao.RiskRuleDao;
import com.risk.detection.engine.RiskContext;
import com.risk.detection.engine.RiskResult;
import com.risk.detection.entity.RiskRule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 规则引擎 - 支持热加载的自定义规则执行器
 * 
 * 核心功能：
 * 1. 从数据库加载规则，支持热更新
 * 2. 执行QLExpress规则表达式
 * 3. 累计风险分数，触发阈值则拦截
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RuleEngine {

    private final RiskRuleDao riskRuleDao;
    private final RedisTemplate<String, Object> redisTemplate;

    /** 本地缓存：规则列表（避免频繁查库） */
    private volatile List<RiskRule> cachedRules = new ArrayList<>();

    /** 最后刷新时间 */
    private volatile long lastRefreshTime = 0;

    /** 缓存过期时间：5分钟 */
    private static final long CACHE_EXPIRE_MS = 5 * 60 * 1000;

    /** 规则引擎配置参数名 */
    private static final String PARAM_OBJECT_NAME = "param";

    /**
     * 启动时加载规则
     */
    @PostConstruct
    public void init() {
        refreshRules();
        log.info("规则引擎初始化完成，已加载 {} 条规则", cachedRules.size());
    }

    /**
     * 每5分钟自动刷新规则（支持热加载）
     */
    @Scheduled(fixedRate = 300000)
    public void scheduledRefresh() {
        refreshRules();
    }

    /**
     * 手动刷新规则
     */
    public void refreshRules() {
        try {
            List<RiskRule> rules = riskRuleDao.lambdaQuery()
                    .eq(RiskRule::getStatus, 1)
                    .orderByAsc(RiskRule::getPriority)
                    .list();

            // 按优先级排序
            rules.sort(Comparator.comparingInt(RiskRule::getPriority));

            this.cachedRules = rules;
            this.lastRefreshTime = System.currentTimeMillis();

            // 同步到Redis缓存
            cacheRulesToRedis(rules);

            log.info("规则已刷新，共 {} 条生效规则", rules.size());

        } catch (Exception e) {
            log.error("刷新规则失败，使用缓存规则", e);
        }
    }

    /**
     * 执行风控规则检查
     */
    public void execute(RiskContext context) {
        // 如果用户在白名单，直接通过
        if (Boolean.TRUE.equals(checkWhiteList(context.getUserId()))) {
            log.debug("用户 {} 在白名单，跳过规则检查", context.getUserId());
            context.setPass(true);
            context.setRiskLevel("LOW");
            return;
        }

        // 如果用户在黑名单，直接拦截
        if (Boolean.TRUE.equals(checkBlackList(context.getUserId()))) {
            context.setPass(false);
            context.setTotalScore(context.getTotalScore() + 40);
            context.addHitRule("USER_BLACKLIST", 40);
            context.setRejectReason("用户在黑名单中");
            context.setRiskLevel("HIGH");
            context.setRiskType("BLACKLIST");
            return;
        }

        // 加载规则
        List<RiskRule> rules = getCachedRules();
        if (rules.isEmpty()) {
            log.warn("没有加载到风控规则，跳过规则检查");
            context.setPass(true);
            return;
        }

        // 构建规则引擎参数上下文
        Map<String, Object> paramMap = buildParamMap(context);

        // 执行规则
        List<String> hitRuleNames = new ArrayList<>();
        int totalScore = 0;

        for (RiskRule rule : rules) {
            try {
                boolean hit = executeRule(rule.getRuleExpression(), paramMap);

                if (hit) {
                    int score = rule.getRiskScore() != null ? rule.getRiskScore() : 0;
                    totalScore += score;
                    hitRuleNames.add(rule.getRuleName());
                    context.addHitRule(rule.getRuleCode(), score);

                    log.debug("规则命中: {} (code={}, score={})",
                            rule.getRuleName(), rule.getRuleCode(), score);
                }

            } catch (Exception e) {
                log.error("规则执行异常: code={}, expr={}",
                        rule.getRuleCode(), rule.getRuleExpression(), e);
            }
        }

        // 设置最终分数和风险等级
        context.setTotalScore(context.getTotalScore() + totalScore);
        context.setRiskLevel(calculateRiskLevel(context.getTotalScore()));

        // 判断是否拦截
        if (context.getTotalScore() >= 60) {
            context.setPass(false);
            context.setRejectReason("风险分数超过阈值，触发拦截");
            context.setRiskType(determineRiskType(hitRuleNames));
        } else {
            context.setPass(true);
        }

        log.info("规则执行完成: userId={}, score={}, level={}, hitRules={}, pass={}",
                context.getUserId(), context.getTotalScore(), context.getRiskLevel(),
                String.join(",", hitRuleNames), context.getPass());
    }

    /**
     * 执行单条规则表达式
     * 使用简单表达式引擎，支持基本比较运算和逻辑运算
     */
    private boolean executeRule(String expression, Map<String, Object> paramMap) {
        if (StringUtils.isEmpty(expression)) {
            return false;
        }

        try {
            // 预处理：将参数名替换为实际值
            String processedExpr = preprocessExpression(expression, paramMap);

            // 使用简单表达式求值
            return evaluateExpression(processedExpr);

        } catch (Exception e) {
            log.error("规则表达式执行失败: expr={}", expression, e);
            return false;
        }
    }

    /**
     * 预处理表达式：将变量替换为实际值
     * 例如: "param.requestCount > 60" -> "15 > 60"
     */
    private String preprocessExpression(String expression, Map<String, Object> paramMap) {
        String result = expression;

        for (Map.Entry<String, Object> entry : paramMap.entrySet()) {
            String varName = PARAM_OBJECT_NAME + "." + entry.getKey();
            Object value = entry.getValue();

            if (value != null) {
                String valueStr;
                if (value instanceof String) {
                    valueStr = "\"" + value + "\"";
                } else if (value instanceof Boolean) {
                    valueStr = value.toString();
                } else {
                    valueStr = String.valueOf(value);
                }
                result = result.replace(varName, valueStr);
            } else {
                result = result.replace(varName, "null");
            }
        }

        return result;
    }

    /**
     * 简单表达式求值器
     * 支持: >, <, >=, <=, ==, !=, &&, ||, !
     */
    private boolean evaluateExpression(String expr) {
        if (expr == null || expr.trim().isEmpty()) {
            return false;
        }

        expr = expr.trim();

        // 处理逻辑运算符
        if (expr.contains("&&")) {
            String[] parts = expr.split("&&");
            for (String part : parts) {
                if (!evaluateExpression(part.trim())) {
                    return false;
                }
            }
            return true;
        }

        if (expr.contains("||")) {
            String[] parts = expr.split("\\|\\|");
            for (String part : parts) {
                if (evaluateExpression(part.trim())) {
                    return true;
                }
            }
            return false;
        }

        // 处理比较运算符
        for (String op : Arrays.asList(">=", "<=", "==", "!=", ">", "<")) {
            if (expr.contains(op)) {
                String[] sides = expr.split(op);
                if (sides.length == 2) {
                    return compare(sides[0].trim(), op, sides[1].trim());
                }
            }
        }

        // 处理布尔字面量
        if (expr.equals("true")) return true;
        if (expr.equals("false")) return false;

        return false;
    }

    /**
     * 执行比较操作
     */
    private boolean compare(String left, String op, String right) {
        try {
            // 尝试数值比较
            if (isNumeric(left) && isNumeric(right)) {
                double l = Double.parseDouble(left);
                double r = Double.parseDouble(right);
                return switch (op) {
                    case ">" -> l > r;
                    case "<" -> l < r;
                    case ">=" -> l >= r;
                    case "<=" -> l <= r;
                    case "==" -> l == r;
                    case "!=" -> l != r;
                    default -> false;
                };
            }

            // 布尔比较
            boolean lBool = parseBoolean(left);
            boolean rBool = parseBoolean(right);
            return switch (op) {
                case "==" -> lBool == rBool;
                case "!=" -> lBool != rBool;
                default -> false;
            };

        } catch (NumberFormatException e) {
            // 字符串比较
            return switch (op) {
                case "==" -> left.equals(right);
                case "!=" -> !left.equals(right);
                default -> false;
            };
        }
    }

    private boolean isNumeric(String s) {
        if (s == null || s.isEmpty()) return false;
        try {
            Double.parseDouble(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean parseBoolean(String s) {
        return "true".equalsIgnoreCase(s) || "1".equals(s);
    }

    /**
     * 构建规则引擎参数上下文
     */
    private Map<String, Object> buildParamMap(RiskContext context) {
        Map<String, Object> map = new HashMap<>();

        // 基础字段
        map.put("userId", context.getUserId());
        map.put("orderId", context.getOrderId());
        map.put("ip", context.getIp());
        map.put("deviceId", context.getDeviceId());
        map.put("amount", context.getAmount());

        // 统计指标（来自Redis）
        map.put("requestCount", context.getRequestCount() != null ? context.getRequestCount() : 0);
        map.put("orderCount", context.getOrderCount() != null ? context.getOrderCount() : 0);
        map.put("cancelCount", context.getCancelCount() != null ? context.getCancelCount() : 0);
        map.put("orderSameGoods", context.getOrderSameGoods() != null ? context.getOrderSameGoods() : false);
        map.put("ipBlacklist", context.getIpBlacklist() != null ? context.getIpBlacklist() : false);
        map.put("ipSegmentCount", context.getIpSegmentCount() != null ? context.getIpSegmentCount() : 0);
        map.put("deviceCount", context.getDeviceCount() != null ? context.getDeviceCount() : 0);
        map.put("registerCount", context.getRegisterCount() != null ? context.getRegisterCount() : 0);
        map.put("userBlacklist", context.getUserBlacklist() != null ? context.getUserBlacklist() : false);
        map.put("deviceBlacklist", context.getDeviceBlacklist() != null ? context.getDeviceBlacklist() : false);
        map.put("userAge", context.getUserAge() != null ? context.getUserAge() : 0);
        map.put("avgAmount", context.getAvgAmount() != null ? context.getAvgAmount() : 0.0);

        return map;
    }

    /**
     * 计算风险等级
     */
    private String calculateRiskLevel(int score) {
        if (score <= 30) return "LOW";
        if (score <= 60) return "MEDIUM";
        return "HIGH";
    }

    /**
     * 判断主要风险类型
     */
    private String determineRiskType(List<String> hitRuleNames) {
        // 根据命中的规则判断主要风险类型
        for (String name : hitRuleNames) {
            if (name.contains("黑名单")) return "BLACKLIST";
        }
        for (String name : hitRuleNames) {
            if (name.contains("高频")) return "HIGH_FREQ";
        }
        for (String name : hitRuleNames) {
            if (name.contains("刷单")) return "BRUSH_ORDER";
        }
        return hitRuleNames.isEmpty() ? "UNKNOWN" : "CUSTOM";
    }

    /**
     * 获取缓存的规则列表
     */
    public List<RiskRule> getCachedRules() {
        // 如果缓存过期，强制刷新
        if (System.currentTimeMillis() - lastRefreshTime > CACHE_EXPIRE_MS) {
            refreshRules();
        }
        return new ArrayList<>(cachedRules);
    }

    /**
     * 检查用户是否在白名单
     */
    private Boolean checkWhiteList(String userId) {
        if (userId == null) return false;
        try {
            Object result = redisTemplate.opsForValue().get("whitelist:user:" + userId);
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 检查用户是否在黑名单
     */
    private Boolean checkBlackList(String userId) {
        if (userId == null) return false;
        try {
            Object result = redisTemplate.opsForValue().get("blacklist:user:" + userId);
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 缓存规则到Redis
     */
    private void cacheRulesToRedis(List<RiskRule> rules) {
        try {
            Map<String, String> ruleMap = rules.stream()
                    .collect(Collectors.toMap(
                            RiskRule::getRuleCode,
                            r -> r.getRuleCode() + ":" + r.getRiskScore(),
                            (a, b) -> a
                    ));
            redisTemplate.opsForHash().putAll("risk:rules:cache", ruleMap);
            redisTemplate.expire("risk:rules:cache", CACHE_EXPIRE_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            log.error("缓存规则到Redis失败", e);
        }
    }
}
