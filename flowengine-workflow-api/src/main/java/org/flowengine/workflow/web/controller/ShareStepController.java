package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.component.ShareStepComponent;
import org.flowengine.workflow.infrastructure.workflow.persistence.ShareStepConfigPO;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 共享步骤控制器 - 允许用户共享自己的步骤配置给其他人使用 *
 * API前缀: /workflow/share-step
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/share-step")
@Tag(name = "共享步骤管理", description = "共享步骤配置相关接口")
public class ShareStepController {

    private final ShareStepComponent shareStepComponent;

    /**
     * 保存共享步骤配置
     */
    @PostMapping("/save")
    @Operation(summary = "保存共享步骤配置", description = "保存用户的步骤配置为共享配置")
    @SaCheckPermission("workflow:share:edit")
    public R<Long> saveShareConfig(@RequestBody ShareStepComponent.ShareStepConfigDTO dto) {
        log.info("保存共享步骤配置: userId={}, stepName={}", dto.getUserId(), dto.getStepName());
        Long id = shareStepComponent.saveShareConfig(dto);
        return R.ok(id);
    }

    /**
     * 更新共享步骤配置
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新共享步骤配置", description = "更新指定的共享步骤配置")
    @SaCheckPermission("workflow:share:edit")
    public R<Void> updateShareConfig(
            @Parameter(description = "配置ID") @PathVariable Long id,
            @RequestBody ShareStepComponent.ShareStepConfigDTO dto) {
        log.info("更新共享步骤配置: id={}", id);
        dto.setId(id);
        shareStepComponent.updateShareConfig(dto);
        return R.ok();
    }

    /**
     * 删除共享步骤配置
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除共享步骤配置", description = "删除指定的共享步骤配置")
    @SaCheckPermission("workflow:share:edit")
    public R<Void> deleteShareConfig(
            @Parameter(description = "配置ID") @PathVariable Long id,
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        log.info("删除共享步骤配置: id={}, userId={}", id, userId);
        shareStepComponent.deleteShareConfig(id, userId);
        return R.ok();
    }

    /**
     * 获取我的共享配置列表
     */
    @GetMapping("/my-list")
    @Operation(summary = "获取我的共享配置", description = "获取当前用户的共享配置列表")
    @SaCheckPermission("workflow:share:query")
    public R<List<ShareStepConfigPO>> getMyShareConfigs(
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        log.info("获取我的共享配置: userId={}", userId);
        var list = shareStepComponent.getMyShareConfigs(userId);
        return R.ok(list);
    }

    /**
     * 获取公开共享配置列表
     */
    @GetMapping("/public-list")
    @Operation(summary = "获取公开共享配置", description = "获取所有公开的共享配置列表")
    @SaCheckPermission("workflow:share:query")
    public R<List<ShareStepConfigPO>> getPublicShareConfigs() {
        log.info("获取公开共享配置列表");
        var list = shareStepComponent.getPublicShareConfigs();
        return R.ok(list);
    }

    /**
     * 获取流程共享配置
     */
    @GetMapping("/by-proc")
    @Operation(summary = "获取流程共享配置", description = "获取指定流程的共享配置列表")
    @SaCheckPermission("workflow:share:query")
    public R<List<ShareStepConfigPO>> getShareConfigsByProcId(
            @Parameter(description = "流程定义ID") @RequestParam String procId) {
        log.info("获取流程共享配置: procId={}", procId);
        var list = shareStepComponent.getShareConfigsByProcId(procId);
        return R.ok(list);
    }

    /**
     * 获取共享配置详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取共享配置详情", description = "获取共享配置的详细信息")
    @SaCheckPermission("workflow:share:query")
    public R<ShareStepConfigPO> getShareConfigDetail(
            @Parameter(description = "配置ID") @PathVariable Long id) {
        log.info("获取共享配置详情: id={}", id);
        var detail = shareStepComponent.getShareConfigDetail(id);
        return R.ok(detail);
    }

    /**
     * 应用共享配置
     */
    @PostMapping("/apply")
    @Operation(summary = "应用共享配置", description = "将共享配置应用到目标流程")
    @SaCheckPermission("workflow:share:use")
    public R<Map<String, String>> applyShareConfig(
            @Parameter(description = "配置ID") @RequestParam Long shareConfigId,
            @Parameter(description = "目标流程ID") @RequestParam String targetProcId,
            @Parameter(description = "目标步骤Key") @RequestParam String targetStepKey) {
        log.info("应用共享配置: shareConfigId={}, targetProcId={}, targetStepKey={}",
                shareConfigId, targetProcId, targetStepKey);
        String config = shareStepComponent.applyShareConfig(shareConfigId, targetProcId, targetStepKey);
        return R.ok(Map.of("stepConfig", config));
    }

    /**
     * 复制共享配置
     */
    @PostMapping("/copy")
    @Operation(summary = "复制共享配置", description = "复制共享配置到自己的私有配置")
    @SaCheckPermission("workflow:share:use")
    public R<Long> copyShareConfig(
            @Parameter(description = "配置ID") @RequestParam Long shareConfigId,
            @Parameter(description = "目标用户ID") @RequestParam Long targetUserId,
            @Parameter(description = "目标用户名") @RequestParam String targetUserName) {
        log.info("复制共享配置: shareConfigId={}, targetUserId={}", shareConfigId, targetUserId);
        Long newId = shareStepComponent.copyShareConfig(shareConfigId, targetUserId, targetUserName);
        return R.ok(newId);
    }
}
