package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.HighPerformanceDiagnosticService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 高性能系统诊断控制器
 * 支持高并发(3000+ TPS)的轻量级诊断接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/diagnostic")
@Tag(name = "系统诊断", description = "高性能系统诊断接口 - 支持3000+TPS")
@SaCheckLogin
public class WorkflowDiagnosticController {

    private final HighPerformanceDiagnosticService diagnosticService;

    @GetMapping("/report")
    @Operation(summary = "诊断报告", description = "生成完整系统诊断报告 - 异步执行")
    public R<CompletableFuture<Map<String, Object>>> generateDiagnosticReport() {
        log.info("开始生成诊断报告");
        CompletableFuture<Map<String, Object>> future = diagnosticService.generateDiagnosticReport();
        return R.ok(future);
    }

    @GetMapping("/hotspots")
    @Operation(summary = "热点分析", description = "获取高频操作热点分析")
    public R<Map<String, Object>> getHotspotsAnalysis() {
        log.debug("获取热点分析");
        try {
            var report = diagnosticService.generateDiagnosticReport().get();
            Object hotspots = report != null ? report.get("hotspots") : null;
            return R.ok(Map.of("hotspots", hotspots != null ? hotspots : Map.of()));
        } catch (Exception e) {
            log.error("获取热点分析失败", e);
            return R.ok(Map.of("hotspots", Map.of()));
        }
    }

    @GetMapping("/suggestions")
    @Operation(summary = "性能建议", description = "获取自动生成的性能优化建议")
    public R<Map<String, Object>> getSuggestions() {
        log.debug("获取性能建议");
        try {
            var report = diagnosticService.generateDiagnosticReport().get();
            Object suggestions = report != null ? report.get("suggestions") : null;
            return R.ok(Map.of("suggestions", suggestions != null ? suggestions : Map.of()));
        } catch (Exception e) {
            log.error("获取性能建议失败", e);
            return R.ok(Map.of("suggestions", Map.of()));
        }
    }

    @GetMapping("/overview")
    @Operation(summary = "系统概览", description = "获取系统概览信息")
    public R<Map<String, Object>> getSystemOverview() {
        log.debug("获取系统概览");
        try {
            var report = diagnosticService.generateDiagnosticReport().get();
            Object overview = report != null ? report.get("systemOverview") : null;
            return R.ok(Map.of("overview", overview != null ? overview : Map.of()));
        } catch (Exception e) {
            log.error("获取系统概览失败", e);
            return R.ok(Map.of("overview", Map.of()));
        }
    }

    @GetMapping("/bottlenecks")
    @Operation(summary = "瓶颈分析", description = "获取系统瓶颈分析")
    public R<Map<String, Object>> getBottlenecks() {
        log.debug("获取瓶颈分析");
        try {
            var report = diagnosticService.generateDiagnosticReport().get();
            Object bottlenecks = report != null ? report.get("bottlenecks") : null;
            return R.ok(Map.of("bottlenecks", bottlenecks != null ? bottlenecks : Map.of()));
        } catch (Exception e) {
            log.error("获取瓶颈分析失败", e);
            return R.ok(Map.of("bottlenecks", Map.of()));
        }
    }

    @PostMapping("/reset")
    @Operation(summary = "重置诊断", description = "重置诊断统计数据")
    public R<String> resetDiagnostics() {
        log.info("重置诊断统计数据");
        diagnosticService.resetStats();
        return new R<>(R.SUCCESS_CODE, "重置成功", "重置成功");
    }
}
