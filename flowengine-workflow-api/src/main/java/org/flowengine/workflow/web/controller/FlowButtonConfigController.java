package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.definition.FlowButtonConfigApplicationService;
import org.flowengine.workflow.application.step.dto.FlowButtonConfigDTO;
import org.flowengine.workflow.application.step.dto.FlowButtonConfigSaveRequest;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 流程按钮配置 Controller
 * API前缀: /workflow/definition/button/config
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/workflow/definition/button/config")
@RequiredArgsConstructor
@Tag(name = "流程按钮配置", description = "流程按钮配置相关接口")
public class FlowButtonConfigController {

    private final FlowButtonConfigApplicationService flowButtonConfigApplicationService;

    /**
     * 获取流程按钮配置
     */
    @GetMapping("/{definitionId}")
    @Operation(summary = "获取流程按钮配置", description = "根据流程定义ID获取按钮配置")
    @SaCheckPermission("workflow:button:query")
    public R<List<FlowButtonConfigDTO>> getButtonConfig(
            @Parameter(description = "流程定义ID", required = true) @PathVariable String definitionId) {
        log.info("获取流程按钮配置: definitionId={}", definitionId);
        return R.ok(flowButtonConfigApplicationService.getButtonConfig(definitionId));
    }

    /**
     * 保存流程按钮配置
     */
    @PostMapping("/")
    @Operation(summary = "保存流程按钮配置", description = "保存或更新流程按钮配置")
    @SaCheckPermission("workflow:button:edit")
    public R<Void> saveButtonConfig(@Validated @RequestBody FlowButtonConfigSaveRequest request) {
        log.info("保存流程按钮配置: definitionId={}", request.getDefinitionId());
        Long userId = LoginHelper.getUserId();
        flowButtonConfigApplicationService.saveButtonConfig(request, userId);
        return R.ok();
    }
}
