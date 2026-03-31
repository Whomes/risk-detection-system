package com.risk.detection.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.risk.detection.dao.UserRiskLevelDao;
import com.risk.detection.entity.UserRiskLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 用户风险等级服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserRiskLevelService {

    private final UserRiskLevelDao userRiskLevelDao;
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 获取用户风险等级
     */
    public UserRiskLevel getByUserId(String userId) {
        return userRiskLevelDao.lambdaQuery()
                .eq(UserRiskLevel::getUserId, userId)
                .one();
    }

    /**
     * 更新用户风险等级
     */
    public void updateScore(String userId, int addScore) {
        UserRiskLevel userRisk = getByUserId(userId);

        if (userRisk == null) {
            userRisk = new UserRiskLevel();
            userRisk.setUserId(userId);
            userRisk.setTotalScore(addScore);
            userRisk.setRiskLevel(calculateLevel(addScore));
            userRisk.setHitCount(1);
            userRiskLevelDao.insert(userRisk);
        } else {
            userRisk.setTotalScore(userRisk.getTotalScore() + addScore);
            userRisk.setRiskLevel(calculateLevel(userRisk.getTotalScore()));
            userRisk.setHitCount(userRisk.getHitCount() + 1);
            userRiskLevelDao.updateById(userRisk);
        }

        // 同步到Redis缓存
        syncToRedis(userRisk);
        log.info("更新用户风险: userId={}, addScore={}, totalScore={}, level={}",
                userId, addScore, userRisk.getTotalScore(), userRisk.getRiskLevel());
    }

    /**
     * 加入黑名单
     */
    public void addToBlacklist(String userId, String reason) {
        UserRiskLevel userRisk = getByUserId(userId);
        if (userRisk == null) {
            userRisk = new UserRiskLevel();
            userRisk.setUserId(userId);
            userRisk.setBlacklist(1);
            userRisk.setBlockReason(reason);
            userRisk.setRiskLevel(3);
            userRiskLevelDao.insert(userRisk);
        } else {
            userRisk.setBlacklist(1);
            userRisk.setBlockReason(reason);
            userRisk.setRiskLevel(3);
            userRiskLevelDao.updateById(userRisk);
        }

        // 同步到Redis
        redisTemplate.opsForValue().set("blacklist:user:" + userId, true);
        log.info("用户加入黑名单: userId={}, reason={}", userId, reason);
    }

    /**
     * 移出黑名单
     */
    public void removeFromBlacklist(String userId) {
        UserRiskLevel userRisk = getByUserId(userId);
        if (userRisk != null) {
            userRisk.setBlacklist(0);
            userRiskLevelDao.updateById(userRisk);
        }
        redisTemplate.delete("blacklist:user:" + userId);
        log.info("用户移出黑名单: userId={}", userId);
    }

    /**
     * 临时封禁用户
     */
    public void tempBlock(String userId, Duration duration, String reason) {
        redisTemplate.opsForValue().set(
                "block:user:" + userId,
                reason,
                duration
        );
        log.info("临时封禁用户: userId={}, duration={}, reason={}", userId, duration, reason);
    }

    /**
     * 检查用户是否被临时封禁
     */
    public boolean isBlocked(String userId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey("block:user:" + userId));
    }

    /**
     * 加入白名单
     */
    public void addToWhitelist(String userId) {
        redisTemplate.opsForValue().set("whitelist:user:" + userId, true);
        log.info("用户加入白名单: userId={}", userId);
    }

    /**
     * 移出白名单
     */
    public void removeFromWhitelist(String userId) {
        redisTemplate.delete("whitelist:user:" + userId);
        log.info("用户移出白名单: userId={}", userId);
    }

    /**
     * 根据分数计算风险等级
     */
    private int calculateLevel(int score) {
        if (score <= 30) return 1;  // 低风险
        if (score <= 60) return 2;  // 中风险
        return 3;                    // 高风险
    }

    /**
     * 同步到Redis
     */
    private void syncToRedis(UserRiskLevel userRisk) {
        try {
            redisTemplate.opsForValue().set(
                    "risk:user:" + userRisk.getUserId(),
                    userRisk.getTotalScore() + ":" + userRisk.getRiskLevel()
            );
        } catch (Exception e) {
            log.error("同步用户风险到Redis失败: userId={}", userRisk.getUserId(), e);
        }
    }
}
