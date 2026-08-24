package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 流程缓存服务
 * 高并发优化：使用Redis缓存减少数据库压力
 */
@Service
@RequiredArgsConstructor
public class WorkflowCacheService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowCacheService.class);

    private final RedisTemplate<String, Object> redisTemplate;

    // 缓存Key前缀
    private static final String PREFIX_PROCESS_TITLE = "flow:title:";
    private static final String PREFIX_PROCESS_DATA = "flow:data:";
    private static final String PREFIX_TASK_COUNT = "flow:task:count:";
    private static final String PREFIX_INST_COUNT = "flow:inst:count:";

    // 缓存过期时间
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(5);
    private static final Duration SHORT_TTL = Duration.ofMinutes(1);
    private static final Duration LONG_TTL = Duration.ofMinutes(30);

    /**
     * 获取流程标题（缓存）
     */
    public String getProcessTitle(String procId, String instId) {
        String key = PREFIX_PROCESS_TITLE + (instId != null ? instId : procId);
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                return cached.toString();
            }
        } catch (Exception e) {
            log.warn("缓存获取失败: key={}", key, e);
        }
        return null;
    }

    /**
     * 设置流程标题缓存
     */
    public void setProcessTitle(String procId, String instId, String title) {
        String key = PREFIX_PROCESS_TITLE + (instId != null ? instId : procId);
        try {
            redisTemplate.opsForValue().set(key, title, DEFAULT_TTL);
        } catch (Exception e) {
            log.warn("缓存设置失败: key={}", key, e);
        }
    }

    /**
     * 获取流程数据（缓存）
     */
    public Object getFlowData(String userId, String procId) {
        String key = PREFIX_PROCESS_DATA + userId + ":" + procId;
        try {
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.warn("缓存获取失败: key={}", key, e);
        }
        return null;
    }

    /**
     * 设置流程数据缓存
     */
    public void setFlowData(String userId, String procId, Object data) {
        String key = PREFIX_PROCESS_DATA + userId + ":" + procId;
        try {
            redisTemplate.opsForValue().set(key, data, SHORT_TTL);
        } catch (Exception e) {
            log.warn("缓存设置失败: key={}", key, e);
        }
    }

    /**
     * 获取任务数量（缓存）
     */
    public Long getTaskCount(String userId) {
        String key = PREFIX_TASK_COUNT + userId;
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                return Long.parseLong(cached.toString());
            }
        } catch (Exception e) {
            log.warn("缓存获取失败: key={}", key, e);
        }
        return null;
    }

    /**
     * 设置任务数量缓存
     */
    public void setTaskCount(String userId, long count) {
        String key = PREFIX_TASK_COUNT + userId;
        try {
            redisTemplate.opsForValue().set(key, count, SHORT_TTL);
        } catch (Exception e) {
            log.warn("缓存设置失败: key={}", key, e);
        }
    }

    /**
     * 获取实例数量（缓存）
     */
    public Long getInstCount(String userId, String procId) {
        String key = PREFIX_INST_COUNT + userId + ":" + (procId != null ? procId : "all");
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                return Long.parseLong(cached.toString());
            }
        } catch (Exception e) {
            log.warn("缓存获取失败: key={}", key, e);
        }
        return null;
    }

    /**
     * 设置实例数量缓存
     */
    public void setInstCount(String userId, String procId, long count) {
        String key = PREFIX_INST_COUNT + userId + ":" + (procId != null ? procId : "all");
        try {
            redisTemplate.opsForValue().set(key, count, SHORT_TTL);
        } catch (Exception e) {
            log.warn("缓存设置失败: key={}", key, e);
        }
    }

    /**
     * 删除流程标题缓存
     */
    public void invalidateProcessTitle(String procId, String instId) {
        String key = PREFIX_PROCESS_TITLE + (instId != null ? instId : procId);
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("缓存删除失败: key={}", key, e);
        }
    }

    /**
     * 删除用户任务缓存
     */
    public void invalidateTaskCount(String userId) {
        String key = PREFIX_TASK_COUNT + userId;
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("缓存删除失败: key={}", key, e);
        }
    }

    /**
     * 删除用户实例缓存
     */
    public void invalidateInstCount(String userId, String procId) {
        String key = PREFIX_INST_COUNT + userId + ":" + (procId != null ? procId : "all");
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("缓存删除失败: key={}", key, e);
        }
    }

    /**
     * 批量删除流程相关缓存
     */
    public void invalidateProcessCaches(String userId, String procId, String instId) {
        invalidateTaskCount(userId);
        invalidateInstCount(userId, procId);
        invalidateProcessTitle(procId, instId);
    }
}
