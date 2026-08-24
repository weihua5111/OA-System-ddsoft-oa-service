package org.flowengine.workflow.web.controller;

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
    public R<List<StepFormDataSourceDTO>> getDataSources(
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        return R.ok(dataSourceService.getDataSourcesByStepId(stepId));
    }

    @GetMapping("/proc-list")
    @Operation(summary = "获取流程数据源列表", description = "根据流程ID获取所有数据源")
    public R<List<StepFormDataSourceDTO>> getDataSourcesByProc(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        return R.ok(dataSourceService.getDataSourcesByProcId(procId));
    }

    @GetMapping("/query")
    @Operation(summary = "查询数据", description = "根据数据源配置查询数据")
    public R<List<Map<String, Object>>> queryData(
            @Parameter(description = "数据源ID") @RequestParam String dataSourceId,
            @Parameter(description = "查询参数") @RequestParam Map<String, Object> params) {
        log.info("查询数据源: dataSourceId={}", dataSourceId);
        return R.ok(dataSourceService.queryDataSource(dataSourceId, params));
    }

    @PostMapping("/save")
    @Operation(summary = "保存数据源", description = "保存或更新数据源")
    public R<String> saveDataSource(@Validated @RequestBody StepFormDataSourceDTO dto) {
        log.info("保存数据源: stepId={}", dto.getStepId());
        dataSourceService.saveDataSource(dto);
        return new R<>(R.SUCCESS_CODE, "保存成功", "保存成功");
    }

    @PostMapping("/batch-save")
    @Operation(summary = "批量保存数据源", description = "批量保存步骤的数据源")
    public R<String> batchSaveDataSource(
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Validated @RequestBody List<StepFormDataSourceDTO> dataSources) {
        log.info("批量保存数据源: stepId={}", stepId);
        dataSourceService.batchSaveDataSource(stepId, dataSources);
        return new R<>(R.SUCCESS_CODE, "保存成功", "保存成功");
    }

    @DeleteMapping("/{dataSourceId}")
    @Operation(summary = "删除数据源", description = "删除指定的数据源")
    public R<String> deleteDataSource(
            @Parameter(description = "数据源ID") @PathVariable String dataSourceId) {
        dataSourceService.deleteDataSource(dataSourceId);
        return new R<>(R.SUCCESS_CODE, "删除成功", "删除成功");
    }
}
