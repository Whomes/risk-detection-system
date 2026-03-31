package com.risk.detection.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 风险检测记录实体
 */
@Data
@TableName("risk_record")
public class RiskRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private String userId;

    /** 订单ID（可为NULL） */
    private String orderId;

    /** 请求唯一标识 */
    private String requestId;

    /** 请求IP地址 */
    private String ip;

    /** 设备ID */
    private String deviceId;

    /** 最终风险分数 */
    private Integer riskScore;

    /** 触发的规则列表（逗号分隔） */
    private String triggerRules;

    /** 风险类型 */
    private String riskType;

    /** 风险等级：LOW/MEDIUM/HIGH */
    private String riskLevel;

    /** 处理结果：0放行 1拦截 2人工复核 */
    private Integer operateResult;

    /** 拦截原因 */
    private String rejectReason;

    /** 额外数据（JSON格式） */
    private String extraData;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除标记 */
    @TableLogic
    private Integer deleted;
}
