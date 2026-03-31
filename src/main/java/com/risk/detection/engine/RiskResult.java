package com.risk.detection.engine;

import lombok.Data;

/**
 * 风控执行结果
 */
@Data
public class RiskResult {

    /** 是否通过：true=放行，false=拦截 */
    private Boolean pass;

    /** 风险分数 */
    private Integer score;

    /** 风险等级：LOW/MEDIUM/HIGH */
    private String level;

    /** 风险类型 */
    private String riskType;

    /** 触发规则列表 */
    private String triggerRules;

    /** 拦截/放行原因 */
    private String message;

    /** 完整上下文 */
    private RiskContext context;

    public static RiskResult pass(RiskContext ctx) {
        RiskResult result = new RiskResult();
        result.setPass(true);
        result.setScore(ctx.getTotalScore());
        result.setLevel(ctx.getRiskLevel());
        result.setRiskType(ctx.getRiskType());
        result.setTriggerRules(String.join(",", ctx.getHitRules().keySet()));
        result.setMessage("风控校验通过");
        result.setContext(ctx);
        return result;
    }

    public static RiskResult block(RiskContext ctx, String reason) {
        RiskResult result = new RiskResult();
        result.setPass(false);
        result.setScore(ctx.getTotalScore());
        result.setLevel(ctx.getRiskLevel());
        result.setRiskType(ctx.getRiskType());
        result.setTriggerRules(String.join(",", ctx.getHitRules().keySet()));
        result.setMessage(reason);
        result.setContext(ctx);
        return result;
    }
}
