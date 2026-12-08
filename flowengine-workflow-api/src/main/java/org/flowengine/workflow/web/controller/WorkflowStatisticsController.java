package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceStatisticsDTO;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceStatisticsApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 流程报表统计控制器 - 兼容前端 /workflow/task/statistics/*
 *
 * 提供流程统计相关的接口，包括：
 * - 总体统计（待办、已办、发起等数量）
 * - 分类统计（按流程类型统计）
 * - 部门统计（按部门统计）
 * - 发起人统计
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/task/statistics", "/workflow/task/report", "/workflow/report"})
@Tag(name = "流程报表统计", description = "流程报表统计接口（兼容前端）")
@SaCheckLogin
public class WorkflowStatisticsController {

    private final ProcessInstanceStatisticsApplicationService statisticsService;
    private final ProcessInstanceApplicationService processInstanceService;
    // 原先本类还注入了 InstInfoMapper，自行调 countGroupBy* 取报表行。
    // 这三组报表已下沉到 ProcessInstanceStatisticsApplicationService（数据访问走 InstInfoRepository 端口），
    // 本层只做响应包装与异常兜底。

    /**
     * 获取流程总体统计 - 前端调用: GET /workflow/task/statistics/overview
     */
    @GetMapping("/overview")
    @Operation(summary = "获取流程总体统计")
    public R<Map<String, Object>> overview(@RequestParam(required = false) String userId) {
        log.info("[流程统计] overview userId={}", userId);
        Long resolvedUserId = resolveUserId(userId);
        if (resolvedUserId == null) {
            return R.fail("无法获取当前用户");
        }

        try {
            String userIdStr = String.valueOf(resolvedUserId);
            ProcessInstanceStatisticsDTO stats = statisticsService.countDoAndDealInstNum(userIdStr);

            Map<String, Object> result = new HashMap<>();
            result.put("todoCount", stats.getTodoCount() != null ? stats.getTodoCount() : 0);
            result.put("doneCount", stats.getDoneCount() != null ? stats.getDoneCount() : 0);
            result.put("myLaunchCount", stats.getMyStartCount() != null ? stats.getMyStartCount() : 0);
            result.put("runningCount", stats.getRunningCount() != null ? stats.getRunningCount() : 0);
            result.put("completedCount", stats.getCompletedCount() != null ? stats.getCompletedCount() : 0);
            result.put("totalCount", stats.getTotalCount() != null ? stats.getTotalCount() : 0);

            return R.ok(result);
        } catch (Exception e) {
            log.error("[流程统计] overview 失败: userId={}, err={}", resolvedUserId, e.getMessage());
            return R.fail("获取统计失败: " + e.getMessage());
        }
    }

    /**
     * 按流程分类统计 - 前端调用: GET /workflow/task/statistics/by-category
     */
    @GetMapping("/by-category")
    @Operation(summary = "按流程分类统计")
    public R<List<Map<String, Object>>> byCategory(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        log.info("[流程统计] byCategory userId={}, startDate={}, endDate={}", userId, startDate, endDate);

        try {
            List<Map<String, Object>> categoryData = statisticsService.reportGroupByProcKey();
            return R.ok(categoryData);
        } catch (Exception e) {
            log.error("[流程统计] byCategory 失败: err={}", e.getMessage());
            return R.ok(List.of());
        }
    }

    /**
     * 按部门统计 - 前端调用: GET /workflow/task/statistics/by-dept
     */
    @GetMapping("/by-dept")
    @Operation(summary = "按部门统计")
    public R<List<Map<String, Object>>> byDept(
            @RequestParam(required = false) String deptId) {
        log.info("[流程统计] byDept deptId={}", deptId);

        try {
            List<Map<String, Object>> deptData = statisticsService.reportGroupByDept();
            return R.ok(deptData);
        } catch (Exception e) {
            log.error("[流程统计] byDept 失败: err={}", e.getMessage());
            return R.ok(List.of());
        }
    }

    /**
     * 获取发起人统计 - 前端调用: GET /workflow/task/statistics/by-starter
     */
    @GetMapping("/by-starter")
    @Operation(summary = "按发起人统计")
    public R<List<Map<String, Object>>> byStarter(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        log.info("[流程统计] byStarter startDate={}, endDate={}", startDate, endDate);

        try {
            List<Map<String, Object>> starterData = statisticsService.reportGroupByStarter();
            return R.ok(starterData);
        } catch (Exception e) {
            log.error("[流程统计] byStarter 失败: err={}", e.getMessage());
            return R.ok(List.of());
        }
    }

    /**
     * 获取流程效率统计 - 前端调用: GET /workflow/task/statistics/efficiency
     */
    @GetMapping("/efficiency")
    @Operation(summary = "获取流程效率统计")
    public R<Map<String, Object>> efficiency(
            @RequestParam(required = false) String procKey,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        log.info("[流程统计] efficiency procKey={}, startDate={}, endDate={}", procKey, startDate, endDate);

        try {
            Map<String, Object> result = new HashMap<>();

            // 获取总体统计
            ProcessInstanceStatisticsDTO overallStats = statisticsService.countDoAndDealInstNumOverall();
            result.put("totalCount", overallStats.getTotalCount() != null ? overallStats.getTotalCount() : 0);
            result.put("runningCount", overallStats.getRunningCount() != null ? overallStats.getRunningCount() : 0);
            result.put("completedCount", overallStats.getCompletedCount() != null ? overallStats.getCompletedCount() : 0);
            result.put("terminatedCount", overallStats.getTerminatedCount() != null ? overallStats.getTerminatedCount() : 0);
            result.put("withdrawnCount", overallStats.getWithdrawnCount() != null ? overallStats.getWithdrawnCount() : 0);

            // 通过率
            double passRate = 0.0;
            if (overallStats.getTotalCount() != null && overallStats.getTotalCount() > 0) {
                long completed = overallStats.getCompletedCount() != null ? overallStats.getCompletedCount() : 0;
                passRate = (double) completed / overallStats.getTotalCount() * 100;
            }
            result.put("passRate", Math.round(passRate * 100.0) / 100.0);

            return R.ok(result);
        } catch (Exception e) {
            log.error("[流程统计] efficiency 失败: err={}", e.getMessage());
            return R.fail("获取效率统计失败: " + e.getMessage());
        }
    }

    /**
     * 获取当前用户ID
     */
    private Long resolveUserId(String userId) {
        if (userId != null && !userId.isBlank()) {
            try {
                return Long.parseLong(userId);
            } catch (NumberFormatException e) {
                log.warn("[流程统计] userId解析失败: {}", userId);
            }
        }
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            log.warn("[流程统计] 获取当前用户失败");
            return null;
        }
    }
}
