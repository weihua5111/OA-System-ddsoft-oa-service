package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.lang.tree.Tree;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysMenu;
import org.flowengine.system.domain.bo.SysMenuBo;
import org.flowengine.system.domain.vo.RouterVo;
import org.flowengine.system.domain.vo.SysMenuVo;
import org.flowengine.system.service.ISysMenuService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/**
 * 菜单信息（dromara 原生骨架，只读兼容层）
 *
 * <p><b>菜单加载与菜单管理的真实入口是 OA 自建的
 * {@code org.flowengine.admin.web.admin.MenuCompatController}（{@code /fe/sys/menu/*}）
 * 与 {@code org.flowengine.admin.web.admin.SysMenuController}（{@code /fe/admin/sys/menu/*}），
 * 前端 {@code /menu-admin/home} 走那两套。</b>
 *
 * <p>20261116 功能去重：RuoYi 菜单管理页前端已不存在，本 Controller 删除全部写端点
 * （新增/修改/删除/级联删除）与零调用读端点（getInfo/roleMenuTreeselect）。
 * 仅保留仍被存活页面调用的读端点：
 * <ul>
 *   <li>{@code /getRouters}：前端 dynamic 路由模式的唯一菜单/路由数据源
 *   （{@code src/store/modules/route/index.ts} 的 initDynamicAuthRoute），20261122 恢复；</li>
 *   <li>{@code /list}：menu-admin 的 MenuBadgeManager、代码生成抽屉的 MenuTreeSelect；</li>
 *   <li>{@code /treeselect}：租户套餐抽屉的 MenuTree；</li>
 *   <li>{@code /tenantPackageMenuTreeselect}：租户套餐抽屉。</li>
 * </ul>
 * 服务层 {@link ISysMenuService} 为角色/租户/权限/SSO 共享基础设施，保留。
 *
 * @author 陈伟华
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/menu")
@Lazy(false)  // 关键菜单Controller，立即初始化确保前端连接时立即可用
public class SysMenuController {

    private final ISysMenuService menuService;

    /**
     * 获取当前用户的路由信息
     *
     * <p>前端 {@code VITE_AUTH_ROUTE_MODE=dynamic} 时唯一的路由/菜单来源：
     * 由登录用户可访问的菜单树生成 RouterVo 树，用于注册业务路由与侧栏菜单。
     */
    @GetMapping("/getRouters")
    public R<List<RouterVo>> getRouters() {
        Long userId = LoginHelper.getUserId();
        List<SysMenu> menus = menuService.selectMenuTreeByUserId(userId);
        return R.ok(menuService.buildMenus(menus));
    }

    /**
     * 获取菜单列表
     */
    @SaCheckRole(value = {
        TenantConstants.SUPER_ADMIN_ROLE_KEY,
        TenantConstants.TENANT_ADMIN_ROLE_KEY
    }, mode = SaMode.OR)
    @SaCheckPermission("system:menu:list")
    @GetMapping("/list")
    public R<List<SysMenuVo>> list(SysMenuBo menu) {
        List<SysMenuVo> menus = menuService.selectMenuList(menu, LoginHelper.getUserId());
        return R.ok(menus);
    }

    /**
     * 获取菜单下拉树列表
     */
    @SaCheckPermission("system:menu:query")
    @GetMapping("/treeselect")
    public R<List<Tree<Long>>> treeselect(SysMenuBo menu) {
        List<SysMenuVo> menus = menuService.selectMenuList(menu, LoginHelper.getUserId());
        return R.ok(menuService.buildMenuTreeSelect(menus));
    }

    /**
     * 加载对应租户套餐菜单列表树
     *
     * @param packageId 租户套餐ID
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @SaCheckPermission("system:menu:query")
    @GetMapping(value = "/tenantPackageMenuTreeselect/{packageId}")
    public R<MenuTreeSelectVo> tenantPackageMenuTreeselect(@PathVariable("packageId") Long packageId) {
        List<SysMenuVo> menus = menuService.selectMenuList(LoginHelper.getUserId());
        List<Tree<Long>> list = menuService.buildMenuTreeSelect(menus);
        // 删除租户管理菜单
        list.removeIf(menu -> menu.getId() == 6L);
        List<Long> ids = new ArrayList<>();
        if (packageId > 0L) {
            ids = menuService.selectMenuListByPackageId(packageId);
        }
        MenuTreeSelectVo selectVo = new MenuTreeSelectVo(ids, list);
        return R.ok(selectVo);
    }

    /**
     * 角色/租户套餐菜单列表树信息
     *
     * @param checkedKeys 选中菜单列表
     * @param menus       菜单下拉树结构列表
     */
    public record MenuTreeSelectVo(List<Long> checkedKeys, List<Tree<Long>> menus) {
    }

}