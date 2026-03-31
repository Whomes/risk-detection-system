package com.risk.detection.controller;

import com.risk.detection.entity.UserRiskLevel;
import com.risk.detection.service.UserRiskLevelService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 用户风险等级管理接口
 */
@Slf4j
@RestController
@RequestMapping("/api/risk/user")
@RequiredArgsConstructor
public class UserRiskController {

    private final UserRiskLevelService userRiskLevelService;

    /**
     * 查询用户风险等级
     */
    @GetMapping("/{userId}")
    public Map<String, Object> getByUserId(@PathVariable String userId) {
        try {
            UserRiskLevel userRisk = userRiskLevelService.getByUserId(userId);
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "success");
            result.put("data", userRisk);
            return result;
        } catch (Exception e) {
            log.error("查询用户风险等级失败: userId={}", userId, e);
            return error(e.getMessage());
        }
    }

    /**
     * 加入黑名单
     */
    @PostMapping("/blacklist/add")
    public Map<String, Object> addBlacklist(
            @RequestParam String userId,
            @RequestParam(required = false) String reason) {

        try {
            userRiskLevelService.addToBlacklist(userId, reason != null ? reason : "管理员操作");
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "用户已加入黑名单");
            return result;
        } catch (Exception e) {
            log.error("加入黑名单失败: userId={}", userId, e);
            return error(e.getMessage());
        }
    }

    /**
     * 移出黑名单
     */
    @PostMapping("/blacklist/remove")
    public Map<String, Object> removeBlacklist(@RequestParam String userId) {
        try {
            userRiskLevelService.removeFromBlacklist(userId);
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "用户已移出黑名单");
            return result;
        } catch (Exception e) {
            log.error("移出黑名单失败: userId={}", userId, e);
            return error(e.getMessage());
        }
    }

    /**
     * 临时封禁用户
     */
    @PostMapping("/block")
    public Map<String, Object> block(
            @RequestParam String userId,
            @RequestParam(defaultValue = "60") long minutes,
            @RequestParam(required = false) String reason) {

        try {
            userRiskLevelService.tempBlock(userId, Duration.ofMinutes(minutes),
                    reason != null ? reason : "触发风控规则");
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "用户已临时封禁 " + minutes + " 分钟");
            return result;
        } catch (Exception e) {
            log.error("临时封禁失败: userId={}", userId, e);
            return error(e.getMessage());
        }
    }

    /**
     * 加入白名单
     */
    @PostMapping("/whitelist/add")
    public Map<String, Object> addWhitelist(@RequestParam String userId) {
        try {
            userRiskLevelService.addToWhitelist(userId);
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "用户已加入白名单");
            return result;
        } catch (Exception e) {
            log.error("加入白名单失败: userId={}", userId, e);
            return error(e.getMessage());
        }
    }

    /**
     * 移出白名单
     */
    @PostMapping("/whitelist/remove")
    public Map<String, Object> removeWhitelist(@RequestParam String userId) {
        try {
            userRiskLevelService.removeFromWhitelist(userId);
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "用户已移出白名单");
            return result;
        } catch (Exception e) {
            log.error("移出白名单失败: userId={}", userId, e);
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
