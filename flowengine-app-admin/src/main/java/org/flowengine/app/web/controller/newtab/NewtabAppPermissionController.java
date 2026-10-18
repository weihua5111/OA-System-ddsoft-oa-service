package org.flowengine.app.web.controller.newtab;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.service.INewtabAppPermissionService;
import org.flowengine.app.web.service.INewtabAppPermissionService.PermissionConfig;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 应用权限Controller
 * 20260515-陈伟华-应用权限管理接口
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Slf4j
@Tag(name = "应用权限管理", description = "应用权限：保存、删除、查询、检查")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/newtab/app-permission")
public class NewtabAppPermissionController {

    private final INewtabAppPermissionService permissionService;

    /**
     * 应用 ACL 写操作为管理操作：模块内无已注册的权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * 保存应用权限
     * 20260515-陈伟华-保存应用的用户、部门、角色权限
     */
    @SaCheckLogin
    @PostMapping("/save")
    @Operation(summary = "保存应用权限", description = "保存应用的用户、部门、角色权限")
    public R<Void> save(@RequestBody PermissionSaveRequest request) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护应用可见性配置");
        }
        boolean result = permissionService.savePermissions(
                request.appId(),
                request.userIds(),
                request.deptIds(),
                request.roleIds()
        );
        return result ? R.ok() : R.fail("保存失败");
    }

    /**
     * 删除应用权限
     * 20260515-陈伟华-删除应用的所有权限配置
     */
    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除应用权限", description = "删除应用的所有权限配置")
    public R<Void> delete(
            @Parameter(description = "应用ID") @RequestParam Long appId) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护应用可见性配置");
        }
        boolean result = permissionService.deletePermissions(appId);
        return result ? R.ok() : R.fail("删除失败");
    }

    /**
     * 查询应用权限
     * 20260515-陈伟华-查询应用配置的权限列表
     */
    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "查询应用权限", description = "查询应用配置的权限列表")
    public R<PermissionConfig> get(
            @Parameter(description = "应用ID") @RequestParam Long appId) {
        PermissionConfig config = permissionService.getPermissions(appId);
        return R.ok(config);
    }

    /**
     * 检查用户是否有应用权限
     * 20260515-陈伟华-判断当前用户是否有权限访问该应用
     */
    @SaCheckLogin
    @GetMapping("/has-permission")
    @Operation(summary = "检查应用权限", description = "判断当前用户是否有权限访问该应用")
    public R<Boolean> hasPermission(
            @Parameter(description = "应用ID") @RequestParam Long appId) {
        boolean result = permissionService.hasPermission(appId);
        return R.ok(result);
    }

    /**
     * 权限保存请求
     * 20260515-陈伟华-应用权限保存请求参数
     */
    public record PermissionSaveRequest(
            Long appId,
            List<Long> userIds,
            List<Long> deptIds,
            List<Long> roleIds
    ) {}
}
