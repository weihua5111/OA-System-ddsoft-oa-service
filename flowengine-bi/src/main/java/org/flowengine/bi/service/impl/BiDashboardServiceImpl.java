package org.flowengine.bi.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.domain.vo.*;
import org.flowengine.bi.service.BiDashboardService;
import org.flowengine.bi.service.BiProjectService;
import org.flowengine.bi.service.BiTaskService;
import org.flowengine.bi.service.BiWorkflowService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * BI仪表盘服务实现类
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BiDashboardServiceImpl implements BiDashboardService {

    private static final String CACHE_KEY_PREFIX = "bi:dashboard:";
    private static final long CACHE_TTL_MINUTES = 5L;

    private final BiProjectService projectService;
    private final BiTaskService taskService;
    private final BiWorkflowService workflowService;
    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public BiDashboardVo getOverview() {
        String cacheKey = CACHE_KEY_PREFIX + "overview";
        BiDashboardVo cached = (BiDashboardVo) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        BiDashboardVo vo = new BiDashboardVo();
        vo.setProjectStat(projectService.getOverview());
        vo.setTaskStat(taskService.getOverview());
        vo.setWorkflowStat(workflowService.getOverview());

        redisTemplate.opsForValue().set(cacheKey, vo, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return vo;
    }

    @Override
    public BiDashboardVo getCompactOverview() {
        String cacheKey = CACHE_KEY_PREFIX + "compact";
        BiDashboardVo cached = (BiDashboardVo) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        BiDashboardVo vo = new BiDashboardVo();
        BiProjectStatVo projectStat = projectService.getOverview();
        BiTaskStatVo taskStat = taskService.getOverview();

        vo.setProjectStat(projectStat);
        vo.setTaskStat(taskStat);

        redisTemplate.opsForValue().set(cacheKey, vo, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return vo;
    }

    @Override
    public BiDashboardVo getProjectOverview() {
        String cacheKey = CACHE_KEY_PREFIX + "project";
        BiDashboardVo cached = (BiDashboardVo) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        BiDashboardVo vo = new BiDashboardVo();
        vo.setProjectStat(projectService.getOverview());

        redisTemplate.opsForValue().set(cacheKey, vo, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return vo;
    }

    @Override
    public BiDashboardVo getTaskOverview() {
        String cacheKey = CACHE_KEY_PREFIX + "task";
        BiDashboardVo cached = (BiDashboardVo) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        BiDashboardVo vo = new BiDashboardVo();
        vo.setTaskStat(taskService.getOverview());

        redisTemplate.opsForValue().set(cacheKey, vo, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return vo;
    }

    @Override
    public BiDashboardVo getWorkflowOverview() {
        String cacheKey = CACHE_KEY_PREFIX + "workflow";
        BiDashboardVo cached = (BiDashboardVo) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        BiDashboardVo vo = new BiDashboardVo();
        vo.setWorkflowStat(workflowService.getOverview());

        redisTemplate.opsForValue().set(cacheKey, vo, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return vo;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<TrendVo> getTrend(String type, String timeRange) {
        String cacheKey = CACHE_KEY_PREFIX + "trend:" + type + ":" + timeRange;
        List<TrendVo> cached = (List<TrendVo>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        List<TrendVo> trend = switch (type) {
            case "project" -> projectService.getStatByTime(timeRange);
            case "task" -> taskService.getStatByTime(timeRange);
            case "workflow" -> workflowService.getTrend(null, null);
            default -> List.of();
        };

        redisTemplate.opsForValue().set(cacheKey, trend, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return trend;
    }

    @Override
    public Object getRanking(String type, Integer limit) {
        String cacheKey = CACHE_KEY_PREFIX + "ranking:" + type + ":" + limit;
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        Object ranking = switch (type) {
            case "project" -> projectService.getRanking(limit);
            case "task" -> taskService.getUserEfficiency(limit);
            case "workflow" -> workflowService.getRanking(limit);
            default -> Map.of();
        };

        redisTemplate.opsForValue().set(cacheKey, ranking, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return ranking;
    }
}
