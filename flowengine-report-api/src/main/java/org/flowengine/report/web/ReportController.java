package org.flowengine.report.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.result.R;
import org.flowengine.report.application.dto.*;
import org.flowengine.report.application.service.ReportApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 报表管理 Controller
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Tag(name = "报表管理", description = "报表的创建、执行、导出等功能")
@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportApplicationService reportService;

    @Operation(summary = "创建报表")
    @PostMapping
    public R<ReportVO> create(@Valid @RequestBody ReportRequestDTO request) {
        return reportService.create(request);
    }

    @Operation(summary = "更新报表")
    @PutMapping("/{id}")
    public R<ReportVO> update(
            @Parameter(description = "报表ID") @PathVariable String id,
            @Valid @RequestBody ReportRequestDTO request) {
        request.setId(id);
        return reportService.update(request);
    }

    @Operation(summary = "删除报表")
    @DeleteMapping("/{id}")
    public R<Void> delete(@Parameter(description = "报表ID") @PathVariable String id) {
        return reportService.delete(id);
    }

    @Operation(summary = "获取报表详情")
    @GetMapping("/{id}")
    public R<ReportVO> getDetail(@Parameter(description = "报表ID") @PathVariable String id) {
        return reportService.getDetail(id);
    }

    @Operation(summary = "分页查询报表")
    @GetMapping("/page")
    public R<List<ReportVO>> queryPage(@ModelAttribute ReportQueryDTO query) {
        return reportService.queryPage(query);
    }

    @Operation(summary = "执行报表")
    @PostMapping("/{id}/execute")
    public R<ReportDataVO> execute(
            @Parameter(description = "报表ID") @PathVariable String id,
            @RequestBody ReportExecuteDTO params) {
        return reportService.execute(id, params);
    }

    @Operation(summary = "导出报表")
    @GetMapping("/{id}/export")
    public R<byte[]> export(
            @Parameter(description = "报表ID") @PathVariable String id,
            @ModelAttribute ReportExecuteDTO params,
            @Parameter(description = "导出格式: xlsx, pdf, csv") @RequestParam(defaultValue = "xlsx") String format) {
        return reportService.export(id, params, format);
    }

    @Operation(summary = "配置报表调度")
    @PutMapping("/{id}/schedule")
    public R<Void> schedule(
            @Parameter(description = "报表ID") @PathVariable String id,
            @Valid @RequestBody ScheduleRequestDTO schedule) {
        return reportService.schedule(id, schedule);
    }

    @Operation(summary = "获取执行历史")
    @GetMapping("/{id}/execution-history")
    public R<List<ReportExecutionVO>> getExecutionHistory(
            @Parameter(description = "报表ID") @PathVariable String id) {
        return reportService.getExecutionHistory(id);
    }
}