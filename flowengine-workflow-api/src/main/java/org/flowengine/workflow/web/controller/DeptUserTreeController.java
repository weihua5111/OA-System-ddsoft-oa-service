package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.DeptUserTreeNodeDTO;
import org.flowengine.workflow.application.workflow.service.DeptUserTreeService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 部门用户树控制器 - 对应 flowsvc 的 MiscController.deptuser
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/dept-user")
@Tag(name = "部门用户树", description = "获取部门用户树结构接口")
@SaCheckLogin
public class DeptUserTreeController {

    private final DeptUserTreeService deptUserTreeService;

    /**
     * 获取部门用户树
     * 对应 flowsvc 的 /misc/deptuser
     * 返回结构：部门树下挂载用户
     */
    @GetMapping("/tree")
    @Operation(summary = "获取部门用户树", description = "获取部门用户树结构，部门下挂载用户")
    public R<List<DeptUserTreeNodeDTO>> getDeptUserTree() {
        return R.ok(deptUserTreeService.getDeptUserTreeV2());
    }

    // ==================== 懒加载功能 ====================

    /**
     * 获取懒加载部门用户树
     * 对应 flowsvc 的 /misc/deptuser/lazy
     */
    @GetMapping("/lazy")
    @Operation(summary = "获取懒加载部门用户树", description = "懒加载模式，根据父节点ID获取子节点")
    public R<List<DeptUserTreeNodeDTO>> getLazyTree(
            @Parameter(description = "父节点ID(部门ID)") @RequestParam(required = false) String parentId) {
        log.info("懒加载部门用户树: parentId={}", parentId);
        return R.ok(deptUserTreeService.getLazyTree(parentId));
    }
}
