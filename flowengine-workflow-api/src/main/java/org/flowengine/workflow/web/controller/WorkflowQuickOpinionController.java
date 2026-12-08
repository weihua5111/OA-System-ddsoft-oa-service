package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.WorkflowQuickOpinionService;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.dto.QuickOpinionDTO;
import org.flowengine.workflow.application.workflow.dto.QuickOpinionGroupDTO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 快捷意见控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/opinion/quick", "/workflow/workflow/approval/opinion/quick"})
@Tag(name = "快捷意见管理", description = "快捷意见相关接口")
public class WorkflowQuickOpinionController {

    private final WorkflowQuickOpinionService quickOpinionService;

    @GetMapping("/list")
    @Operation(summary = "获取快捷意见列表", description = "获取当前用户的快捷意见列表")
    @SaCheckPermission("workflow:opinion:query")
    public R<List<QuickOpinionDTO>> list(
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        return R.ok(quickOpinionService.list(userId));
    }

    @GetMapping("/group/list")
    @Operation(summary = "获取意见分组列表", description = "获取当前用户的意见分组列表")
    @SaCheckPermission("workflow:opinion:query")
    public R<List<QuickOpinionGroupDTO>> groupList(
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        return R.ok(quickOpinionService.groupList(userId));
    }

    @PostMapping("/save")
    @Operation(summary = "保存快捷意见", description = "保存新的快捷意见")
    @SaCheckPermission("workflow:opinion:edit")
    public R<Long> save(@RequestBody QuickOpinionDTO dto) {
        return R.ok(quickOpinionService.save(dto));
    }

    @PostMapping("/group/save")
    @Operation(summary = "保存意见分组", description = "保存新的意见分组")
    @SaCheckPermission("workflow:opinion:edit")
    public R<Long> saveGroup(@RequestBody QuickOpinionGroupDTO dto) {
        return R.ok(quickOpinionService.saveGroup(dto));
    }

    @PutMapping("/{opinionId}")
    @Operation(summary = "更新快捷意见", description = "更新指定的快捷意见")
    @SaCheckPermission("workflow:opinion:edit")
    public R<Void> update(
            @Parameter(description = "意见ID") @PathVariable Long opinionId,
            @RequestBody QuickOpinionDTO dto) {
        quickOpinionService.update(opinionId, dto);
        return R.ok("success");
    }

    @DeleteMapping("/{opinionId}")
    @Operation(summary = "删除快捷意见", description = "删除指定的快捷意见")
    @SaCheckPermission("workflow:opinion:edit")
    public R<Void> delete(
            @Parameter(description = "意见ID") @PathVariable Long opinionId) {
        quickOpinionService.delete(opinionId);
        return R.ok("success");
    }

    @PutMapping("/group/{groupId}")
    @Operation(summary = "更新意见分组", description = "更新指定的意见分组")
    @SaCheckPermission("workflow:opinion:edit")
    public R<Void> updateGroup(
            @Parameter(description = "分组ID") @PathVariable Long groupId,
            @RequestBody QuickOpinionGroupDTO dto) {
        quickOpinionService.updateGroup(groupId, dto);
        return R.ok("success");
    }

    @DeleteMapping("/group/{groupId}")
    @Operation(summary = "删除意见分组", description = "删除指定的意见分组")
    @SaCheckPermission("workflow:opinion:edit")
    public R<Void> deleteGroup(
            @Parameter(description = "分组ID") @PathVariable Long groupId) {
        quickOpinionService.deleteGroup(groupId);
        return R.ok("success");
    }

    @PostMapping("/reset")
    @Operation(summary = "重置为默认", description = "将快捷意见重置为默认")
    @SaCheckPermission("workflow:opinion:edit")
    public R<Void> resetToDefault(
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        quickOpinionService.resetToDefault(userId);
        return R.ok("success");
    }
}
