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
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.menu.domain.SysMenuEntity;
import org.flowengine.system.service.MenuAdminActionPort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统菜单管理REST API
 * 参照oa-jees… jeespring MenuController实现
 *
 * <p>菜单节点读写委派同一领域端口 {@link MenuAdminActionPort}（与 /fe/sys/menu/*
 * 及 AI Action Mesh menu.node.* 双轨同源）；角色/用户授权查询仍经 SysMenuApplicationService，
 * 保留原 URL、权限注解、DTO 与返回体兼容。</p>
 */
@Slf4j
@RestController("feSysMenuController")
@RequiredArgsConstructor
@RequestMapping("/fe/admin/sys/menu")
@Tag(name = "系统菜单管理", description = "菜单管理相关接口")
public class SysMenuController {

    private final SysMenuApplicationService menuService;
    private final MenuAdminActionPort menuAdminPort;

    @GetMapping("/tree")
    @Operation(summary = "获取菜单树")
    @SaCheckPermission("system:menu:list")
    public R<List<SysMenuEntity>> getTree() {
        List<SysMenuEntity> allMenus = menuAdminPort.listMenuNodes();
        return R.ok(buildMenuTree(allMenus, 0L));
    }

    @GetMapping("/all")
    @Operation(summary = "获取所有菜单列表")
    @SaCheckPermission("system:menu:list")
    public R<List<SysMenuEntity>> getAll() {
        return R.ok(menuAdminPort.listMenuNodes());
    }

    @GetMapping("/{menuId}")
    @Operation(summary = "获取菜单详情")
    @SaCheckPermission("system:menu:query")
    public R<SysMenuEntity> getDetail(
            @Parameter(description = "菜单ID") @PathVariable Long menuId) {
        return R.ok(menuAdminPort.getMenuNode(menuId));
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

    // 本端点按调用方给定的 userId 返回其按钮级权限码，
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
        return R.ok(menuAdminPort.listMenuNodesByParent(parentId));
    }

    @PostMapping
    @Operation(summary = "创建菜单")
    @SaCheckPermission("system:menu:add")
    public R<SysMenuEntity> create(@Validated @RequestBody SysMenuSaveDTO dto) {
        Long parentId = dto.getParentId() != null ? dto.getParentId() : 0L;
        if (menuService.checkMenuNameUnique(parentId, dto.getMenuName(), 0L)) {
            throw new IllegalArgumentException("菜单名称已存在");
        }
        if (dto.getPerms() != null && !dto.getPerms().isEmpty()
                && menuService.checkPermsUnique(dto.getPerms(), 0L)) {
            throw new IllegalArgumentException("权限标识已存在");
        }
        Map<String, Object> params = toNodeParams(dto, null, true, parentId);
        Map<String, Object> saved = menuAdminPort.saveMenuNode(params);
        Long menuId = toLong(saved.get("menuId"));
        log.info("创建菜单成功: menuId={}, menuName={}", menuId, dto.getMenuName());
        return R.ok(menuAdminPort.getMenuNode(menuId));
    }

    @PutMapping("/{menuId}")
    @Operation(summary = "更新菜单")
    @SaCheckPermission("system:menu:edit")
    public R<SysMenuEntity> update(
            @Parameter(description = "菜单ID") @PathVariable Long menuId,
            @Validated @RequestBody SysMenuSaveDTO dto) {
        SysMenuEntity existing = menuAdminPort.getMenuNode(menuId);
        if (existing == null) {
            throw new IllegalArgumentException("菜单不存在");
        }
        Long parentId = dto.getParentId() != null ? dto.getParentId() : 0L;
        if (menuService.checkMenuNameUnique(parentId, dto.getMenuName(), menuId)) {
            throw new IllegalArgumentException("菜单名称已存在");
        }
        if (dto.getPerms() != null && !dto.getPerms().isEmpty()
                && menuService.checkPermsUnique(dto.getPerms(), menuId)) {
            throw new IllegalArgumentException("权限标识已存在");
        }
        Map<String, Object> params = toNodeParams(dto, existing, false, parentId);
        params.put("menuId", menuId);
        params.put("id", menuId);
        menuAdminPort.saveMenuNode(params);
        log.info("更新菜单成功: menuId={}, menuName={}", menuId, dto.getMenuName());
        return R.ok(menuAdminPort.getMenuNode(menuId));
    }

