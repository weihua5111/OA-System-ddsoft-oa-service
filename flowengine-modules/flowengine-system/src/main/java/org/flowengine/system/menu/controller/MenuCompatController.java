package org.flowengine.system.menu.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.menu.domain.SysMenuExtend;
import org.flowengine.system.menu.domain.SysMenuType;
import org.flowengine.system.menu.domain.SysMenuTypeConfig;
import org.flowengine.system.menu.mapper.SysMenuExtendMapper;
import org.flowengine.system.menu.mapper.SysMenuTypeConfigMapper;
import org.flowengine.system.menu.service.SysMenuPopupService;
import org.flowengine.system.service.MenuAdminActionPort;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * MenuCompatController
 *
 * <p><b>OA 菜单体系的真实入口 Controller。前端 {@code /menu-admin/home}（菜单管理首页）以及侧栏菜单渲染，
 * 全部走本 Controller 的 {@code /fe/sys/menu/*} 接口。</b></p>
 *
 * <p>菜单类型（sys_menu_type / sys_menu_type_config）与菜单节点（sys_menu / sys_menu_extend）的
 * 读写统一委派领域端口 {@link MenuAdminActionPort}（与 AI Action Mesh menu.* 动作双轨同源）；
 * 本类只保留参数解析、响应体字段兼容、兼容缓存失效与弹框/访问验证等外围逻辑，
 * 不再直接拼 SQL 写业务表。</p>
 */
@Slf4j
@RestController("feMenuCompatController")
@RequestMapping("/fe/sys")
@RequiredArgsConstructor
public class MenuCompatController {

    private final MenuAdminActionPort menuAdminPort;
    // 菜单访问弹框的判定与限次，计数落 sys_menu_popup_stat
    private final SysMenuPopupService menuPopupService;
    private final SysMenuTypeConfigMapper menuTypeConfigMapper;
    private final SysMenuExtendMapper sysMenuExtendMapper;
    private final JdbcTemplate jdbcTemplate;
    private final MenuCompatCache menuCompatCache;

    /**
     * SQL注入检测模式
     */
    private static final Pattern SQL_INJECTION_PATTERN = Pattern.compile(
        "('.+--)|(;)|(\\b(SELECT|INSERT|UPDATE|DELETE|DROP|ALTER|CREATE|TRUNCATE|EXEC|UNION|OR|AND)\\b.*\\b(WHERE|FROM|INTO|SET|VALUES)\\b)",
        Pattern.CASE_INSENSITIVE
    );

    private boolean isSqlInjectionSafe(String input) {
        if (input == null || input.trim().isEmpty()) {
            return false;
        }
        if (SQL_INJECTION_PATTERN.matcher(input).find()) {
            log.warn("[Security] 检测到潜在SQL注入输入: input={}", input);
            return false;
        }
        String[] dangerousChars = {"'", ";", "--", "/*", "*/", "xp_", "sp_"};
        for (String danger : dangerousChars) {
            if (input.contains(danger)) {
                log.warn("[Security] 检测到危险字符: char={}, input={}", danger, input);
                return false;
            }
        }
        return true;
    }

    private Long validateNumericInput(String input) {
        if (input == null || input.trim().isEmpty()) {
            return null;
        }
        if (!isSqlInjectionSafe(input)) {
            return null;
        }
        try {
            return Long.parseLong(input.trim());
        } catch (NumberFormatException e) {
            log.warn("[Security] 数字格式验证失败: input={}", input);
            return null;
        }
    }

    /** 去掉领域异常消息的 [CODE] 前缀，保持兼容接口既有提示文案 */
    private static String stripCode(ServiceException e) {
        String msg = e == null ? null : e.getMessage();
        if (msg == null) {
            return "operation failed";
        }
        if (msg.startsWith("[")) {
            int idx = msg.indexOf(']');
            if (idx > 0 && idx + 1 < msg.length()) {
                return msg.substring(idx + 1).trim();
            }
        }
        return msg;
    }

    // ==================== Menu Type API ====================

    @PostMapping("/menu/getMenuType")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getMenuType(@RequestBody(required = false) Map<String, Object> params) {
        log.debug("[CompatAPI] POST /sys/menu/getMenuType called, params={}", params);
        Long queryId = getLong(params == null ? Collections.emptyMap() : params, "id");
        if (queryId == null) {
            queryId = getLong(params == null ? Collections.emptyMap() : params, "menuTypeId");
        }

        List<SysMenuType> types = menuAdminPort.listMenuTypes(queryId, true);

        List<Map<String, Object>> result = new ArrayList<>();
        for (SysMenuType type : types) {
            Map<String, Object> item = new LinkedHashMap<>();
            String typeIdStr = type.getTypeId() == null ? null : String.valueOf(type.getTypeId());
            item.put("typeId", typeIdStr);
            item.put("id", typeIdStr);
            item.put("idStr", typeIdStr);
            item.put("name", type.getName());
            item.put("orderNum", type.getOrderNum());
            item.put("status", type.getStatus());
            item.put("isDefault", type.getIsDefault());
            item.put("choose", "1".equals(type.getIsDefault()) ? 1 : 0);
            item.put("createBy", type.getCreateBy());
            item.put("createTime", type.getCreateTime());
            item.put("more", type.getMore());
            item.put("pushType", type.getPushType());
            item.put("moreCss", type.getMoreCss());
            item.put("iconLocal", type.getIconLocal());
            item.put("pointUrl", type.getPointUrl());
            item.put("windowWidth", type.getWindowWidth());
            item.put("windowHeight", type.getWindowHeight());
            result.add(item);
        }
        return R.ok(result);
    }

    // 注意：GET /fe/sys/menu/type/default 已由 SysMenuTypeController#getDefaultMenuType 提供（前端走 /fe/sys/menu/type/default）

    @PostMapping("/menu/v2/getMenuType")
    @SaCheckLogin
    public R<Map<String, Object>> getV2MenuType(@RequestBody(required = false) Map<String, Object> params) {
        log.debug("[CompatAPI] POST /sys/menu/v2/getMenuType called, params={}", params);
        List<SysMenuType> types = menuAdminPort.listMenuTypes(null, true);

        List<Map<String, Object>> convertedTypes = new ArrayList<>();
        for (SysMenuType type : types) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("typeId", type.getTypeId() == null ? null : String.valueOf(type.getTypeId()));
            item.put("name", type.getName());
            item.put("orderNum", type.getOrderNum());
            item.put("status", type.getStatus());
            item.put("isDefault", type.getIsDefault());
            item.put("createBy", type.getCreateBy());
            item.put("createTime", type.getCreateTime());
            item.put("id", item.get("typeId"));
            convertedTypes.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", convertedTypes);
        result.put("total", types.size());
        result.put("pageNo", 1);
        result.put("pageSize", 20);
        return R.ok(result);
    }

    @PostMapping("/menu/addMenuType")
    @SaCheckPermission("system:menu:add")
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public R<Map<String, Object>> addMenuType(@RequestBody Map<String, Object> params) {
        log.debug("[CompatAPI] POST /sys/menu/addMenuType called, params={}", params);
        try {
            Map<String, Object> saved = menuAdminPort.saveMenuType(params);
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("id", saved.get("id"));
            response.put("name", saved.get("name"));
            response.put("code", "0");
            return R.ok(response);
        } catch (ServiceException e) {
            return R.fail(stripCode(e));
        }
    }

    @PostMapping("/menu/delMenuType")
    @SaCheckPermission("system:menu:remove")
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public R<Void> delMenuType(@RequestBody Map<String, Object> params) {
        log.debug("[CompatAPI] POST /sys/menu/delMenuType called, params={}", params);

        Object idObj = params.get("id");
        if (idObj == null) {
            return R.fail("Menu type ID cannot be empty");
        }
        String typeIdStr = idObj instanceof Number
            ? String.valueOf(((Number) idObj).longValue())
            : idObj.toString();
        Long validatedId = validateNumericInput(typeIdStr);
        if (validatedId == null) {
            log.warn("[Security] type_id包含非法字符或格式错误: typeIdStr={}", typeIdStr);
            return R.fail("Invalid type_id format");
        }
        try {
            menuAdminPort.deleteMenuType(validatedId);
            menuCompatCache.evictMenuList(validatedId);
            menuCompatCache.evictAllMenus();
            return R.ok();
        } catch (ServiceException e) {
            return R.fail(stripCode(e));
        } catch (Exception e) {
            log.error("[CompatAPI] Delete failed", e);
            return R.fail("Failed to delete menu type: " + e.getMessage());
        }
    }

    @PutMapping("/menu/setDefaultMenuType")
    @SaCheckPermission("system:menu:edit")
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public R<Void> setDefaultMenuType(@RequestBody Map<String, Object> params) {
        log.debug("[CompatAPI] PUT /fe/sys/menu/setDefaultMenuType called, params={}", params);
        Object idObj = params.get("id");
        if (idObj == null) {
            log.warn("[CompatAPI] id is null");
            return R.fail("Menu type ID cannot be empty");
        }
        String typeIdStr = idObj instanceof Number
            ? String.valueOf(((Number) idObj).longValue())
            : idObj.toString();
        Long validatedId = validateNumericInput(typeIdStr);
        if (validatedId == null) {
            log.warn("[Security] type_id包含非法字符或格式错误: typeIdStr={}", typeIdStr);
            return R.fail("Invalid type_id format");
        }
        try {
            menuAdminPort.setDefaultMenuType(validatedId);
            return R.ok();
        } catch (ServiceException e) {
            return R.fail(stripCode(e));
        } catch (Exception e) {
            log.error("[CompatAPI] SQL execution failed", e);
            return R.fail("Failed to set default menu type: " + e.getMessage());
        }
    }

    @GetMapping("/menu/copyAddMenuType")
    @SaCheckLogin
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public R<Map<String, Object>> copyAddMenuType(
            @RequestParam("id") String id,
            @RequestParam(value = "newName", required = false) String newName,
            @RequestParam(value = "name", required = false) String name) {
        String finalName = (newName != null && !newName.isBlank()) ? newName : name;
        log.debug("[CompatAPI] GET /sys/menu/copyAddMenuType called, id={}, newName={}, name={}", id, newName, name);
        if (finalName == null || finalName.isBlank()) {
            return R.fail("New name cannot be empty");
        }
        try {
            long validatedId = Long.parseLong(id);
            Map<String, Object> saved = menuAdminPort.copyMenuType(validatedId, finalName);
            Long newTypeId = toLongObj(saved.get("typeId"));
            if (newTypeId != null) {
                menuCompatCache.evictMenuList(newTypeId);
                menuCompatCache.evictAllMenus();
            }
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("id", saved.get("id"));
            response.put("name", saved.get("name"));
            return R.ok(response);
        } catch (ServiceException e) {
            return R.fail(stripCode(e));
        } catch (Exception e) {
            log.error("[CompatAPI] Copy menu type failed", e);
            return R.fail("Failed to copy menu type: " + e.getMessage());
        }
    }

    // ==================== Menu Type Config API ====================

    @GetMapping("/menuTypeConfig/getAllConfigs")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getAllMenuTypeConfigs() {
        log.debug("[CompatAPI] GET /sys/menuTypeConfig/getAllConfigs called");
        List<SysMenuType> menuTypes = menuAdminPort.listMenuTypes(null, false);
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysMenuType menuType : menuTypes) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("typeId", menuType.getTypeId() == null ? null : String.valueOf(menuType.getTypeId()));
            item.put("name", menuType.getName());
            item.put("type", menuType.getType());
            item.put("orderNum", menuType.getOrderNum());
            item.put("status", menuType.getStatus());

            SysMenuTypeConfig config = menuTypeConfigMapper.selectByMenuTypeId(menuType.getTypeId());
            if (config != null) {
                item.put("displayType", config.getDisplayType());
                item.put("effectPage", config.getEffectPage());
                item.put("floatPosition", config.getFloatPosition());
                item.put("isMovable", config.getIsMovable());
                item.put("isCollapsed", config.getIsCollapsed());
            } else {
                item.put("displayType", "hover");
                item.put("effectPage", "");
                item.put("floatPosition", "left-center");
                item.put("isMovable", "yes");
                item.put("isCollapsed", "no");
            }
            result.add(item);
        }
        return R.ok(result);
    }

    @PostMapping("/menuTypeConfig/saveConfigs")
    @SaCheckPermission("system:menu:edit")
    @Transactional(rollbackFor = Exception.class)
    public R<Void> saveMenuTypeConfigs(@RequestBody List<Map<String, Object>> configs) {
        log.debug("[CompatAPI] POST /sys/menuTypeConfig/saveConfigs called, configs={}", configs);

        for (Map<String, Object> configData : configs) {
            Object typeIdObj = configData.get("typeId");
            if (typeIdObj == null) {
                continue;
            }
            Long typeId;
            try {
                typeId = typeIdObj instanceof Number
                    ? ((Number) typeIdObj).longValue()
                    : Long.parseLong(typeIdObj.toString());
            } catch (NumberFormatException e) {
                log.warn("[CompatAPI] Invalid typeId: {}", typeIdObj);
                continue;
            }
            SysMenuTypeConfig existingConfig = menuTypeConfigMapper.selectByMenuTypeId(typeId);
            if (existingConfig != null) {
                existingConfig.setDisplayType(getString(configData, "displayType"));
                existingConfig.setEffectPage(getString(configData, "effectPage"));
                existingConfig.setFloatPosition(getString(configData, "floatPosition"));
                existingConfig.setIsMovable(getString(configData, "isMovable"));
                existingConfig.setIsCollapsed(getString(configData, "isCollapsed"));
                existingConfig.setUpdateTime(java.time.LocalDateTime.now());
                menuTypeConfigMapper.updateById(existingConfig);
            } else {
                SysMenuTypeConfig newConfig = new SysMenuTypeConfig();
                newConfig.setMenuTypeId(typeId);
                newConfig.setDisplayType(getString(configData, "displayType", "hover"));
                newConfig.setEffectPage(getString(configData, "effectPage"));
                newConfig.setFloatPosition(getString(configData, "floatPosition", "left-center"));
                newConfig.setIsMovable(getString(configData, "isMovable", "yes"));
                newConfig.setIsCollapsed(getString(configData, "isCollapsed", "no"));
                newConfig.setDelFlag("0");
                newConfig.setCreateTime(java.time.LocalDateTime.now());
                menuTypeConfigMapper.insert(newConfig);
            }
        }
        return R.ok();
    }

    // ==================== Menu Node API ====================

    @GetMapping("/menu/getMenuByMenuType")
    @SaCheckLogin
    public R<Map<String, Object>> getMenuByMenuType(
            @RequestParam(value = "type", required = false, defaultValue = "biz-container") String type,
            @RequestParam(value = "parentId", required = false, defaultValue = "0") String parentId,
            @RequestParam(value = "isShow", required = false) String isShow) {
        long _t0 = System.currentTimeMillis();
        log.debug("[CompatAPI] GET /menu/getMenuByMenuType called, type={}, parentId={}, isShow={}", type, parentId, isShow);

        String typeValue = (type == null || type.isBlank()) ? null : type.trim();
        boolean cacheable = "0".equals(parentId) && (isShow == null || isShow.isBlank()) && typeValue != null;

        if (cacheable) {
            java.util.Optional<List<Map<String, Object>>> cached = menuCompatCache.getMenuList(typeValue);
            // 空列表不入缓存可信结果：历史上父节点过滤 bug 曾把空列表写进 L1/L2，命中空缓存会把错菜单固化
            if (cached.isPresent() && !cached.get().isEmpty()) {
                long _t1 = System.currentTimeMillis();
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("menuType", type);
                result.put("menuList", cached.get());
                result.put("bizContainerMenus", new ArrayList<>());
                log.info("[MenuCompat] getMenuByMenuType type={} hit=CACHE cost={}ms size={}",
                    typeValue, (_t1 - _t0), cached.get().size());
                return R.ok(result);
            }
        }
        try {
            // 20261228 修复：parentId 缺省/defaultValue="0" 表示「整棵菜单树平铺」，不是只查 parent_id=0 的节点；
            // 该库菜单套根节点 parent_id=1（旧菜单为 0），此前新增的 parentId 过滤把根过滤成 0 行 → 默认菜单空
            String parentFilter = (parentId == null || parentId.isBlank() || "0".equals(parentId.trim()))
                    ? null : parentId;
            Map<String, Object> data = menuAdminPort.queryMenuNodes(type, parentFilter, isShow);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> resultMenus = (List<Map<String, Object>>) data.get("menuList");
            long _t1 = System.currentTimeMillis();
            if (cacheable && resultMenus != null && !resultMenus.isEmpty()) {
                menuCompatCache.putMenuList(typeValue, resultMenus);
                log.info("[MenuCompat] getMenuByMenuType type={} hit=DB->CACHED cost={}ms size={} cacheStats=[{}]",
                    typeValue, (_t1 - _t0), resultMenus.size(), menuCompatCache.stats());
            } else {
                log.info("[MenuCompat] getMenuByMenuType type={} hit=DB cost={}ms size={} (cacheable={}, 空结果不缓存)",
                    typeValue, (_t1 - _t0), resultMenus == null ? 0 : resultMenus.size(), cacheable);
            }
            return R.ok(data);
        } catch (ServiceException e) {
            log.error("[CompatAPI] getMenuByMenuType failed", e);
            return R.fail(stripCode(e));
        } catch (Exception e) {
            log.error("[CompatAPI] getMenuByMenuType failed", e);
            return R.fail("Failed to get menus: " + e.getMessage());
        }
    }

    @GetMapping("/menu/getMenu")
    @SaCheckLogin
    public R<Map<String, Object>> getMenu(@RequestParam("id") String idStr) {
        Long id = parseId(idStr);
        log.debug("[CompatAPI] GET /menu/getMenu called, id={}, parsed={}", idStr, id);
        if (id == null) {
            return R.fail("Invalid menu ID");
        }
        return R.ok(menuAdminPort.getMenuNodeCompat(id));
    }

    @PostMapping("/menu/save")
    @SaCheckPermission("system:menu:edit")
    @Transactional(rollbackFor = Exception.class)
    public R<Map<String, Object>> saveMenu(@RequestBody Map<String, Object> params) {
        log.debug("[CompatAPI] POST /menu/save called, params={}", params);
        Map<String, Object> saved = menuAdminPort.saveMenuNode(params);
        Long oldTypeId = toLongObj(saved.get("oldTypeId"));
        Long newTypeId = toLongObj(saved.get("typeId"));

        if (oldTypeId != null && newTypeId != null && !oldTypeId.equals(newTypeId)) {
            menuCompatCache.evictMenuList(oldTypeId);
            log.debug("[MenuCompatCache] saveMenu evict oldTypeId={} (menu moved to newTypeId={})", oldTypeId, newTypeId);
        }
        Long evictTypeId = newTypeId != null ? newTypeId : oldTypeId;
        if (evictTypeId != null) {
            menuCompatCache.evictMenuList(evictTypeId);
            log.debug("[MenuCompatCache] saveMenu evict typeId={}", evictTypeId);
        } else {
            menuCompatCache.evict(null);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", saved.get("id"));
        log.debug("[CompatAPI] POST /menu/save saved menu, id={}", saved.get("id"));
        return R.ok(response);
    }

    @PostMapping("/menu/updateSort")
    @SaCheckPermission("system:menu:edit")
    @Transactional(rollbackFor = Exception.class)
    public R<Void> updateSort(@RequestParam("id") Long id, @RequestParam("sortOrder") Integer sortOrder) {
        log.debug("[CompatAPI] POST /menu/updateSort called, id={}, sortOrder={}", id, sortOrder);
        Map<String, Object> saved = menuAdminPort.sortMenuNode(id, sortOrder);
        Long typeId = toLongObj(saved.get("typeId"));
        if (typeId != null) {
            menuCompatCache.evictMenuList(typeId);
            menuCompatCache.evictAllMenus();
            log.debug("[MenuCompatCache] updateSort evict typeId={}", typeId);
        } else {
            menuCompatCache.evict(null);
        }
        return R.ok();
    }

    @PostMapping("/menu/delMenu")
    @SaCheckPermission("system:menu:remove")
    @Transactional(rollbackFor = Exception.class)
    public R<Void> delMenu(@RequestBody Map<String, Object> params) {
        log.debug("[CompatAPI] POST /sys/menu/delMenu called, params={}", params);
        Object idObj = params.get("id");
        Long menuId = parseId(idObj);
        if (menuId == null) {
            return R.fail("Menu ID cannot be empty");
        }
        try {
            Map<String, Object> saved = menuAdminPort.deleteMenuNode(menuId, false);
            Long typeIdForEvict = toLongObj(saved.get("typeId"));
            if (typeIdForEvict != null) {
                menuCompatCache.evictMenuList(typeIdForEvict);
                menuCompatCache.evictAllMenus();
            } else {
                menuCompatCache.evict(null);
            }
            return R.ok();
        } catch (Exception e) {
            log.error("[CompatAPI] Delete menu failed", e);
            return R.fail("Failed to delete menu: " + e.getMessage());
        }
    }

    // ==================== Menu Visit Popup ====================

    @PostMapping("/menu/popup/check")
    @SaCheckLogin
    public R<Map<String, Object>> checkMenuPopup(@RequestBody Map<String, Object> params) {
        Object menuIdValue = params.get("menuId");
        if (menuIdValue == null) {
            menuIdValue = params.get("id");
        }
        Long menuId = parseId(menuIdValue);
        if (menuId == null) {
            return R.fail("Invalid menu ID");
        }
        Long userId = LoginHelper.getUserId();
        return R.ok(menuPopupService.check(menuId, userId));
    }

    // ==================== Verify APIs ====================

    @GetMapping("/menu/verify/type")
    @SaCheckLogin
    public R<Map<String, Object>> getVerifyType(@RequestParam("menuId") String menuIdStr) {
        Long menuId = parseId(menuIdStr);
        log.debug("[CompatAPI] GET /sys/menu/verify/type called, menuId={}", menuId);
        Map<String, Object> result = new LinkedHashMap<>();
        Integer verifyType = resolveVerifyType(menuId);
        Integer cacheMinutes = 30;
        SysMenuExtend extend = findMenuExtend(menuId);
        if (extend != null && extend.getVerifyCacheMinutes() != null && extend.getVerifyCacheMinutes() > 0) {
            cacheMinutes = extend.getVerifyCacheMinutes();
        }
        result.put("verifyType", verifyType);
        result.put("needVerify", verifyType != 0);
        result.put("cacheMinutes", cacheMinutes);
        return R.ok(result);
    }

    @GetMapping("/menu/verify/pwd")
    @SaCheckLogin
    public R<Map<String, Object>> verifyPassword(
            @RequestParam("menuId") String menuIdStr,
            @RequestParam(value = "password", required = false) String password) {
        Long menuId = parseId(menuIdStr);
        log.debug("[CompatAPI] GET /sys/menu/verify/pwd called, menuId={}", menuId);
        Integer verifyType = resolveVerifyType(menuId);
        boolean verified = true;
        String message = null;
        if (verifyType == 1) {
            SysMenuExtend extend = findMenuExtend(menuId);
            String expected = extend == null ? null : extend.getVerifyPassword();
            verified = expected != null && !expected.isBlank() && expected.equals(password);
            if (!verified) {
                message = "密码不正确";
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("verified", verified);
        result.put("menuId", menuId);
        result.put("verifyType", verifyType);
        if (message != null) {
            result.put("message", message);
        }
        return R.ok(result);
    }

    @GetMapping("/menu/verify/access")
    @SaCheckLogin
    public R<Map<String, Object>> checkMenuAccess(@RequestParam("menuId") String menuIdStr) {
        Long menuId = parseId(menuIdStr);
        Integer verifyType = resolveVerifyType(menuId);
        log.debug("[CompatAPI] GET /sys/menu/verify/access called, menuId={}, verifyType={}", menuId, verifyType);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("menuId", menuId);
        result.put("verifyType", verifyType);

        if (verifyType == 0 || verifyType == 1) {
            result.put("verified", true);
            result.put("needPassword", verifyType == 1);
            return R.ok(result);
        }

        boolean verified = matchesAccessList(menuId, verifyType);
        result.put("verified", verified);
        result.put("needPassword", false);
        if (!verified) {
            result.put("message", verifyType == 2 ? "手机验证未开通，请联系管理员" : "无权访问该菜单");
        }
        return R.ok(result);
    }

    /** 按名单判定准入：3=用户、4=部门、5=角色；其余类型没有校验源一律不放行 */
    private boolean matchesAccessList(Long menuId, Integer verifyType) {
        Long userId = currentUserId();
        if (userId == null) {
            return false;
        }
        if (LoginHelper.isSuperAdmin(userId)) {
            return true;
        }
        SysMenuExtend extend = findMenuExtend(menuId);
        if (extend == null) {
            return false;
        }
        if (verifyType == 3) {
            return containsId(extend.getVerifyUserIds(), userId);
        }
        if (verifyType == 4) {
            Long deptId = currentDeptId(userId);
            return deptId != null && containsId(extend.getVerifyDeptIds(), deptId);
        }
        if (verifyType == 5) {
            for (Long roleId : currentRoleIds(userId)) {
                if (containsId(extend.getVerifyRoleIds(), roleId)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean containsId(String csv, Long id) {
        if (csv == null || id == null) {
            return false;
        }
        String target = String.valueOf(id);
        for (String part : csv.split(",")) {
            if (target.equals(part.trim())) {
                return true;
            }
        }
        return false;
    }

    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            log.warn("[CompatAPI] 读取当前登录用户失败", e);
            return null;
        }
    }

    private Long currentDeptId(Long userId) {
        try {
            Long deptId = LoginHelper.getDeptId();
            if (deptId != null) {
                return deptId;
            }
        } catch (Exception ignored) {
        }
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT dept_id FROM sys_user WHERE user_id = ?", userId);
            if (!rows.isEmpty()) {
                Object value = rows.get(0).get("dept_id");
                if (value instanceof Number number) {
                    return number.longValue();
                }
            }
        } catch (Exception e) {
            log.warn("[CompatAPI] 读取当前用户部门失败, userId={}", userId, e);
        }
        return null;
    }

    private List<Long> currentRoleIds(Long userId) {
        List<Long> roleIds = new ArrayList<>();
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT role_id FROM sys_user_role WHERE user_id = ?", userId);
            for (Map<String, Object> row : rows) {
                Object value = row.get("role_id");
                if (value instanceof Number number) {
                    roleIds.add(number.longValue());
                }
            }
        } catch (Exception e) {
            log.warn("[CompatAPI] 读取当前用户角色失败, userId={}", userId, e);
        }
        return roleIds;
    }

    private Integer resolveVerifyType(Long menuId) {
        SysMenuExtend extend = findMenuExtend(menuId);
        return extend == null || extend.getVerifyType() == null ? 0 : extend.getVerifyType();
    }

    private SysMenuExtend findMenuExtend(Long menuId) {
        if (menuId == null || menuId <= 0) {
            return null;
        }
        try {
            LambdaQueryWrapper<SysMenuExtend> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(SysMenuExtend::getMenuId, menuId).last("limit 1");
            return sysMenuExtendMapper.selectOne(wrapper);
        } catch (Exception e) {
            log.warn("[CompatAPI] 读取菜单扩展配置失败，按未配置验证处理, menuId={}", menuId, e);
            return null;
        }
    }

    @GetMapping("/menu/uris/back")
    @SaCheckLogin
    public R<List<String>> getBackIpList() {
        log.debug("[CompatAPI] GET /menu/uris/back called");
        return R.ok(new ArrayList<>());
    }

    @GetMapping("/menu/getAllMenus")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getAllMenus() {
        long _t0 = System.currentTimeMillis();
        log.debug("[CompatAPI] GET /sys/menu/getAllMenus called");
        java.util.Optional<List<Map<String, Object>>> cached = menuCompatCache.getAllMenus();
        if (cached.isPresent()) {
            long _t1 = System.currentTimeMillis();
            log.info("[MenuCompat] getAllMenus hit=CACHE cost={}ms size={}", (_t1 - _t0), cached.get().size());
            return R.ok(cached.get());
        }
        List<Map<String, Object>> result = menuAdminPort.listAllMenuNodesCompat();
        menuCompatCache.putAllMenus(result);
        long _t1 = System.currentTimeMillis();
        log.info("[MenuCompat] getAllMenus hit=DB->CACHED cost={}ms size={}", (_t1 - _t0), result.size());
        return R.ok(result);
    }

    // ==================== Helper Methods ====================

    private String getString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    private String getString(Map<String, Object> map, String key, String defaultValue) {
        Object value = map.get(key);
        return value != null && !value.toString().isBlank() ? value.toString() : defaultValue;
    }

    private Integer getInt(Map<String, Object> map, String key, Integer defaultValue) {
        Object value = map.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private Long getLong(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long toLongObj(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    protected Long parseId(Object idObj) {
        if (idObj == null) {
            return null;
        }
        try {
            if (idObj instanceof Number) {
                return ((Number) idObj).longValue();
            }
            String str = idObj.toString().trim();
            if (str.isEmpty()) {
                return null;
            }
            return Long.parseLong(str);
        } catch (NumberFormatException e) {
            log.warn("[parseId] Failed to parse id: {}", idObj);
            return null;
        }
    }
}
