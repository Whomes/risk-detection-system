package com.risk.detection.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.risk.detection.entity.RiskRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 风险记录 Mapper
 */
@Mapper
public interface RiskRecordDao extends BaseMapper<RiskRecord> {
}
