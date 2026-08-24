package org.flowengine.bi.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.domain.vo.BiProjectStatVo;
import org.flowengine.bi.domain.vo.ProjectRankingVo;
import org.flowengine.bi.domain.vo.TrendVo;
import org.flowengine.bi.service.BiProjectService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * BI项目统计Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/bi/project/stat")
@RequiredArgsConstructor
@Tag(name = "BI项目统计接口", description = "项目统计数据接口")
public class BiProjectController {

    private final BiProjectService projectService;

    /**
     * 获取项目总览
     */
    @GetMapping("/overview")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "获取项目总览", description = "获取项目统计数据总览")
    public R<BiProjectStatVo> getOverview() {
        long startTime = System.currentTimeMillis();
        BiProjectStatVo vo = projectService.getOverview();
        log.info("[Performance] Project stat overview loaded, cost={}ms", System.currentTimeMillis() - startTime);
        return R.ok(vo);
    }

    /**
     * 按状态统计
     */
    @GetMapping("/byStatus")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按状态统计", description = "按项目状态分组统计")
    public R<Map<String, Long>> getStatByStatus() {
        Map<String, Long> stat = projectService.getStatByStatus();
        return R.ok(stat);
    }

    /**
     * 按负责人统计
     */
    @GetMapping("/byUser")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按负责人统计", description = "按项目负责人分组统计")
    public R<Object> getStatByUser() {
        Object stat = projectService.getStatByUser();
        return R.ok(stat);
    }

    /**
     * 按部门统计
     */
    @GetMapping("/byDept")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按部门统计", description = "按部门分组统计")
    public R<Object> getStatByDept() {
        Object stat = projectService.getStatByDept();
        return R.ok(stat);
    }

    /**
     * 按时间统计
     */
    @GetMapping("/byTime")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "按时间统计", description = "按时间维度统计项目趋势")
    public R<List<TrendVo>> getStatByTime(
            @Parameter(description = "时间类型: day/week/month/year") @RequestParam(defaultValue = "month") String timeType) {
        List<TrendVo> stat = projectService.getStatByTime(timeType);
        return R.ok(stat);
    }

    /**
     * 趋势分析
     */
    @GetMapping("/trend")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "趋势分析", description = "项目趋势分析")
    public R<List<TrendVo>> getTrend(
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        List<TrendVo> trend = projectService.getTrend(startDate, endDate);
        return R.ok(trend);
    }

    /**
     * 项目排名
     */
    @GetMapping("/ranking")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "项目排名", description = "项目完成率排名")
    public R<List<ProjectRankingVo>> getRanking(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "20") Integer limit) {
        List<ProjectRankingVo> ranking = projectService.getRanking(limit);
        return R.ok(ranking);
    }

    /**
     * 项目明细列表
     */
    @GetMapping("/detail")
    @SaCheckPermission("bi:dashboard:view")
    @Operation(summary = "项目明细列表", description = "项目明细数据列表")
    public R<Object> getDetailList(
            @Parameter(description = "查询参数") @RequestParam Map<String, Object> params) {
        Object list = projectService.getDetailList(params);
        return R.ok(list);
    }
}
