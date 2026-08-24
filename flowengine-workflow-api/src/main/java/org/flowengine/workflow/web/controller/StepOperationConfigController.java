package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.step.StepOperationConfigApplicationServiceImpl;
import org.flowengine.workflow.application.step.dto.StepOperationConfigDTO;
import org.flowengine.workflow.application.step.dto.StepOperationConfigSaveRequest;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 步骤操作配置 Controller
 * API前缀: /workflow/step/operation/config
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/workflow/step/operation/config")
@RequiredArgsConstructor
@Tag(name = "步骤操作配置", description = "步骤操作配置相关接口")
@Validated
public class StepOperationConfigController {

    private final StepOperationConfigApplicationServiceImpl stepOperationConfigApplicationService;

    /**
     * 获取步骤操作配置
     */
    @GetMapping
    @Operation(summary = "获取步骤操作配置", description = "根据流程定义ID和步骤ID获取步骤操作配置")
    @SaCheckPermission("flow:step:operation:query")
    public R<StepOperationConfigDTO> getConfig(
            @Parameter(description = "流程定义ID") @RequestParam String definitionId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        log.info("获取步骤操作配置: definitionId={}, stepId={}", definitionId, stepId);
        return R.ok(stepOperationConfigApplicationService.getConfig(definitionId, stepId));
    }

    /**
     * 保存步骤操作配置
     */
    @PostMapping
    @Operation(summary = "保存步骤操作配置", description = "保存或更新步骤操作配置")
    @SaCheckPermission("flow:step:operation:edit")
    public R<Void> saveConfig(@RequestBody @Validated StepOperationConfigSaveRequest request) {
        log.info("保存步骤操作配置: definitionId={}, stepId={}", 
                request.getDefinitionId(), request.getStepId());
        stepOperationConfigApplicationService.saveConfig(request);
        return R.ok();
    }
}
