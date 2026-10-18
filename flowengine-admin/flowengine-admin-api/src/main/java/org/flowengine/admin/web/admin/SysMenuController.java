package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysMenuSaveDTO;
import org.flowengine.admin.application.service.SysMenuApplicationService;
import org.flowengine.admin.domain.entity.SysMenuEntity;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 系统菜单管理REST API
 * 参照oa-jees… jeespring MenuController实现
 */
@Slf4j
@RestController("feSysMenuController")
@RequiredArgsConstructor
@RequestMapping("/fe/admin/sys/menu")
@Tag(name = "系统菜单管理", description = "菜单管理相关接口")
public class SysMenuController {

    private final SysMenuApplicationService menuService;

    @GetMapping("/tree")
    @Operation(summary = "获取菜单树")
    @SaCheckPermission("system:menu:list")
    public R<List<SysMenuEntity>> getTree() {
        List<SysMenuEntity> tree = menuService.findTree();
        return R.ok(tree);
    }

    @GetMapping("/all")
    @Operation(summary = "获取所有菜单列表")
    @SaCheckPermission("system:menu:list")
    public R<List<SysMenuEntity>> getAll() {
        List<SysMenuEntity> menus = menuService.findAll();
        return R.ok(menus);
    }

    @GetMapping("/{menuId}")
    @Operation(summary = "获取菜单详情")
    @SaCheckPermission("system:menu:query")
    public R<SysMenuEntity> getDetail(
            @Parameter(description = "菜单ID") @PathVariable Long menuId) {
        SysMenuEntity menu = menuService.getById(menuId);
        return R.ok(menu);
    }

    @GetMapping("/role/{roleId}")
    @Operation(summary = "获取角色拥有的菜单")
    @SaCheckPermission("system:menu:query")
    public R<List<SysMenuEntity>> getByRoleId(
            @Parameter(description = "角色ID") @PathVariable Long roleId) {
        List<SysMenuEntity> menus = menuService.findByRoleId(roleId);
        return R.ok(menus);
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "获取用户拥有的菜单")
    @SaCheckPermission("system:user:query")
    public R<List<SysMenuEntity>> getByUserId(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        List<SysMenuEntity> menus = menuService.findByUserId(userId);
        return R.ok(menus);
    }

    // 20261018-chenweihua-安全整改：本端点按调用方给定的 userId 返回其按钮级权限码，
    // 此前无权限注解，任意登录用户遍历 userId 即可拿到全租户的授权模型字典，
    // 为定向提权提供精确侦察素材，属 H-4 的主要暴露面。
    @GetMapping("/user/{userId}/perms")
    @Operation(summary = "获取用户拥有的按钮权限")
    @SaCheckPermission("system:user:query")
    public R<List<String>> getPermsByUserId(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        List<String> perms = menuService.findPermsByUserId(userId);
        return R.ok(perms);
    }

    @GetMapping("/parent/{parentId}")
    @Operation(summary = "获取父菜单下的子菜单")
    @SaCheckPermission("system:menu:query")
    public R<List<SysMenuEntity>> getByParentId(
            @Parameter(description = "父菜单ID") @PathVariable Long parentId) {
        List<SysMenuEntity> menus = menuService.findByParentId(parentId);
        return R.ok(menus);
    }

    @PostMapping
    @Operation(summary = "创建菜单")
    @SaCheckPermission("system:menu:add")
    public R<SysMenuEntity> create(@Validated @RequestBody SysMenuSaveDTO dto) {
        SysMenuEntity menu = menuService.create(dto);
        return R.ok(menu);
    }

    @PutMapping("/{menuId}")
    @Operation(summary = "更新菜单")
    @SaCheckPermission("system:menu:edit")
    public R<SysMenuEntity> update(
            @Parameter(description = "菜单ID") @PathVariable Long menuId,
            @Validated @RequestBody SysMenuSaveDTO dto) {
        SysMenuEntity menu = menuService.update(menuId, dto);
        return R.ok(menu);
    }

    @DeleteMapping("/{menuId}")
    @Operation(summary = "删除菜单")
    @SaCheckPermission("system:menu:remove")
    public R<Void> delete(
            @Parameter(description = "菜单ID") @PathVariable Long menuId) {
        menuService.delete(menuId);
        return R.ok();
    }

    @GetMapping("/check/menuName")
    @Operation(summary = "检查菜单名称是否唯一")
    public R<Boolean> checkMenuNameUnique(
            @Parameter(description = "父菜单ID") @RequestParam Long parentId,
            @Parameter(description = "菜单名称") @RequestParam String menuName,
            @Parameter(description = "排除的菜单ID") @RequestParam(required = false) Long excludeMenuId) {
        boolean isUnique = menuService.checkMenuNameUnique(parentId, menuName, excludeMenuId);
        return R.ok(isUnique);
    }

    @GetMapping("/check/perms")
    @Operation(summary = "检查权限标识是否唯一")
    public R<Boolean> checkPermsUnique(
            @Parameter(description = "权限标识") @RequestParam String perms,
            @Parameter(description = "排除的菜单ID") @RequestParam(required = false) Long excludeMenuId) {
        boolean isUnique = menuService.checkPermsUnique(perms, excludeMenuId);
        return R.ok(isUnique);
    }

    // 20261018-chenweihua-安全整改：原先取不到登录态时兜底返回 1L / "admin"，
    // 即把「读不到」伪装成「你是超管」。此处改为 fail-closed，读不到就明确失败。
    @GetMapping("/current/userId")
    @Operation(summary = "获取当前登录用户ID")
    public R<Long> getCurrentUserId() {
        if (!StpUtil.isLogin()) {
            throw new ServiceException("未获取到登录态");
        }
        return R.ok(Long.valueOf(StpUtil.getLoginIdAsString()));
    }

    @GetMapping("/current/userName")
    @Operation(summary = "获取当前登录用户名")
    public R<String> getCurrentUserName() {
        if (!StpUtil.isLogin()) {
            throw new ServiceException("未获取到登录态");
        }
        Object loginName = StpUtil.getSession().get("loginName");
        return R.ok("获取成功", loginName != null ? loginName.toString() : StpUtil.getLoginIdAsString());
    }
}
