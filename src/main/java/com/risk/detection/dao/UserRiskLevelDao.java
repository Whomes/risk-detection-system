package com.risk.detection.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.risk.detection.entity.UserRiskLevel;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户风险等级 Mapper
 */
@Mapper
public interface UserRiskLevelDao extends BaseMapper<UserRiskLevel> {
}
