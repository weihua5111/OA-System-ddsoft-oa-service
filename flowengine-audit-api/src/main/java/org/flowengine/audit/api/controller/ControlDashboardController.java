package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.dashboard.DashboardCoverageDto;
import org.flowengine.audit.application.dto.dashboard.DashboardDeficiencyDto;
import org.flowengine.audit.application.dto.dashboard.DashboardHeatmapDto;
import org.flowengine.audit.application.dto.dashboard.DashboardOverviewDto;
import org.flowengine.audit.application.dto.dashboard.DashboardTrendDto;
import org.flowengine.audit.application.service.ControlDashboardService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内控看板接口（BE-W01-12）：总览卡片 / 热力图 / 覆盖率 / 缺陷分布 / 趋势 / 刷新预热。
 * 权限码统一 `audit:dashboard:query`；数据为只读聚合，仅 refresh 写操作留痕。
 */
@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/audit/v1/control/dashboard")
public class ControlDashboardController {

    private final ControlDashboardService dashboardService;

    /** 总览汇总卡片（9 卡片 + 热力图 + 趋势取数口径同源）。 */
    @SaCheckPermission("audit:dashboard:query")
    @GetMapping("/overview")
    public R<DashboardOverviewDto> overview() {
        return R.ok(dashboardService.overview());
    }

    /** 风险 5×5 热力图；type=inherent（固有，默认）| residual（剩余）。 */
    @SaCheckPermission("audit:dashboard:query")
    @GetMapping("/heatmap")
    public R<DashboardHeatmapDto> heatmap(@RequestParam(defaultValue = "inherent") String type) {
        return R.ok(dashboardService.heatmap(type));
    }

    /** 控制覆盖率：按风险维度分组 + 总体口径 + 无控制风险清单。 */
    @SaCheckPermission("audit:dashboard:query")
    @GetMapping("/coverage")
    public R<DashboardCoverageDto> coverage() {
        return R.ok(dashboardService.coverage());
    }

    /** 缺陷分布：等级 / 来源 / 单位 / 状态 + 整改率 + 超期数。 */
    @SaCheckPermission("audit:dashboard:query")
    @GetMapping("/deficiency")
    public R<DashboardDeficiencyDto> deficiency() {
        return R.ok(dashboardService.deficiency());
    }

    /** 趋势：近 N 个月，无数据月份补 0；months 默认 12，上限 36。 */
    @SaCheckPermission("audit:dashboard:query")
    @GetMapping("/trend")
    public R<DashboardTrendDto> trend(@RequestParam(defaultValue = "12") int months) {
        return R.ok(dashboardService.trend(months));
    }

    /** 刷新 / 预热读模型并写操作留痕；不修改任何业务数据。 */
    @SaCheckPermission("audit:dashboard:query")
    @PostMapping("/refresh")
    public R<DashboardOverviewDto> refresh() {
        return R.ok(dashboardService.refresh(AuditOperator.name()));
    }
}
