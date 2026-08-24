package org.flowengine.bi.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.domain.vo.*;
import org.flowengine.bi.infrastructure.mapper.BiProjectStatMapper;
import org.flowengine.bi.service.BiProjectService;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * BI项目统计服务实现类
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BiProjectServiceImpl implements BiProjectService {

    private static final String CACHE_KEY_PREFIX = "bi:project:";
    private static final long CACHE_TTL_MINUTES = 5L;

    private final BiProjectStatMapper projectStatMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public BiProjectStatVo getOverview() {
        String cacheKey = CACHE_KEY_PREFIX + "overview";
        BiProjectStatVo cached = (BiProjectStatVo) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        BiProjectStatVo vo = new BiProjectStatVo();

        Long totalCount = projectStatMapper.selectProjectTotalCount();
        Long completedCount = projectStatMapper.selectCompletedProjectCount();
        Long delayedCount = projectStatMapper.selectDelayedProjectCount();

        vo.setTotalCount(totalCount != null ? totalCount : 0L);
        vo.setCompletedCount(completedCount != null ? completedCount : 0L);
        vo.setDelayedCount(delayedCount != null ? delayedCount : 0L);
        vo.setNormalCount(vo.getTotalCount() - vo.getCompletedCount() - vo.getDelayedCount());

        if (vo.getTotalCount() > 0) {
            BigDecimal completionRate = BigDecimal.valueOf(vo.getCompletedCount())
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(vo.getTotalCount()), 2, RoundingMode.HALF_UP);
            vo.setCompletionRate(completionRate);
        } else {
            vo.setCompletionRate(BigDecimal.ZERO);
        }

        vo.setByStatus(getStatByStatus());
        vo.setByDept(getDeptStatList());
        vo.setTrend(getStatByTime("month"));
        vo.setRanking(getRanking(20));

        redisTemplate.opsForValue().set(cacheKey, vo, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return vo;
    }

    @Override
    public Map<String, Long> getStatByStatus() {
        List<Map<String, Object>> result = projectStatMapper.selectProjectCountByStatus();
        Map<String, Long> statusMap = new HashMap<>();
        for (Map<String, Object> item : result) {
            String status = String.valueOf(item.get("status"));
            Long count = ((Number) item.get("count")).longValue();
            statusMap.put(status, count);
        }
        return statusMap;
    }

    @Override
    public List<DeptStatVo> getStatByUser() {
        return getDeptStatList();
    }

    @Override
    public Object getStatByDept() {
        return getDeptStatList();
    }

    private List<DeptStatVo> getDeptStatList() {
        List<Map<String, Object>> result = projectStatMapper.selectProjectCountByDept();
        List<DeptStatVo> deptStats = new java.util.ArrayList<>();
        long total = result.stream().mapToLong(m -> ((Number) m.get("count")).longValue()).sum();

        for (Map<String, Object> item : result) {
            DeptStatVo vo = new DeptStatVo();
            vo.setDeptId(((Number) item.get("deptId")).longValue());
            vo.setDeptName((String) item.get("deptName"));
            vo.setCount(((Number) item.get("count")).longValue());
            if (total > 0) {
                vo.setPercentage(vo.getCount() * 100.0 / total);
            } else {
                vo.setPercentage(0.0);
            }
            deptStats.add(vo);
        }
        return deptStats;
    }

    @Override
    public List<TrendVo> getStatByTime(String timeType) {
        List<Map<String, Object>> result;
        if ("day".equalsIgnoreCase(timeType)) {
            result = projectStatMapper.selectProjectTrendByDay();
        } else if ("year".equalsIgnoreCase(timeType)) {
            result = projectStatMapper.selectProjectTrendByYear();
        } else {
            // 默认按月
            result = projectStatMapper.selectProjectTrendByMonth();
        }
        return convertToTrendList(result);
    }

    @Override
    public List<TrendVo> getTrend(String startDate, String endDate) {
        return getStatByTime("month");
    }

    @Override
    public List<ProjectRankingVo> getRanking(Integer limit) {
        List<Map<String, Object>> result = projectStatMapper.selectProjectRanking();
        List<ProjectRankingVo> rankings = new java.util.ArrayList<>();
        int rank = 1;
        for (Map<String, Object> item : result) {
            if (rank > limit) break;
            ProjectRankingVo vo = new ProjectRankingVo();
            vo.setProjectId(((Number) item.get("projectId")).longValue());
            vo.setProjectName((String) item.get("projectName"));
            vo.setLeaderName((String) item.get("leaderName"));
            Object progress = item.get("completionRate");
            if (progress != null) {
                vo.setCompletionRate(BigDecimal.valueOf(((Number) progress).doubleValue()));
            }
            Object delayedDays = item.get("delayedDays");
            if (delayedDays != null) {
                vo.setDelayedDays(((Number) delayedDays).intValue());
            }
            vo.setRank(rank++);
            rankings.add(vo);
        }
        return rankings;
    }

    @Override
    public Object getDetailList(Map<String, Object> params) {
        return Map.of();
    }

    private List<TrendVo> convertToTrendList(List<Map<String, Object>> result) {
        List<TrendVo> trends = new java.util.ArrayList<>();
        for (Map<String, Object> item : result) {
            TrendVo vo = new TrendVo();
            vo.setDate((String) item.get("date"));
            Object count = item.get("count");
            if (count != null) {
                vo.setCount(((Number) count).longValue());
            }
            trends.add(vo);
        }
        return trends;
    }
}
