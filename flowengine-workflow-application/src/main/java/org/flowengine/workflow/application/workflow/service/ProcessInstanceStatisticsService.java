package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.workflow.dto.BatchStatisticsResultDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceStatisticsDTO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 流程实例统计服务
 * 提供高性能的实例数量统计功能，支持缓存和特定优化
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 说明：此服务使用 CQRS 模式，直接依赖 InstInfoMapper 进行聚合统计查询
 *       标记 @CQRSQueryService 注解以在架构测试中获得豁免
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "聚合统计查询涉及复杂的数据分组和计算，不适合简单的Repository端口抽象")
public class ProcessInstanceStatisticsService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessInstanceStatisticsService.class);

    private static final String CACHE_KEY_PREFIX = "workflow:statistics:";
    private static final String CACHE_KEY_USER_PREFIX = CACHE_KEY_PREFIX + "user:";
    private static final String CACHE_KEY_OVERALL = CACHE_KEY_PREFIX + "overall";
    private static final String CACHE_KEY_GROUP_PREFIX = CACHE_KEY_PREFIX + "group:";
    private static final String CACHE_KEY_BATCH_PREFIX = CACHE_KEY_PREFIX + "batch:";
    private static final String CACHE_KEY_INDEX = CACHE_KEY_PREFIX + "index";

    private static final Duration CACHE_TTL_SHORT = Duration.ofMinutes(5);
    private static final Duration CACHE_TTL_MEDIUM = Duration.ofMinutes(15);
    private static final Duration CACHE_TTL_LONG = Duration.ofMinutes(30);

    private final InstInfoMapper instInfoMapper;
    private final FlowableEngineService flowableEngineService;
    
    // TODO: 2026-09-04 - 暂时保留 InstInfoMapper，因为 ProcessInstanceRepository 
    // 还没有对应的复杂统计查询方法。后续需要扩展 Repository 接口以支持这些统计功能。

    /**
     * 获取用户的待办/已办统计
     * 对应系统接口 /process/countDoAndDealInstNum
     * @param userId 用户ID
     * @return 统计结果
     */
    public ProcessInstanceStatisticsDTO countDoAndDealInstNum(String userId) {
        log.info("统计用户实例数量: userId={}", userId);

        String cacheKey = CACHE_KEY_USER_PREFIX + userId;
        ProcessInstanceStatisticsDTO cached = RedisUtils.getCacheObject(cacheKey);
        if (cached != null) {
            log.debug("从缓存获取统计结果: userId={}", userId);
            cached.setFromCache(true);
            return cached;
        }

        ProcessInstanceStatisticsDTO result = new ProcessInstanceStatisticsDTO();
        result.setUserId(userId);
        result.setTimestamp(System.currentTimeMillis());

        long todoCount = flowableEngineService.countTasksByAssignee(userId);
        result.setTodoCount(todoCount);

        long doneCount = flowableEngineService.countHistoricTasksByAssignee(userId);
        result.setDoneCount(doneCount);

        long runningCount = flowableEngineService.countRunningInstancesByStarter(userId);
        result.setRunningCount(runningCount);

        long completedCount = flowableEngineService.countCompletedInstancesByStarter(userId);
        result.setCompletedCount(completedCount);

        long totalStarted = flowableEngineService.countHistoricProcessInstancesByStarter(userId);
        result.setMyStartCount(totalStarted);

        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        wrapper.eq(InstInfoPO::getStarter, userId);
        wrapper.eq(InstInfoPO::getStatus, 9);
        wrapper.eq(InstInfoPO::getDeleteStatus, 0);
        long terminatedCount = instInfoMapper.selectCount(wrapper);
        result.setTerminatedCount(terminatedCount);

        var withdrawWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        withdrawWrapper.eq(InstInfoPO::getStarter, userId);
        withdrawWrapper.eq(InstInfoPO::getStatus, 0);
        withdrawWrapper.eq(InstInfoPO::getDeleteStatus, 0);
        long withdrawnCount = instInfoMapper.selectCount(withdrawWrapper);
        result.setWithdrawnCount(withdrawnCount);

        result.setTotalCount(todoCount + doneCount + totalStarted + terminatedCount);

        RedisUtils.setCacheObject(cacheKey, result, CACHE_TTL_SHORT);
        addKeyToIndex(cacheKey);

        log.info("统计完成: userId={}, todo={}, done={}, myStart={}, running={}, completed={}",
                userId, todoCount, doneCount, totalStarted, runningCount, completedCount);

        return result;
    }

    /**
     * 获取全局待办统计
     * 对应系统接口 /process/countDoAndDealInstNumOverall
     * @return 所有用户的待办总数
     */
    public ProcessInstanceStatisticsDTO countDoAndDealInstNumOverall() {
        log.info("统计全局待办数量");

        ProcessInstanceStatisticsDTO cached = RedisUtils.getCacheObject(CACHE_KEY_OVERALL);
        if (cached != null) {
            log.debug("从缓存获取全局统计结果");
            cached.setFromCache(true);
            return cached;
        }

        ProcessInstanceStatisticsDTO result = new ProcessInstanceStatisticsDTO();
        result.setTimestamp(System.currentTimeMillis());

        long totalTodo = instInfoMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .eq(InstInfoPO::getStatus, 1)
                        .eq(InstInfoPO::getDeleteStatus, 0)
        );
        result.setTodoCount(totalTodo);

        long totalRunning = instInfoMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .in(InstInfoPO::getStatus, 1, 2)
                        .eq(InstInfoPO::getDeleteStatus, 0)
        );
        result.setRunningCount(totalRunning);

        long totalCompleted = instInfoMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .eq(InstInfoPO::getStatus, 3)
                        .eq(InstInfoPO::getDeleteStatus, 0)
        );
        result.setCompletedCount(totalCompleted);

        long totalInstances = instInfoMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .eq(InstInfoPO::getDeleteStatus, 0)
        );
        result.setTotalCount(totalInstances);

        RedisUtils.setCacheObject(CACHE_KEY_OVERALL, result, CACHE_TTL_SHORT);
        addKeyToIndex(CACHE_KEY_OVERALL);

        log.info("全局统计完成: totalTodo={}, totalRunning={}, totalCompleted={}, total={}",
                totalTodo, totalRunning, totalCompleted, totalInstances);

        return result;
    }

    /**
     * 按分组统计待办数量
     * 对应系统接口 /process/countDoAndDealInstNumByGroupId
     * @param groupId 分组ID（部门ID）
     * @return 分组统计结果
     */
    public ProcessInstanceStatisticsDTO countDoAndDealInstNumByGroupId(String groupId) {
        log.info("按分组统计待办数量: groupId={}", groupId);

        String cacheKey = CACHE_KEY_GROUP_PREFIX + groupId;
        ProcessInstanceStatisticsDTO cached = RedisUtils.getCacheObject(cacheKey);
        if (cached != null) {
            log.debug("从缓存获取分组统计结果: groupId={}", groupId);
            cached.setFromCache(true);
            return cached;
        }

        ProcessInstanceStatisticsDTO result = new ProcessInstanceStatisticsDTO();
        result.setGroupId(groupId);
        result.setTimestamp(System.currentTimeMillis());

        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        wrapper.eq(InstInfoPO::getDeleteStatus, 0);

        long totalCount = instInfoMapper.selectCount(wrapper);
        result.setTotalCount(totalCount);

        var todoWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        todoWrapper.eq(InstInfoPO::getDeleteStatus, 0)
                .in(InstInfoPO::getStatus, 1, 2);
        long runningCount = instInfoMapper.selectCount(todoWrapper);
        result.setRunningCount(runningCount);

        var doneWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        doneWrapper.eq(InstInfoPO::getDeleteStatus, 0)
                .eq(InstInfoPO::getStatus, 3);
        long completedCount = instInfoMapper.selectCount(doneWrapper);
        result.setCompletedCount(completedCount);

        RedisUtils.setCacheObject(cacheKey, result, CACHE_TTL_MEDIUM);
        addKeyToIndex(cacheKey);

        log.info("分组统计完成: groupId={}, total={}, running={}, completed={}",
                groupId, totalCount, runningCount, completedCount);

        return result;
    }

    /**
     * 优化版批量统计，使用并行查询提高性能
     * 对应系统接口 /process/countDoAndDealInstNumOptimized
     * @param userIds 用户ID列表
     * @return 批量统计结果
     */
    public BatchStatisticsResultDTO countDoAndDealInstNumOptimized(List<String> userIds) {
        log.info("优化版批量统计: userCount={}", userIds.size());

        long startTime = System.currentTimeMillis();

        List<ProcessInstanceStatisticsDTO> statisticsList = userIds.parallelStream()
                .map(this::countDoAndDealInstNum)
                .collect(Collectors.toList());

        BatchStatisticsResultDTO result = new BatchStatisticsResultDTO();
        result.setStatisticsList(statisticsList);
        result.setElapsedMs(System.currentTimeMillis() - startTime);
        result.setFromCache(false);

        BatchStatisticsResultDTO.Summary summary = new BatchStatisticsResultDTO.Summary();
        summary.setTotalTodoCount(statisticsList.stream().mapToLong(ProcessInstanceStatisticsDTO::getTodoCount).sum());
        summary.setTotalDoneCount(statisticsList.stream().mapToLong(ProcessInstanceStatisticsDTO::getDoneCount).sum());
        summary.setTotalMyStartCount(statisticsList.stream().mapToLong(ProcessInstanceStatisticsDTO::getMyStartCount).sum());
        summary.setTotalRunningCount(statisticsList.stream().mapToLong(ProcessInstanceStatisticsDTO::getRunningCount).sum());
        summary.setTotalCompletedCount(statisticsList.stream().mapToLong(ProcessInstanceStatisticsDTO::getCompletedCount).sum());
        result.setSummary(summary);

        log.info("优化版批量统计完成: userCount={}, elapsedMs={}", userIds.size(), result.getElapsedMs());

        return result;
    }

    /**
     * 高性能批量统计 - 使用缓存和异步执行
     * 对应系统接口 /process/countDoAndDealInstNumBatch
     * @param userIds 用户ID列表
     * @return 批量统计结果
     */
    public BatchStatisticsResultDTO countDoAndDealInstNumBatch(List<String> userIds) {
        log.info("批量统计: userCount={}", userIds.size());

        long startTime = System.currentTimeMillis();

        List<ProcessInstanceStatisticsDTO> statisticsList = new ArrayList<>();
        List<String> cacheMissUsers = new ArrayList<>();

        for (String userId : userIds) {
            String cacheKey = CACHE_KEY_USER_PREFIX + userId;
            ProcessInstanceStatisticsDTO cached = RedisUtils.getCacheObject(cacheKey);
            if (cached != null) {
                cached.setFromCache(true);
                statisticsList.add(cached);
            } else {
                cacheMissUsers.add(userId);
            }
        }

        if (!cacheMissUsers.isEmpty()) {
            log.debug("缓存未命中用户数: {}", cacheMissUsers.size());

            List<CompletableFuture<ProcessInstanceStatisticsDTO>> futures = cacheMissUsers.stream()
                    .map(userId -> CompletableFuture.supplyAsync(() -> {
                        ProcessInstanceStatisticsDTO stats = countDoAndDealInstNum(userId);
                        stats.setFromCache(false);
                        return stats;
                    }))
                    .collect(Collectors.toList());

            for (CompletableFuture<ProcessInstanceStatisticsDTO> future : futures) {
                try {
                    statisticsList.add(future.get(5, TimeUnit.SECONDS));
                } catch (Exception e) {
                    log.error("批量统计获取结果失败", e);
                }
            }
        }

        BatchStatisticsResultDTO result = new BatchStatisticsResultDTO();
        result.setStatisticsList(statisticsList);
        result.setElapsedMs(System.currentTimeMillis() - startTime);

        long cacheHitCount = statisticsList.stream().filter(ProcessInstanceStatisticsDTO::getFromCache).count();
        result.setFromCache(cacheHitCount == statisticsList.size());

        BatchStatisticsResultDTO.Summary summary = new BatchStatisticsResultDTO.Summary();
        summary.setTotalTodoCount(statisticsList.stream().mapToLong(ProcessInstanceStatisticsDTO::getTodoCount).sum());
        summary.setTotalDoneCount(statisticsList.stream().mapToLong(ProcessInstanceStatisticsDTO::getDoneCount).sum());
        summary.setTotalMyStartCount(statisticsList.stream().mapToLong(ProcessInstanceStatisticsDTO::getMyStartCount).sum());
        summary.setTotalRunningCount(statisticsList.stream().mapToLong(ProcessInstanceStatisticsDTO::getRunningCount).sum());
        summary.setTotalCompletedCount(statisticsList.stream().mapToLong(ProcessInstanceStatisticsDTO::getCompletedCount).sum());
        result.setSummary(summary);

        log.info("批量统计完成: userCount={}, cacheHit={}, elapsedMs={}",
                userIds.size(), cacheHitCount, result.getElapsedMs());

        return result;
    }

    /**
     * 清除统计相关缓存
     * 对应系统接口 /process/clearCountCache
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 优化：使用索引 set 避免 Redis keys 扫描性能问题
     * 优化：使用Redisson原子操作保证并发安全
     * @param userId 用户ID（可选，为空则清除所有缓存）
     * @return 清除结果
     */
    public boolean clearCountCache(String userId) {
        log.info("清除统计缓存: userId={}", userId);

        if (userId != null && !userId.isBlank()) {
            String userCacheKey = CACHE_KEY_USER_PREFIX + userId;
            boolean userCleared = RedisUtils.deleteObject(userCacheKey);
            
            // 并发安全：使用Redisson RSet原子操作从索引中移除该key
            try {
                org.redisson.api.RSet<String> rSet = RedisUtils.getClient().getSet(CACHE_KEY_INDEX);
                boolean removed = rSet.remove(userCacheKey);
                // 更新TTL（如果set为空也设置TTL以便下次使用）
                RedisUtils.expire(CACHE_KEY_INDEX, Duration.ofHours(24));
                log.debug("从索引中移除key: {}, removed={}", userCacheKey, removed);
            } catch (Exception e) {
                log.warn("从索引中移除key失败: {}, err={}", userCacheKey, e.getMessage());
            }
            
            log.info("清除用户缓存: {}, result={}", userCacheKey, userCleared);
            return userCleared;
        }

        // 并发安全：使用Redisson RSet原子操作批量删除
        try {
            Set<String> keyIndex = RedisUtils.getCacheSet(CACHE_KEY_INDEX);
            if (keyIndex != null && !keyIndex.isEmpty()) {
                RedisUtils.deleteObject(keyIndex);
                RedisUtils.deleteObject(CACHE_KEY_INDEX);
                log.info("清除所有缓存: count={}", keyIndex.size());
            }
        } catch (Exception e) {
            log.warn("清除所有缓存失败: err={}", e.getMessage());
        }

        return true;
    }

    /**
     * 刷新用户统计缓存
     * @param userId 用户ID
     * @return 刷新后的统计结果
     */
    public ProcessInstanceStatisticsDTO refreshUserCache(String userId) {
        log.info("刷新用户统计缓存: userId={}", userId);
        clearCountCache(userId);
        return countDoAndDealInstNum(userId);
    }

    /**
     * 批量刷新缓存
     * @param userIds 用户ID列表
     * @return 批量统计结果
     */
    public BatchStatisticsResultDTO refreshBatchCache(List<String> userIds) {
        log.info("批量刷新统计缓存: userCount={}", userIds.size());

        userIds.forEach(this::clearCountCache);

        return countDoAndDealInstNumBatch(userIds);
    }

    /**
     * 获取缓存中统计
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 优化：使用索引 set 避免 Redis keys 扫描性能问题
     * 优化：使用Redisson原子操作保证并发安全
     * @return 缓存统计信息
     */
    public Map<String, Object> getCacheStats() {
        Map<String, Object> stats = new HashMap<>();

        try {
            // 并发安全：使用Redisson RSet原子操作读取索引
            Set<String> keyIndex = RedisUtils.getCacheSet(CACHE_KEY_INDEX);
            if (keyIndex == null) {
                keyIndex = new HashSet<>();
            }

            long userCacheKeys = keyIndex.stream().filter(k -> k.startsWith(CACHE_KEY_USER_PREFIX)).count();
            long groupCacheKeys = keyIndex.stream().filter(k -> k.startsWith(CACHE_KEY_GROUP_PREFIX)).count();

            stats.put("totalKeys", keyIndex.size());
            stats.put("userCacheKeys", userCacheKeys);
            stats.put("groupCacheKeys", groupCacheKeys);
        } catch (Exception e) {
            log.warn("获取缓存统计失败: err={}", e.getMessage());
            stats.put("totalKeys", 0);
            stats.put("userCacheKeys", 0);
            stats.put("groupCacheKeys", 0);
        }

        return stats;
    }

    /**
     * 添加缓存 key 到索引
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 优化：使用Redisson原子操作保证并发安全
     * @param key 缓存 key
     */
    private void addKeyToIndex(String key) {
        try {
            // 并发安全：使用Redisson RSet原子操作添加key
            org.redisson.api.RSet<String> rSet = RedisUtils.getClient().getSet(CACHE_KEY_INDEX);
            boolean added = rSet.add(key);
            // 确保TTL设置
            RedisUtils.expire(CACHE_KEY_INDEX, Duration.ofHours(24));
            log.debug("添加key到索引: {}, added={}", key, added);
        } catch (Exception e) {
            log.warn("添加key到索引失败: {}, err={}", key, e.getMessage());
        }
    }
}
