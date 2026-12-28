package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.menu.domain.SysMenuType;
import org.flowengine.system.menu.domain.SysMenuTypeConfig;
import org.flowengine.system.service.MenuAdminActionPort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单类型控制器
 * 支持多套菜单配置
 *
 * <p>读写均委派同一领域端口 {@link MenuAdminActionPort}（与菜单管理页 /fe/sys/menu/*
 * 及 AI Action Mesh menu.type.* 双轨同源），保留原 URL、权限注解、DTO 与返回体兼容。</p>
 */
@Slf4j
@Validated
@RestController("feSysMenuTypeController")
@RequestMapping("/fe/sys/menu/type")
@RequiredArgsConstructor
public class SysMenuTypeController {

    private final MenuAdminActionPort menuAdminPort;

    /**
     * 获取菜单类型列表
     */
    @SaCheckPermission("system:menu:list")
    @GetMapping("/list")
    public R<List<SysMenuType>> getMenuTypeList() {
        return R.ok(menuAdminPort.listMenuTypes(null, true));
    }

    /**
     * 获取所有菜单类型（包括停用的）
     */
    @SaCheckPermission("system:menu:list")
    @GetMapping("/all")
    public R<List<SysMenuType>> getAllMenuTypes() {
        return R.ok(menuAdminPort.listMenuTypes(null, false));
    }

    /**
     * 获取默认菜单类型（供侧栏菜单渲染用，无需权限，只要登录即可）
     * 改造：返回 Map 形式的大数 ID 字符串（idStr），解决前端 JS 大数精度丢失问题
     * 字段格式与 MenuCompatController#getMenuType 列表项保持一致，便于前端统一处理
     */
    @SaCheckLogin
    @GetMapping("/default")
    public R<Map<String, Object>> getDefaultMenuType() {
        log.debug("[SysMenuTypeController] GET /fe/sys/menu/type/default called");
        SysMenuType defaultType = menuAdminPort.getDefaultMenuType();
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
        List<SysMenuType> types = menuAdminPort.listMenuTypes(typeId, false);
        return R.ok(types == null || types.isEmpty() ? null : types.get(0));
    }

    /**
     * 新增菜单类型
     */
    @SaCheckPermission("system:menu:add")
    @PostMapping
    public R<Void> addMenuType(@Validated @RequestBody SysMenuType menuType) {
        try {
            menuAdminPort.saveMenuType(toParams(menuType, true));
            return toAjax(true);
        } catch (ServiceException e) {
            if (e.getMessage() != null && e.getMessage().contains("MENU_TYPE_NAME_DUPLICATE")) {
                return R.fail("新增菜单类型'" + menuType.getName() + "'失败，名称已存在");
            }
            log.warn("[SysMenuTypeController] addMenuType failed: {}", e.getMessage());
            return toAjax(false);
        }
    }

    /**
     * 更新菜单类型
     */
    @SaCheckPermission("system:menu:edit")
    @PutMapping
    public R<Void> updateMenuType(@Validated @RequestBody SysMenuType menuType) {
        try {
            menuAdminPort.saveMenuType(toParams(menuType, false));
            return toAjax(true);
        } catch (ServiceException e) {
            if (e.getMessage() != null && e.getMessage().contains("MENU_TYPE_NAME_DUPLICATE")) {
                return R.fail("修改菜单类型'" + menuType.getName() + "'失败，名称已存在");
            }
            log.warn("[SysMenuTypeController] updateMenuType failed: {}", e.getMessage());
            return toAjax(false);
        }
    }

    /**
     * 删除菜单类型
     */
    @SaCheckPermission("system:menu:remove")
    @DeleteMapping("/{typeId}")
    public R<Void> deleteMenuType(@PathVariable Long typeId) {
        try {
            menuAdminPort.deleteMenuType(typeId);
            return toAjax(true);
        } catch (ServiceException e) {
            log.warn("[SysMenuTypeController] deleteMenuType failed: {}", e.getMessage());
            return toAjax(false);
        }
    }

