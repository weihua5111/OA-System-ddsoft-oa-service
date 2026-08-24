package org.flowengine.bi.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.domain.vo.BiDashboardVo;
import org.flowengine.bi.service.BiDashboardService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * BI仪表盘Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/bi/dashboard")
@RequiredArgsConstructor
@Tag(name = "BI仪表盘接口", description = "BI仪表盘统计接口")
public class BiDashboardController {

    private final BiDashboardService dashboardService;

    /**
     * 获取全局概览数据
     */
    @GetMapping("/overview")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取全局概览数据", description = "获取仪表盘全局统计数据")
    public R<BiDashboardVo> getOverview() {
        long startTime = System.currentTimeMillis();
        BiDashboardVo vo = dashboardService.getOverview();
        log.info("[Performance] Dashboard overview loaded, cost={}ms", System.currentTimeMillis() - startTime);
        return R.ok(vo);
    }

    /**
     * 获取精简版概览(移动端)
     */
    @GetMapping("/compact")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取精简版概览", description = "获取精简版仪表盘数据，适用于移动端")
    public R<BiDashboardVo> getCompactOverview() {
        BiDashboardVo vo = dashboardService.getCompactOverview();
        return R.ok(vo);
    }

    /**
     * 获取项目统计概览
     */
    @GetMapping("/project")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取项目统计概览", description = "获取项目统计数据")
    public R<BiDashboardVo> getProjectOverview() {
        BiDashboardVo vo = dashboardService.getProjectOverview();
        return R.ok(vo);
    }

    /**
     * 获取任务统计概览
     */
    @GetMapping("/task")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取任务统计概览", description = "获取任务统计数据")
    public R<BiDashboardVo> getTaskOverview() {
        BiDashboardVo vo = dashboardService.getTaskOverview();
        return R.ok(vo);
    }

    /**
     * 获取流程统计概览
     */
    @GetMapping("/workflow")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取流程统计概览", description = "获取流程统计数据")
    public R<BiDashboardVo> getWorkflowOverview() {
        BiDashboardVo vo = dashboardService.getWorkflowOverview();
        return R.ok(vo);
    }

    /**
     * 获取趋势数据
     */
    @GetMapping("/trend")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取趋势数据", description = "获取项目/任务/流程的趋势数据")
    public R<Object> getTrend(
            @Parameter(description = "趋势类型: project/task/workflow") @RequestParam String type,
            @Parameter(description = "时间范围: day/week/month/year") @RequestParam(defaultValue = "month") String timeRange) {
        Object trend = dashboardService.getTrend(type, timeRange);
        return R.ok(trend);
    }

    /**
     * 获取排名数据
     */
    @GetMapping("/ranking")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取排名数据", description = "获取项目/任务/流程的排名数据")
    public R<Object> getRanking(
            @Parameter(description = "排名类型: project/task/workflow") @RequestParam String type,
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "10") Integer limit) {
        Object ranking = dashboardService.getRanking(type, limit);
        return R.ok(ranking);
    }
}
