package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.FlowLedgerConfigDTO;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.application.workflow.service.FlowLedgerService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 台账控制器 - 对应 flowsvc 的 FlowLedgerController
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/ledger")
@Tag(name = "台账管理", description = "台账配置相关接口")
@SaCheckLogin
public class FlowLedgerController {

    private final FlowLedgerService flowLedgerService;

    @GetMapping("/config")
    @Operation(summary = "获取台账配置", description = "根据流程ID + 流程版本号获取台账配置")
    public R<FlowLedgerConfigDTO> getConfig(
            @Parameter(description = "流程ID") @RequestParam String flowId,
            @Parameter(description = "流程版本号（必传），必须 >= 1；缺失或非法返回业务异常")
            @RequestParam(required = false) Integer procVersion) {
        return R.ok(flowLedgerService.getConfigByFlowId(flowId, procVersion));
    }

    @GetMapping("/config/list")
    @Operation(summary = "获取台账配置列表",
            description = "根据流程ID获取该流程全部版本的台账配置，按返回项 procVersion 区分版本")
    public R<List<FlowLedgerConfigDTO>> getConfigList(
            @Parameter(description = "流程ID") @RequestParam String flowId) {
        return R.ok(flowLedgerService.getConfigListByFlowId(flowId));
    }

    @PostMapping("/config/save")
    @Operation(summary = "保存台账配置",
            description = "按 (flowId, procVersion) 保存或更新台账配置（procVersion 必填且 >= 1）；"
                    + "前端仅在 data.saved===true 时弹成功")
    public R<SaveResult> saveConfig(@Validated @RequestBody FlowLedgerConfigDTO dto) {
        log.info("保存台账配置: flowId={}, procVersion={}", dto.getFlowId(), dto.getProcVersion());
        SaveResult result = flowLedgerService.saveConfig(dto);
        if (result.isSaved()) {
            return R.ok(result);
        }
        log.warn("保存台账配置未真存: flowId={}, procVersion={}, result={}",
                dto.getFlowId(), dto.getProcVersion(), result);
        return new R<>(R.FAIL_CODE, "保存失败：数据库未确认写入", result);
    }

    @DeleteMapping("/config/{configId}")
    @Operation(summary = "删除台账配置", description = "删除指定的台账配置")
    public R<String> deleteConfig(
            @Parameter(description = "配置ID") @PathVariable String configId) {
        flowLedgerService.deleteConfig(configId);
        return new R<>(R.SUCCESS_CODE, "删除成功", null);
    }

    /**
     * 根据URL获取台账配置
     * 对应旧接口：/model/ledger/config/byUrl
     */
    @GetMapping("/config/byUrl")
    @Operation(summary = "根据URL获取台账配置", description = "根据台账页面URL获取对应的配置信息")
    public R<FlowLedgerConfigDTO> getConfigByUrl(
            @Parameter(description = "台账URL") @RequestParam String url) {
        log.info("根据URL获取台账配置: url={}", url);
        FlowLedgerConfigDTO config = flowLedgerService.getConfigByUrl(url);
        return R.ok(config);
    }
}
