package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workflow.application.workflow.service.WorkflowBadgeService;
import org.flowengine.workflow.application.workflow.vo.WorkflowBadgeVO;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.dto.WorkflowBadgeDTO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 角标控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/badge")
@Tag(name = "角标管理", description = "工作流角标相关接口")
public class WorkflowBadgeController {

    private final WorkflowBadgeService badgeService;

    @GetMapping("/getByProcId")
    @Operation(summary = "根据流程ID获取角标", description = "获取指定流程定义的用户角标数量")
    @SaCheckPermission("workflow:badge:query")
    public R<WorkflowBadgeDTO> getByProcId(
            @Parameter(description = "流程定义ID") @RequestParam String procId) {
        return R.ok(badgeService.getByProcId(procId));
    }

    @GetMapping("/getBatchByProcIds")
    @Operation(summary = "批量获取角标", description = "根据流程定义ID列表批量获取角标数量")
    @SaCheckPermission("workflow:badge:query")
    public R<Map<String, Integer>> getBatchByProcIds(
            @Parameter(description = "流程定义ID列表") @RequestParam List<String> procIds) {
        return R.ok(badgeService.getBatchByProcIds(procIds));
    }

    @GetMapping("/getTotalBadge")
    @Operation(summary = "获取用户总角标", description = "获取当前登录用户的总角标数量")
    @SaCheckPermission("workflow:badge:query")
    public R<Long> getTotalBadge() {
        Long userId = LoginHelper.getUserId();
        return R.ok(badgeService.getTotalBadge(userId));
    }

    @PostMapping("/refresh")
    @Operation(summary = "刷新角标", description = "刷新当前登录用户的角标数据")
    @SaCheckPermission("workflow:badge:edit")
    public R<Void> refreshBadge(
            @Parameter(description = "待办数量") @RequestParam(defaultValue = "0") Integer todoCount,
            @Parameter(description = "已办数量") @RequestParam(defaultValue = "0") Integer doneCount,
            @Parameter(description = "抄送数量") @RequestParam(defaultValue = "0") Integer ccCount) {
        Long userId = LoginHelper.getUserId();
        badgeService.refreshBadge(userId, todoCount, doneCount, ccCount);
        return R.ok("success");
    }

    @GetMapping("/list")
    @Operation(summary = "获取用户角标列表", description = "获取当前登录用户的所有角标数据")
    @SaCheckPermission("workflow:badge:query")
    public R<List<WorkflowBadgeVO>> getUserBadges() {
        Long userId = LoginHelper.getUserId();
        return R.ok(badgeService.getUserBadges(userId));
    }
}
