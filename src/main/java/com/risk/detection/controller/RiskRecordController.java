package com.risk.detection.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.risk.detection.entity.RiskRecord;
import com.risk.detection.service.RiskRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 风险记录查询接口
 */
@Slf4j
@RestController
@RequestMapping("/api/risk/record")
@RequiredArgsConstructor
public class RiskRecordController {

    private final RiskRecordService riskRecordService;

    /**
     * 分页查询风险记录
     */
    @GetMapping("/list")
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String riskLevel,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {

        try {
            Page<RiskRecord> page = riskRecordService.listPage(
                    pageNum, pageSize, userId, riskLevel, startTime, endTime);

            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "success");
            result.put("data", page.getRecords());
            result.put("total", page.getTotal());
            result.put("pageNum", page.getCurrent());
            result.put("pageSize", page.getSize());
            return result;

        } catch (Exception e) {
            log.error("查询风险记录失败", e);
            return error(e.getMessage());
        }
    }

    /**
     * 根据ID查询详情
     */
    @GetMapping("/{id}")
    public Map<String, Object> getById(@PathVariable Long id) {
        try {
            RiskRecord record = riskRecordService.getById(id);
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "success");
            result.put("data", record);
            return result;
        } catch (Exception e) {
            log.error("查询风险记录详情失败: id={}", id, e);
            return error(e.getMessage());
        }
    }

    /**
     * 统计风险记录
     */
    @GetMapping("/statistics")
    public Map<String, Object> statistics(
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {

        try {
            long highCount = riskRecordService.countByLevel("HIGH",
                    startTime != null ? java.time.LocalDateTime.parse(startTime) : null,
                    endTime != null ? java.time.LocalDateTime.parse(endTime) : null);
            long mediumCount = riskRecordService.countByLevel("MEDIUM", null, null);
            long lowCount = riskRecordService.countByLevel("LOW", null, null);

            Map<String, Object> data = new HashMap<>();
            data.put("HIGH", highCount);
            data.put("MEDIUM", mediumCount);
            data.put("LOW", lowCount);
            data.put("TOTAL", highCount + mediumCount + lowCount);

            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "success");
            result.put("data", data);
            return result;

        } catch (Exception e) {
            log.error("统计风险记录失败", e);
            return error(e.getMessage());
        }
    }

    /**
     * 查询用户最近的风险记录
     */
    @GetMapping("/recent/{userId}")
    public Map<String, Object> recentByUser(
            @PathVariable String userId,
            @RequestParam(defaultValue = "10") int limit) {

        try {
            var records = riskRecordService.listRecentByUser(userId, limit);
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "success");
            result.put("data", records);
            return result;
        } catch (Exception e) {
            log.error("查询最近风险记录失败: userId={}", userId, e);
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
