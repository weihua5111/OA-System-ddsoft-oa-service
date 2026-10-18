package org.flowengine.report.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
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
 * <p><b>20261018 安全加固（F-11）</b>：本类 9 个端点此前零权限注解。
 * 复核确认 {@code flowengine-report-api} <b>当前并未被任何运行模块依赖</b>
 * （只有 {@code flowengine-archtest} 与根 pom 的 dependencyManagement 引用它），
 * 且 {@code ReportApplicationService} 只有接口、没有实现类——也就是说这组接口
 * 实际不会被 Spring 装配，属于未完成的脚手架代码，不是「线上可被匿名调用的洞」。
 *
 * <p>本次仍补齐权限码，理由不是「现在有洞」，而是「将来会变成洞」：
 * 一旦有人把该模块加进 server 的依赖、并补上 Service 实现，这 9 个端点会立刻
 * 以「登录即可增删改报表、执行任意数据查询」的形态上线。补注解的成本是 9 行，
 * 事后追查的成本是又一次审计。权限码未登记进 {@code sys_menu}，因此默认
 * fail-closed（除超级管理员外无人可用），正好符合「未启用模块不应被使用」的预期。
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

    @SaCheckPermission("report:report:add")
    @Operation(summary = "创建报表")
    @PostMapping
    public R<ReportVO> create(@Valid @RequestBody ReportRequestDTO request) {
        return reportService.create(request);
    }

    @SaCheckPermission("report:report:edit")
    @Operation(summary = "更新报表")
    @PutMapping("/{id}")
    public R<ReportVO> update(
            @Parameter(description = "报表ID") @PathVariable String id,
            @Valid @RequestBody ReportRequestDTO request) {
        request.setId(id);
        return reportService.update(request);
    }

    @SaCheckPermission("report:report:remove")
    @Operation(summary = "删除报表")
    @DeleteMapping("/{id}")
    public R<Void> delete(@Parameter(description = "报表ID") @PathVariable String id) {
        return reportService.delete(id);
    }

    @SaCheckPermission("report:report:query")
    @Operation(summary = "获取报表详情")
    @GetMapping("/{id}")
    public R<ReportVO> getDetail(@Parameter(description = "报表ID") @PathVariable String id) {
        return reportService.getDetail(id);
    }

    @SaCheckPermission("report:report:query")
    @Operation(summary = "分页查询报表")
    @GetMapping("/page")
    public R<List<ReportVO>> queryPage(@ModelAttribute ReportQueryDTO query) {
        return reportService.queryPage(query);
    }

    @SaCheckPermission("report:report:execute")
    @Operation(summary = "执行报表")
    @PostMapping("/{id}/execute")
    public R<ReportDataVO> execute(
            @Parameter(description = "报表ID") @PathVariable String id,
            @RequestBody ReportExecuteDTO params) {
        return reportService.execute(id, params);
    }

    @SaCheckPermission("report:report:export")
    @Operation(summary = "导出报表")
    @GetMapping("/{id}/export")
    public R<byte[]> export(
            @Parameter(description = "报表ID") @PathVariable String id,
            @ModelAttribute ReportExecuteDTO params,
            @Parameter(description = "导出格式: xlsx, pdf, csv") @RequestParam(defaultValue = "xlsx") String format) {
        return reportService.export(id, params, format);
    }

    @SaCheckPermission("report:report:schedule")
    @Operation(summary = "配置报表调度")
    @PutMapping("/{id}/schedule")
    public R<Void> schedule(
            @Parameter(description = "报表ID") @PathVariable String id,
            @Valid @RequestBody ScheduleRequestDTO schedule) {
        return reportService.schedule(id, schedule);
    }

    @SaCheckPermission("report:report:query")
    @Operation(summary = "获取执行历史")
    @GetMapping("/{id}/execution-history")
    public R<List<ReportExecutionVO>> getExecutionHistory(
            @Parameter(description = "报表ID") @PathVariable String id) {
        return reportService.getExecutionHistory(id);
    }
}