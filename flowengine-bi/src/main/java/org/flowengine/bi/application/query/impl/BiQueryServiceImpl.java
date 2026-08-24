package org.flowengine.bi.application.query.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.application.query.BiQueryService;
import org.flowengine.bi.application.query.dto.ProjectStatQueryDTO;
import org.flowengine.bi.application.query.dto.TaskStatQueryDTO;
import org.flowengine.bi.application.query.dto.WorkflowStatQueryDTO;
import org.flowengine.bi.application.query.vo.ProjectStatQueryVO;
import org.flowengine.bi.application.query.vo.TaskStatQueryVO;
import org.flowengine.bi.application.query.vo.WorkflowStatQueryVO;
import org.flowengine.bi.domain.vo.DeptStatVo;
import org.flowengine.bi.domain.vo.ProjectRankingVo;
import org.flowengine.bi.domain.vo.TrendVo;
import org.flowengine.bi.domain.vo.UserEfficiencyVo;
import org.flowengine.bi.domain.vo.TeamWorkloadVo;
import org.flowengine.bi.domain.vo.WorkflowRankingVo;
import org.flowengine.bi.infrastructure.mapper.BiProjectStatMapper;
import org.flowengine.bi.infrastructure.mapper.BiTaskStatMapper;
import org.flowengine.bi.infrastructure.mapper.BiWorkflowStatMapper;
import org.flowengine.bi.service.BiProjectService;
import org.flowengine.bi.service.BiTaskService;
import org.flowengine.bi.service.BiWorkflowService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * BI 查询服务实现类
 * <p>
 * 通过持有 BI 专属 Mapper（BiTaskStatMapper / BiProjectStatMapper / BiWorkflowStatMapper）
 * 实现统计聚合查询，禁止持有业务表 Mapper，禁止使用 SELECT *。
 * <p>
 * 显式列名约束：
 * <ul>
 *   <li>BiTaskStatMapper 所有 @Select 均显式列出列名，不含 *</li>
 *   <li>BiProjectStatMapper 所有 @Select 均显式列出列名，不含 *</li>
 *   <li>BiWorkflowStatMapper 所有 @Select 均显式列出列名，不含 *</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BiQueryServiceImpl implements BiQueryService {

    // ========== BI 专属 Mapper（仅查统计相关列，不持有业务 Mapper） ==========

    private final BiTaskStatMapper taskStatMapper;
    private final BiProjectStatMapper projectStatMapper;
    private final BiWorkflowStatMapper workflowStatMapper;

    // ========== 业务聚合服务（通过 Application Service 接口访问，不直接持有业务 Mapper） ==========

    private final BiTaskService taskService;
    private final BiProjectService projectService;
    private final BiWorkflowService workflowService;

    // ========== 任务统计查询实现 ==========

    @Override
    public TaskStatQueryVO queryTaskStats(TaskStatQueryDTO queryDTO) {
        TaskStatQueryVO vo = new TaskStatQueryVO();

        // 基础计数
        vo.setTotalCount(queryTaskTotalCount());
        vo.setTodoCount(queryTodoTaskCount());
        vo.setInProgressCount(queryInProgressTaskCount());
        vo.setCompletedCount(queryCompletedTaskCount());
        vo.setOverdueCount(queryOverdueTaskCount());

        // 计算完成率
        if (vo.getTotalCount() != null && vo.getTotalCount() > 0 && vo.getCompletedCount() != null) {
            BigDecimal rate = BigDecimal.valueOf(vo.getCompletedCount())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(vo.getTotalCount()), 2, RoundingMode.HALF_UP);
            vo.setCompletionRate(rate);
        } else {
            vo.setCompletionRate(BigDecimal.ZERO);
        }

        // 维度聚合：按状态
        List<Map<String, Object>> byStatusRaw = taskStatMapper.selectTaskCountByStatus();
        if (byStatusRaw != null && !byStatusRaw.isEmpty()) {
            Map<String, Long> byStatus = new LinkedHashMap<>();
            for (Map<String, Object> row : byStatusRaw) {
                Object statusKey = row.get("status");
                Object countVal = row.get("count");
                byStatus.put(String.valueOf(statusKey),
                        countVal != null ? ((Number) countVal).longValue() : 0L);
            }
            vo.setByStatus(byStatus);
        }

        // 维度聚合：按优先级
        List<Map<String, Object>> byPriorityRaw = taskStatMapper.selectTaskCountByPriority();
        if (byPriorityRaw != null && !byPriorityRaw.isEmpty()) {
            Map<String, Long> byPriority = new LinkedHashMap<>();
            for (Map<String, Object> row : byPriorityRaw) {
                Object priorityKey = row.get("priority");
                Object countVal = row.get("count");
                byPriority.put(String.valueOf(priorityKey),
                        countVal != null ? ((Number) countVal).longValue() : 0L);
            }
            vo.setByPriority(byPriority);
        }

        // 维度聚合：按部门（Top10）
        List<Map<String, Object>> byDeptRaw = taskStatMapper.selectTaskCountByDept();
        if (byDeptRaw != null && !byDeptRaw.isEmpty()) {
            Long total = vo.getTotalCount() != null ? vo.getTotalCount() : 1L;
            List<TaskStatQueryVO.DeptStatItem> deptItems = byDeptRaw.stream().limit(10).map(row -> {
                TaskStatQueryVO.DeptStatItem item = new TaskStatQueryVO.DeptStatItem();
                item.setDeptId(toLong(row.get("deptId")));
                item.setDeptName(toStr(row.get("deptName")));
                item.setCount(toLong(row.get("count")));
                item.setPercentage(calcPercentage(item.getCount(), total));
                return item;
            }).collect(Collectors.toList());
            vo.setByDept(deptItems);
        }

        // 趋势数据
        List<TrendVo> trendRaw = taskService.getStatByTime(queryDTO != null ? queryDTO.getTimeType() : "month");
        if (trendRaw != null) {
            List<TaskStatQueryVO.TrendItem> trend = trendRaw.stream().map(t -> {
                TaskStatQueryVO.TrendItem item = new TaskStatQueryVO.TrendItem();
                item.setDate(t.getDate());
                item.setCount(t.getCount());
                item.setValue(t.getValue());
                item.setChainRate(t.getChainRate());
                item.setYearOnYearRate(t.getYearOnYearRate());
                return item;
            }).collect(Collectors.toList());
            vo.setTrend(trend);
        }

        // 任务排名（Top20）
        List<Map<String, Object>> rankingRaw = taskStatMapper.selectTaskRanking();
        if (rankingRaw != null && !rankingRaw.isEmpty()) {
            List<TaskStatQueryVO.TaskRankingItem> ranking = new ArrayList<>();
            int rank = 1;
            for (Map<String, Object> row : rankingRaw) {
                if (rank > 20) break;
                TaskStatQueryVO.TaskRankingItem item = new TaskStatQueryVO.TaskRankingItem();
                item.setUserId(toLong(row.get("userId")));
                item.setUserName(toStr(row.get("userName")));
                item.setCompletedCount(toLong(row.get("completedCount")));
                item.setOverdueCount(toLong(row.get("overdueCount")));
                item.setRank(rank++);
                ranking.add(item);
            }
            vo.setTaskRanking(ranking);
        }

        // 个人效率分析（Top50）
        List<UserEfficiencyVo> efficiencyRaw = taskService.getUserEfficiency(
                queryDTO != null && queryDTO.getLimit() != null ? queryDTO.getLimit() : 50);
        if (efficiencyRaw != null) {
            List<TaskStatQueryVO.UserEfficiencyItem> efficiency = efficiencyRaw.stream().map(e -> {
                TaskStatQueryVO.UserEfficiencyItem item = new TaskStatQueryVO.UserEfficiencyItem();
                item.setUserId(e.getUserId());
                item.setUserName(e.getUserName());
                item.setDeptId(e.getDeptId());
                item.setDeptName(e.getDeptName());
                item.setTotalTaskCount(e.getTotalTaskCount());
                item.setCompletedTaskCount(e.getCompletedTaskCount());
                item.setOverdueTaskCount(e.getOverdueTaskCount());
                item.setAvgCompleteTime(e.getAvgCompleteTime());
                item.setCompletionRate(e.getCompletionRate());
                item.setOnTimeRate(e.getOnTimeRate());
                item.setEfficiencyScore(e.getEfficiencyScore());
                return item;
            }).collect(Collectors.toList());
            vo.setUserEfficiency(efficiency);
        }

        // 团队工作量分析
        List<TeamWorkloadVo> workloadRaw = taskService.getTeamWorkload();
        if (workloadRaw != null) {
            List<TaskStatQueryVO.TeamWorkloadItem> workload = workloadRaw.stream().map(w -> {
                TaskStatQueryVO.TeamWorkloadItem item = new TaskStatQueryVO.TeamWorkloadItem();
                item.setDeptId(w.getDeptId());
                item.setDeptName(w.getDeptName());
                item.setMemberCount(w.getMemberCount());
                item.setTotalTaskCount(w.getTotalTaskCount());
                item.setInProgressCount(w.getInProgressCount());
                item.setCompletedCount(w.getCompletedCount());
                item.setOverdueCount(w.getOverdueCount());
                item.setAvgWorkload(w.getAvgWorkload());
                item.setWorkloadLevel(w.getWorkloadLevel());
                return item;
            }).collect(Collectors.toList());
            vo.setTeamWorkload(workload);
        }

        return vo;
    }

    @Override
    public Long queryTaskTotalCount() {
        return taskStatMapper.selectTaskTotalCount();
    }

    @Override
    public Long queryTodoTaskCount() {
        return taskStatMapper.selectTodoTaskCount();
    }

    @Override
    public Long queryInProgressTaskCount() {
        return taskStatMapper.selectInProgressTaskCount();
    }

    @Override
    public Long queryCompletedTaskCount() {
        return taskStatMapper.selectCompletedTaskCount();
    }

    @Override
    public Long queryOverdueTaskCount() {
        return taskStatMapper.selectOverdueTaskCount();
    }

    // ========== 项目统计查询实现 ==========

    @Override
    public ProjectStatQueryVO queryProjectStats(ProjectStatQueryDTO queryDTO) {
        ProjectStatQueryVO vo = new ProjectStatQueryVO();

        // 基础计数
        vo.setTotalCount(queryProjectTotalCount());
        vo.setDelayedCount(queryDelayedProjectCount());
        vo.setCompletedCount(queryCompletedProjectCount());

        // 计算完成率
        if (vo.getTotalCount() != null && vo.getTotalCount() > 0 && vo.getCompletedCount() != null) {
            BigDecimal rate = BigDecimal.valueOf(vo.getCompletedCount())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(vo.getTotalCount()), 2, RoundingMode.HALF_UP);
            vo.setCompletionRate(rate);
        } else {
            vo.setCompletionRate(BigDecimal.ZERO);
        }

        // 维度聚合：按状态
        List<Map<String, Object>> byStatusRaw = projectStatMapper.selectProjectCountByStatus();
        if (byStatusRaw != null && !byStatusRaw.isEmpty()) {
            Map<String, Long> byStatus = new LinkedHashMap<>();
            for (Map<String, Object> row : byStatusRaw) {
                Object statusKey = row.get("status");
                Object countVal = row.get("count");
                byStatus.put(String.valueOf(statusKey),
                        countVal != null ? ((Number) countVal).longValue() : 0L);
            }
            vo.setByStatus(byStatus);
            // 计算正常项目数（总数 - 延期 - 已完成）
            Long delayed = vo.getDelayedCount() != null ? vo.getDelayedCount() : 0L;
            Long completed = vo.getCompletedCount() != null ? vo.getCompletedCount() : 0L;
            Long total = vo.getTotalCount() != null ? vo.getTotalCount() : 0L;
            vo.setNormalCount(Math.max(0L, total - delayed - completed));
        }

        // 维度聚合：按部门（Top10）
        List<Map<String, Object>> byDeptRaw = projectStatMapper.selectProjectCountByDept();
        if (byDeptRaw != null && !byDeptRaw.isEmpty()) {
            Long total = vo.getTotalCount() != null ? vo.getTotalCount() : 1L;
            List<ProjectStatQueryVO.DeptStatItem> deptItems = byDeptRaw.stream().limit(10).map(row -> {
                ProjectStatQueryVO.DeptStatItem item = new ProjectStatQueryVO.DeptStatItem();
                item.setDeptId(toLong(row.get("deptId")));
                item.setDeptName(toStr(row.get("deptName")));
                item.setCount(toLong(row.get("count")));
                item.setPercentage(calcPercentage(item.getCount(), total));
                return item;
            }).collect(Collectors.toList());
            vo.setByDept(deptItems);
        }

        // 趋势数据
        List<TrendVo> trendRaw = projectService.getStatByTime(queryDTO != null ? queryDTO.getTimeType() : "month");
        if (trendRaw != null) {
            List<ProjectStatQueryVO.TrendItem> trend = trendRaw.stream().map(t -> {
                ProjectStatQueryVO.TrendItem item = new ProjectStatQueryVO.TrendItem();
                item.setDate(t.getDate());
                item.setCount(t.getCount());
                item.setValue(t.getValue());
                item.setChainRate(t.getChainRate());
                item.setYearOnYearRate(t.getYearOnYearRate());
                return item;
            }).collect(Collectors.toList());
            vo.setTrend(trend);
        }

        // 项目排名（Top20）
        List<ProjectRankingVo> rankingRaw = projectService.getRanking(
                queryDTO != null && queryDTO.getLimit() != null ? queryDTO.getLimit() : 20);
        if (rankingRaw != null) {
            List<ProjectStatQueryVO.ProjectRankingItem> ranking = new ArrayList<>();
            int rank = 1;
            for (ProjectRankingVo r : rankingRaw) {
                if (rank > 20) break;
                ProjectStatQueryVO.ProjectRankingItem item = new ProjectStatQueryVO.ProjectRankingItem();
                item.setProjectId(r.getProjectId());
                item.setProjectName(r.getProjectName());
                item.setLeaderName(r.getLeaderName());
                item.setCompletionRate(r.getCompletionRate());
                item.setDelayedDays(r.getDelayedDays());
                item.setRank(rank++);
                ranking.add(item);
            }
            vo.setRanking(ranking);
        }

        return vo;
    }

    @Override
    public Long queryProjectTotalCount() {
        return projectStatMapper.selectProjectTotalCount();
    }

    @Override
    public Long queryDelayedProjectCount() {
        return projectStatMapper.selectDelayedProjectCount();
    }

    @Override
    public Long queryCompletedProjectCount() {
        return projectStatMapper.selectCompletedProjectCount();
    }

    // ========== 工作流统计查询实现 ==========

    @Override
    public WorkflowStatQueryVO queryWorkflowStats(WorkflowStatQueryDTO queryDTO) {
        WorkflowStatQueryVO vo = new WorkflowStatQueryVO();

        // 基础计数
        vo.setTotalCount(queryWorkflowTotalCount());
        vo.setRunningCount(queryRunningWorkflowCount());
        vo.setCompletedCount(queryCompletedWorkflowCount());
        vo.setCancelledCount(queryCancelledWorkflowCount());

        // 维度聚合：按流程类型（Top10）
        List<Map<String, Object>> byTypeRaw = workflowStatMapper.selectWorkflowCountByType();
        if (byTypeRaw != null && !byTypeRaw.isEmpty()) {
            Map<String, Long> byType = new LinkedHashMap<>();
            for (Map<String, Object> row : byTypeRaw) {
                Object nameKey = row.get("processName");
                Object countVal = row.get("count");
                byType.put(toStr(nameKey),
                        countVal != null ? ((Number) countVal).longValue() : 0L);
            }
            vo.setByType(byType);
        }

        // 维度聚合：按部门（Top10）
        List<Map<String, Object>> byDeptRaw = workflowStatMapper.selectWorkflowCountByDept();
        if (byDeptRaw != null && !byDeptRaw.isEmpty()) {
            Long total = vo.getTotalCount() != null ? vo.getTotalCount() : 1L;
            List<WorkflowStatQueryVO.DeptStatItem> deptItems = byDeptRaw.stream().limit(10).map(row -> {
                WorkflowStatQueryVO.DeptStatItem item = new WorkflowStatQueryVO.DeptStatItem();
                item.setDeptId(toLong(row.get("deptId")));
                item.setDeptName(toStr(row.get("deptName")));
                item.setCount(toLong(row.get("count")));
                item.setPercentage(calcPercentage(item.getCount(), total));
                return item;
            }).collect(Collectors.toList());
            vo.setByDept(deptItems);
        }

        // 趋势数据
        List<TrendVo> trendRaw = workflowService.getTrend(null, null);
        if (trendRaw != null) {
            List<WorkflowStatQueryVO.TrendItem> trend = trendRaw.stream().map(t -> {
                WorkflowStatQueryVO.TrendItem item = new WorkflowStatQueryVO.TrendItem();
                item.setDate(t.getDate());
                item.setCount(t.getCount());
                item.setValue(t.getValue());
                item.setChainRate(t.getChainRate());
                item.setYearOnYearRate(t.getYearOnYearRate());
                return item;
            }).collect(Collectors.toList());
            vo.setTrend(trend);
        }

        // 流程效率数据
        Map<String, Object> efficiencyRaw = workflowStatMapper.selectWorkflowEfficiency();
        if (efficiencyRaw != null && !efficiencyRaw.isEmpty()) {
            vo.setAvgProcessTime(toDecimal(efficiencyRaw.get("avgProcessTime")));
            vo.setMinProcessTime(toDecimal(efficiencyRaw.get("minProcessTime")));
            vo.setMaxProcessTime(toDecimal(efficiencyRaw.get("maxProcessTime")));
        }

        // 流程排名（Top20）
        List<WorkflowRankingVo> rankingRaw = workflowService.getRanking(
                queryDTO != null && queryDTO.getLimit() != null ? queryDTO.getLimit() : 20);
        if (rankingRaw != null) {
            List<WorkflowStatQueryVO.WorkflowRankingItem> ranking = new ArrayList<>();
            int rank = 1;
            for (WorkflowRankingVo r : rankingRaw) {
                if (rank > 20) break;
                WorkflowStatQueryVO.WorkflowRankingItem item = new WorkflowStatQueryVO.WorkflowRankingItem();
                item.setProcessDefinitionId(r.getProcessDefinitionId());
                item.setProcessName(r.getProcessName());
                item.setStartCount(r.getStartCount());
                item.setAvgProcessTime(r.getAvgProcessTime());
                item.setCompletionRate(r.getCompletionRate());
                item.setRank(rank++);
                ranking.add(item);
            }
            vo.setRanking(ranking);
        }

        return vo;
    }

    @Override
    public Long queryWorkflowTotalCount() {
        return workflowStatMapper.selectWorkflowTotalCount();
    }

    @Override
    public Long queryRunningWorkflowCount() {
        return workflowStatMapper.selectRunningWorkflowCount();
    }

    @Override
    public Long queryCompletedWorkflowCount() {
        return workflowStatMapper.selectCompletedWorkflowCount();
    }

    @Override
    public Long queryCancelledWorkflowCount() {
        return workflowStatMapper.selectCancelledWorkflowCount();
    }

    // ========== 私有工具方法 ==========

    private Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String toStr(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private BigDecimal toDecimal(Object value) {
        if (value == null) return null;
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return BigDecimal.valueOf(((Number) value).doubleValue());
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Double calcPercentage(Long count, Long total) {
        if (count == null || total == null || total == 0) return 0.0;
        return BigDecimal.valueOf(count)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