    @DeleteMapping("/{menuId}")
    @Operation(summary = "删除菜单")
    @SaCheckPermission("system:menu:remove")
    public R<Void> delete(
            @Parameter(description = "菜单ID") @PathVariable Long menuId) {
        // 保留管理侧删除前置校验（子菜单 / 角色引用），写入统一委派端口
        menuAdminPort.deleteMenuNode(menuId, true);
        log.info("删除菜单成功: menuId={}", menuId);
        return R.ok("success");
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

    // 原先取不到登录态时兜底返回 1L / "admin"，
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

    // ==================== 内部工具 ====================

    private Map<String, Object> toNodeParams(SysMenuSaveDTO dto, SysMenuEntity existing,
                                             boolean create, Long parentId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", dto.getMenuName());
        m.put("parentId", parentId);
        m.put("sort", dto.getSort() != null ? dto.getSort()
                : (existing != null && existing.getSort() != null ? existing.getSort() : 0));
        Long typeId = dto.getType();
        if (typeId == null && parentId != null && parentId > 0) {
            SysMenuEntity parent = menuAdminPort.getMenuNode(parentId);
            if (parent != null) {
                typeId = parent.getTypeId();
            }
        }
        if (typeId == null && existing != null) {
            typeId = existing.getTypeId();
        }
        if (typeId != null) {
            m.put("typeId", typeId);
        }
        putIfNotNull(m, "path", dto.getPath());
        putIfNotNull(m, "component", dto.getComponent());
        putIfNotNull(m, "routeName", dto.getRouteName());
        m.put("isFrame", dto.getIsFrame() != null ? dto.getIsFrame()
                : (existing != null ? existing.getIsFrame() : "0"));
        m.put("isCache", dto.getIsCache() != null ? dto.getIsCache()
                : (existing != null ? existing.getIsCache() : "0"));
        m.put("menuType", dto.getMenuType() != null ? dto.getMenuType()
                : (existing != null ? existing.getMenuType() : "C"));
        m.put("visible", dto.getVisible() != null ? dto.getVisible()
                : (existing != null ? existing.getVisible() : "0"));
        m.put("status", dto.getStatus() != null ? dto.getStatus()
                : (existing != null ? existing.getStatus() : "0"));
        m.put("perms", dto.getPerms());
        m.put("icon", dto.getIcon() != null ? dto.getIcon()
                : (existing != null ? existing.getIcon() : "#"));
        putIfNotNull(m, "href", dto.getHref());
        putIfNotNull(m, "target", dto.getTarget());
        putIfNotNull(m, "topMenuId", dto.getTopMenuId());
        putIfNotNull(m, "appIcon", dto.getAppIcon());
        putIfNotNull(m, "isFolding", dto.getIsFolding());
        putIfNotNull(m, "foldingType", dto.getFoldingType());
        putIfNotNull(m, "menuAddress", dto.getMenuAddress());
        putIfNotNull(m, "menuCategory", dto.getMenuCategory());
        m.put("isShow", parseIsShow(dto.getIsShow()));
        putIfNotNull(m, "remark", dto.getRemark());
        return m;
    }

    private static void putIfNotNull(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private static Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // 兼容isShow字段整数化，支持0/1与旧布尔语义
    private Integer parseIsShow(String isShow) {
        if (isShow == null || isShow.isBlank()) {
            return 1;
        }
        String normalized = isShow.trim();
        if ("1".equals(normalized) || "true".equalsIgnoreCase(normalized)) {
            return 1;
        }
        if ("0".equals(normalized) || "false".equalsIgnoreCase(normalized)) {
            return 0;
        }
        try {
            return Integer.parseInt(normalized);
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    private List<SysMenuEntity> buildMenuTree(List<SysMenuEntity> allMenus, Long parentId) {
        List<SysMenuEntity> tree = new ArrayList<>();
        if (allMenus == null) {
            return tree;
        }
        for (SysMenuEntity menu : allMenus) {
            Long pid = menu.getParentId() == null ? 0L : menu.getParentId();
            if (pid.equals(parentId)) {
                List<SysMenuEntity> children = buildMenuTree(allMenus, menu.getMenuId());
                menu.setChildren(children);
                menu.setHasChildren(!children.isEmpty());
                tree.add(menu);
            }
        }
        return tree;
    }
}
