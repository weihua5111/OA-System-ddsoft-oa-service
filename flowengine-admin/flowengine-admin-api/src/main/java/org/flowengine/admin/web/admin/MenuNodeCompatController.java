package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.entity.SysMenuEntity;
import org.flowengine.admin.infrastructure.mapper.SysMenuMapper;
import org.flowengine.common.result.R;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 20260425-MenuNodeCompatController
 * 
 * Purpose: Handle /menu/* paths that the new frontend calls directly.
 * 
 * New frontend calls old backend API paths -> compatible endpoints:
 * <ul>
 *   <li>GET  /menu/getMenuByMenuType -> Get menu list by type</li>
 *   <li>GET  /menu/getMenu          -> Get menu detail</li>
 *   <li>POST /menu/save             -> Save menu node</li>
 *   <li>POST /menu/updateSort       -> Update menu sort</li>
 * </ul>
 */
@Slf4j
@RestController("flowengineMenuNodeCompatController")
@RequestMapping("/fe/menu")
@RequiredArgsConstructor
public class MenuNodeCompatController {

    private final SysMenuMapper sysMenuMapper;

    @GetMapping("/getMenuByMenuType")
    @SaCheckLogin
    public R<Map<String, Object>> getMenuByMenuType(
            @RequestParam(value = "type", required = false, defaultValue = "biz-container") String type,
            @RequestParam(value = "parentId", required = false, defaultValue = "0") String parentId,
            @RequestParam(value = "isShow", required = false) String isShow) {
        log.info("[CompatAPI] GET /menu/getMenuByMenuType called, type={}, parentId={}, isShow={}", type, parentId, isShow);

        List<SysMenuEntity> menus;
        Long typeIdLong = null;
        try {
            typeIdLong = Long.parseLong(type);
        } catch (NumberFormatException ignored) {
        }

        LambdaQueryWrapper<SysMenuEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysMenuEntity::getDelFlag, "0");

        if (typeIdLong != null) {
            wrapper.eq(SysMenuEntity::getTypeId, typeIdLong);
        }

        if (parentId != null && !parentId.equals("0")) {
            try {
                wrapper.eq(SysMenuEntity::getParentId, Long.parseLong(parentId));
            } catch (NumberFormatException ignored) {
            }
        }

        wrapper.orderByAsc(SysMenuEntity::getSort);
        menus = sysMenuMapper.selectList(wrapper);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("menuType", type);
        result.put("menuList", menus);
        result.put("bizContainerMenus", new ArrayList<>());
        return R.ok(result);
    }

    @GetMapping("/getMenu")
    @SaCheckLogin
    public R<SysMenuEntity> getMenu(@RequestParam("id") Long id) {
        log.info("[CompatAPI] GET /menu/getMenu called, id={}", id);
        SysMenuEntity menu = sysMenuMapper.selectById(id);
        return R.ok(menu);
    }

    @PostMapping("/save")
    @SaCheckPermission("system:menu:edit")
    @Transactional(rollbackFor = Exception.class)
    public R<Map<String, Object>> saveMenu(@RequestBody Map<String, Object> params) {
        log.info("[CompatAPI] POST /menu/save called, params={}", params);

        SysMenuEntity menu = new SysMenuEntity();

        Object menuIdObj = params.get("menuId");
        if (menuIdObj != null) {
            try {
                Long menuId = menuIdObj instanceof Number
                    ? ((Number) menuIdObj).longValue()
                    : Long.parseLong(menuIdObj.toString());
                menu.setMenuId(menuId);
            } catch (NumberFormatException ignored) {
            }
        }

        menu.setMenuName(getString(params, "name"));
        menu.setHref(getString(params, "href"));
        menu.setIcon(getString(params, "icon"));
        menu.setPath(getString(params, "path"));
        menu.setComponent(getString(params, "component"));
        menu.setPerms(getString(params, "perms"));
        menu.setRemark(getString(params, "remark"));

        Object parentIdObj = params.get("parentId");
        if (parentIdObj != null) {
            try {
                menu.setParentId(parentIdObj instanceof Number
                    ? ((Number) parentIdObj).longValue()
                    : Long.parseLong(parentIdObj.toString()));
            } catch (NumberFormatException ignored) {
            }
        }

        Object sortObj = params.get("sort");
        if (sortObj != null) {
            menu.setSort(sortObj instanceof Number
                ? ((Number) sortObj).intValue()
                : Integer.parseInt(sortObj.toString()));
        }

        Object typeIdObj = params.get("typeId");
        if (typeIdObj != null) {
            try {
                menu.setTypeId(typeIdObj instanceof Number
                    ? ((Number) typeIdObj).longValue()
                    : Long.parseLong(typeIdObj.toString()));
            } catch (NumberFormatException ignored) {
            }
        }

        menu.setDelFlag("0");
        menu.setStatus(getString(params, "status", "0"));
        menu.setIsShow(getInt(params, "isShow", 1));
        menu.setIsFrame(getString(params, "isFrame", "1"));
        menu.setIsCache(getString(params, "isCache", "0"));
        menu.setMenuType(getString(params, "menuType", "C"));
        menu.setVisible(getString(params, "visible", "0"));
        menu.setCreateTime(java.time.LocalDateTime.now());

        Map<String, Object> response = new LinkedHashMap<>();

        if (menu.getMenuId() != null) {
            sysMenuMapper.updateById(menu);
            response.put("id", menu.getMenuId());
            log.info("[CompatAPI] POST /menu/save updated menu, id={}", menu.getMenuId());
        } else {
            sysMenuMapper.insert(menu);
            response.put("id", menu.getMenuId());
            log.info("[CompatAPI] POST /menu/save inserted menu, id={}", menu.getMenuId());
        }

        return R.ok(response);
    }

    @PostMapping("/updateSort")
    @SaCheckPermission("system:menu:edit")
    @Transactional(rollbackFor = Exception.class)
    public R<Void> updateSort(@RequestParam("id") Long id, @RequestParam("sortOrder") Integer sortOrder) {
        log.info("[CompatAPI] POST /menu/updateSort called, id={}, sortOrder={}", id, sortOrder);
        SysMenuEntity menu = new SysMenuEntity();
        menu.setMenuId(id);
        menu.setSort(sortOrder);
        sysMenuMapper.updateById(menu);
        return R.ok();
    }

    private String getString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    private String getString(Map<String, Object> map, String key, String defaultValue) {
        Object value = map.get(key);
        return value != null && !value.toString().isBlank() ? value.toString() : defaultValue;
    }

    // 20260519-陈伟华-菜单管理100%对齐：兼容isShow整数字段解析
    private Integer getInt(Map<String, Object> map, String key, Integer defaultValue) {
        Object value = map.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }
}
