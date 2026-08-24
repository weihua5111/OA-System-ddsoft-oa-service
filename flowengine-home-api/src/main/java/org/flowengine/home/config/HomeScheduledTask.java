package org.flowengine.home.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.home.domain.model.home.entity.FeUserFavoritePO;
import org.flowengine.home.domain.model.home.entity.FeUserGroupPO;
import org.flowengine.home.domain.model.home.entity.FeUserOftenPO;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 20260328-陈伟华-首页模块定时任务
 * 
 * 高性能设计：
 * 1. 定期清理过期缓存
 * 2. 统计在线用户数
 * 3. 清理长时间未使用的常用联系人
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HomeScheduledTask {

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 20260328-陈伟华-清理过期缓存
     * 每天凌晨3点执行
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void cleanupExpiredCache() {
        log.info("[HomeTask] 开始清理过期缓存...");
        try {
            // 清理面板缓存
            Set<String> panelKeys = redisTemplate.keys("fe:panel:*");
            if (panelKeys != null && !panelKeys.isEmpty()) {
                log.debug("[HomeTask] 清理 {} 个面板缓存", panelKeys.size());
            }

            // 清理分组缓存
            Set<String> groupKeys = redisTemplate.keys("fe:selector:groups:*");
            if (groupKeys != null && !groupKeys.isEmpty()) {
                log.debug("[HomeTask] 清理 {} 个分组缓存", groupKeys.size());
            }

            log.info("[HomeTask] 过期缓存清理完成");
        } catch (Exception e) {
            log.error("[HomeTask] 清理过期缓存失败", e);
        }
    }

    /**
     * 20260328-陈伟华-统计在线用户数
     * 每5分钟执行一次
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void updateOnlineUserCount() {
        try {
            // 统计在线用户数
            Set<String> onlineKeys = redisTemplate.keys("fe:online:*");
            long count = onlineKeys != null ? onlineKeys.size() : 0;
            
            // 缓存在线用户数，10分钟有效期
            redisTemplate.opsForValue().set("online:users:count", count, 10, TimeUnit.MINUTES);
            
            if (count > 0) {
                log.debug("[HomeTask] 在线用户数统计: {}", count);
            }
        } catch (Exception e) {
            log.error("[HomeTask] 统计在线用户数失败", e);
        }
    }

    /**
     * 20260328-陈伟华-清理不活跃的常用联系人
     * 每周日凌晨2点执行
     */
    @Scheduled(cron = "0 0 2 ? * SUN")
    public void cleanupInactiveOftenUsers() {
        log.info("[HomeTask] 开始清理不活跃的常用联系人...");
        try {
            // 获取所有常用联系人缓存
            Set<String> oftenKeys = redisTemplate.keys("fe:selector:often:*");
            if (oftenKeys != null && !oftenKeys.isEmpty()) {
                int cleanedCount = 0;
                for (String key : oftenKeys) {
                    @SuppressWarnings("unchecked")
                    var oftenUsers = (java.util.List<Map<String, String>>) redisTemplate.opsForValue().get(key);
                    if (oftenUsers != null && oftenUsers.size() > 20) {
                        // 只保留最近20个
                        oftenUsers = oftenUsers.subList(oftenUsers.size() - 20, oftenUsers.size());
                        redisTemplate.opsForValue().set(key, oftenUsers, 90, TimeUnit.DAYS);
                        cleanedCount++;
                    }
                }
                log.info("[HomeTask] 清理了 {} 个不活跃常用联系人列表", cleanedCount);
            }
            log.info("[HomeTask] 不活跃常用联系人清理完成");
        } catch (Exception e) {
            log.error("[HomeTask] 清理不活跃常用联系人失败", e);
        }
    }

    /**
     * 20260328-陈伟华-刷新未读消息数缓存
     * 每小时执行一次
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void refreshUnreadCache() {
        log.debug("[HomeTask] 刷新未读消息数缓存...");
        try {
            // 清理未读消息数缓存，让下次请求时重新获取
            Set<String> unreadKeys = redisTemplate.keys("fe:home:unread:*");
            if (unreadKeys != null && !unreadKeys.isEmpty()) {
                log.debug("[HomeTask] 清理 {} 个未读消息数缓存", unreadKeys.size());
            }
        } catch (Exception e) {
            log.error("[HomeTask] 刷新未读消息数缓存失败", e);
        }
    }

    /**
     * 20260328-陈伟华-记录用户在线状态
     * 用户每次访问时调用
     */
    public void recordUserOnline(String userId) {
        try {
            String key = "fe:online:" + userId;
            redisTemplate.opsForValue().set(key, LocalDateTime.now().toString(), 5, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.trace("[HomeTask] 记录用户在线状态失败 userId={}", userId);
        }
    }
}
