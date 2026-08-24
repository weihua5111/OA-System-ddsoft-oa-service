package org.flowengine.bi.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.domain.vo.*;
import org.flowengine.bi.infrastructure.mapper.BiTaskStatMapper;
import org.flowengine.bi.service.BiTaskService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * BI任务统计服务实现类
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BiTaskServiceImpl implements BiTaskService {

    private static final String CACHE_KEY_PREFIX = "bi:task:";
    private static final long CACHE_TTL_MINUTES = 5L;

    private final BiTaskStatMapper taskStatMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public BiTaskStatVo getOverview() {
        String cacheKey = CACHE_KEY_PREFIX + "overview";
        BiTaskStatVo cached = (BiTaskStatVo) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        BiTaskStatVo vo = new BiTaskStatVo();

        Long totalCount = taskStatMapper.selectTaskTotalCount();
        Long todoCount = taskStatMapper.selectTodoTaskCount();
        Long inProgressCount = taskStatMapper.selectInProgressTaskCount();
        Long completedCount = taskStatMapper.selectCompletedTaskCount();
        Long overdueCount = taskStatMapper.selectOverdueTaskCount();

        vo.setTotalCount(totalCount != null ? totalCount : 0L);
        vo.setTodoCount(todoCount != null ? todoCount : 0L);
        vo.setInProgressCount(inProgressCount != null ? inProgressCount : 0L);
        vo.setCompletedCount(completedCount != null ? completedCount : 0L);
        vo.setOverdueCount(overdueCount != null ? overdueCount : 0L);

        if (vo.getTotalCount() > 0) {
            BigDecimal completionRate = BigDecimal.valueOf(vo.getCompletedCount())
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(vo.getTotalCount()), 2, RoundingMode.HALF_UP);
            vo.setCompletionRate(completionRate);
        } else {
            vo.setCompletionRate(BigDecimal.ZERO);
        }

        vo.setByStatus(getStatByStatus());
        vo.setByPriority(getStatByPriority());
        vo.setByDept(getDeptStatList());
        vo.setTrend(getStatByTime("month"));

        redisTemplate.opsForValue().set(cacheKey, vo, CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return vo;
    }

    @Override
    public Map<String, Long> getStatByStatus() {
        List<Map<String, Object>> result = taskStatMapper.selectTaskCountByStatus();
        Map<String, Long> statusMap = new HashMap<>();
        for (Map<String, Object> item : result) {
            String status = String.valueOf(item.get("status"));
            Long count = ((Number) item.get("count")).longValue();
            statusMap.put(status, count);
        }
        return statusMap;
    }

    @Override
    public Map<String, Long> getStatByPriority() {
        List<Map<String, Object>> result = taskStatMapper.selectTaskCountByPriority();
        Map<String, Long> priorityMap = new HashMap<>();
        for (Map<String, Object> item : result) {
            String priority = String.valueOf(item.get("priority"));
            Long count = ((Number) item.get("count")).longValue();
            priorityMap.put(priority, count);
        }
        return priorityMap;
    }

    @Override
    public Object getStatByUser() {
        return getUserEfficiency(20);
    }

    @Override
    public Object getStatByDept() {
        return getDeptStatList();
    }

    private List<DeptStatVo> getDeptStatList() {
        List<Map<String, Object>> result = taskStatMapper.selectTaskCountByDept();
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
            result = taskStatMapper.selectTaskTrendByDay();
        } else if ("year".equalsIgnoreCase(timeType)) {
            result = taskStatMapper.selectTaskTrendByYear();
        } else {
            // 默认按月
            result = taskStatMapper.selectTaskTrendByMonth();
        }
        return convertToTrendList(result);
    }

    @Override
    public Object getOverdueStat() {
        return Map.of("overdueCount", getOverview().getOverdueCount());
    }

    @Override
    public List<UserEfficiencyVo> getUserEfficiency(Integer limit) {
        List<Map<String, Object>> result = taskStatMapper.selectUserEfficiency();
        List<UserEfficiencyVo> efficiencies = new java.util.ArrayList<>();
        int rank = 1;
        for (Map<String, Object> item : result) {
            if (rank > limit) break;
            UserEfficiencyVo vo = new UserEfficiencyVo();
            vo.setUserId(((Number) item.get("userId")).longValue());
            vo.setUserName((String) item.get("userName"));

            Object deptId = item.get("deptId");
            if (deptId != null) {
                vo.setDeptId(((Number) deptId).longValue());
            }
            Object deptName = item.get("deptName");
            if (deptName != null) {
                vo.setDeptName((String) deptName);
            }

            Object totalTaskCount = item.get("totalTaskCount");
            if (totalTaskCount != null) {
                vo.setTotalTaskCount(((Number) totalTaskCount).longValue());
            }
            Object completedTaskCount = item.get("completedTaskCount");
            if (completedTaskCount != null) {
                vo.setCompletedTaskCount(((Number) completedTaskCount).longValue());
            }
            Object overdueTaskCount = item.get("overdueTaskCount");
            if (overdueTaskCount != null) {
                vo.setOverdueTaskCount(((Number) overdueTaskCount).longValue());
            }
            Object avgCompleteTime = item.get("avgCompleteTime");
            if (avgCompleteTime != null) {
                vo.setAvgCompleteTime(BigDecimal.valueOf(((Number) avgCompleteTime).doubleValue())
                    .setScale(2, RoundingMode.HALF_UP));
            }

            if (vo.getTotalTaskCount() > 0) {
                BigDecimal completionRate = BigDecimal.valueOf(vo.getCompletedTaskCount())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(vo.getTotalTaskCount()), 2, RoundingMode.HALF_UP);
                vo.setCompletionRate(completionRate);
            }

            vo.setEfficiencyScore(BigDecimal.valueOf(rank));
            efficiencies.add(vo);
            rank++;
        }
        return efficiencies;
    }

    @Override
    public List<TeamWorkloadVo> getTeamWorkload() {
        List<Map<String, Object>> result = taskStatMapper.selectTeamWorkload();
        List<TeamWorkloadVo> workloads = new java.util.ArrayList<>();
        for (Map<String, Object> item : result) {
            TeamWorkloadVo vo = new TeamWorkloadVo();
            Object deptId = item.get("deptId");
            if (deptId != null) {
                vo.setDeptId(((Number) deptId).longValue());
            }
            vo.setDeptName((String) item.get("deptName"));

            Object memberCount = item.get("memberCount");
            if (memberCount != null) {
                vo.setMemberCount(((Number) memberCount).intValue());
            }
            Object totalTaskCount = item.get("totalTaskCount");
            if (totalTaskCount != null) {
                vo.setTotalTaskCount(((Number) totalTaskCount).longValue());
            }
            Object inProgressCount = item.get("inProgressCount");
            if (inProgressCount != null) {
                vo.setInProgressCount(((Number) inProgressCount).longValue());
            }
            Object completedCount = item.get("completedCount");
            if (completedCount != null) {
                vo.setCompletedCount(((Number) completedCount).longValue());
            }
            Object overdueCount = item.get("overdueCount");
            if (overdueCount != null) {
                vo.setOverdueCount(((Number) overdueCount).longValue());
            }

            if (vo.getMemberCount() > 0) {
                BigDecimal avgWorkload = BigDecimal.valueOf(vo.getTotalTaskCount())
                    .divide(BigDecimal.valueOf(vo.getMemberCount()), 2, RoundingMode.HALF_UP);
                vo.setAvgWorkload(avgWorkload);
            }

            vo.setWorkloadLevel("normal");
            workloads.add(vo);
        }
        return workloads;
    }

    private List<TrendVo> convertToTrendList(List<Map<String, Object>> result) {
        List<TrendVo> trends = new java.util.ArrayList<>();
        for (Map<String, Object> item : result) {
            TrendVo trend = new TrendVo();
            trend.setDate((String) item.get("date"));
            Object count = item.get("count");
            if (count != null) {
                trend.setCount(((Number) count).longValue());
            }
            trends.add(trend);
        }
        return trends;
    }
}
