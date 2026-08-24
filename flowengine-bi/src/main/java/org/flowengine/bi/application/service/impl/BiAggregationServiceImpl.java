package org.flowengine.bi.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.application.service.BiAggregationService;
import org.flowengine.bi.domain.vo.*;
import org.flowengine.bi.service.BiProjectService;
import org.flowengine.bi.service.BiTaskService;
import org.flowengine.bi.service.BiWorkflowService;
import org.flowengine.common.monitor.resilience.ResilienceExecutor;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceStatisticsApplicationService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * BI聚合服务实现类 - 重构版
 * <p>
 * 通过Application Service接口访问业务模块数据，构建BI专属视图。
 * <p>
 * 解耦策略：
 * - 不直接持有业务模块的Mapper，仅通过业务API的Application Service接口获取数据
 * - 所有返回类型为BI专属的VO/DTO，不暴露业务PO
 * - 使用依赖注入而非硬编码SQL查询业务表
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BiAggregationServiceImpl implements BiAggregationService {

    private final BiProjectService projectService;
    private final BiTaskService taskService;
    private final BiWorkflowService workflowService;
    private final ProcessInstanceStatisticsApplicationService processStatisticsService;

    private static final String CACHE_KEY_PREFIX = "bi:aggregation:";
    private static final long CACHE_TTL_MINUTES = 5L;

    // ========== 项目聚合实现 ==========

    @Override
    public BiProjectSummaryVO getProjectSummary(Long projectId) {
        if (projectId == null) {
            return null;
        }

        BiProjectSummaryVO vo = new BiProjectSummaryVO();
        vo.setProjectId(projectId);

        BiProjectStatVo overview = projectService.getOverview();
        if (overview != null && overview.getTotalCount() != null) {
            vo.setTaskCount(overview.getTotalCount().intValue());
            vo.setCompletedCount(overview.getCompletedCount() != null ? overview.getCompletedCount().intValue() : 0);
            vo.setOverdueCount(overview.getDelayedCount() != null ? overview.getDelayedCount().intValue() : 0);
            if (overview.getCompletionRate() != null) {
                vo.setCompletionRate(overview.getCompletionRate().doubleValue());
                vo.setProgress(overview.getCompletionRate().intValue());
            }
        }

        vo.setWorkflowInstanceCount(0L);
        return vo;
    }

    @Override
    public Map<String, Object> getProjectList(Map<String, Object> params) {
        String projectName = (String) params.get("projectName");
        String status = (String) params.get("status");
        int pageNo = params.get("pageNo") != null ? (int) params.get("pageNo") : 1;
        int pageSize = params.get("pageSize") != null ? (int) params.get("pageSize") : 20;

        List<BiProjectSummaryVO> allProjects = buildProjectSummaryList();

        List<BiProjectSummaryVO> filtered = allProjects.stream()
                .filter(p -> projectName == null || projectName.isEmpty()
                        || (p.getProjectName() != null && p.getProjectName().contains(projectName)))
                .filter(p -> status == null || status.isEmpty() || Objects.equals(status, p.getStatus()))
                .collect(Collectors.toList());

        int total = filtered.size();
        int start = (pageNo - 1) * pageSize;
        int end = Math.min(start + pageSize, total);
        List<BiProjectSummaryVO> pageList = start < total ? filtered.subList(start, end) : Collections.emptyList();

        Map<String, Object> result = new HashMap<>();
        result.put("list", pageList);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Override
    public List<TrendVo> getProjectTrend(String timeType) {
        return projectService.getStatByTime(timeType);
    }

    @Override
    public List<ProjectRankingVo> getProjectRanking(Integer limit) {
        return projectService.getRanking(limit);
    }

    @Override
    public Map<String, Long> getProjectStatByStatus() {
        return projectService.getStatByStatus();
    }

    // ========== 任务聚合实现 ==========

    @Override
    public BiTaskSummaryVO getTaskSummary(Long taskId) {
        if (taskId == null) {
            return null;
        }

        BiTaskSummaryVO vo = new BiTaskSummaryVO();
        vo.setTaskId(taskId);
        vo.setOverdue(false);

        BiTaskStatVo overview = taskService.getOverview();
        if (overview != null) {
            vo.setTotalTaskCount(overview.getTotalCount() != null ? overview.getTotalCount() : 0L);
            vo.setCompletedCount(overview.getCompletedCount() != null ? overview.getCompletedCount() : 0L);
            vo.setOverdueCount(overview.getOverdueCount() != null ? overview.getOverdueCount() : 0L);

            if (overview.getTotalCount() != null && overview.getTotalCount() > 0
                    && overview.getCompletedCount() != null) {
                int progress = (int) (overview.getCompletedCount() * 100 / overview.getTotalCount());
                vo.setProgress(progress);
            }
            vo.setOverdue(overview.getOverdueCount() != null && overview.getOverdueCount() > 0);
        }

        return vo;
    }

    @Override
    public Map<String, Object> getTaskList(Map<String, Object> params) {
        String title = (String) params.get("title");
        String status = (String) params.get("status");
        Long executorId = params.get("executorId") != null ? ((Number) params.get("executorId")).longValue() : null;
        int pageNo = params.get("pageNo") != null ? (int) params.get("pageNo") : 1;
        int pageSize = params.get("pageSize") != null ? (int) params.get("pageSize") : 20;

        List<BiTaskSummaryVO> allTasks = buildTaskSummaryList();

        List<BiTaskSummaryVO> filtered = allTasks.stream()
                .filter(t -> title == null || title.isEmpty()
                        || (t.getTitle() != null && t.getTitle().contains(title)))
                .filter(t -> status == null || status.isEmpty() || Objects.equals(status, t.getStatus()))
                .filter(t -> executorId == null || Objects.equals(executorId, t.getExecutorId()))
                .collect(Collectors.toList());

        int total = filtered.size();
        int start = (pageNo - 1) * pageSize;
        int end = Math.min(start + pageSize, total);
        List<BiTaskSummaryVO> pageList = start < total ? filtered.subList(start, end) : Collections.emptyList();

        Map<String, Object> result = new HashMap<>();
        result.put("list", pageList);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Override
    public List<TrendVo> getTaskTrend(String timeType) {
        return taskService.getStatByTime(timeType);
    }

    @Override
    public List<UserEfficiencyVo> getUserEfficiency(Integer limit) {
        return taskService.getUserEfficiency(limit);
    }

    @Override
    public List<TeamWorkloadVo> getTeamWorkload() {
        return taskService.getTeamWorkload();
    }

    // ========== 工作流聚合实现 ==========

    @Override
    public BiWorkflowTaskVO getWorkflowTaskSummary(String taskId) {
        if (taskId == null || taskId.isEmpty()) {
            return null;
        }

        BiWorkflowTaskVO vo = new BiWorkflowTaskVO();
        vo.setTaskId(taskId);
        vo.setStatus("RUNNING");
        vo.setStatusText("进行中");
        return vo;
    }

    @Override
    public BiWorkflowInstanceVO getWorkflowInstanceSummary(String instanceId) {
        if (instanceId == null || instanceId.isEmpty()) {
            return null;
        }

        BiWorkflowInstanceVO vo = new BiWorkflowInstanceVO();
        vo.setInstanceId(instanceId);
        vo.setStatus("RUNNING");
        vo.setStatusText("运行中");
        return vo;
    }

    @Override
    public List<TrendVo> getWorkflowTrend(String timeType) {
        return workflowService.getTrend(null, null);
    }

    @Override
    public List<WorkflowRankingVo> getWorkflowRanking(Integer limit) {
        return workflowService.getRanking(limit);
    }

    // ========== 部门聚合实现 ==========

    @Override
    public List<BiDeptStatVO> getDeptStat(String type) {
        List<BiDeptStatVO> deptStats = new ArrayList<>();

        switch (type) {
            case "project" -> deptStats = convertProjectDeptStat();
            case "task" -> deptStats = convertTaskDeptStat();
            case "workflow" -> deptStats = convertWorkflowDeptStat();
        }

        int rank = 1;
        for (BiDeptStatVO dept : deptStats) {
            dept.setRank(rank++);
        }

        return deptStats;
    }

    // ========== 仪表盘聚合实现 ==========

    @Override
    public BiDashboardVo getDashboard() {
        long startTime = System.currentTimeMillis();

        // 并行查询三个统计维度，任一模块超时或异常不影响其他模块返回
        List<Supplier<BiProjectStatVo>> projectTasks = List.of(
                () -> projectService.getOverview()
        );
        List<Supplier<BiTaskStatVo>> taskTasks = List.of(
                () -> taskService.getOverview()
        );
        List<Supplier<BiWorkflowStatVo>> workflowTasks = List.of(
                () -> workflowService.getOverview()
        );

        List<BiProjectStatVo> projectResults = ResilienceExecutor.executeWithTimeout(
                projectTasks, 2, null, "BiAggregationService"
        );
        List<BiTaskStatVo> taskResults = ResilienceExecutor.executeWithTimeout(
                taskTasks, 2, null, "BiAggregationService"
        );
        List<BiWorkflowStatVo> workflowResults = ResilienceExecutor.executeWithTimeout(
                workflowTasks, 2, null, "BiAggregationService"
        );

        BiDashboardVo vo = new BiDashboardVo();
        vo.setProjectStat(projectResults.isEmpty() ? null : projectResults.get(0));
        vo.setTaskStat(taskResults.isEmpty() ? null : taskResults.get(0));
        vo.setWorkflowStat(workflowResults.isEmpty() ? null : workflowResults.get(0));

        long executionTime = System.currentTimeMillis() - startTime;
        log.debug("[BiAggregation] getDashboard 并行聚合完成, 执行时间={}ms", executionTime);
        return vo;
    }

    @Override
    public BiDashboardVo getCompactDashboard() {
        long startTime = System.currentTimeMillis();

        List<Supplier<BiProjectStatVo>> projectTasks = List.of(
                () -> projectService.getOverview()
        );
        List<Supplier<BiTaskStatVo>> taskTasks = List.of(
                () -> taskService.getOverview()
        );

        List<BiProjectStatVo> projectResults = ResilienceExecutor.executeWithTimeout(
                projectTasks, 2, null, "BiAggregationService"
        );
        List<BiTaskStatVo> taskResults = ResilienceExecutor.executeWithTimeout(
                taskTasks, 2, null, "BiAggregationService"
        );

        BiDashboardVo vo = new BiDashboardVo();
        vo.setProjectStat(projectResults.isEmpty() ? null : projectResults.get(0));
        vo.setTaskStat(taskResults.isEmpty() ? null : taskResults.get(0));

        long executionTime = System.currentTimeMillis() - startTime;
        log.debug("[BiAggregation] getCompactDashboard 并行聚合完成, 执行时间={}ms", executionTime);
        return vo;
    }

    // ========== 私有辅助方法 ==========

    private List<BiProjectSummaryVO> buildProjectSummaryList() {
        List<ProjectRankingVo> ranking = projectService.getRanking(20);
        List<BiProjectSummaryVO> projects = new ArrayList<>();

        int rank = 1;
        for (ProjectRankingVo item : ranking) {
            BiProjectSummaryVO vo = new BiProjectSummaryVO();
            vo.setProjectId(item.getProjectId());
            vo.setProjectName(item.getProjectName());
            vo.setLeaderName(item.getLeaderName());
            if (item.getCompletionRate() != null) {
                vo.setCompletionRate(item.getCompletionRate().doubleValue());
                vo.setProgress(item.getCompletionRate().intValue());
            }
            vo.setDelayedDays(item.getDelayedDays());
            vo.setOverdue(item.getDelayedDays() != null && item.getDelayedDays() > 0);
            vo.setRank(rank++);
            projects.add(vo);
        }

        return projects;
    }

    private List<BiTaskSummaryVO> buildTaskSummaryList() {
        List<TeamWorkloadVo> workload = taskService.getTeamWorkload();
        List<BiTaskSummaryVO> tasks = new ArrayList<>();

        for (TeamWorkloadVo item : workload) {
            BiTaskSummaryVO vo = new BiTaskSummaryVO();
            if (item.getDeptId() != null) {
                vo.setExecutorDeptId(item.getDeptId());
            }
            vo.setExecutorDeptName(item.getDeptName());
            vo.setTotalTaskCount(item.getTotalTaskCount() != null ? item.getTotalTaskCount() : 0L);
            vo.setCompletedCount(item.getCompletedCount() != null ? item.getCompletedCount() : 0L);
            vo.setOverdueCount(item.getOverdueCount() != null ? item.getOverdueCount() : 0L);
            vo.setOverdue(item.getOverdueCount() != null && item.getOverdueCount() > 0);
            tasks.add(vo);
        }

        return tasks;
    }

    private List<BiDeptStatVO> convertProjectDeptStat() {
        BiProjectStatVo overview = projectService.getOverview();
        List<BiDeptStatVO> deptStats = new ArrayList<>();

        if (overview != null && overview.getByDept() != null) {
            for (Object obj : overview.getByDept()) {
                if (obj instanceof org.flowengine.bi.domain.vo.DeptStatVo dept) {
                    BiDeptStatVO vo = new BiDeptStatVO();
                    vo.setDeptId(dept.getDeptId());
                    vo.setDeptName(dept.getDeptName());
                    vo.setCount(dept.getCount());
                    vo.setPercentage(dept.getPercentage());
                    deptStats.add(vo);
                }
            }
        }

        return deptStats;
    }

    private List<BiDeptStatVO> convertTaskDeptStat() {
        BiTaskStatVo overview = taskService.getOverview();
        List<BiDeptStatVO> deptStats = new ArrayList<>();

        if (overview != null && overview.getByDept() != null) {
            for (Object obj : overview.getByDept()) {
                if (obj instanceof org.flowengine.bi.domain.vo.DeptStatVo dept) {
                    BiDeptStatVO vo = new BiDeptStatVO();
                    vo.setDeptId(dept.getDeptId());
                    vo.setDeptName(dept.getDeptName());
                    vo.setCount(dept.getCount());
                    vo.setPercentage(dept.getPercentage());
                    deptStats.add(vo);
                }
            }
        }

        return deptStats;
    }

    private List<BiDeptStatVO> convertWorkflowDeptStat() {
        BiWorkflowStatVo overview = workflowService.getOverview();
        List<BiDeptStatVO> deptStats = new ArrayList<>();

        if (overview != null && overview.getByDept() != null) {
            for (Object obj : overview.getByDept()) {
                if (obj instanceof org.flowengine.bi.domain.vo.DeptStatVo dept) {
                    BiDeptStatVO vo = new BiDeptStatVO();
                    vo.setDeptId(dept.getDeptId());
                    vo.setDeptName(dept.getDeptName());
                    vo.setCount(dept.getCount());
                    vo.setPercentage(dept.getPercentage());
                    deptStats.add(vo);
                }
            }
        }

        return deptStats;
    }

    private String determineWorkloadLevel(Long todoCount, Long completedCount) {
        if (todoCount == null || completedCount == null) {
            return "normal";
        }
        long total = todoCount + completedCount;
        if (total == 0) {
            return "low";
        }
        double ratio = (double) todoCount / total;
        if (ratio < 0.3) {
            return "low";
        } else if (ratio < 0.6) {
            return "normal";
        } else if (ratio < 0.8) {
            return "high";
        } else {
            return "critical";
        }
    }
}
