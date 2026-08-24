package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.WorkflowQuickOpinionService;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.dto.QuickOpinionDTO;
import org.flowengine.workflow.application.workflow.dto.QuickOpinionGroupDTO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 快捷意见控制器 - 2.10 意见与评价 - 快捷意见管理
 *
 * 前端前缀: /workflow/quick-opinion/*
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/quick-opinion", "/workflow/workflow/approval/quick-opinion", "/workflow/workflow/approval/opinion/quick"})
@Tag(name = "快捷意见管理", description = "2.10 意见与评价 - 快捷意见管理接口")
@Validated
public class QuickOpinionController {

    private final WorkflowQuickOpinionService quickOpinionService;

    /**
     * 获取当前用户的快捷意见列表
     * 前端端点: /workflow/quick-opinion/list
     */
    @GetMapping("/list")
    @Operation(summary = "获取快捷意见列表", description = "获取当前用户的快捷意见列表")
    @SaCheckPermission("workflow:quickopinion:query")
    public R<List<QuickOpinionDTO>> list() {
        Long userId = StpUtil.getLoginIdAsLong();
        log.info("获取快捷意见列表: userId={}", userId);
        return R.ok(quickOpinionService.list(userId));
    }

    /**
     * 获取当前用户的意见分组列表
     * 前端端点: /workflow/quick-opinion/group/list
     */
    @GetMapping("/group/list")
    @Operation(summary = "获取意见分组列表", description = "获取当前用户的意见分组列表")
    @SaCheckPermission("workflow:quickopinion:query")
    public R<List<QuickOpinionGroupDTO>> groupList() {
        Long userId = StpUtil.getLoginIdAsLong();
        log.info("获取意见分组列表: userId={}", userId);
        return R.ok(quickOpinionService.groupList(userId));
    }

    /**
     * 创建快捷意见
     * 前端端点: /workflow/quick-opinion/create
     */
    @PostMapping
    @Operation(summary = "创建快捷意见", description = "创建新的快捷意见")
    @SaCheckPermission("workflow:quickopinion:add")
    public R<Long> create(@RequestBody @Valid QuickOpinionDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        dto.setUserId(userId);
        log.info("创建快捷意见: userId={}, opinionText={}", userId, dto.getOpinionText());
        Long id = quickOpinionService.save(dto);
        return R.ok(id);
    }

    /**
     * 创建意见分组
     * 前端端点: /workflow/quick-opinion/group/create
     */
    @PostMapping("/group")
    @Operation(summary = "创建意见分组", description = "创建新的意见分组")
    @SaCheckPermission("workflow:quickopinion:add")
    public R<Long> createGroup(@RequestBody @Valid QuickOpinionGroupDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        dto.setUserId(userId);
        log.info("创建意见分组: userId={}, groupName={}", userId, dto.getGroupName());
        Long id = quickOpinionService.saveGroup(dto);
        return R.ok(id);
    }

    /**
     * 更新快捷意见
     * 前端端点: /workflow/quick-opinion/update
     */
    @PutMapping("/{opinionId}")
    @Operation(summary = "更新快捷意见", description = "更新指定ID的快捷意见")
    @SaCheckPermission("workflow:quickopinion:edit")
    public R<Void> update(
            @Parameter(description = "意见ID") @PathVariable Long opinionId,
            @RequestBody @Valid QuickOpinionDTO dto) {
        log.info("更新快捷意见: opinionId={}, opinionText={}", opinionId, dto.getOpinionText());
        quickOpinionService.update(opinionId, dto);
        return R.ok();
    }

    /**
     * 更新意见分组
     * 前端端点: /workflow/quick-opinion/group/update
     */
    @PutMapping("/group/{groupId}")
    @Operation(summary = "更新意见分组", description = "更新指定ID的意见分组")
    @SaCheckPermission("workflow:quickopinion:edit")
    public R<Void> updateGroup(
            @Parameter(description = "分组ID") @PathVariable Long groupId,
            @RequestBody @Valid QuickOpinionGroupDTO dto) {
        log.info("更新意见分组: groupId={}, groupName={}", groupId, dto.getGroupName());
        quickOpinionService.updateGroup(groupId, dto);
        return R.ok();
    }

    /**
     * 删除快捷意见
     * 前端端点: /workflow/quick-opinion/delete
     */
    @DeleteMapping("/{opinionId}")
    @Operation(summary = "删除快捷意见", description = "删除指定ID的快捷意见")
    @SaCheckPermission("workflow:quickopinion:remove")
    public R<Void> delete(
            @Parameter(description = "意见ID") @PathVariable Long opinionId) {
        log.info("删除快捷意见: opinionId={}", opinionId);
        quickOpinionService.delete(opinionId);
        return R.ok();
    }

    /**
     * 删除意见分组
     * 前端端点: /workflow/quick-opinion/group/delete
     */
    @DeleteMapping("/group/{groupId}")
    @Operation(summary = "删除意见分组", description = "删除指定ID的意见分组")
    @SaCheckPermission("workflow:quickopinion:remove")
    public R<Void> deleteGroup(
            @Parameter(description = "分组ID") @PathVariable Long groupId) {
        log.info("删除意见分组: groupId={}", groupId);
        quickOpinionService.deleteGroup(groupId);
        return R.ok();
    }

    /**
     * 重置为默认快捷意见
     * 前端端点: /workflow/quick-opinion/reset
     */
    @PostMapping("/reset")
    @Operation(summary = "重置为默认", description = "重置当前用户的快捷意见为系统默认")
    @SaCheckPermission("workflow:quickopinion:reset")
    public R<Void> resetToDefault() {
        Long userId = StpUtil.getLoginIdAsLong();
        log.info("重置快捷意见为默认: userId={}", userId);
        quickOpinionService.resetToDefault(userId);
        return R.ok();
    }
}
