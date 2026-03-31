package com.risk.detection.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.risk.detection.entity.RiskRule;
import com.risk.detection.service.RiskRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 风控规则管理接口
 */
@Slf4j
@RestController
@RequestMapping("/api/risk/rule")
@RequiredArgsConstructor
public class RiskRuleController {

    private final RiskRuleService riskRuleService;

    /**
     * 查询规则列表（分页）
     */
    @GetMapping("/list")
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String ruleCode,
            @RequestParam(required = false) Integer status) {

        try {
            Page<RiskRule> page = riskRuleService.listPage(pageNum, pageSize, ruleCode, status);

            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "success");
            result.put("data", page.getRecords());
            result.put("total", page.getTotal());
            result.put("pageNum", page.getCurrent());
            result.put("pageSize", page.getSize());
            return result;

        } catch (Exception e) {
            log.error("查询规则列表失败", e);
            return error(e.getMessage());
        }
    }

    /**
     * 根据ID查询规则
     */
    @GetMapping("/{id}")
    public Map<String, Object> getById(@PathVariable Long id) {
        try {
            RiskRule rule = riskRuleService.getById(id);
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "success");
            result.put("data", rule);
            return result;
        } catch (Exception e) {
            log.error("查询规则失败: id={}", id, e);
            return error(e.getMessage());
        }
    }

    /**
     * 新增规则
     */
    @PostMapping("/add")
    public Map<String, Object> add(@RequestBody RiskRule rule) {
        try {
            RiskRule saved = riskRuleService.add(rule);
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "新增规则成功");
            result.put("data", saved);
            return result;
        } catch (Exception e) {
            log.error("新增规则失败", e);
            return error(e.getMessage());
        }
    }

    /**
     * 更新规则
     */
    @PostMapping("/update")
    public Map<String, Object> update(@RequestBody RiskRule rule) {
        try {
            boolean success = riskRuleService.update(rule);
            Map<String, Object> result = new HashMap<>();
            result.put("code", success ? 200 : 500);
            result.put("msg", success ? "更新规则成功" : "更新规则失败");
            return result;
        } catch (Exception e) {
            log.error("更新规则失败", e);
            return error(e.getMessage());
        }
    }

    /**
     * 删除规则
     */
    @PostMapping("/delete/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        try {
            boolean success = riskRuleService.delete(id);
            Map<String, Object> result = new HashMap<>();
            result.put("code", success ? 200 : 500);
            result.put("msg", success ? "删除规则成功" : "删除规则失败");
            return result;
        } catch (Exception e) {
            log.error("删除规则失败: id={}", id, e);
            return error(e.getMessage());
        }
    }

    /**
     * 启用/禁用规则
     */
    @PostMapping("/status")
    public Map<String, Object> updateStatus(
            @RequestParam Long id,
            @RequestParam Integer status) {
        try {
            boolean success = riskRuleService.updateStatus(id, status);
            Map<String, Object> result = new HashMap<>();
            result.put("code", success ? 200 : 500);
            result.put("msg", success ? "状态更新成功" : "状态更新失败");
            return result;
        } catch (Exception e) {
            log.error("更新规则状态失败: id={}, status={}", id, status, e);
            return error(e.getMessage());
        }
    }

    /**
     * 刷新规则缓存（手动热加载）
     */
    @PostMapping("/refresh")
    public Map<String, Object> refresh() {
        try {
            riskRuleService.refreshCache();
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "规则缓存已刷新");
            return result;
        } catch (Exception e) {
            log.error("刷新规则缓存失败", e);
            return error(e.getMessage());
        }
    }

    private Map<String, Object> error(String msg) {
        Map<String, Object> result = new HashMap<>();
        result.put("code", 500);
        result.put("msg", msg);
        return result;
    }
}
