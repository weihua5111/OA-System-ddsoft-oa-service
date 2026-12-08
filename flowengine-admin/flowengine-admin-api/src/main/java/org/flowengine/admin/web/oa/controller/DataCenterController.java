package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.CategoryDTO;
import org.flowengine.admin.application.home.dto.DataCenterSummaryDTO;
import org.flowengine.admin.application.home.dto.TrendChartDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 数据中心REST API
 * 提供统计卡片汇总、趋势图、分类占比等数据接口
 *
 */
@Slf4j
@RestController("feDataCenterController")
@RequiredArgsConstructor
@Validated
@RequestMapping("/fe/oa/datacenter")
@Tag(name = "数据中心", description = "数据中心统计接口")
@SaCheckLogin
public class DataCenterController {

    private final HomeDashboardAppService dashboardAppService;

    @GetMapping("/summary")
    @Operation(summary = "获取统计卡片汇总", description = "获取任务统计和流程统计汇总数据")
    public R<DataCenterSummaryDTO> getSummary(
            @Parameter(description = "时间范围: week/month/quarter/year")
            @RequestParam(defaultValue = "month") String timeRange) {
        log.info("获取统计卡片汇总: timeRange={}", timeRange);
        DataCenterSummaryDTO summary = dashboardAppService.getDataCenterSummary(timeRange);
        return R.ok(summary);
    }

    @GetMapping("/trend")
    @Operation(summary = "获取趋势数据", description = "获取柱状图趋势数据")
    public R<TrendChartDTO> getTrend(
            @Parameter(description = "时间范围: week/month/quarter")
            @RequestParam(defaultValue = "week") String timeRange) {
        log.info("获取趋势数据: timeRange={}", timeRange);
        TrendChartDTO trend = dashboardAppService.getDataCenterTrend(timeRange);
        return R.ok(trend);
    }

    @GetMapping("/category")
    @Operation(summary = "获取分类占比", description = "获取饼图分类占比数据")
    public R<List<CategoryDTO>> getCategory() {
        log.info("获取分类占比");
        List<CategoryDTO> categories = dashboardAppService.getDataCenterCategory();
        return R.ok(categories);
    }
}