    /**
     * 批量删除菜单类型
     */
    @SaCheckPermission("system:menu:remove")
    @DeleteMapping("/batch")
    public R<Void> deleteMenuTypes(@RequestBody List<Long> typeIds) {
        if (typeIds == null || typeIds.isEmpty()) {
            return toAjax(false);
        }
        boolean any = false;
        try {
            for (Long typeId : typeIds) {
                if (typeId == null) {
                    continue;
                }
                try {
                    menuAdminPort.deleteMenuType(typeId);
                    any = true;
                } catch (ServiceException e) {
                    if (e.getMessage() == null || !e.getMessage().contains("MENU_TYPE_NOT_FOUND")) {
                        throw e;
                    }
                }
            }
            return toAjax(any);
        } catch (ServiceException e) {
            log.warn("[SysMenuTypeController] deleteMenuTypes failed: {}", e.getMessage());
            return toAjax(false);
        }
    }

    /**
     * 设置默认菜单类型
     */
    @SaCheckPermission("system:menu:edit")
    @PutMapping("/default/{typeId}")
    public R<Void> setDefault(@PathVariable Long typeId) {
        try {
            menuAdminPort.setDefaultMenuType(typeId);
            return toAjax(true);
        } catch (ServiceException e) {
            log.warn("[SysMenuTypeController] setDefault failed: {}", e.getMessage());
            return toAjax(false);
        }
    }

    /**
     * 实体 DTO → 端口参数 Map。
     * create=true 时对未传字段按旧直接插库的列默认值（status='0'/is_default='0'/order_num=0）补齐，
     * 保持 POST /fe/sys/menu/type 原有落库语义。
     */
    private Map<String, Object> toParams(SysMenuType t, boolean create) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (t.getTypeId() != null) {
            m.put("id", t.getTypeId());
        }
        m.put("name", t.getName());
        putIfNotNull(m, "subNameOne", t.getSubNameOne());
        putIfNotNull(m, "subNameTwo", t.getSubNameTwo());
        putIfNotNull(m, "subNameTre", t.getSubNameTre());
        putIfNotNull(m, "subNameOneColor", t.getSubNameOneColor());
        putIfNotNull(m, "color", t.getColor());
        putIfNotNull(m, "fontSize", t.getFontSize());
        putIfNotNull(m, "menuLocal", t.getMenuLocal());
        putIfNotNull(m, "layout", t.getLayout());
        putIfNotNull(m, "more", t.getMore());
        if (t.getMoreCounts() != null) {
            m.put("moreCounts", t.getMoreCounts());
        }
        putIfNotNull(m, "moreCss", t.getMoreCss());
        putIfNotNull(m, "pushType", t.getPushType());
        putIfNotNull(m, "pointUrl", t.getPointUrl());
        putIfNotNull(m, "windowWidth", t.getWindowWidth());
        putIfNotNull(m, "windowHeight", t.getWindowHeight());
        putIfNotNull(m, "iconPath", t.getIconPath());
        putIfNotNull(m, "iconLocal", t.getIconLocal());
        putIfNotNull(m, "imgList", t.getImgList());
        putIfNotNull(m, "displayType", t.getDisplayType());
        putIfNotNull(m, "effectPage", t.getEffectPage());
        putIfNotNull(m, "floatPosition", t.getFloatPosition());
        putIfNotNull(m, "isMovable", t.getIsMovable());
        putIfNotNull(m, "isCollapsed", t.getIsCollapsed());
        putIfNotNull(m, "contextMenuId", t.getContextMenuId());
        putIfNotNull(m, "remark", t.getRemark());
        if (t.getOrderNum() != null) {
            m.put("orderNum", t.getOrderNum());
        } else if (create) {
            m.put("orderNum", 0);
        }
        if (t.getStatus() != null) {
            m.put("status", t.getStatus());
        } else if (create) {
            m.put("status", "0");
        }
        if (t.getIsDefault() != null) {
            m.put("isDefault", t.getIsDefault());
        } else if (create) {
            m.put("isDefault", "0");
        }
        if (t.getConfigs() != null) {
            List<Map<String, Object>> configs = new ArrayList<>();
            for (SysMenuTypeConfig cfg : t.getConfigs()) {
                if (cfg == null) {
                    continue;
                }
                Map<String, Object> one = new LinkedHashMap<>();
                putIfNotNull(one, "displayType", cfg.getDisplayType());
                putIfNotNull(one, "effectPage", cfg.getEffectPage());
                putIfNotNull(one, "floatPosition", cfg.getFloatPosition());
                putIfNotNull(one, "isMovable", cfg.getIsMovable());
                putIfNotNull(one, "isCollapsed", cfg.getIsCollapsed());
                configs.add(one);
            }
            m.put("configs", configs);
        }
        return m;
    }

    private static void putIfNotNull(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok("success") : R.fail("operation failed");
    }
}
