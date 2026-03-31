package com.risk.detection.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.risk.detection.dao.RiskRecordDao;
import com.risk.detection.entity.RiskRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险记录服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskRecordService {

    private final RiskRecordDao riskRecordDao;

    /**
     * 分页查询风险记录
     */
    public Page<RiskRecord> listPage(int pageNum, int pageSize, String userId,
                                       String riskLevel, String startTime, String endTime) {
        Page<RiskRecord> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<RiskRecord> wrapper = new LambdaQueryWrapper<>();

        if (userId != null && !userId.isEmpty()) {
            wrapper.eq(RiskRecord::getUserId, userId);
        }
        if (riskLevel != null && !riskLevel.isEmpty()) {
            wrapper.eq(RiskRecord::getRiskLevel, riskLevel);
        }
        if (startTime != null && !startTime.isEmpty()) {
            wrapper.ge(RiskRecord::getCreateTime, startTime);
        }
        if (endTime != null && !endTime.isEmpty()) {
            wrapper.le(RiskRecord::getCreateTime, endTime);
        }

        wrapper.orderByDesc(RiskRecord::getCreateTime);
        return riskRecordDao.selectPage(page, wrapper);
    }

    /**
     * 异步保存风险记录
     */
    @Async
    public void saveAsync(RiskRecord record) {
        try {
            riskRecordDao.insert(record);
        } catch (Exception e) {
            log.error("异步保存风险记录失败: userId={}", record.getUserId(), e);
        }
    }

    /**
     * 保存风险记录（同步）
     */
    public RiskRecord save(RiskRecord record) {
        riskRecordDao.insert(record);
        return record;
    }

    /**
     * 根据ID查询
     */
    public RiskRecord getById(Long id) {
        return riskRecordDao.selectById(id);
    }

    /**
     * 统计风险记录数量
     */
    public long countByLevel(String riskLevel, LocalDateTime startTime, LocalDateTime endTime) {
        LambdaQueryWrapper<RiskRecord> wrapper = new LambdaQueryWrapper<>();
        if (riskLevel != null) {
            wrapper.eq(RiskRecord::getRiskLevel, riskLevel);
        }
        if (startTime != null) {
            wrapper.ge(RiskRecord::getCreateTime, startTime);
        }
        if (endTime != null) {
            wrapper.le(RiskRecord::getCreateTime, endTime);
        }
        return riskRecordDao.selectCount(wrapper);
    }

    /**
     * 查询用户最近的风险记录
     */
    public List<RiskRecord> listRecentByUser(String userId, int limit) {
        return riskRecordDao.lambdaQuery()
                .eq(RiskRecord::getUserId, userId)
                .orderByDesc(RiskRecord::getCreateTime)
                .last("LIMIT " + limit)
                .list();
    }
}
