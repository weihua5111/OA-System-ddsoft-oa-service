package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.BatchStatisticsResultDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceStatisticsDTO;
import org.flowengine.workflow.domain.model.value.ProcessInstanceStatisticsVO;
import org.flowengine.workflow.domain.gateway.WorkflowStatisticsGateway;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 流程实例统计应用服务
 * 提供高性能的实例数量统计功能，支持缓存和特定优化。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ProcessInstanceStatisticsApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessInstanceStatisticsApplicationService.class);

    private static final String CACHE_KEY_PREFIX = "workflow:statistics:";
    private static final String CACHE_KEY_USER_PREFIX = CACHE_KEY_PREFIX + "user:";
    private static final String CACHE_KEY_OVERALL = CACHE_KEY_PREFIX + "overall";
    private static final String CACHE_KEY_GROUP_PREFIX = CACHE_KEY_PREFIX + "group:";
    private static final String CACHE_KEY_BATCH_PREFIX = CACHE_KEY_PREFIX + "batch:";

    private static final Duration CACHE_TTL_SHORT = Duration.ofMinutes(5);
    private static final Duration CACHE_TTL_MEDIUM = Duration.ofMinutes(15);

    private final WorkflowStatisticsGateway statisticsGateway;

    /**
     * 20261015-P1-7a：为承接 WorkflowStatisticsController 的三组报表查询而新增。
     * 报表走 domain 端口而非再加一个 gateway：分组统计的触发点只有报表页，
     * 且返回的就是裸行（列名即前端契约），再包一层 VO 只是空转。
     */
    private final InstInfoRepository instInfoRepository;

    /**
     * 流程分类报表：按流程 key 分组统计实例数。
     *
     * @return 每行 {procKey, count}
     */
    public List<Map<String, Object>> reportGroupByProcKey() {
        return instInfoRepository.countGroupByProcKey();
    }

    /**
     * 部门报表：按 starter 分组统计实例数。
     * <p>
     * 方法名与前端路由（/by-dept）一致，但分组维度实际是发起人——这是既有口径，
     * 见 {@link InstInfoRepository#countGroupByStarter()} 的说明。
     *
     * @return 每行 {userId, count}
     */
    public List<Map<String, Object>> reportGroupByDept() {
        return instInfoRepository.countGroupByStarter();
    }

    /**
     * 发起人报表：按流程 key 分组统计实例数（带 count 倒序）。
     *
     * @return 每行 {procKey, count}
     */
    public List<Map<String, Object>> reportGroupByStarter() {
        return instInfoRepository.countGroupByProcKeyOrdered();
    }

    public ProcessInstanceStatisticsDTO countDoAndDealInstNum(String userId) {
        log.info("统计用户实例数量: userId={}", userId);

        String cacheKey = CACHE_KEY_USER_PREFIX + userId;
        ProcessInstanceStatisticsDTO cached = RedisUtils.getCacheObject(cacheKey);
        if (cached != null) {
            log.debug("从缓存获取统计结果 userId={}", userId);
            cached.setFromCache(true);
            return cached;
        }

        ProcessInstanceStatisticsVO vo = statisticsGateway.computeUserStatistics(userId);
        ProcessInstanceStatisticsDTO result = toDTO(vo);

        RedisUtils.setCacheObject(cacheKey, result, CACHE_TTL_SHORT);

        log.info("统计完成: userId={}, todo={}, done={}, myStart={}, running={}, completed={}",
                userId, result.getTodoCount(), result.getDoneCount(),
                result.getMyStartCount(), result.getRunningCount(), result.getCompletedCount());

        return result;
    }

    public ProcessInstanceStatisticsDTO countDoAndDealInstNumOverall() {
        log.info("统计全局待办数量");

        ProcessInstanceStatisticsDTO cached = RedisUtils.getCacheObject(CACHE_KEY_OVERALL);
        if (cached != null) {
            log.debug("从缓存获取全局统计结果");
            cached.setFromCache(true);
            return cached;
        }

        ProcessInstanceStatisticsVO vo = statisticsGateway.computeOverallStatistics();
        ProcessInstanceStatisticsDTO result = toDTO(vo);

        RedisUtils.setCacheObject(CACHE_KEY_OVERALL, result, CACHE_TTL_SHORT);

        log.info("全局统计完成: totalTodo={}, totalRunning={}, totalCompleted={}, total={}",
                result.getTodoCount(), result.getRunningCount(),
                result.getCompletedCount(), result.getTotalCount());

        return result;
    }

    public ProcessInstanceStatisticsDTO countDoAndDealInstNumByGroupId(String groupId) {
        log.info("按分组统计待办数量: groupId={}", groupId);

        String cacheKey = CACHE_KEY_GROUP_PREFIX + groupId;
        ProcessInstanceStatisticsDTO cached = RedisUtils.getCacheObject(cacheKey);
        if (cached != null) {
            log.debug("从缓存获取分组统计结果: groupId={}", groupId);
            cached.setFromCache(true);
            return cached;
        }

        ProcessInstanceStatisticsVO vo = statisticsGateway.computeGroupStatistics(groupId);
        ProcessInstanceStatisticsDTO result = toDTO(vo);

        RedisUtils.setCacheObject(cacheKey, result, CACHE_TTL_MEDIUM);

        log.info("分组统计完成: groupId={}, total={}, running={}, completed={}",
                groupId, result.getTotalCount(), result.getRunningCount(), result.getCompletedCount());

        return result;
    }

    public BatchStatisticsResultDTO countDoAndDealInstNumOptimized(List<String> userIds) {
        log.info("优化版大批量统计: userCount={}", userIds.size());

        long startTime = System.currentTimeMillis();

        List<ProcessInstanceStatisticsDTO> statisticsList = userIds.stream()
                .map(this::countDoAndDealInstNum)
                .collect(Collectors.toList());

        BatchStatisticsResultDTO result = buildBatchResult(statisticsList, startTime);
        result.setFromCache(false);

        log.info("优化版大批量统计完成: userCount={}, elapsedMs={}", userIds.size(), result.getElapsedMs());

        return result;
    }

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

        BatchStatisticsResultDTO result = buildBatchResult(statisticsList, startTime);

        long cacheHitCount = statisticsList.stream()
                .filter(s -> s.getFromCache() != null && s.getFromCache())
                .count();
        result.setFromCache(cacheHitCount == statisticsList.size());

        log.info("批量统计完成: userCount={}, cacheHit={}, elapsedMs={}",
                userIds.size(), cacheHitCount, result.getElapsedMs());

        return result;
    }

    public boolean clearCountCache(String userId) {
        log.info("清理统计缓存: userId={}", userId);

        if (userId != null && !userId.isBlank()) {
            String userCacheKey = CACHE_KEY_USER_PREFIX + userId;
            boolean userCleared = RedisUtils.deleteObject(userCacheKey);
            log.info("清理用户缓存: {}, result={}", userCacheKey, userCleared);
            return userCleared;
        }

        Collection<String> allKeys = RedisUtils.keys(CACHE_KEY_PREFIX + "*");
        if (allKeys != null && !allKeys.isEmpty()) {
            RedisUtils.deleteObject(allKeys);
            log.info("清理所有统计缓存: count={}", allKeys.size());
        }

        return true;
    }

    public ProcessInstanceStatisticsDTO refreshUserCache(String userId) {
        log.info("刷新用户统计缓存: userId={}", userId);
        clearCountCache(userId);
        return countDoAndDealInstNum(userId);
    }

    public BatchStatisticsResultDTO refreshBatchCache(List<String> userIds) {
        log.info("批量刷新统计缓存: userCount={}", userIds.size());

        userIds.forEach(this::clearCountCache);

        return countDoAndDealInstNumBatch(userIds);
    }

    public Map<String, Object> getCacheStats() {
        Map<String, Object> stats = new HashMap<>();

        Collection<String> allKeys = RedisUtils.keys(CACHE_KEY_PREFIX + "*");
        stats.put("totalKeys", allKeys != null ? allKeys.size() : 0);

        Collection<String> userKeys = RedisUtils.keys(CACHE_KEY_USER_PREFIX + "*");
        stats.put("userCacheKeys", userKeys != null ? userKeys.size() : 0);

        Collection<String> groupKeys = RedisUtils.keys(CACHE_KEY_GROUP_PREFIX + "*");
        stats.put("groupCacheKeys", groupKeys != null ? groupKeys.size() : 0);

        return stats;
    }

    private BatchStatisticsResultDTO buildBatchResult(List<ProcessInstanceStatisticsDTO> statisticsList, long startTime) {
        BatchStatisticsResultDTO result = new BatchStatisticsResultDTO();
        result.setStatisticsList(statisticsList);
        result.setElapsedMs(System.currentTimeMillis() - startTime);

        BatchStatisticsResultDTO.Summary summary = new BatchStatisticsResultDTO.Summary();
        summary.setTotalTodoCount(statisticsList.stream().mapToLong(s -> s.getTodoCount() != null ? s.getTodoCount() : 0L).sum());
        summary.setTotalDoneCount(statisticsList.stream().mapToLong(s -> s.getDoneCount() != null ? s.getDoneCount() : 0L).sum());
        summary.setTotalMyStartCount(statisticsList.stream().mapToLong(s -> s.getMyStartCount() != null ? s.getMyStartCount() : 0L).sum());
        summary.setTotalRunningCount(statisticsList.stream().mapToLong(s -> s.getRunningCount() != null ? s.getRunningCount() : 0L).sum());
        summary.setTotalCompletedCount(statisticsList.stream().mapToLong(s -> s.getCompletedCount() != null ? s.getCompletedCount() : 0L).sum());
        result.setSummary(summary);

        return result;
    }

    private ProcessInstanceStatisticsDTO toDTO(ProcessInstanceStatisticsVO vo) {
        if (vo == null) {
            return null;
        }
        ProcessInstanceStatisticsDTO dto = new ProcessInstanceStatisticsDTO();
        dto.setUserId(vo.getUserId());
        dto.setGroupId(vo.getGroupId());
        dto.setTimestamp(vo.getTimestamp());
        dto.setTodoCount(vo.getTodoCount());
        dto.setDoneCount(vo.getDoneCount());
        dto.setRunningCount(vo.getRunningCount());
        dto.setCompletedCount(vo.getCompletedCount());
        dto.setMyStartCount(vo.getMyStartCount());
        dto.setTerminatedCount(vo.getTerminatedCount());
        dto.setWithdrawnCount(vo.getWithdrawnCount());
        dto.setTotalCount(vo.getTotalCount());
        dto.setFromCache(false);
        return dto;
    }
}