package com.risk.detection.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.risk.detection.dao.RiskRuleDao;
import com.risk.detection.engine.rule.RuleEngine;
import com.risk.detection.entity.RiskRule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 风控规则管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskRuleService {

    private final RiskRuleDao riskRuleDao;
    private final RuleEngine ruleEngine;

    /**
     * 分页查询规则列表
     */
    public Page<RiskRule> listPage(int pageNum, int pageSize, String ruleCode, Integer status) {
        Page<RiskRule> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<RiskRule> wrapper = new LambdaQueryWrapper<>();

        if (ruleCode != null && !ruleCode.isEmpty()) {
            wrapper.like(RiskRule::getRuleCode, ruleCode);
        }
        if (status != null) {
            wrapper.eq(RiskRule::getStatus, status);
        }

        wrapper.orderByAsc(RiskRule::getPriority);
        return riskRuleDao.selectPage(page, wrapper);
    }

    /**
     * 获取所有启用的规则
     */
    public List<RiskRule> listEnableRules() {
        return riskRuleDao.lambdaQuery()
                .eq(RiskRule::getStatus, 1)
                .orderByAsc(RiskRule::getPriority)
                .list();
    }

    /**
     * 根据ID查询规则
     */
    public RiskRule getById(Long id) {
        return riskRuleDao.selectById(id);
    }

    /**
     * 新增规则
     */
    @Transactional(rollbackFor = Exception.class)
    public RiskRule add(RiskRule rule) {
        riskRuleDao.insert(rule);
        // 刷新规则引擎缓存
        ruleEngine.refreshRules();
        log.info("新增风控规则: code={}, name={}, score={}",
                rule.getRuleCode(), rule.getRuleName(), rule.getRiskScore());
        return rule;
    }

    /**
     * 更新规则
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean update(RiskRule rule) {
        boolean success = riskRuleDao.updateById(rule) > 0;
        if (success) {
            // 刷新规则引擎缓存（热加载）
            ruleEngine.refreshRules();
            log.info("更新风控规则: code={}", rule.getRuleCode());
        }
        return success;
    }

    /**
     * 删除规则（逻辑删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        boolean success = riskRuleDao.deleteById(id) > 0;
        if (success) {
            ruleEngine.refreshRules();
        }
        return success;
    }

    /**
     * 启用/禁用规则
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(Long id, Integer status) {
        RiskRule rule = new RiskRule();
        rule.setId(id);
        rule.setStatus(status);
        boolean success = riskRuleDao.updateById(rule) > 0;
        if (success) {
            ruleEngine.refreshRules();
            log.info("变更规则状态: id={}, status={}", id, status);
        }
        return success;
    }

    /**
     * 刷新规则缓存（手动触发）
     */
    public void refreshCache() {
        ruleEngine.refreshRules();
    }
}
