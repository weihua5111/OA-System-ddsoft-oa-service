package org.flowengine.workflow.application.workflow.service;

import org.flowengine.common.redis.utils.RedisUtils;
import org.redisson.api.BatchResult;
import org.redisson.api.RBatch;
import org.redisson.api.RScript;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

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
        return getAtomic(procTodoKey(userId, procKey));
    }

    public long getTotalTodoCountByProc(String procKey) {
        return getAtomic(procTotalTodoKey(procKey));
    }

    public Map<String, Long> getTodoCountByProcs(String userId, List<String> procKeys) {
        return getAtomicCounts(procKeys, procKey -> procTodoKey(userId, procKey));
    }

    /**
     * 批量获取多个流程的待办总数。
     *
     * 意图：统计看板逐个流程读取总待办时，N 个流程就是 N 次 Redis 往返，这里改为一次批处理。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    public Map<String, Long> getTotalTodoCountByProcs(List<String> procKeys) {
        return getAtomicCounts(procKeys, this::procTotalTodoKey);
    }

    /**
     * 批量读取计数器。
     *
     * 意图：把 N 次 GET 合并为一次网络往返，返回值按入参顺序对齐。
     * Redis 中不存在的 key 按 0 计，与单 key 读取的缺失语义保持一致。
     *
     * 注意：不能改用 RedisUtils.getCacheObjects —— 它内部仍是逐个读取，
     * 且走对象桶编解码，与本计数器使用的 RAtomicLong 整型编解码不同，取到的值会是错的。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     *
     * @param keys 计数器完整 key
     * @return 与入参顺序对应的计数值
     */
    public List<Long> getAtomicValues(List<String> keys) {
        List<String> requested = keys == null ? Collections.emptyList() : keys;
        List<?> responses = executeBatch(requested);
        List<Long> values = new ArrayList<>(requested.size());
        for (Object response : responses) {
            values.add(response instanceof Number number ? number.longValue() : 0L);
        }
        // 补齐到入参长度，保证调用方按下标取值时不会发生越界
        while (values.size() < requested.size()) {
            values.add(0L);
        }
        return values;
    }

    /**
     * 用 Redisson 批处理一次性读取多个原子计数器。
     */
    private List<?> executeBatch(List<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyList();
        }
        RBatch batch = RedisUtils.getClient().createBatch();
        for (String key : keys) {
            batch.getAtomicLong(key).getAsync();
        }
        BatchResult<?> batchResult = batch.execute();
        return batchResult.getResponses();
    }

    /**
     * 按业务维度批量取计数器，并还原成业务key到计数值的映射。
     */
    private Map<String, Long> getAtomicCounts(List<String> businessKeys, Function<String, String> redisKeyResolver) {
        Map<String, Long> counts = new HashMap<>();
        if (businessKeys == null || businessKeys.isEmpty()) {
            return counts;
        }
        List<Long> values = getAtomicValues(businessKeys.stream().map(redisKeyResolver).toList());
        for (int i = 0; i < businessKeys.size(); i++) {
            counts.put(businessKeys.get(i), i < values.size() ? values.get(i) : 0L);
        }
        return counts;
    }

    private String procTodoKey(String userId, String procKey) {
        return PROC_STATS_PREFIX + procKey + ":user:" + userId + ":todo";
    }

    private String procTotalTodoKey(String procKey) {
        return PROC_STATS_PREFIX + procKey + ":total:todo";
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

    /**
     * 20261015-chenweihua：自减且不低于 0 的原子脚本。
     * 原实现是 DECR → 判断 → SET 三条独立命令：两个并发各自 DECR 到 -1 后再各自 SET 0，
     * 会丢掉一次递减；进程若在 DECR 与 SET 之间崩溃，计数还会永久卡在负数。
     * Lua 在 Redis 单线程里一次性执行完，天然具备原子性。
     */
    private static final String DECR_NOT_BELOW_ZERO_LUA =
            "local v = redis.call('decr', KEYS[1]) " +
            "if v < 0 then redis.call('set', KEYS[1], 0) return 0 end " +
            "return v";

    private void normalizeNonNegative(String key) {
        try {
            // Redis 的 DECR 返回整数，Redisson 用 LONG 承载（旧版本叫 INTEGER，4.x 已改名）
            RedisUtils.getClient().getScript().eval(
                    RScript.Mode.READ_WRITE,
                    DECR_NOT_BELOW_ZERO_LUA,
                    RScript.ReturnType.LONG,
                    Collections.singletonList(key));
        } catch (Exception e) {
            // 计数是旁路：脚本执行失败不能影响审批主链路，退回旧实现，最坏是偶发计数偏差而不是流程中断
            log.warn("[统计计数] 原子自减失败，退回非原子实现: key={}, err={}", key, e.getMessage());
            long value = RedisUtils.decrAtomicValue(key);
            if (value < 0) {
                RedisUtils.setAtomicValue(key, 0L);
            }
        }
    }
}
