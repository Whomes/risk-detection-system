package com.risk.detection.controller;

import com.risk.detection.engine.RiskResult;
import com.risk.detection.service.RiskCheckService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 风控校验接口 - 订单风控主入口
 */
@Slf4j
@RestController
@RequestMapping("/api/risk")
@RequiredArgsConstructor
public class RiskCheckController {

    private final RiskCheckService riskCheckService;

    /**
     * 订单风控校验接口
     *
     * POST /api/risk/check/order
     * 请求参数：
     * {
     *   "userId": "用户ID",
     *   "orderId": "订单ID",
     *   "amount": 199.00,
     *   "ip": "192.168.1.100",
     *   "deviceId": "设备ID"
     * }
     *
     * 返回：
     * {
     *   "code": 200,
     *   "msg": "success",
     *   "data": {
     *     "pass": false,
     *     "score": 85,
     *     "level": "HIGH",
     *     "message": "请求过于频繁，请稍后再试"
     *   }
     * }
     */
    @PostMapping("/check/order")
    public Map<String, Object> checkOrder(@RequestBody Map<String, Object> request) {
        try {
            String userId = (String) request.get("userId");
            String orderId = (String) request.get("orderId");
            Double amount = request.get("amount") != null
                    ? Double.parseDouble(request.get("amount").toString()) : 0.0;
            String ip = (String) request.get("ip");
            String deviceId = (String) request.get("deviceId");

            RiskResult result = riskCheckService.checkOrder(userId, orderId, amount, ip, deviceId);

            Map<String, Object> data = new HashMap<>();
            data.put("pass", result.getPass());
            data.put("score", result.getScore());
            data.put("level", result.getLevel());
            data.put("message", result.getMessage());
            data.put("triggerRules", result.getTriggerRules());

            return success(data);

        } catch (Exception e) {
            log.error("风控校验异常", e);
            return error("风控校验失败: " + e.getMessage());
        }
    }

    /**
     * 通用风控校验接口
     * 支持不同业务类型：ORDER/PAY/LOGIN/REGISTER等
     */
    @PostMapping("/check")
    public Map<String, Object> check(@RequestBody Map<String, Object> request) {
        try {
            String userId = (String) request.get("userId");
            String businessId = (String) request.get("businessId");
            String businessType = (String) request.get("businessType");
            String ip = (String) request.get("ip");
            String deviceId = (String) request.get("deviceId");
            @SuppressWarnings("unchecked")
            Map<String, Object> extraData = (Map<String, Object>) request.get("extraData");

            RiskResult result = riskCheckService.check(
                    userId, businessId, businessType, ip, deviceId,
                    extraData != null ? extraData : new HashMap<>());

            Map<String, Object> data = new HashMap<>();
            data.put("pass", result.getPass());
            data.put("score", result.getScore());
            data.put("level", result.getLevel());
            data.put("message", result.getMessage());
            data.put("triggerRules", result.getTriggerRules());

            return success(data);

        } catch (Exception e) {
            log.error("风控校验异常", e);
            return error("风控校验失败: " + e.getMessage());
        }
    }

    /**
     * 批量风控校验（用于活动报名等场景）
     */
    @PostMapping("/check/batch")
    public Map<String, Object> checkBatch(@RequestBody Map<String, Object> request) {
        try {
            @SuppressWarnings("unchecked")
            java.util.List<Map<String, Object>> items = (java.util.List<Map<String, Object>>) request.get("items");

            java.util.List<Map<String, Object>> results = new java.util.ArrayList<>();
            for (Map<String, Object> item : items) {
                String userId = (String) item.get("userId");
                String businessId = (String) item.get("businessId");
                Double amount = item.get("amount") != null
                        ? Double.parseDouble(item.get("amount").toString()) : 0.0;
                String ip = (String) item.get("ip");
                String deviceId = (String) item.get("deviceId");

                RiskResult result = riskCheckService.checkOrder(userId, businessId, amount, ip, deviceId);

                Map<String, Object> r = new HashMap<>();
                r.put("userId", userId);
                r.put("businessId", businessId);
                r.put("pass", result.getPass());
                r.put("score", result.getScore());
                r.put("level", result.getLevel());
                results.add(r);
            }

            return success(results);

        } catch (Exception e) {
            log.error("批量风控校验异常", e);
            return error("批量风控校验失败: " + e.getMessage());
        }
    }

    private Map<String, Object> success(Object data) {
        Map<String, Object> result = new HashMap<>();
        result.put("code", 200);
        result.put("msg", "success");
        result.put("data", data);
        return result;
    }

    private Map<String, Object> error(String msg) {
        Map<String, Object> result = new HashMap<>();
        result.put("code", 500);
        result.put("msg", msg);
        return result;
    }
}
