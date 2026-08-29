package org.flowengine.workflow.application.workflow.service;

import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程统计计数器服务。
 */
@Service
public class WorkflowStatsCounterService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowStatsCounterService.class);

    private static final String USER_STATS_PREFIX = "workflow:stats:user:";
    private static final String PROC_STATS_PREFIX = "workflow:stats:proc:";

    public long getTodoCount(String userId) {
        return getAtomic(USER_STATS_PREFIX + userId + ":todo");
    }

    public long getDoneCount(String userId) {
        return getAtomic(USER_STATS_PREFIX + userId + ":done");
    }

    public long getApplyCount(String userId) {
        return getAtomic(USER_STATS_PREFIX + userId + ":apply");
    }

    public long getCcCount(String userId) {
        return getAtomic(USER_STATS_PREFIX + userId + ":cc");
    }

    public long getTodoCountByProc(String userId, String procKey) {
        return getAtomic(PROC_STATS_PREFIX + procKey + ":user:" + userId + ":todo");
    }

    public long getTotalTodoCountByProc(String procKey) {
        return getAtomic(PROC_STATS_PREFIX + procKey + ":total:todo");
    }

    public Map<String, Long> getTodoCountByProcs(String userId, List<String> procKeys) {
        Map<String, Long> result = new HashMap<>();
        for (String procKey : procKeys) {
            result.put(procKey, getTodoCountByProc(userId, procKey));
        }
        return result;
    }

    public void onTaskCreated(String userId, String procKey) {
        RedisUtils.incrAtomicValue(USER_STATS_PREFIX + userId + ":todo");
        if (procKey != null) {
            RedisUtils.incrAtomicValue(PROC_STATS_PREFIX + procKey + ":user:" + userId + ":todo");
            RedisUtils.incrAtomicValue(PROC_STATS_PREFIX + procKey + ":total:todo");
        }
        log.debug("任务创建，待办+1: userId={}, procKey={}", userId, procKey);
    }

    public void onTaskCompleted(String userId, String procKey) {
        RedisUtils.incrAtomicValue(USER_STATS_PREFIX + userId + ":done");
        normalizeNonNegative(USER_STATS_PREFIX + userId + ":todo");
        if (procKey != null) {
            normalizeNonNegative(PROC_STATS_PREFIX + procKey + ":user:" + userId + ":todo");
            normalizeNonNegative(PROC_STATS_PREFIX + procKey + ":total:todo");
        }
        log.debug("任务完成，已办+1: userId={}, procKey={}", userId, procKey);
    }

    public void onProcessStarted(String userId) {
        RedisUtils.incrAtomicValue(USER_STATS_PREFIX + userId + ":apply");
        log.debug("流程启动，申请+1: userId={}", userId);
    }

    public void onTaskAssigned(String userId, String procKey) {
        RedisUtils.incrAtomicValue(USER_STATS_PREFIX + userId + ":todo");
        if (procKey != null) {
            RedisUtils.incrAtomicValue(PROC_STATS_PREFIX + procKey + ":user:" + userId + ":todo");
            RedisUtils.incrAtomicValue(PROC_STATS_PREFIX + procKey + ":total:todo");
        }
        log.debug("任务领取，待办+1: userId={}, procKey={}", userId, procKey);
    }

    public void onTaskTransferred(String fromUserId, String toUserId, String procKey) {
        RedisUtils.incrAtomicValue(USER_STATS_PREFIX + toUserId + ":todo");
        normalizeNonNegative(USER_STATS_PREFIX + fromUserId + ":todo");
        if (procKey != null) {
            RedisUtils.incrAtomicValue(PROC_STATS_PREFIX + procKey + ":user:" + toUserId + ":todo");
            normalizeNonNegative(PROC_STATS_PREFIX + procKey + ":user:" + fromUserId + ":todo");
        }
        log.debug("任务转交: from={}, to={}, procKey={}", fromUserId, toUserId, procKey);
    }

    public void onTaskReturned(String starterUserId, String procKey) {
        RedisUtils.incrAtomicValue(USER_STATS_PREFIX + starterUserId + ":todo");
        if (procKey != null) {
            RedisUtils.incrAtomicValue(PROC_STATS_PREFIX + procKey + ":user:" + starterUserId + ":todo");
            RedisUtils.incrAtomicValue(PROC_STATS_PREFIX + procKey + ":total:todo");
        }
        log.debug("任务退回，待办+1: userId={}, procKey={}", starterUserId, procKey);
    }

    public void onCcAdded(String userId) {
        RedisUtils.incrAtomicValue(USER_STATS_PREFIX + userId + ":cc");
        log.debug("抄送增加，抄送+1: userId={}", userId);
    }

    public void initializeUserFromDb(String userId, long todoCount, long doneCount, long applyCount, long ccCount) {
        RedisUtils.setAtomicValue(USER_STATS_PREFIX + userId + ":todo", todoCount);
        RedisUtils.setAtomicValue(USER_STATS_PREFIX + userId + ":done", doneCount);
        RedisUtils.setAtomicValue(USER_STATS_PREFIX + userId + ":apply", applyCount);
        RedisUtils.setAtomicValue(USER_STATS_PREFIX + userId + ":cc", ccCount);
        log.info("用户计数器初始化完成: userId={}", userId);
    }

    public void initializeProcFromDb(String procKey, Map<String, Long> userTodoCounts, long totalTodo) {
        for (Map.Entry<String, Long> entry : userTodoCounts.entrySet()) {
            String key = PROC_STATS_PREFIX + procKey + ":user:" + entry.getKey() + ":todo";
            RedisUtils.setAtomicValue(key, entry.getValue());
        }
        RedisUtils.setAtomicValue(PROC_STATS_PREFIX + procKey + ":total:todo", totalTodo);
        log.info("流程计数器初始化完成: procKey={}", procKey);
    }

    public void resetUser(String userId) {
        RedisUtils.deleteObject(USER_STATS_PREFIX + userId + ":todo");
        RedisUtils.deleteObject(USER_STATS_PREFIX + userId + ":done");
        RedisUtils.deleteObject(USER_STATS_PREFIX + userId + ":apply");
        RedisUtils.deleteObject(USER_STATS_PREFIX + userId + ":cc");
        log.info("用户计数器重置完成: userId={}", userId);
    }

    public Map<String, Long> getFullUserStats(String userId) {
        Map<String, Long> stats = new HashMap<>();
        stats.put("todoNum", getTodoCount(userId));
        stats.put("doneNum", getDoneCount(userId));
        stats.put("applyNum", getApplyCount(userId));
        stats.put("ccNum", getCcCount(userId));
        return stats;
    }

    private long getAtomic(String key) {
        Long count = RedisUtils.getAtomicValue(key);
        return count != null ? count : 0L;
    }

    private void normalizeNonNegative(String key) {
        long value = RedisUtils.decrAtomicValue(key);
        if (value < 0) {
            RedisUtils.setAtomicValue(key, 0L);
        }
    }
}
