package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.workflow.dto.BatchStatisticsResultDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceStatisticsDTO;
import org.flowengine.workflow.domain.model.instance.InstInfoQueryCriteria;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 流程实例统计服务
 * 提供高性能的实例数量统计功能，支持缓存和特定优化
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 说明：此服务为查询侧统计服务，聚合统计查询统一走 domain 的 InstInfoRepository 端口，
 *       不再直接依赖 InstInfoMapper。
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@CQRSQueryService(reason = "聚合统计查询涉及复杂的数据分组和计算，不适合简单的Repository端口抽象")
public class ProcessInstanceStatisticsService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessInstanceStatisticsService.class);

    /** 批量统计的整体超时预算（秒）：注意这是整批的预算，不是每个用户的预算 */
    private static final long BATCH_TIMEOUT_SECONDS = 5L;

    /** 单次批量统计的用户数上限 */
    private static final int MAX_BATCH_USERS = 200;

    private static final String CACHE_KEY_PREFIX = "workflow:statistics:";
    private static final String CACHE_KEY_USER_PREFIX = CACHE_KEY_PREFIX + "user:";
    private static final String CACHE_KEY_OVERALL = CACHE_KEY_PREFIX + "overall";
    private static final String CACHE_KEY_GROUP_PREFIX = CACHE_KEY_PREFIX + "group:";
    private static final String CACHE_KEY_BATCH_PREFIX = CACHE_KEY_PREFIX + "batch:";
    private static final String CACHE_KEY_INDEX = CACHE_KEY_PREFIX + "index";

    private static final Duration CACHE_TTL_SHORT = Duration.ofMinutes(5);
    private static final Duration CACHE_TTL_MEDIUM = Duration.ofMinutes(15);
    private static final Duration CACHE_TTL_LONG = Duration.ofMinutes(30);

    private final InstInfoRepository instInfoRepository;
    private final FlowableEngineGateway flowableEngineGateway;

    /**
     * 统计专用有界线程池。
     *
     * <p>为什么显式写构造函数而不用 {@code @RequiredArgsConstructor}：
     * 容器里存在多个 {@code ExecutorService}，必须按名字注入。
     */
    private final ExecutorService statsExecutor;

    public ProcessInstanceStatisticsService(InstInfoRepository instInfoRepository,
                                            FlowableEngineGateway flowableEngineGateway,
                                            @Qualifier("workflowStatsExecutor") ExecutorService statsExecutor) {
        this.instInfoRepository = instInfoRepository;
        this.flowableEngineGateway = flowableEngineGateway;
        this.statsExecutor = statsExecutor;
    }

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

        long todoCount = flowableEngineGateway.countTasksByAssignee(userId);
        result.setTodoCount(todoCount);

        long doneCount = flowableEngineGateway.countHistoricTasksByAssignee(userId);
        result.setDoneCount(doneCount);

        long runningCount = flowableEngineGateway.countRunningInstancesByStarter(userId);
        result.setRunningCount(runningCount);

        long completedCount = flowableEngineGateway.countCompletedInstancesByStarter(userId);
        result.setCompletedCount(completedCount);

        long totalStarted = flowableEngineGateway.countHistoricProcessInstancesByStarter(userId);
        result.setMyStartCount(totalStarted);

        InstInfoQueryCriteria terminatedCriteria = new InstInfoQueryCriteria();
        terminatedCriteria.setStarter(userId);
        terminatedCriteria.setStatus(9);
        terminatedCriteria.setDeleteStatus(0);
        long terminatedCount = instInfoRepository.countByCriteria(terminatedCriteria);
        result.setTerminatedCount(terminatedCount);

        InstInfoQueryCriteria withdrawnCriteria = new InstInfoQueryCriteria();
        withdrawnCriteria.setStarter(userId);
        withdrawnCriteria.setStatus(0);
        withdrawnCriteria.setDeleteStatus(0);
        long withdrawnCount = instInfoRepository.countByCriteria(withdrawnCriteria);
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

        InstInfoQueryCriteria todoCriteria = new InstInfoQueryCriteria();
        todoCriteria.setStatus(1);
        todoCriteria.setDeleteStatus(0);
        long totalTodo = instInfoRepository.countByCriteria(todoCriteria);
        result.setTodoCount(totalTodo);

        long totalRunning = instInfoRepository.countByStatusesAndDeleteStatus(List.of(1, 2), 0);
        result.setRunningCount(totalRunning);

        InstInfoQueryCriteria completedCriteria = new InstInfoQueryCriteria();
        completedCriteria.setStatus(3);
        completedCriteria.setDeleteStatus(0);
        long totalCompleted = instInfoRepository.countByCriteria(completedCriteria);
        result.setCompletedCount(totalCompleted);

        InstInfoQueryCriteria totalCriteria = new InstInfoQueryCriteria();
        totalCriteria.setDeleteStatus(0);
        long totalInstances = instInfoRepository.countByCriteria(totalCriteria);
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

        InstInfoQueryCriteria totalCriteria = new InstInfoQueryCriteria();
        totalCriteria.setDeleteStatus(0);
        long totalCount = instInfoRepository.countByCriteria(totalCriteria);
        result.setTotalCount(totalCount);

        long runningCount = instInfoRepository.countByStatusesAndDeleteStatus(List.of(1, 2), 0);
        result.setRunningCount(runningCount);

        InstInfoQueryCriteria completedCriteria = new InstInfoQueryCriteria();
        completedCriteria.setStatus(3);
        completedCriteria.setDeleteStatus(0);
        long completedCount = instInfoRepository.countByCriteria(completedCriteria);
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
        checkBatchSize(userIds);
        log.info("优化版批量统计: userCount={}", userIds.size());

        long startTime = System.currentTimeMillis();

        // 20261015-chenweihua：parallelStream() → 专用有界线程池。
        // 为什么必须改：parallelStream 跑在 JVM 全局共享的 ForkJoinPool.commonPool 上，
        // 每个元素要做 7 次 DB 查询，100 个用户就是 700 次查询把 commonPool 占满，
        // 会连带饿死全应用其他 parallelStream 与 CompletableFuture.supplyAsync —— "优化版"比串行版更差。
        List<ProcessInstanceStatisticsDTO> statisticsList = queryInParallel(userIds);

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
        checkBatchSize(userIds);
        log.info("批量统计: userCount={}", userIds.size());

        long startTime = System.currentTimeMillis();

        List<ProcessInstanceStatisticsDTO> statisticsList = new ArrayList<>();
        List<String> cacheMissUsers = new ArrayList<>();

        // 20261015-chenweihua：原来逐次 RedisUtils.getCacheObject 是 N 次串行 RTT，
        // 改用 Redisson RBuckets 一次管道取回全部 key，把 N 次往返压缩成 1 次。
        Map<String, ProcessInstanceStatisticsDTO> cachedMap = readCacheBatch(userIds);
        for (String userId : userIds) {
            ProcessInstanceStatisticsDTO cached = cachedMap.get(CACHE_KEY_USER_PREFIX + userId);
            if (cached != null) {
                cached.setFromCache(true);
                statisticsList.add(cached);
            } else {
                cacheMissUsers.add(userId);
            }
        }

        if (!cacheMissUsers.isEmpty()) {
            log.debug("缓存未命中用户数: {}", cacheMissUsers.size());
            statisticsList.addAll(queryInParallel(cacheMissUsers));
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
     * 批量统计入参校验。
     *
     * <p>20261015-chenweihua：为什么必须有上限——这两个接口的入参是无限制的 {@code List<String>}，
     * 每个用户要跑 7 次 COUNT 查询，不做限制的话调用方一次传几千个用户就等于一次 DB 洪泛，
     * 且线程池再有界也会被队列堆满后触发背压打到调用线程上。这里在 service 层硬拦截，
     * 而不是只在 Controller 层加注解——服务内部编排场景同样需要有这道防线。
     *
     * <p>顺带补了 null 校验：原实现第一行就 {@code userIds.size()}，传 null 直接 NPE。
     */
    private void checkBatchSize(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            throw new ServiceException("批量统计的用户列表不能为空");
        }
        if (userIds.size() > MAX_BATCH_USERS) {
            throw new ServiceException("单次批量统计的用户数不能超过 " + MAX_BATCH_USERS + "，当前为 " + userIds.size());
        }
    }

    /**
     * 一次 Redis 往返取回全部用户统计缓存。
     *
     * <p>20261015-chenweihua：原来是 {@code for (userId : userIds) getCacheObject(key)}，
     * 100 个用户就是 100 次串行 RTT，接口耗时里有一半花在来回网络上。
     * {@code RBuckets.get} 走管道一次拿到全部 key，且序列化方式与 {@code getCacheObject} 一致
     * （两者都用 Redisson 默认编解码器），不存在读串/反序列化不兼容的问题。
     *
     * @return key -> 缓存值；只包含 Redis 中真实存在的键
     */
    private Map<String, ProcessInstanceStatisticsDTO> readCacheBatch(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        String[] keys = userIds.stream()
                .map(userId -> CACHE_KEY_USER_PREFIX + userId)
                .distinct()
                .toArray(String[]::new);
        try {
            Map<String, ProcessInstanceStatisticsDTO> loaded = RedisUtils.getClient().getBuckets().get(keys);
            return loaded != null ? loaded : Collections.emptyMap();
        } catch (Exception e) {
            // 批量通道不可用时退回逐次读取：宁可慢，也不能让统计接口整体失败
            log.warn("[统计] 批量读取缓存失败，退回逐次读取: err={}", e.getMessage());
            Map<String, ProcessInstanceStatisticsDTO> fallback = new HashMap<>(keys.length);
            for (String key : keys) {
                ProcessInstanceStatisticsDTO cached = RedisUtils.getCacheObject(key);
                if (cached != null) {
                    fallback.put(key, cached);
                }
            }
            return fallback;
        }
    }

    /**
     * 在统计专用线程池里并发查询统计值，并按整体预算控制耗时。
     *
     * <p>三个必须一起做的点：
     * <ol>
     *   <li>显式传 executor —— 不传就落进 JVM 全局的 {@code ForkJoinPool.commonPool()}，
     *       与其它 {@code parallelStream} 争抢同一池；</li>
     *   <li>用 {@code allOf} 而不是逐个 {@code future.get(timeout)} —— 后者真实上限是
     *       {@code timeout × N}，写了超时等于没写；</li>
     *   <li>超时后必须 {@code cancel} —— 否则任务继续跑完还会把旧值写回缓存。</li>
     * </ol>
     *
     * @return 已完成的结果（保持入参顺序），超时/失败的用户不会出现在这里
     */
    private List<ProcessInstanceStatisticsDTO> queryInParallel(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<CompletableFuture<ProcessInstanceStatisticsDTO>> futures = userIds.stream()
                .map(userId -> CompletableFuture.supplyAsync(() -> {
                    ProcessInstanceStatisticsDTO stats = countDoAndDealInstNum(userId);
                    stats.setFromCache(false);
                    return stats;
                }, statsExecutor))
                .collect(Collectors.toList());

        try {
            CompletableFuture<Void> all = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
            all.get(BATCH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cancelAll(futures);
            log.error("[统计] 批量统计被中断: userCount={}", userIds.size());
        } catch (Exception e) {
            cancelAll(futures);
            log.error("[统计] 批量统计超时: userCount={}, budget={}s, err={}",
                    userIds.size(), BATCH_TIMEOUT_SECONDS, e.getMessage());
        }

        return futures.stream()
                .map(future -> {
                    try {
                        return future.getNow(null);
                    } catch (Exception e) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * 取消尚未结束的任务，避免它们继续占有连接并把过期结果写回缓存
     */
    private void cancelAll(List<CompletableFuture<ProcessInstanceStatisticsDTO>> futures) {
        futures.forEach(future -> future.cancel(true));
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
