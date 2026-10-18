package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.impl.WorkflowLogServiceImpl;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 工作流日志管理控制器
 *
 * <p>提供日志监控、配置、分析等23个接口。
 *
 * <p>接口分类:
 * <ul>
 *   <li>9.1 日志控制 (9个接口)</li>
 *   <li>9.2 新日志监控 (5个接口)</li>
 *   <li>9.3 压缩日志 (3个接口)</li>
 *   <li>9.4 日志监控 (2个接口)</li>
 *   <li>9.5 性能日志 (2个接口)</li>
 *   <li>9.6 业务日志 (2个接口)</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/log", "/workflow/workflow/log"})
@Tag(name = "日志管理", description = "工作流日志管理接口 - 支持日志监控、配置和分析")
public class WorkflowLogController {

    private final WorkflowLogServiceImpl workflowLogService;

    // ==================== 9.1 日志控制 (9个接口) ====================

    /**
     * 获取日志状态
     */
    @GetMapping("/admin/status")
    @Operation(summary = "获取日志状态", description = "获取当前日志配置状态")
    public R<Map<String, Object>> getLogStatus() {
        log.debug("获取日志状态");
        return R.ok(workflowLogService.getLogStatus());
    }

    @GetMapping("/list")
    @Operation(summary = "流程日志列表(兼容)")
    public R<Map<String, Object>> listLogs(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String instId,
            @RequestParam(required = false) String procId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {
        List<Map<String, Object>> list = "business".equalsIgnoreCase(type)
                ? workflowLogService.getBusinessLogs()
                : workflowLogService.getNewLogs();
        
        if (instId != null && !instId.isBlank()) {
            list = list.stream()
                    .filter(log -> instId.equals(log.get("instId")))
                    .toList();
        }
        if (procId != null && !procId.isBlank()) {
            list = list.stream()
                    .filter(log -> procId.equals(log.get("procId")))
                    .toList();
        }
        
        return R.ok(Map.of(
                "list", list, 
                "total", list.size(), 
                "page", page, 
                "size", size,
                "type", type == null ? "all" : type
        ));
    }

    @GetMapping("/export")
    @Operation(summary = "导出流程日志(兼容)")
    public R<Map<String, Object>> exportLogs(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String format) {
        return R.ok(Map.of(
                "success", true, 
                "type", type == null ? "all" : type, 
                "format", format == null ? "excel" : format,
                "message", "导出任务已创建"
        ));
    }

    @GetMapping("/detail/{logId}")
    @Operation(summary = "获取日志详情(兼容)")
    public R<Map<String, Object>> getLogDetail(@PathVariable String logId) {
        return R.ok(workflowLogService.getLogDetail(logId));
    }

    @PostMapping("/filter")
    @Operation(summary = "过滤日志(兼容)")
    public R<Map<String, Object>> filterLogs(@RequestBody Map<String, Object> filter) {
        List<Map<String, Object>> list = workflowLogService.filterLogs(filter);
        return R.ok(Map.of("list", list, "total", list.size()));
    }

    /**
     * 获取日志使用情况
     */
    @GetMapping("/admin/usage")
    @Operation(summary = "获取日志使用", description = "获取日志文件使用统计")
    public R<Map<String, Object>> getLogUsage() {
        log.debug("获取日志使用情况");
        return R.ok(workflowLogService.getLogUsage());
    }

    /**
     * 启用日志(按时间秒)
     */
    @PostMapping("/admin/enable")
    @Operation(summary = "启用日志", description = "启用日志记录(按时间秒)")
    public R<Map<String, Object>> enableLog(
            @Parameter(description = "持续秒数") @RequestParam(required = false) Integer seconds) {
        // 20261017-R2B(R2-051)：启停审计/性能日志属管理操作，system:log:manage 未注册，内联管理员守卫
        assertLogManageAdmin();
        log.info("启用日志, seconds={}", seconds);
        return R.ok(workflowLogService.enableLog(seconds));
    }

    /**
     * 禁用日志
     */
    @PostMapping("/admin/disable")
    @Operation(summary = "禁用日志", description = "禁用日志记录")
    public R<Map<String, Object>> disableLog() {
        // 20261017-R2B(R2-051)：禁用日志属管理操作，内联管理员守卫
        assertLogManageAdmin();
        log.info("禁用日志");
        return R.ok(workflowLogService.disableLog());
    }

    /**
     * 设置业务日志
     */
    @PostMapping("/admin/business")
    @Operation(summary = "设置业务日志", description = "配置业务日志模块和级别")
    public R<Map<String, Object>> setBusinessLog(
            @Parameter(description = "模块名称") @RequestParam String module,
            @Parameter(description = "日志级别") @RequestParam String level) {
        // 20261017-R2B(R2-051)：配置业务日志属管理操作，内联管理员守卫
        assertLogManageAdmin();
        log.info("设置业务日志, module={}, level={}", module, level);
        return R.ok(workflowLogService.setBusinessLog(module, level));
    }

    /**
     * 获取业务日志状态
     */
    @GetMapping("/admin/business/status")
    @Operation(summary = "获取业务日志状态", description = "获取业务日志配置状态")
    public R<Map<String, Object>> getBusinessLogStatus() {
        log.debug("获取业务日志状态");
        return R.ok(workflowLogService.getBusinessLogStatus());
    }

    /**
     * 设置性能日志
     */
    @PostMapping("/admin/performance")
    @Operation(summary = "设置性能日志", description = "配置性能日志模块和级别")
    public R<Map<String, Object>> setPerformanceLog(
            @Parameter(description = "模块名称") @RequestParam String module,
            @Parameter(description = "日志级别") @RequestParam String level) {
        // 20261017-R2B(R2-051)：配置性能日志属管理操作，内联管理员守卫
        assertLogManageAdmin();
        log.info("设置性能日志, module={}, level={}", module, level);
        return R.ok(workflowLogService.setPerformanceLog(module, level));
    }

    /**
     * 20261017-R2B(R2-051)：日志启停/配置管理，system:log:manage 未注册，内联管理员守卫。
     */
    private void assertLogManageAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限管理日志配置，请联系管理员");
        }
    }

    /**
     * 获取性能日志状态
     */
    @GetMapping("/admin/performance/status")
    @Operation(summary = "获取性能日志状态", description = "获取性能日志配置状态")
    public R<Map<String, Object>> getPerformanceLogStatus() {
        log.debug("获取性能日志状态");
        return R.ok(workflowLogService.getPerformanceLogStatus());
    }

    // ==================== 9.2 新日志监控 (5个接口) ====================

    /**
     * 获取新日志列表
     */
    @GetMapping("/new")
    @Operation(summary = "获取新日志", description = "获取日志目录下的日志文件列表")
    public R<List<Map<String, Object>>> getNewLogs() {
        log.debug("获取新日志列表");
        return R.ok(workflowLogService.getNewLogs());
    }

    /**
     * 获取日志内容
     */
    @GetMapping("/new/{fileName}")
    @Operation(summary = "获取日志内容", description = "根据文件名获取日志文件内容")
    public R<Map<String, Object>> getLogContent(
            @Parameter(description = "文件名") @PathVariable String fileName) {
        log.debug("获取日志内容, fileName={}", fileName);
        return R.ok(workflowLogService.getNewLogContent(fileName));
    }

    /**
     * 获取今日日志
     */
    @GetMapping("/new/today")
    @Operation(summary = "获取今日日志", description = "获取当天的日志内容")
    public R<List<Map<String, Object>>> getTodayLog() {
        log.debug("获取今日日志");
        return R.ok(workflowLogService.getTodayLogs());
    }

    /**
     * 获取日志配置
     */
    @GetMapping("/config")
    @Operation(summary = "获取日志配置", description = "获取当前日志配置信息")
    public R<Map<String, Object>> getLogConfig() {
        log.debug("获取日志配置");
        return R.ok(workflowLogService.getLogConfig());
    }

    /**
     * 获取日志趋势
     */
    @GetMapping("/trend")
    @Operation(summary = "获取日志趋势", description = "获取日志增长趋势数据")
    public R<Map<String, Object>> getLogTrend() {
        log.debug("获取日志趋势");
        return R.ok(workflowLogService.getLogTrend());
    }

    // ==================== 9.3 压缩日志 (3个接口) ====================

    /**
     * 获取压缩日志列表
     */
    @GetMapping("/compressed")
    @Operation(summary = "获取压缩日志", description = "获取压缩日志文件列表")
    public R<List<Map<String, Object>>> getCompressedLogs() {
        log.debug("获取压缩日志列表");
        return R.ok(workflowLogService.getCompressedLogs());
    }

    /**
     * 获取压缩日志内容
     */
    @GetMapping("/compressed/{fileName}")
    @Operation(summary = "获取压缩日志内容", description = "读取压缩日志文件内容")
    public R<Map<String, Object>> getCompressedLogContent(
            @Parameter(description = "文件名") @PathVariable String fileName) {
        log.debug("获取压缩日志内容, fileName={}", fileName);
        return R.ok(workflowLogService.getCompressedLogContent(fileName));
    }

    /**
     * 获取压缩日志列表详情
     */
    @GetMapping("/compressed/list")
    @Operation(summary = "获取压缩日志列表", description = "获取压缩日志文件详细信息")
    public R<List<Map<String, Object>>> getCompressedLogList() {
        log.debug("获取压缩日志列表详情");
        return R.ok(workflowLogService.getCompressedLogList());
    }

    // ==================== 9.4 日志监控 (2个接口) ====================

    /**
     * 获取业务日志
     */
    @GetMapping("/business")
    @Operation(summary = "获取业务日志", description = "获取业务相关日志")
    public R<Map<String, Object>> getBusinessLogs(
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        log.debug("获取业务日志列表, page={}, pageSize={}, size={}, startTime={}, endTime={}", page, pageSize, size, startTime, endTime);
        List<Map<String, Object>> rows = workflowLogService.getBusinessLogs();
        int actualSize = resolvePageSize(pageSize, size);
        return R.ok(buildPagedResult(rows, page, actualSize));
    }

    /**
     * 获取日志分析
     */
    @GetMapping("/analysis")
    @Operation(summary = "获取日志分析", description = "获取日志分析统计")
    public R<Map<String, Object>> getLogAnalysis() {
        log.debug("获取日志分析");
        return R.ok(workflowLogService.getLogAnalysis());
    }

    // ==================== 9.5 性能日志 (2个接口) ====================

    /**
     * 获取性能日志列表
     */
    @GetMapping("/performance")
    @Operation(summary = "获取性能日志", description = "获取性能相关日志列表")
    public R<Map<String, Object>> getPerformanceLogs(
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        log.debug("获取性能日志列表, page={}, pageSize={}, size={}, startTime={}, endTime={}", page, pageSize, size, startTime, endTime);
        List<Map<String, Object>> rows = workflowLogService.getPerformanceLogs();
        int actualSize = resolvePageSize(pageSize, size);
        return R.ok(buildPagedResult(rows, page, actualSize));
    }

    /**
     * 获取性能日志内容
     */
    @GetMapping("/performance/{fileName}")
    @Operation(summary = "获取性能日志内容", description = "根据文件名获取性能日志内容")
    public R<Map<String, Object>> getPerformanceLogContent(
            @Parameter(description = "文件名") @PathVariable String fileName) {
        log.debug("获取性能日志内容, fileName={}", fileName);
        return R.ok(workflowLogService.getPerformanceLogContent(fileName));
    }

    // ==================== 9.6 业务日志 (2个接口) ====================

    /**
     * 获取业务日志列表
     */
    @GetMapping("/business/list")
    @Operation(summary = "获取业务日志列表", description = "获取业务日志文件列表")
    public R<List<Map<String, Object>>> getBusinessLogList() {
        log.debug("获取业务日志列表");
        return R.ok(workflowLogService.getBusinessLogsAlt());
    }

    /**
     * 获取业务日志内容
     */
    @GetMapping("/business/{fileName}")
    @Operation(summary = "获取业务日志内容", description = "根据文件名获取业务日志内容")
    public R<Map<String, Object>> getBusinessLogContent(
            @Parameter(description = "文件名") @PathVariable String fileName) {
        log.debug("获取业务日志内容, fileName={}", fileName);
        return R.ok(workflowLogService.getBusinessLogContent(fileName));
    }

    /**
     * 兼容旧端 pageSize / size 双参数，优先 pageSize。
     */
    private int resolvePageSize(Integer pageSize, Integer size) {
        Integer resolved = pageSize != null ? pageSize : size;
        if (resolved == null || resolved <= 0) {
            return 20;
        }
        return resolved;
    }

    /**
     * 兼容旧端 rows+total 与新端 list+total 双字段返回。
     */
    private Map<String, Object> buildPagedResult(List<Map<String, Object>> sourceRows, Integer page, Integer pageSize) {
        List<Map<String, Object>> rows = sourceRows == null ? Collections.emptyList() : sourceRows;
        int currentPage = page == null || page <= 0 ? 1 : page;
        int fromIndex = Math.min((currentPage - 1) * pageSize, rows.size());
        int toIndex = Math.min(fromIndex + pageSize, rows.size());
        List<Map<String, Object>> pageRows = rows.subList(fromIndex, toIndex);

        return Map.of(
                "rows", pageRows,
                "list", pageRows,
                "total", rows.size(),
                "page", currentPage,
                "pageSize", pageSize
        );
    }
}
