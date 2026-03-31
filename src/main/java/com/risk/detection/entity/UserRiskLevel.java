package com.risk.detection.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 用户风险等级实体
 */
@Data
@TableName("user_risk_level")
public class UserRiskLevel {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private String userId;

    /** 累计风险分 */
    private Integer totalScore;

    /** 当前风险等级：1低 2中 3高 */
    private Integer riskLevel;

    /** 是否在黑名单：0否 1是 */
    private Integer blacklist;

    /** 是否在白名单：0否 1是 */
    private Integer whiteList;

    /** 临时封禁截止时间 */
    private LocalDateTime blockUntil;

    /** 封禁原因 */
    private String blockReason;

    /** 累计命中风控次数 */
    private Integer hitCount;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 逻辑删除标记 */
    @TableLogic
    private Integer deleted;
}
