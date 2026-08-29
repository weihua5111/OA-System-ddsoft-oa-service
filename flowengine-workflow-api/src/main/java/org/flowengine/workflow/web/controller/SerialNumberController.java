package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.definition.SerialNumberApplicationService;
import org.flowengine.workflow.application.definition.dto.SerialNumberDTO;
import org.flowengine.workflow.application.definition.dto.SerialNumberSaveRequest;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 编号配置 Controller
 * API前缀: /workflow/definition/serial/number
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/workflow/definition/serial/number")
@RequiredArgsConstructor
@Tag(name = "编号配置", description = "流程编号配置相关接口")
public class SerialNumberController {

    private final SerialNumberApplicationService serialNumberApplicationService;

    /**
     * 获取流程编号配置
     */
    @GetMapping("/{definitionId}")
    @Operation(summary = "获取流程编号配置", description = "根据流程定义ID获取编号配置")
    @SaCheckPermission("workflow:serial:query")
    public R<SerialNumberDTO> getSerialNumberConfig(
            @Parameter(description = "流程定义ID", required = true) @PathVariable String definitionId) {
        log.info("获取流程编号配置: definitionId={}", definitionId);
        return R.ok(serialNumberApplicationService.getSerialNumberConfig(definitionId));
    }

    /**
     * 保存流程编号配置
     */
    @PostMapping("/")
    @Operation(summary = "保存流程编号配置", description = "保存或更新流程编号配置")
    @SaCheckPermission("workflow:serial:edit")
    public R<Void> saveSerialNumberConfig(@Validated @RequestBody SerialNumberSaveRequest request) {
        log.info("保存流程编号配置: definitionId={}", request.getDefinitionId());
        Long userId = LoginHelper.getUserId();
        serialNumberApplicationService.saveSerialNumberConfig(request, userId);
        return R.ok();
    }
}
