package com.risk.detection.engine.ratelimit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/**
 * Redis + Lua 滑动窗口限流器
 * 保证高并发下的原子性限流操作
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SlidingWindowRateLimiter {

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * Lua 脚本：滑动窗口限流
     * - 移除窗口外的旧记录
     * - 统计当前窗口内请求数
     * - 添加本次请求记录
     * - 设置过期时间
     */
    private static final String SLIDING_WINDOW_LUA = """
            local key = KEYS[1]
            local now = tonumber(ARGV[1])
            local window = tonumber(ARGV[2])
            local limit = tonumber(ARGV[3])
            local windowStart = now - window

            -- 移除窗口外的旧记录
            redis.call('ZREMRANGEBYSCORE', key, 0, windowStart)

            -- 统计当前窗口内请求数
            local count = redis.call('ZCARD', key)

            -- 如果已达上限，返回拦截
            if count >= limit then
                return {1, count}
            end

            -- 添加本次请求（用时间戳+随机数作为唯一ID）
            redis.call('ZADD', key, now, now .. ':' .. math.random())

            -- 设置过期时间（窗口时长 + 缓冲时间）
            redis.call('EXPIRE', key, math.ceil(window / 1000) + 60)

            return {0, count + 1}
            """;

    private static final DefaultRedisScript<java.util.List> SCRIPT = new DefaultRedisScript<>();

    static {
        SCRIPT.setScriptText(SLIDING_WINDOW_LUA);
        SCRIPT.setResultType(java.util.List.class);
    }

    /**
     * 执行滑动窗口限流检查
     *
     * @param keyPrefix     Redis Key 前缀（如 "risk:request:", "risk:order:"）
     * @param identifier     标识符（如 userId、IP、deviceId）
     * @param windowMs       窗口大小（毫秒），如 60000 = 1分钟
     * @param maxCount       窗口内最大允许次数
     * @return true=通过，false=被限流拦截
     */
    public boolean isAllowed(String keyPrefix, String identifier, long windowMs, int maxCount) {
        String key = keyPrefix + identifier;
        long now = System.currentTimeMillis();

        try {
            @SuppressWarnings("unchecked")
            java.util.List<Long> result = redisTemplate.execute(
                    SCRIPT,
                    java.util.List.of(key),
                    String.valueOf(now),
                    String.valueOf(windowMs),
                    String.valueOf(maxCount)
            );

            if (result == null || result.isEmpty()) {
                log.warn("限流脚本执行异常，返回null，视为通过: key={}", key);
                return true;
            }

            long blocked = result.get(0);
            long currentCount = result.size() > 1 ? result.get(1) : 0;

            if (blocked == 1) {
                log.warn("触发限流: key={}, window={}ms, limit={}, current={}",
                        key, windowMs, maxCount, currentCount);
                return false;
            }

            return true;

        } catch (Exception e) {
            log.error("限流检查异常，视为通过: key={}, error={}", key, e.getMessage());
            // 限流异常时默认放行，避免影响正常业务
            return true;
        }
    }

    /**
     * 通用限流方法 - 默认用户维度
     */
    public boolean checkUserRequestLimit(String userId, int windowSeconds, int maxCount) {
        return isAllowed("risk:req:", userId, windowSeconds * 1000L, maxCount);
    }

    /**
     * 订单限流方法
     */
    public boolean checkUserOrderLimit(String userId, int windowSeconds, int maxCount) {
        return isAllowed("risk:order:", userId, windowSeconds * 1000L, maxCount);
    }

    /**
     * IP维度限流
     */
    public boolean checkIpLimit(String ip, int windowSeconds, int maxCount) {
        return isAllowed("risk:ip:", ip, windowSeconds * 1000L, maxCount);
    }

    /**
     * 设备维度限流
     */
    public boolean checkDeviceLimit(String deviceId, int windowSeconds, int maxCount) {
        return isAllowed("risk:device:", deviceId, windowSeconds * 1000L, maxCount);
    }

    /**
     * 获取当前窗口内访问次数（不计数）
     */
    public long getCurrentCount(String keyPrefix, String identifier, long windowMs) {
        String key = keyPrefix + identifier;
        long now = System.currentTimeMillis();
        long windowStart = now - windowMs;

        try {
            // 移除过期数据后统计
            redisTemplate.opsForZSet().removeRangeByScore(key, 0, windowStart);
            Long count = redisTemplate.opsForZSet().zCard(key);
            return count != null ? count : 0;
        } catch (Exception e) {
            log.error("获取计数异常: key={}", key, e);
            return 0;
        }
    }
}
