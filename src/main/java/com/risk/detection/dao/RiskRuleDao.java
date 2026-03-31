package com.risk.detection.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.risk.detection.entity.RiskRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 风控规则 Mapper
 */
@Mapper
public interface RiskRuleDao extends BaseMapper<RiskRule> {
}
