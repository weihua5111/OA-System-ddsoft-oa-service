package org.flowengine.admin.web.admin;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysRoleSaveDTO;
import org.flowengine.admin.application.service.SysRoleApplicationService;
import org.flowengine.admin.domain.entity.SysMenuEntity;
import org.flowengine.admin.domain.entity.SysRoleEntity;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 系统角色管理REST API
 * 参照oa-jees… jeespring RoleController实现
 */
@Slf4j
@RestController("feSysRoleController")
@RequiredArgsConstructor
@RequestMapping("/fe/admin/sys/role")
@Tag(name = "系统角色管理", description = "角色管理相关接口")
public class SysRoleController {

    private final SysRoleApplicationService roleService;

    @GetMapping("/page")
    @Operation(summary = "分页查询角色列表")
    public R<IPage<SysRoleEntity>> page(
            @Parameter(description = "角色名称") @RequestParam(required = false) String roleName,
            @Parameter(description = "角色权限字符") @RequestParam(required = false) String roleKey,
            @Parameter(description = "状态") @RequestParam(required = false) String status,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {
        IPage<SysRoleEntity> page = roleService.findPage(roleName, roleKey, status, pageNum, pageSize);
        return R.ok(page);
    }

    @GetMapping("/list")
    @Operation(summary = "查询所有角色列表")
    public R<List<SysRoleEntity>> list() {
        List<SysRoleEntity> roles = roleService.findAllNormal();
        return R.ok(roles);
    }

    /**
     * 兼容老前端（trunk / RoleSelector）的接口：GET /admin/api/role/findList
     * 参数：name（关键字，可选）、pageNo（页码，默认 1）、pageSize（每页条数，默认 10）
     * 返回：直接扁平的角色列表（前端 RoleSelector 期望的格式）
     *
     * 注意：本 Controller 的类级 @RequestMapping 是 /fe/admin/sys/role，
     * 不能直接在此声明 /admin/api/role/findList（会被拼到类级上），
     * 因此额外建 SysRoleCompatController 处理老路径
     */
    /* 旧的 @GetMapping 注解已移除，见 SysRoleCompatController */
    @SuppressWarnings("unused")
    private void reserveFindListCompat() {
        // 占位，旧的 findListCompat 已迁移到 SysRoleCompatController
    }

    @GetMapping("/{roleId}")
    @Operation(summary = "获取角色详情")
    public R<SysRoleEntity> getDetail(
            @Parameter(description = "角色ID") @PathVariable Long roleId) {
        SysRoleEntity role = roleService.getDetail(roleId);
        return R.ok(role);
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "查询用户拥有的角色")
    public R<List<SysRoleEntity>> getByUserId(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        List<SysRoleEntity> roles = roleService.findByUserId(userId);
        return R.ok(roles);
    }

    @GetMapping("/{roleId}/menus")
    @Operation(summary = "获取角色菜单权限")
    public R<List<SysMenuEntity>> getRoleMenus(
            @Parameter(description = "角色ID") @PathVariable Long roleId) {
        List<SysMenuEntity> menus = roleService.getRoleMenus(roleId);
        return R.ok(menus);
    }

    @PostMapping
    @Operation(summary = "创建角色")
    public R<SysRoleEntity> create(@Validated @RequestBody SysRoleSaveDTO dto) {
        SysRoleEntity role = roleService.create(dto);
        return R.ok(role);
    }

    @PutMapping("/{roleId}")
    @Operation(summary = "更新角色")
    public R<SysRoleEntity> update(
            @Parameter(description = "角色ID") @PathVariable Long roleId,
            @Validated @RequestBody SysRoleSaveDTO dto) {
        SysRoleEntity role = roleService.update(roleId, dto);
        return R.ok(role);
    }

    @DeleteMapping("/{roleId}")
    @Operation(summary = "删除角色")
    public R<Void> delete(
            @Parameter(description = "角色ID") @PathVariable Long roleId) {
        roleService.delete(roleId);
        return R.ok();
    }

    @PutMapping("/{roleId}/authorize")
    @Operation(summary = "授权角色（设置菜单权限）")
    public R<Void> authorize(
            @Parameter(description = "角色ID") @PathVariable Long roleId,
            @Parameter(description = "菜单ID列表") @RequestParam(required = false) List<Long> menuIds,
            @Parameter(description = "部门ID列表") @RequestParam(required = false) List<Long> deptIds) {
        roleService.authorize(roleId, menuIds, deptIds);
        return R.ok();
    }

    @GetMapping("/check/roleName")
    @Operation(summary = "检查角色名称是否唯一")
    public R<Boolean> checkRoleNameUnique(
            @Parameter(description = "角色名称") @RequestParam String roleName,
            @Parameter(description = "排除的角色ID") @RequestParam(required = false) Long excludeRoleId) {
        SysRoleEntity role = roleService.getById(excludeRoleId != null ? excludeRoleId : 0L);
        boolean unique = role == null || !role.getRoleName().equals(roleName);
        return R.ok(unique);
    }

    @GetMapping("/check/roleKey")
    @Operation(summary = "检查角色权限字符串是否唯一")
    public R<Boolean> checkRoleKeyUnique(
            @Parameter(description = "角色权限字符") @RequestParam String roleKey,
            @Parameter(description = "排除的角色ID") @RequestParam(required = false) Long excludeRoleId) {
        SysRoleEntity role = roleService.getById(excludeRoleId != null ? excludeRoleId : 0L);
        boolean unique = role == null || !role.getRoleKey().equals(roleKey);
        return R.ok(unique);
    }
}
