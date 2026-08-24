package org.flowengine.bi.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.bi.domain.vo.BiExportTaskVo;
import org.flowengine.bi.service.BiExportService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import java.util.List;
import java.util.Map;

/**
 * BI导出Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/bi/export")
@RequiredArgsConstructor
@Tag(name = "BI导出接口", description = "BI报表导出接口")
public class BiExportController {

    private final BiExportService exportService;

    /**
     * 导出Excel
     */
    @PostMapping("/excel")
    @SaCheckPermission("bi:export:export")
    @Operation(summary = "导出Excel", description = "同步导出Excel报表")
    public R<Map<String, Object>> exportExcel(@RequestBody Map<String, Object> params) {
        long startTime = System.currentTimeMillis();
        Map<String, Object> result = exportService.exportExcel(params);
        log.info("[Performance] Excel export completed, cost={}ms", System.currentTimeMillis() - startTime);
        return R.ok(result);
    }

    /**
     * 导出PDF
     */
    @PostMapping("/pdf")
    @SaCheckPermission("bi:export:export")
    @Operation(summary = "导出PDF", description = "同步导出PDF报表")
    public R<Map<String, Object>> exportPdf(@RequestBody Map<String, Object> params) {
        long startTime = System.currentTimeMillis();
        Map<String, Object> result = exportService.exportPdf(params);
        log.info("[Performance] PDF export completed, cost={}ms", System.currentTimeMillis() - startTime);
        return R.ok(result);
    }

    /**
     * 异步导出
     */
    @PostMapping("/async")
    @SaCheckPermission("bi:export:export")
    @Operation(summary = "异步导出", description = "异步导出报表，返回任务ID")
    public R<Long> exportAsync(@RequestBody Map<String, Object> params) {
        Long userId = getCurrentUserId();
        String userName = getCurrentUserName();
        Long taskId = exportService.exportAsync(params, userId, userName);
        return R.ok(taskId);
    }

    /**
     * 查询导出任务状态
     */
    @GetMapping("/task/{taskId}")
    @SaCheckPermission("bi:export:view")
    @Operation(summary = "查询导出任务状态", description = "查询异步导出任务状态")
    public R<BiExportTaskVo> getTaskStatus(
            @Parameter(description = "任务ID") @PathVariable Long taskId) {
        BiExportTaskVo task = exportService.getTaskStatus(taskId);
        return R.ok(task);
    }

    /**
     * 下载导出文件
     */
    @GetMapping("/download/{taskId}")
    @SaCheckPermission("bi:export:download")
    @Operation(summary = "下载导出文件", description = "下载已完成的导出文件")
    public RedirectView downloadFile(
            @Parameter(description = "任务ID") @PathVariable Long taskId,
            HttpServletResponse response) {
        Long userId = getCurrentUserId();
        String filePath = exportService.downloadFile(taskId, userId);
        return new RedirectView("/api/bi/export/file?path=" + filePath);
    }

    /**
     * 获取导出历史
     */
    @GetMapping("/history")
    @SaCheckPermission("bi:export:view")
    @Operation(summary = "获取导出历史", description = "获取当前用户的导出历史记录")
    public R<List<BiExportTaskVo>> getExportHistory(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNo,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") Integer pageSize) {
        Long userId = getCurrentUserId();
        List<BiExportTaskVo> history = exportService.getExportHistory(userId, pageNo, pageSize);
        return R.ok(history);
    }

    /**
     * 删除导出任务
     */
    @DeleteMapping("/task/{taskId}")
    @SaCheckPermission("bi:export:delete")
    @Operation(summary = "删除导出任务", description = "删除指定的导出任务")
    public R<Void> deleteTask(
            @Parameter(description = "任务ID") @PathVariable Long taskId) {
        Long userId = getCurrentUserId();
        exportService.deleteTask(taskId, userId);
        return R.ok();
    }

    private Long getCurrentUserId() {
        try {
            Object loginId = StpUtil.getLoginId();
            if (loginId instanceof Long) {
                return (Long) loginId;
            } else if (loginId instanceof String) {
                return Long.parseLong((String) loginId);
            }
            return Long.parseLong(loginId.toString());
        } catch (Exception e) {
            return 1L;
        }
    }

    private String getCurrentUserName() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "系统用户";
        }
    }
}
