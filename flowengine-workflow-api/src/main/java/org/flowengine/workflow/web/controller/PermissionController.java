package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.permission.PermissionApplicationService;
import org.flowengine.workflow.application.permission.dto.*;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 权限 Controller
 * API前缀: /flow/permission
 *
 */
@Slf4j
@RestController
// 移除第三个前缀 /workflow/workflow/authority。
// 原因：该前缀与 ProcessAuthorityController 的前缀重复，两者的 POST /save 落到同一个
// URL，属于同一 method+path 被两个 handler 声明（RouteMappingGuard 已报出）。前端实际调用的是
// /workflow/authority/save（ProcessAuthorityController），本类的 /save 走 /flow/permission/save，
// 因此去掉这个别名前缀不影响任何在用调用，只消除歧义。
@RequestMapping({"/flow/permission", "/workflow/workflow/settings/permission"})
@RequiredArgsConstructor
@Tag(name = "流程权限", description = "流程步骤权限相关接口")
@SaCheckLogin
public class PermissionController {

    private final PermissionApplicationService permissionApplicationService;

    /**
     * 获取步骤权限配置
     */
    @GetMapping("/step/{processDefId}/{stepKey}")
    @Operation(summary = "获取步骤权限配置", description = "获取指定步骤的权限配置")
    public R<StepPermissionDTO> getStepPermission(
            @Parameter(description = "流程定义ID") @PathVariable String processDefId,
            @Parameter(description = "步骤Key") @PathVariable String stepKey) {
        log.info("获取步骤权限配置: processDefId={}, stepKey={}", processDefId, stepKey);
        return R.ok(permissionApplicationService.getStepPermission(processDefId, stepKey));
    }

    /**
     * 保存步骤权限
     */
    @GetMapping("/detail")
    @Operation(summary = "获取权限配置(兼容)", description = "兼容前端按query查询权限配置")
    public R<StepPermissionDTO> getPermissionDetail(
            @RequestParam(required = false) String processDefId,
            @RequestParam(required = false) String definitionId,
            @RequestParam(required = false) String stepKey,
            @RequestParam(required = false) String stepId) {
        String resolvedProcessDefId = processDefId != null && !processDefId.isBlank() ? processDefId : definitionId;
        String resolvedStepKey = stepKey != null && !stepKey.isBlank() ? stepKey : stepId;
        if (resolvedProcessDefId == null || resolvedProcessDefId.isBlank()) {
            return R.fail("流程定义ID为空");
        }
        if (resolvedStepKey == null || resolvedStepKey.isBlank()) {
            return R.fail("步骤Key为空");
        }
        return R.ok(permissionApplicationService.getStepPermission(resolvedProcessDefId, resolvedStepKey));
    }

    @PostMapping("/step")
    @Operation(summary = "保存步骤权限", description = "保存步骤的权限配置")
    public R<Void> saveStepPermission(@RequestBody PermissionSaveRequest request) {
        log.info("保存步骤权限: processDefId={}, stepKey={}", request.getProcessDefId(), request.getStepKey());
        permissionApplicationService.saveStepPermission(request);
        return R.ok("success");
    }

    /**
     * 校验权限
     */
    @GetMapping("/check/{processDefId}/{stepKey}")
    @Operation(summary = "校验权限", description = "检查当前用户是否有权限处理指定步骤")
    public R<Boolean> checkPermission(
            @Parameter(description = "流程定义ID") @PathVariable String processDefId,
            @Parameter(description = "步骤Key") @PathVariable String stepKey) {
        log.info("校验权限: processDefId={}, stepKey={}", processDefId, stepKey);
        boolean hasPermission = permissionApplicationService.checkPermission(
            processDefId, stepKey, getCurrentUserId());
        return R.ok(hasPermission);
    }

    /**
     * 获取可办理人列表
     */
    @GetMapping("/assignable/{processDefId}/{stepKey}")
    @Operation(summary = "获取可办理人列表", description = "获取指定步骤的可办理人员列表")
    public R<List<Long>> getAssignableUsers(
            @Parameter(description = "流程定义ID") @PathVariable String processDefId,
            @Parameter(description = "步骤Key") @PathVariable String stepKey) {
        log.info("获取可办理人列表: processDefId={}, stepKey={}", processDefId, stepKey);
        return R.ok(permissionApplicationService.getAssignableUsers(processDefId, stepKey));
    }

    @PostMapping("/save")
    @Operation(summary = "保存权限设置(兼容)")
    public R<java.util.Map<String, Object>> savePermission(@RequestBody java.util.Map<String, Object> data) {
        try {
            String processDefId = String.valueOf(data.getOrDefault("processDefId", data.get("definitionId")));
            String stepKey = String.valueOf(data.getOrDefault("stepKey", data.get("stepId")));
            if (processDefId == null || "null".equals(processDefId) || processDefId.isBlank()) {
                return R.fail("流程定义ID不能为空");
            }
            if (stepKey == null || "null".equals(stepKey) || stepKey.isBlank()) {
                return R.fail("步骤Key不能为空");
            }
            permissionApplicationService.savePermissionSettings(data);
            return R.ok(java.util.Map.of("success", true, "message", "保存成功"));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/validate")
    @Operation(summary = "校验权限冲突(兼容)")
    public R<java.util.Map<String, Object>> validatePermission(@RequestBody java.util.Map<String, Object> data) {
        java.util.List<String> conflicts = permissionApplicationService.validatePermissionConflicts(data);
        return R.ok(java.util.Map.of(
                "valid", conflicts.isEmpty(),
                "conflicts", conflicts,
                "message", conflicts.isEmpty() ? "校验通过" : "存在权限冲突"
        ));
    }

    /**
     * 获取当前用户ID
     */
    private Long getCurrentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            log.warn("获取当前用户ID失败，使用默认值: {}", e.getMessage());
            return 1L;
        }
    }
}
