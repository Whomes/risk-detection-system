-- =====================================================
-- 交易风险实时检测系统 - 数据库初始化脚本
-- =====================================================

CREATE DATABASE IF NOT EXISTS risk_detection DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE risk_detection;

-- =====================================================
-- 1. 风险规则表
-- =====================================================
CREATE TABLE IF NOT EXISTS `risk_rule` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    `rule_name` VARCHAR(64) NOT NULL COMMENT '规则名称',
    `rule_code` VARCHAR(64) NOT NULL COMMENT '规则编码（唯一标识）',
    `rule_expression` TEXT NOT NULL COMMENT '规则表达式（QLExpress语法）',
    `rule_desc` VARCHAR(255) DEFAULT NULL COMMENT '规则描述',
    `risk_score` INT NOT NULL DEFAULT 0 COMMENT '命中该规则的风险分数',
    `risk_type` VARCHAR(32) DEFAULT NULL COMMENT '风险类型：HIGH_FREQ/REPEAT_ORDER/ABNORMAL_IP/BLACKLIST等',
    `status` TINYINT DEFAULT 1 COMMENT '状态：1启用 0禁用',
    `priority` INT DEFAULT 100 COMMENT '优先级（越小越先执行）',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除：0未删除 1已删除',
    UNIQUE KEY `uk_rule_code` (`rule_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='风控规则配置表';

-- =====================================================
-- 2. 风险检测记录表
-- =====================================================
CREATE TABLE IF NOT EXISTS `risk_record` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    `user_id` VARCHAR(64) NOT NULL COMMENT '用户ID',
    `order_id` VARCHAR(64) DEFAULT NULL COMMENT '订单ID（可为NULL）',
    `request_id` VARCHAR(64) DEFAULT NULL COMMENT '请求唯一标识',
    `ip` VARCHAR(64) DEFAULT NULL COMMENT '请求IP地址',
    `device_id` VARCHAR(128) DEFAULT NULL COMMENT '设备ID',
    `risk_score` INT NOT NULL DEFAULT 0 COMMENT '最终风险分数',
    `trigger_rules` VARCHAR(500) DEFAULT NULL COMMENT '触发的规则列表（逗号分隔）',
    `risk_type` VARCHAR(32) DEFAULT NULL COMMENT '风险类型',
    `risk_level` VARCHAR(16) DEFAULT NULL COMMENT '风险等级：LOW/MEDIUM/HIGH',
    `operate_result` TINYINT DEFAULT NULL COMMENT '处理结果：0放行 1拦截 2人工复核',
    `reject_reason` VARCHAR(255) DEFAULT NULL COMMENT '拦截原因',
    `extra_data` TEXT DEFAULT NULL COMMENT '额外数据（JSON格式）',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '检测时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除',
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_create_time` (`create_time`),
    INDEX `idx_risk_level` (`risk_level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='风险检测记录表';

-- =====================================================
-- 3. 用户风险等级表
-- =====================================================
CREATE TABLE IF NOT EXISTS `user_risk_level` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    `user_id` VARCHAR(64) NOT NULL COMMENT '用户ID（唯一）',
    `total_score` INT DEFAULT 0 COMMENT '累计风险分',
    `risk_level` TINYINT DEFAULT 1 COMMENT '当前风险等级：1低 2中 3高',
    `blacklist` TINYINT DEFAULT 0 COMMENT '是否在黑名单：0否 1是',
    `white_list` TINYINT DEFAULT 0 COMMENT '是否在白名单：0否 1是',
    `block_until` DATETIME DEFAULT NULL COMMENT '临时封禁截止时间',
    `block_reason` VARCHAR(255) DEFAULT NULL COMMENT '封禁原因',
    `hit_count` INT DEFAULT 0 COMMENT '累计命中风控次数',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除',
    UNIQUE KEY `uk_user_id` (`user_id`),
    INDEX `idx_risk_level` (`risk_level`),
    INDEX `idx_blacklist` (`blacklist`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户风险等级表';

-- =====================================================
-- 4. 初始化预置风控规则
-- =====================================================
INSERT INTO `risk_rule` (`rule_name`, `rule_code`, `rule_expression`, `rule_desc`, `risk_score`, `risk_type`, `status`, `priority`) VALUES
-- 高频访问规则
('高频访问拦截', 'HIGH_FREQ_ACCESS', 'param.requestCount > 60', '1分钟内请求超过60次', 20, 'HIGH_FREQ', 1, 10),
('高频下单拦截', 'HIGH_FREQ_ORDER', 'param.orderCount > 10', '1分钟内下单超过10次', 25, 'HIGH_FREQ', 1, 11),
-- 重复行为规则
('重复下单检测', 'REPEAT_ORDER', 'param.orderSameGoods == true', '短时间内重复购买相同商品', 15, 'REPEAT_ORDER', 1, 20),
('频繁取消订单', 'CANCEL_FREQ', 'param.cancelCount > 3', '1小时内取消订单超过3次', 15, 'CANCEL_FREQ', 1, 21),
-- IP异常规则
('异常IP检测', 'ABNORMAL_IP', 'param.ipBlacklist == true', 'IP在黑名单中', 25, 'ABNORMAL_IP', 1, 30),
('IP段异常', 'IP_SEGMENT_ABNORMAL', 'param.ipSegmentCount > 5', '同一IP段注册账号超过5个', 20, 'IP_SEGMENT_ABNORMAL', 1, 31),
-- 账号异常规则
('多设备登录', 'MULTI_DEVICE', 'param.deviceCount > 3', '同一账号登录超过3个设备', 20, 'MULTI_DEVICE', 1, 40),
('账号批量注册', 'BATCH_REGISTER', 'param.registerCount > 10', '1分钟内注册账号超过10个', 30, 'BATCH_REGISTER', 1, 41),
-- 黑名单规则
('用户黑名单', 'USER_BLACKLIST', 'param.userBlacklist == true', '用户在黑名单中', 40, 'BLACKLIST', 1, 1),
('设备黑名单', 'DEVICE_BLACKLIST', 'param.deviceBlacklist == true', '设备在黑名单中', 35, 'BLACKLIST', 1, 2),
-- 交易异常规则
('大额订单监控', 'LARGE_AMOUNT', 'param.amount > 5000', '单笔订单金额超过5000元', 10, 'LARGE_AMOUNT', 1, 50),
('新账号大额', 'NEW_USER_LARGE_AMOUNT', '(param.userAge < 7) && (param.amount > 1000)', '新账号（7天内）大额消费', 25, 'ABNORMAL_TRADE', 1, 51),
('高频小额刷单', 'HIGH_FREQ_SMALL', '(param.orderCount > 5) && (param.avgAmount < 10)', '高频小额刷单嫌疑', 30, 'BRUSH_ORDER', 1, 52);
