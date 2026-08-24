package org.flowengine.bi.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.domain.vo.BiWorkflowStatVo;
import org.flowengine.bi.domain.vo.EfficiencyVo;
import org.flowengine.bi.domain.vo.TrendVo;
import org.flowengine.bi.domain.vo.WorkflowRankingVo;
import org.flowengine.bi.service.BiWorkflowService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * BI流程统计Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/bi/workflow/stat")
@RequiredArgsConstructor
@Tag(name = "BI流程统计接口", description = "流程统计数据接口")
public class BiWorkflowController {

    private final BiWorkflowService workflowService;

    /**
     * 获取流程总览
     */
    @GetMapping("/overview")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取流程总览", description = "获取流程统计数据总览")
    public R<BiWorkflowStatVo> getOverview() {
        long startTime = System.currentTimeMillis();
        BiWorkflowStatVo vo = workflowService.getOverview();
        log.info("[Performance] Workflow stat overview loaded, cost={}ms", System.currentTimeMillis() - startTime);
        return R.ok(vo);
    }

    /**
     * 按流程类型统计
     */
    @GetMapping("/byType")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按流程类型统计", description = "按流程类型分组统计")
    public R<Object> getStatByType() {
        Object stat = workflowService.getStatByType();
        return R.ok(stat);
    }

    /**
     * 按部门统计
     */
    @GetMapping("/byDept")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按部门统计", description = "按部门分组统计")
    public R<Object> getStatByDept() {
        Object stat = workflowService.getStatByDept();
        return R.ok(stat);
    }

    /**
     * 效率分析
     */
    @GetMapping("/efficiency")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "效率分析", description = "获取流程处理效率分析数据")
    public R<EfficiencyVo> getEfficiency() {
        EfficiencyVo stat = workflowService.getEfficiency();
        return R.ok(stat);
    }

    /**
     * 平均处理时间
     */
    @GetMapping("/avgTime")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "平均处理时间", description = "获取流程平均处理时间")
    public R<Object> getAvgProcessTime(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String processDefinitionId) {
        Object stat = workflowService.getAvgProcessTime(processDefinitionId);
        return R.ok(stat);
    }

    /**
     * 趋势分析
     */
    @GetMapping("/trend")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "趋势分析", description = "流程趋势分析")
    public R<List<TrendVo>> getTrend(
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        List<TrendVo> trend = workflowService.getTrend(startDate, endDate);
        return R.ok(trend);
    }

    /**
     * 流程排名
     */
    @GetMapping("/ranking")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "流程排名", description = "流程统计排名")
    public R<List<WorkflowRankingVo>> getRanking(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "20") Integer limit) {
        List<WorkflowRankingVo> ranking = workflowService.getRanking(limit);
        return R.ok(ranking);
    }
}
