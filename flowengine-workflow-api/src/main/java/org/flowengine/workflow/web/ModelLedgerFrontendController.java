package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.FlowLedgerConfigDTO;
import org.flowengine.workflow.application.workflow.dto.FlowLedgerSaveRequestDTO;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.application.workflow.service.FlowLedgerService;
import org.flowengine.workflow.application.workflow.service.FormDataApplicationService;
import org.flowengine.workflow.application.workflow.vo.FlowLedgerColumnVO;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/flowhost/model/ledger", "/model/ledger"})
@Tag(name = "台账配置(前端匹配)", description = "URL与前端保持一致 - 支持 /flowhost 前缀兼容旧版前端")
@SaCheckLogin
public class ModelLedgerFrontendController {

    private final FlowLedgerService flowLedgerService;
    private final FormDataApplicationService formDataApplicationService;

    /**
     * 获取台账配置
     * 支持前端传递 procId/stepId 参数（兼容旧版前端）
     * <p>
     * 2026-10-16：新增 procVersion。台账配置按 (flowId, procVersion) 唯一，
     * 前端必须传当前打开的流程版本号，否则读到的是别的版本的台账。
     */
    @GetMapping("/config")
    @Operation(summary = "获取台账配置")
    public R<FlowLedgerConfigDTO> getConfig(
            @Parameter(description = "流程ID") @RequestParam(required = false) String flowId,
            @Parameter(description = "流程定义ID（兼容旧版前端）") @RequestParam(required = false) String procId,
            @Parameter(description = "步骤ID（兼容旧版前端）") @RequestParam(required = false) String stepId,
            @Parameter(description = "流程版本号（必传），必须 >= 1；缺失或非法返回业务异常")
            @RequestParam(required = false) Integer procVersion) {
        String effectiveFlowId = flowId != null ? flowId : procId;
        log.info("获取台账配置: flowId={}, procId={}, stepId={}, procVersion={}",
                effectiveFlowId, procId, stepId, procVersion);
        FlowLedgerConfigDTO config = flowLedgerService.getConfigByFlowId(effectiveFlowId, procVersion);
        return R.ok(config);
    }

    /**
     * 保存台账配置
     * 支持前端传递的参数（兼容旧版前端）
     * <p>
     * 2026-10-16：procVersion 由请求体 {@code FlowLedgerSaveRequestDTO.procVersion} 带入，
     * 必传且 >= 1。服务端按 (flowId, procVersion) 定位行，不信任前端回传的 configId。
     */
    @PostMapping("/config/save")
    @Operation(summary = "保存台账配置")
    public R<SaveResult> saveConfig(@Valid @RequestBody FlowLedgerSaveRequestDTO request) {
        log.info("保存台账配置: procId={}, stepId={}, modelId={}, procVersion={}",
                request.getProcId(), request.getStepId(), request.getModelId(), request.getProcVersion());

        FlowLedgerConfigDTO dto = request.toConfigDTO();
        SaveResult result = flowLedgerService.saveConfig(dto);
        if (result.isSaved()) {
            return R.ok(result);
        }
        log.warn("保存台账配置(前端匹配)未真存: procId={}, result={}", request.getProcId(), result);
        return new R<>(R.FAIL, "保存失败：数据库未确认写入", result);
    }

    /**
     * 刷新台账URL
     * 支持 procId/stepId 参数（兼容旧版前端）
     * <p>
     * 2026-10-16：新增 procVersion，返回当前打开版本的台账 URL。
     */
    @PostMapping("/config/refreshUrl")
    @Operation(summary = "刷新台账URL")
    public R<String> refreshUrl(
            @Parameter(description = "流程ID") @RequestParam(required = false) String flowId,
            @Parameter(description = "流程定义ID（兼容旧版前端）") @RequestParam(required = false) String procId,
            @Parameter(description = "步骤ID（兼容旧版前端）") @RequestParam(required = false) String stepId,
            @Parameter(description = "流程版本号（必传），必须 >= 1；缺失或非法返回业务异常")
            @RequestParam(required = false) Integer procVersion) {
        String effectiveFlowId = flowId != null ? flowId : procId;
        log.info("刷新台账URL: flowId={}, procId={}, stepId={}, procVersion={}",
                effectiveFlowId, procId, stepId, procVersion);

        FlowLedgerConfigDTO config = flowLedgerService.getConfigByFlowId(effectiveFlowId, procVersion);
        if (config != null) {
            log.info("刷新台账URL成功: flowId={}, procVersion={}", effectiveFlowId, procVersion);
            return R.ok(config.getLedgerUrl());
        } else {
            return R.<String>fail("台账配置不存在");
        }
    }

    @GetMapping("/properties")
    @Operation(summary = "获取流程属性列表")
    public R<List<Map<String, Object>>> getProperties(
            @Parameter(description = "流程ID") @RequestParam String flowId) {
        log.info("获取流程属性列表 flowId={}", flowId);

        List<Map<String, Object>> properties = new ArrayList<>();
        addProperty(properties, "instId", "实例ID", "string");
        addProperty(properties, "name", "流程名称", "string");
        addProperty(properties, "sn", "流水号", "string");
        addProperty(properties, "startTime", "开始时间", "datetime");
        addProperty(properties, "starter", "发起人", "string");
        addProperty(properties, "urgency", "紧急程度", "string");
        addProperty(properties, "status", "状态", "string");
        addProperty(properties, "currentStepName", "当前步骤", "string");
        addProperty(properties, "createTime", "创建时间", "datetime");
        addProperty(properties, "updateTime", "更新时间", "datetime");

        return R.ok(properties);
    }

    private void addProperty(List<Map<String, Object>> list, String field, String label, String type) {
        Map<String, Object> prop = new HashMap<>();
        prop.put("field", field);
        prop.put("label", label);
        prop.put("type", type);
        list.add(prop);
    }

    @GetMapping("/formFields")
    @Operation(summary = "获取表单字段列表")
    public R<List<Map<String, Object>>> getFormFields(
            @Parameter(description = "流程ID") @RequestParam String flowId,
            @Parameter(description = "表单ID") @RequestParam(required = false) String formId) {
        log.info("获取表单字段列表: flowId={}, formId={}", flowId, formId);

        try {
            var columnPOs = formDataApplicationService.getFormColumns(formId);

            List<Map<String, Object>> fields = new ArrayList<>();
            for (var column : columnPOs) {
                Map<String, Object> field = new HashMap<>();
                field.put("field", column.getColumnId());
                field.put("label", column.getColumnTitle() != null ? column.getColumnTitle() : column.getColumnName());
                field.put("type", column.getColumnType());
                field.put("width", column.getColumnWidth());
                field.put("sortable", column.getSortable() != null && column.getSortable() != 0);
                field.put("searchable", column.getSearchable() != null && column.getSearchable() != 0);
                fields.add(field);
            }

            return R.ok(fields);
        } catch (Exception e) {
            log.error("获取表单字段列表失败: flowId={}, error={}", flowId, e.getMessage(), e);
            return R.<List<Map<String, Object>>>fail("获取失败: " + e.getMessage());
        }
    }
}
