package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.StepFormDataSourceDTO;
import org.flowengine.workflow.application.workflow.service.StepFormDataSourceService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 步骤表单数据源控制器 - 对应 flowsvc 的 StepFormDataSourceController
 *
 * <p><b>20261018 安全加固（M-02）</b>：本控制器此前零权限注解，任意登录用户即可
 * 「保存一段任意 SQL → 按 ID 执行 → 原样取回结果」，等价于全库可读的 SQL 执行器
 * （详见 {@code docs/20261017-后端全面安全审计报告-合并版-v2.md} M-02）。
 * 现按「设计期 / 运行期」拆分权限：
 * <ul>
 *   <li>写操作（save / batch-save / delete）→ {@code workflow:datasource:edit}，
 *       只有流程设计者需要；</li>
 *   <li>读操作（list / proc-list / query）→ {@code workflow:datasource:query}，
 *       表单设计器的预览与取数需要。</li>
 * </ul>
 * 权限点由 {@code db/migration/20261018_workflow_datasource_permissions.sql} 登记，
 * 并自动授予「已有流程建模权限」的角色，避免上线后设计者全员 403。
 *
 * <p>SQL / URL 本身的安全性由应用层校验（{@code SqlSelectGuard} / {@code SsrfGuard}）
 * 兜底，权限码只解决「谁能配置」。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/step-datasource")
@Tag(name = "步骤表单数据源管理", description = "步骤表单数据源相关接口")
public class StepFormDataSourceController {

    private final StepFormDataSourceService dataSourceService;

    @GetMapping("/list")
    @Operation(summary = "获取数据源列表", description = "根据步骤ID获取数据源列表")
    @SaCheckPermission("workflow:datasource:query")
    public R<List<StepFormDataSourceDTO>> getDataSources(
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        return R.ok(dataSourceService.getDataSourcesByStepId(stepId));
    }

    @GetMapping("/proc-list")
    @Operation(summary = "获取流程数据源列表", description = "根据流程ID获取所有数据源")
    @SaCheckPermission("workflow:datasource:query")
    public R<List<StepFormDataSourceDTO>> getDataSourcesByProc(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        return R.ok(dataSourceService.getDataSourcesByProcId(procId));
    }

    @GetMapping("/query")
    @Operation(summary = "查询数据", description = "根据数据源配置查询数据")
    @SaCheckPermission("workflow:datasource:query")
    public R<List<Map<String, Object>>> queryData(
            @Parameter(description = "数据源ID") @RequestParam String dataSourceId,
            @Parameter(description = "查询参数") @RequestParam Map<String, Object> params) {
        log.info("查询数据源: dataSourceId={}", dataSourceId);
        return R.ok(dataSourceService.queryDataSource(dataSourceId, params));
    }

    @PostMapping("/save")
    @Operation(summary = "保存数据源", description = "保存或更新数据源")
    @SaCheckPermission("workflow:datasource:edit")
    public R<String> saveDataSource(@Validated @RequestBody StepFormDataSourceDTO dto) {
        log.info("保存数据源: stepId={}", dto.getStepId());
        dataSourceService.saveDataSource(dto);
        return new R<>(R.SUCCESS_CODE, "保存成功", "保存成功");
    }

    @PostMapping("/batch-save")
    @Operation(summary = "批量保存数据源", description = "批量保存步骤的数据源")
    @SaCheckPermission("workflow:datasource:edit")
    public R<String> batchSaveDataSource(
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Validated @RequestBody List<StepFormDataSourceDTO> dataSources) {
        log.info("批量保存数据源: stepId={}", stepId);
        dataSourceService.batchSaveDataSource(stepId, dataSources);
        return new R<>(R.SUCCESS_CODE, "保存成功", "保存成功");
    }

    @DeleteMapping("/{dataSourceId}")
    @Operation(summary = "删除数据源", description = "删除指定的数据源")
    @SaCheckPermission("workflow:datasource:edit")
    public R<String> deleteDataSource(
            @Parameter(description = "数据源ID") @PathVariable String dataSourceId) {
        dataSourceService.deleteDataSource(dataSourceId);
        return new R<>(R.SUCCESS_CODE, "删除成功", "删除成功");
    }
}
