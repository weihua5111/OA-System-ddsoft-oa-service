package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.lang.Dict;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.WorkflowStampService;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.dto.StampUsageDTO;
import org.flowengine.workflow.application.workflow.dto.WorkflowStampDTO;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 印章控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/stamp")
@Tag(name = "印章管理", description = "印章相关接口")
public class WorkflowStampController {

    private final WorkflowStampService stampService;

    @GetMapping("/list")
    @Operation(summary = "获取印章列表", description = "获取当前用户的印章列表")
    @SaCheckPermission("workflow:stamp:query")
    public R<List<WorkflowStampDTO>> list(
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        return R.ok(stampService.list(userId));
    }

    @GetMapping("/{stampId}")
    @Operation(summary = "获取印章详情", description = "根据ID获取印章详情")
    @SaCheckPermission("workflow:stamp:query")
    public R<WorkflowStampDTO> getById(
            @Parameter(description = "印章ID") @PathVariable Long stampId) {
        return R.ok(stampService.getById(stampId));
    }

    @PostMapping("/upload")
    @Operation(summary = "上传印章", description = "上传新的印章图片")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Long> upload(
            @Parameter(description = "统一上传入口返回的 fileHref（印章图片）") @RequestParam("fileHref") String fileHref,
            @Parameter(description = "印章名称") @RequestParam("stampName") String stampName,
            @Parameter(description = "印章类型") @RequestParam(value = "stampType", defaultValue = "PERSONAL") String stampType,
            @Parameter(description = "用户ID（服务端忽略，只认登录态）") @RequestParam(required = false) Long userId) {
        try {
            Long stampId = stampService.upload(fileHref, stampName, stampType, userId);
            return R.ok(stampId);
        } catch (Exception e) {
            log.error("登记印章失败", e);
            return R.fail("登记失败: " + e.getMessage());
        }
    }

    @PutMapping("/update")
    @Operation(summary = "更新印章", description = "更新印章信息")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Void> update(@RequestBody WorkflowStampDTO dto) {
        stampService.update(dto);
        return R.ok("success");
    }

    @DeleteMapping("/{stampId}")
    @Operation(summary = "删除印章", description = "删除指定的印章")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Void> delete(
            @Parameter(description = "印章ID") @PathVariable Long stampId) {
        stampService.delete(stampId);
        return R.ok("success");
    }

    @PutMapping("/setDefault")
    @Operation(summary = "设置默认印章", description = "将指定印章设为默认印章")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Void> setDefault(
            @Parameter(description = "印章ID") @RequestParam Long stampId) {
        stampService.setDefault(stampId);
        return R.ok("success");
    }

    @PostMapping("/use")
    @Operation(summary = "使用印章", description = "在流程实例上使用印章")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Long> useStamp(@RequestBody StampUsageDTO dto) {
        return R.ok(stampService.useStamp(dto));
    }

    @GetMapping("/usage/list")
    @Operation(summary = "获取印章使用记录", description = "获取印章使用记录列表")
    @SaCheckPermission("workflow:stamp:query")
    public R<List<StampUsageDTO>> getUsageList(
            @Parameter(description = "实例ID") @RequestParam(required = false) String instId) {
        return R.ok(stampService.getUsageList(instId));
    }

    @DeleteMapping("/usage/{usageId}")
    @Operation(summary = "删除使用记录", description = "删除印章使用记录")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Void> deleteUsage(
            @Parameter(description = "使用记录ID") @PathVariable Long usageId) {
        stampService.deleteUsage(usageId);
        return R.ok("success");
    }

    @GetMapping("/instance/{instId}")
    @Operation(summary = "获取实例印章", description = "获取流程实例上的所有印章")
    @SaCheckPermission("workflow:stamp:query")
    public R<List<StampUsageDTO>> getInstStamps(
            @Parameter(description = "实例ID") @PathVariable String instId) {
        return R.ok(stampService.getInstStamps(instId));
    }

    @GetMapping("/step")
    @Operation(summary = "获取步骤印章", description = "获取流程步骤上的印章")
    @SaCheckPermission("workflow:stamp:query")
    public R<List<StampUsageDTO>> getStepStamps(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        return R.ok(stampService.getStepStamps(instId, stepId));
    }
}
