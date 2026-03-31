package com.risk.detection.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 风控规则实体
 */
@Data
@TableName("risk_rule")
public class RiskRule {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则名称 */
    private String ruleName;

    /** 规则编码（唯一标识） */
    private String ruleCode;

    /** 规则表达式（QLExpress语法） */
    private String ruleExpression;

    /** 规则描述 */
    private String ruleDesc;

    /** 命中该规则的风险分数 */
    private Integer riskScore;

    /** 风险类型：HIGH_FREQ/REPEAT_ORDER/ABNORMAL_IP/BLACKLIST等 */
    private String riskType;

    /** 状态：1启用 0禁用 */
    private Integer status;

    /** 优先级（越小越先执行） */
    private Integer priority;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除标记 */
    @TableLogic
    private Integer deleted;
}
