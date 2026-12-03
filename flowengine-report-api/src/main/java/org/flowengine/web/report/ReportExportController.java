package org.flowengine.web.report;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.report.dto.ReportExportRequestDTO;
import org.flowengine.application.report.dto.ReportExportResponseDTO;
import org.flowengine.application.report.service.ReportExportApplicationService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 报表导出控制器
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/report/export")
@Tag(name = "报表导出管理", description = "报表导出管理接口")
@SaCheckLogin
public class ReportExportController {

    private final ReportExportApplicationService reportExportApplicationService;

    /**
     * 创建导出任务
     */
    @PostMapping
    @Operation(summary = "创建导出任务", description = "创建一个报表导出任务")
    public R<ReportExportResponseDTO> createExportTask(@Validated @RequestBody ReportExportRequestDTO request) {
        Long userId = getCurrentUserId();
        String userName = getCurrentUserName();
        ReportExportResponseDTO result = reportExportApplicationService.createExportTask(request, userId, userName);

        // 异步执行导出
        reportExportApplicationService.executeExport(result.getExportId());

        return R.ok(result);
    }

    /**
     * 查询导出状态
     */
    @GetMapping("/{exportId}/status")
    @Operation(summary = "查询导出状态", description = "查询导出任务的状态")
    public R<ReportExportResponseDTO> getExportStatus(
            @Parameter(description = "导出记录ID") @PathVariable Long exportId) {
        ReportExportResponseDTO result = reportExportApplicationService.getExportStatus(exportId);
        return R.ok(result);
    }

    /**
     * 获取下载URL
     */
    @GetMapping("/{exportId}/download")
    @Operation(summary = "获取下载URL", description = "获取导出文件的下载URL")
    public R<String> getDownloadUrl(
            @Parameter(description = "导出记录ID") @PathVariable Long exportId) {
        String downloadUrl = reportExportApplicationService.getDownloadUrl(exportId);
        return R.ok("获取成功", downloadUrl);
    }

    /**
     * 获取当前登录用户ID
     */
    private Long getCurrentUserId() {
        try {
            return Long.valueOf(StpUtil.getLoginId().toString());
        } catch (Exception e) {
            return 1L;
        }
    }

    /**
     * 获取当前登录用户名
     */
    private String getCurrentUserName() {
        try {
            return StpUtil.getLoginId().toString();
        } catch (Exception e) {
            return "admin";
        }
    }
}