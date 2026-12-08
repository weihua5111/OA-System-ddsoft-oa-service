package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.*;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 用餐管理REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/meal")
@Tag(name = "用餐管理", description = "用餐管理相关接口")
@SaCheckLogin
public class MealController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取用餐配置
     */
    @GetMapping("/config")
    @Operation(summary = "获取用餐配置", description = "获取用餐截止时间等配置信息")
    public R<MealConfigDTO> getMealConfig() {
        log.info("获取用餐配置");
        MealConfigDTO config = homeDashboardAppService.getMealConfig();
        return R.ok(config);
    }

    /**
     * 获取今日订餐状态
     */
    @GetMapping("/today")
    @Operation(summary = "获取今日订餐状态", description = "获取当前用户今日午餐和晚餐的订餐状态")
    public R<MealTodayDTO> getTodayMeal() {
        log.info("获取今日订餐状态");
        MealTodayDTO today = homeDashboardAppService.getTodayMeal();
        return R.ok(today);
    }

    /**
     * 提交订餐
     *
     * @param request 订餐请求
     */
    @PostMapping("/order")
    @Operation(summary = "提交订餐", description = "提交午餐或晚餐的订餐/取消订餐")
    public R<MealOrderResultDTO> submitMealOrder(@RequestBody MealOrderRequest request) {
        log.info("提交订餐: type={}, status={}", request.getType(), request.getStatus());
        MealOrderResultDTO result = homeDashboardAppService.submitMealOrder(request);
        return R.ok(result);
    }

    /**
     * 获取用餐统计
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取用餐统计", description = "获取今日用餐统计数据")
    public R<MealStatisticsDTO> getMealStatistics() {
        log.info("获取用餐统计");
        MealStatisticsDTO statistics = homeDashboardAppService.getMealStatistics();
        return R.ok(statistics);
    }
}
