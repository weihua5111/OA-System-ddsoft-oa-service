package org.flowengine.bi.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.domain.vo.BiTaskStatVo;
import org.flowengine.bi.domain.vo.TeamWorkloadVo;
import org.flowengine.bi.domain.vo.TrendVo;
import org.flowengine.bi.domain.vo.UserEfficiencyVo;
import org.flowengine.bi.service.BiTaskService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * BI任务统计Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/bi/task/stat")
@RequiredArgsConstructor
@Tag(name = "BI任务统计接口", description = "任务统计数据接口")
public class BiTaskController {

    private final BiTaskService taskService;

    /**
     * 获取任务总览
     */
    @GetMapping("/overview")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取任务总览", description = "获取任务统计数据总览")
    public R<BiTaskStatVo> getOverview() {
        long startTime = System.currentTimeMillis();
        BiTaskStatVo vo = taskService.getOverview();
        log.info("[Performance] Task stat overview loaded, cost={}ms", System.currentTimeMillis() - startTime);
        return R.ok(vo);
    }

    /**
     * 按状态统计
     */
    @GetMapping("/byStatus")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按状态统计", description = "按任务状态分组统计")
    public R<Map<String, Long>> getStatByStatus() {
        Map<String, Long> stat = taskService.getStatByStatus();
        return R.ok(stat);
    }

    /**
     * 按优先级统计
     */
    @GetMapping("/byPriority")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按优先级统计", description = "按任务优先级分组统计")
    public R<Map<String, Long>> getStatByPriority() {
        Map<String, Long> stat = taskService.getStatByPriority();
        return R.ok(stat);
    }

    /**
     * 按负责人统计
     */
    @GetMapping("/byUser")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按负责人统计", description = "按任务负责人分组统计")
    public R<Object> getStatByUser() {
        Object stat = taskService.getStatByUser();
        return R.ok(stat);
    }

    /**
     * 按部门统计
     */
    @GetMapping("/byDept")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按部门统计", description = "按部门分组统计")
    public R<Object> getStatByDept() {
        Object stat = taskService.getStatByDept();
        return R.ok(stat);
    }

    /**
     * 按时间统计
     */
    @GetMapping("/byTime")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按时间统计", description = "按时间维度统计任务趋势")
    public R<List<TrendVo>> getStatByTime(
            @Parameter(description = "时间类型: day/week/month/year") @RequestParam(defaultValue = "month") String timeType) {
        List<TrendVo> stat = taskService.getStatByTime(timeType);
        return R.ok(stat);
    }

    /**
     * 超期任务统计
     */
    @GetMapping("/overdue")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "超期任务统计", description = "获取超期任务统计数据")
    public R<Object> getOverdueStat() {
        Object stat = taskService.getOverdueStat();
        return R.ok(stat);
    }

    /**
     * 个人效率分析
     */
    @GetMapping("/userEfficiency")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "个人效率分析", description = "获取个人任务效率分析数据")
    public R<List<UserEfficiencyVo>> getUserEfficiency(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "20") Integer limit) {
        List<UserEfficiencyVo> stat = taskService.getUserEfficiency(limit);
        return R.ok(stat);
    }

    /**
     * 团队工作量分析
     */
    @GetMapping("/teamWorkload")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "团队工作量分析", description = "获取团队工作量分析数据")
    public R<List<TeamWorkloadVo>> getTeamWorkload() {
        List<TeamWorkloadVo> stat = taskService.getTeamWorkload();
        return R.ok(stat);
    }
}
