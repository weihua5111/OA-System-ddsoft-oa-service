package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.service.SysMenuTypeService;
import org.flowengine.admin.domain.entity.SysMenuType;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单类型控制器
 * 支持多套菜单配置
 */
@Slf4j
@Validated
@RestController("feSysMenuTypeController")
@RequestMapping("/fe/sys/menu/type")
@RequiredArgsConstructor
public class SysMenuTypeController {

    private final SysMenuTypeService menuTypeService;

    /**
     * 获取菜单类型列表
     */
    @SaCheckPermission("system:menu:list")
    @GetMapping("/list")
    public R<List<SysMenuType>> getMenuTypeList() {
        return R.ok(menuTypeService.getNormalMenuTypes());
    }

    /**
     * 获取所有菜单类型（包括停用的）
     */
    @SaCheckPermission("system:menu:list")
    @GetMapping("/all")
    public R<List<SysMenuType>> getAllMenuTypes() {
        return R.ok(menuTypeService.getAllMenuTypes());
    }

    /**
     * 获取默认菜单类型（供侧栏菜单渲染用，无需权限，只要登录即可）
     * 20260718-陈伟华-改造：返回 Map 形式的大数 ID 字符串（idStr），解决前端 JS 大数精度丢失问题
     * 字段格式与 MenuCompatController#getMenuType 列表项保持一致，便于前端统一处理
     */
    @SaCheckLogin
    @GetMapping("/default")
    public R<Map<String, Object>> getDefaultMenuType() {
        log.debug("[SysMenuTypeController] GET /fe/sys/menu/type/default called");
        SysMenuType defaultType = menuTypeService.getDefaultMenuType();
        if (defaultType == null) {
            log.warn("[SysMenuTypeController] no default menu type found (is_default=1)");
            return R.fail("No default menu type configured");
        }
        Map<String, Object> item = new LinkedHashMap<>();
        String typeIdStr = defaultType.getId() == null ? null : String.valueOf(defaultType.getId());
        item.put("typeId", typeIdStr);
        item.put("id", typeIdStr);
        item.put("idStr", typeIdStr);
        item.put("name", defaultType.getName());
        item.put("orderNum", defaultType.getOrderNum());
        item.put("status", defaultType.getStatus());
        item.put("isDefault", defaultType.getIsDefault());
        item.put("choose", "1".equals(defaultType.getIsDefault()) ? 1 : 0);
        item.put("createBy", defaultType.getCreateBy());
        item.put("createTime", defaultType.getCreateTime());
        // 20261117-chenweihua-应用按钮：透出类型级「更多设置」配置字段，供顶栏九点应用按钮解析弹框
        // more=app 时：pushType(2菜单/1URL/0剩余) moreCss(样式1-6) iconLocal(0左/1右) pointUrl/windowWidth/windowHeight
        item.put("more", defaultType.getMore());
        item.put("pushType", defaultType.getPushType());
        item.put("moreCss", defaultType.getMoreCss());
        item.put("iconLocal", defaultType.getIconLocal());
        item.put("pointUrl", defaultType.getPointUrl());
        item.put("windowWidth", defaultType.getWindowWidth());
        item.put("windowHeight", defaultType.getWindowHeight());
        log.info("[SysMenuTypeController] getDefaultMenuType: typeId={}, name={}", typeIdStr, defaultType.getName());
        return R.ok(item);
    }

    /**
     * 获取菜单类型详情
     */
    @SaCheckPermission("system:menu:query")
    @GetMapping("/{typeId}")
    public R<SysMenuType> getMenuType(@PathVariable Long typeId) {
        return R.ok(menuTypeService.getMenuTypeById(typeId));
    }

    /**
     * 新增菜单类型
     */
    @SaCheckPermission("system:menu:add")
    @PostMapping
    public R<Void> addMenuType(@Validated @RequestBody SysMenuType menuType) {
        if (!menuTypeService.checkNameUnique(menuType.getName(), null)) {
            return R.fail("新增菜单类型'" + menuType.getName() + "'失败，名称已存在");
        }
        return toAjax(menuTypeService.addMenuType(menuType));
    }

    /**
     * 更新菜单类型
     */
    @SaCheckPermission("system:menu:edit")
    @PutMapping
    public R<Void> updateMenuType(@Validated @RequestBody SysMenuType menuType) {
        if (!menuTypeService.checkNameUnique(menuType.getName(), menuType.getTypeId())) {
            return R.fail("修改菜单类型'" + menuType.getName() + "'失败，名称已存在");
        }
        return toAjax(menuTypeService.updateMenuType(menuType));
    }

    /**
     * 删除菜单类型
     */
    @SaCheckPermission("system:menu:remove")
    @DeleteMapping("/{typeId}")
    public R<Void> deleteMenuType(@PathVariable Long typeId) {
        return toAjax(menuTypeService.deleteMenuType(typeId));
    }

    /**
     * 批量删除菜单类型
     */
    @SaCheckPermission("system:menu:remove")
    @DeleteMapping("/batch")
    public R<Void> deleteMenuTypes(@RequestBody List<Long> typeIds) {
        return toAjax(menuTypeService.deleteMenuTypes(typeIds));
    }

    /**
     * 设置默认菜单类型
     */
    @SaCheckPermission("system:menu:edit")
    @PutMapping("/default/{typeId}")
    public R<Void> setDefault(@PathVariable Long typeId) {
        return toAjax(menuTypeService.setDefault(typeId));
    }

    /**
     * 复制菜单类型
     */
    @SaCheckPermission("system:menu:add")
    @PostMapping("/copy/{typeId}")
    public R<Long> copyMenuType(@PathVariable Long typeId, @RequestParam String newName) {
        Long newTypeId = menuTypeService.copyMenuType(typeId, newName);
        if (newTypeId == null) {
            return R.fail("复制菜单类型失败，原始类型不存在");
        }
        return R.ok(newTypeId);
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
