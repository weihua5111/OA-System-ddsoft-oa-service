package org.flowengine.bi.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.application.service.BiAggregationService;
import org.flowengine.bi.domain.vo.*;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * BI聚合数据Controller
 * <p>
 * 通过BiAggregationService提供解耦后的BI聚合数据接口。
 * 所有接口返回BI专属的VO/DTO，不直接暴露业务模块的PO/Entity。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/bi/aggregation")
@RequiredArgsConstructor
@Tag(name = "BI聚合数据接口", description = "BI聚合数据接口 - 解耦业务模块")
public class BiAggregationController {

    private final BiAggregationService aggregationService;

    // ========== 项目聚合接口 ==========

    /**
     * 获取项目汇总信息
     */
    @GetMapping("/project/{id}")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取项目汇总信息", description = "获取指定项目的BI汇总信息")
    public R<BiProjectSummaryVO> getProjectSummary(
            @Parameter(description = "项目ID") @PathVariable Long id) {
        return R.ok(aggregationService.getProjectSummary(id));
    }

    /**
     * 获取项目列表(分页)
     */
    @GetMapping("/project/list")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取项目列表", description = "获取项目列表(分页)")
    public R<Map<String, Object>> getProjectList(
            @Parameter(description = "项目名称") @RequestParam(required = false) String projectName,
            @Parameter(description = "项目状态") @RequestParam(required = false) String status,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNo,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") Integer pageSize) {
        Map<String, Object> params = Map.of(
                "projectName", projectName != null ? projectName : "",
                "status", status != null ? status : "",
                "pageNo", pageNo,
                "pageSize", pageSize
        );
        return R.ok(aggregationService.getProjectList(params));
    }

    /**
     * 获取项目趋势
     */
    @GetMapping("/project/trend")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取项目趋势", description = "获取项目趋势数据")
    public R<List<TrendVo>> getProjectTrend(
            @Parameter(description = "时间类型: day/week/month/year") @RequestParam(defaultValue = "month") String timeType) {
        return R.ok(aggregationService.getProjectTrend(timeType));
    }

    /**
     * 获取项目排名
     */
    @GetMapping("/project/ranking")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取项目排名", description = "获取项目完成率排名")
    public R<List<ProjectRankingVo>> getProjectRanking(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "20") Integer limit) {
        return R.ok(aggregationService.getProjectRanking(limit));
    }

    // ========== 任务聚合接口 ==========

    /**
     * 获取任务汇总信息
     */
    @GetMapping("/task/{id}")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取任务汇总信息", description = "获取指定任务的BI汇总信息")
    public R<BiTaskSummaryVO> getTaskSummary(
            @Parameter(description = "任务ID") @PathVariable Long id) {
        return R.ok(aggregationService.getTaskSummary(id));
    }

    /**
     * 获取任务列表(分页)
     */
    @GetMapping("/task/list")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取任务列表", description = "获取任务列表(分页)")
    public R<Map<String, Object>> getTaskList(
            @Parameter(description = "任务标题") @RequestParam(required = false) String title,
            @Parameter(description = "任务状态") @RequestParam(required = false) String status,
            @Parameter(description = "执行人ID") @RequestParam(required = false) Long executorId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNo,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") Integer pageSize) {
        Map<String, Object> params = Map.of(
                "title", title != null ? title : "",
                "status", status != null ? status : "",
                "executorId", executorId != null ? executorId : 0L,
                "pageNo", pageNo,
                "pageSize", pageSize
        );
        return R.ok(aggregationService.getTaskList(params));
    }

    /**
     * 获取任务趋势
     */
    @GetMapping("/task/trend")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取任务趋势", description = "获取任务趋势数据")
    public R<List<TrendVo>> getTaskTrend(
            @Parameter(description = "时间类型: day/week/month/year") @RequestParam(defaultValue = "month") String timeType) {
        return R.ok(aggregationService.getTaskTrend(timeType));
    }

    /**
     * 获取个人效率分析
     */
    @GetMapping("/task/efficiency")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取个人效率分析", description = "获取个人任务效率分析数据")
    public R<List<UserEfficiencyVo>> getUserEfficiency(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "20") Integer limit) {
        return R.ok(aggregationService.getUserEfficiency(limit));
    }

    /**
     * 获取团队工作量分析
     */
    @GetMapping("/task/workload")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取团队工作量分析", description = "获取团队工作量分析数据")
    public R<List<TeamWorkloadVo>> getTeamWorkload() {
        return R.ok(aggregationService.getTeamWorkload());
    }

    // ========== 工作流聚合接口 ==========

    /**
     * 获取工作流任务汇总
     */
    @GetMapping("/workflow/task/{taskId}")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取工作流任务汇总", description = "获取指定工作流任务的BI汇总信息")
    public R<BiWorkflowTaskVO> getWorkflowTaskSummary(
            @Parameter(description = "工作流任务ID") @PathVariable String taskId) {
        return R.ok(aggregationService.getWorkflowTaskSummary(taskId));
    }

    /**
     * 获取工作流实例汇总
     */
    @GetMapping("/workflow/instance/{instanceId}")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取工作流实例汇总", description = "获取指定工作流实例的BI汇总信息")
    public R<BiWorkflowInstanceVO> getWorkflowInstanceSummary(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId) {
        return R.ok(aggregationService.getWorkflowInstanceSummary(instanceId));
    }

    /**
     * 获取工作流趋势
     */
    @GetMapping("/workflow/trend")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取工作流趋势", description = "获取工作流趋势数据")
    public R<List<TrendVo>> getWorkflowTrend(
            @Parameter(description = "时间类型: day/week/month/year") @RequestParam(defaultValue = "month") String timeType) {
        return R.ok(aggregationService.getWorkflowTrend(timeType));
    }

    /**
     * 获取工作流排名
     */
    @GetMapping("/workflow/ranking")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取工作流排名", description = "获取工作流统计排名")
    public R<List<WorkflowRankingVo>> getWorkflowRanking(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "20") Integer limit) {
        return R.ok(aggregationService.getWorkflowRanking(limit));
    }

    // ========== 部门聚合接口 ==========

    /**
     * 获取部门统计
     */
    @GetMapping("/dept/stat")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取部门统计", description = "获取指定类型的部门统计数据")
    public R<List<BiDeptStatVO>> getDeptStat(
            @Parameter(description = "统计类型: project/task/workflow") @RequestParam String type) {
        return R.ok(aggregationService.getDeptStat(type));
    }

    // ========== 仪表盘聚合接口 ==========

    /**
     * 获取BI仪表盘全局概览
     */
    @GetMapping("/dashboard")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取BI仪表盘全局概览", description = "获取完整仪表盘统计数据")
    public R<BiDashboardVo> getDashboard() {
        long startTime = System.currentTimeMillis();
        BiDashboardVo vo = aggregationService.getDashboard();
        log.info("[Performance] BI Dashboard loaded, cost={}ms", System.currentTimeMillis() - startTime);
        return R.ok(vo);
    }

    /**
     * 获取精简版仪表盘(移动端)
     */
    @GetMapping("/dashboard/compact")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取精简版仪表盘", description = "获取精简版仪表盘数据，适用于移动端")
    public R<BiDashboardVo> getCompactDashboard() {
        return R.ok(aggregationService.getCompactDashboard());
    }
}
