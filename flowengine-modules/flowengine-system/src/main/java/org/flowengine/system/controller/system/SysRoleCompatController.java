package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.bo.SysRoleBo;
import org.flowengine.system.domain.vo.SysRoleVo;
import org.flowengine.system.menu.domain.SysMenuEntity;
import org.flowengine.system.menu.mapper.SysMenuMapper;
import org.flowengine.system.service.ISysRoleService;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * 角色管理兼容层（对外 URL 与 admin 旧实现保持一致）。
 *
 * <p>20261118 角色去重：原 flowengine-admin 的 SysRoleController 暴露
 * {@code /fe/admin/sys/role/**} 给角色管理页做「新增 / 编辑 / 查询已授权菜单 / 授权」。
 * 这套端点内部实现有缺陷（时间戳当主键、部门权限未落库、硬编码 createBy），
 * 因此不是把代码搬过来，而是把 URL 保留、实现委托给 system 自身完整的角色服务。</p>
 *
 * <p>class 级不加 {@code @RequestMapping}，每个方法写全路径，
 * 避免与 {@link SysRoleController} 的 /system/role 冲突。</p>
 */
@RestController("sysRoleCompatController")
@RequiredArgsConstructor
public class SysRoleCompatController {

    private final ISysRoleService roleService;
    private final SysMenuMapper menuMapper;

    @SaCheckPermission("system:role:list")
    @GetMapping("/fe/admin/sys/role/page")
    public R<List<SysRoleVo>> page(
            @RequestParam(required = false) String roleName,
            @RequestParam(required = false) String roleKey,
            @RequestParam(required = false) String status) {
        SysRoleBo bo = new SysRoleBo();
        bo.setRoleName(roleName);
        bo.setRoleKey(roleKey);
        bo.setStatus(status);
        return R.ok(roleService.selectRoleList(bo));
    }

    @SaCheckPermission("system:role:list")
    @GetMapping("/fe/admin/sys/role/list")
    public R<List<SysRoleVo>> list() {
        return R.ok(roleService.selectRoleAll());
    }

    @SaCheckPermission("system:role:query")
    @GetMapping("/fe/admin/sys/role/{roleId}")
    public R<SysRoleVo> getById(@PathVariable Long roleId) {
        return R.ok(roleService.selectRoleById(roleId));
    }

    @SaCheckPermission("system:role:query")
    @GetMapping("/fe/admin/sys/role/user/{userId}")
    public R<List<SysRoleVo>> findByUserId(@PathVariable Long userId) {
        return R.ok(roleService.selectRolesByUserId(userId));
    }

    /**
     * 角色已授权菜单节点。
     *
     * <p>返回 {@link SysMenuEntity}，其中 {@code typeId} 来自 sys_menu.type 列，
     * 授权树据此按「菜单套」分组勾选 —— 这是不能直接用 /system/role 系列端点替代的原因。</p>
     */
    @SaCheckPermission("system:role:query")
    @GetMapping("/fe/admin/sys/role/{roleId}/menus")
    public R<List<SysMenuEntity>> getRoleMenus(@PathVariable Long roleId) {
        return R.ok(menuMapper.selectMenusByRoleId(roleId));
    }

    @SaCheckPermission("system:role:add")
    @PostMapping("/fe/admin/sys/role")
    public R<Void> create(@RequestBody SysRoleBo bo) {
        roleService.checkRoleAllowed(bo);
        if (!roleService.checkRoleNameUnique(bo)) {
            return R.fail("新增角色'" + bo.getRoleName() + "'失败，角色名称已存在");
        }
        if (!roleService.checkRoleKeyUnique(bo)) {
            return R.fail("新增角色'" + bo.getRoleName() + "'失败，角色权限已存在");
        }
        return toAjax(roleService.insertRole(bo));
    }

    @SaCheckPermission("system:role:edit")
    @PutMapping("/fe/admin/sys/role/{roleId}")
    public R<Void> update(@PathVariable Long roleId, @RequestBody SysRoleBo bo) {
        bo.setRoleId(roleId);
        roleService.checkRoleAllowed(bo);
        roleService.checkRoleDataScope(roleId);
        if (!roleService.checkRoleNameUnique(bo)) {
            return R.fail("修改角色'" + bo.getRoleName() + "'失败，角色名称已存在");
        }
        if (!roleService.checkRoleKeyUnique(bo)) {
            return R.fail("修改角色'" + bo.getRoleName() + "'失败，角色权限已存在");
        }
        return toAjax(roleService.updateRole(bo));
    }

    @SaCheckPermission("system:role:remove")
    @DeleteMapping("/fe/admin/sys/role/{roleId}")
    public R<Void> delete(@PathVariable Long roleId) {
        return toAjax(roleService.deleteRoleById(roleId));
    }

    /**
     * 授权角色（菜单 + 部门）。
     *
     * <p>内部走 system 的 authDataScope：会真实写入 sys_role_menu 与 sys_role_dept；
     * admin 旧实现的 saveRoleDepts 是空方法（只打 warn），这里顺带修复。</p>
     */
    @SaCheckPermission("system:role:edit")
    @PutMapping("/fe/admin/sys/role/{roleId}/authorize")
    public R<Void> authorize(
            @PathVariable Long roleId,
            @RequestParam(required = false) List<Long> menuIds,
            @RequestParam(required = false) List<Long> deptIds) {
        SysRoleVo role = roleService.selectRoleById(roleId);
        if (role == null) {
            return R.fail("角色不存在");
        }
        SysRoleBo bo = new SysRoleBo();
        bo.setRoleId(roleId);
        bo.setRoleName(role.getRoleName());
        bo.setRoleKey(role.getRoleKey());
        bo.setRoleSort(role.getRoleSort());
        bo.setDataScope(role.getDataScope());
        bo.setStatus(role.getStatus());
        bo.setMenuIds(menuIds == null ? null : menuIds.toArray(Long[]::new));
        bo.setDeptIds(deptIds == null ? null : deptIds.toArray(Long[]::new));
        roleService.checkRoleAllowed(bo);
        return toAjax(roleService.authDataScope(bo));
    }

    @SaCheckPermission("system:role:list")
    @GetMapping("/fe/admin/sys/role/check/roleName")
    public R<Boolean> checkRoleName(
            @RequestParam String roleName,
            @RequestParam(required = false) Long excludeRoleId) {
        SysRoleBo bo = new SysRoleBo();
        bo.setRoleName(roleName);
        if (excludeRoleId != null) bo.setRoleId(excludeRoleId);
        return R.ok(roleService.checkRoleNameUnique(bo));
    }

    @SaCheckPermission("system:role:list")
    @GetMapping("/fe/admin/sys/role/check/roleKey")
    public R<Boolean> checkRoleKey(
            @RequestParam String roleKey,
            @RequestParam(required = false) Long excludeRoleId) {
        SysRoleBo bo = new SysRoleBo();
        bo.setRoleKey(roleKey);
        if (excludeRoleId != null) bo.setRoleId(excludeRoleId);
        return R.ok(roleService.checkRoleKeyUnique(bo));
    }

    /** /admin/api/role/findList —— 老前端与桌面端的角色下拉兼容端点 */
    @GetMapping("/admin/api/role/findList")
    public R<List<SysRoleVo>> findList() {
        return R.ok(roleService.selectRoleAll());
    }

    private R<Void> toAjax(int rows) {
        return rows > 0 ? R.ok() : R.fail("操作失败");
    }
}
