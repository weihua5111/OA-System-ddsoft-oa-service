package org.flowengine.system.menu.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.menu.service.SysMenuPopupService;
import org.flowengine.system.menu.service.SysMenuTypeService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.flowengine.system.menu.domain.SysMenuEntity;
import org.flowengine.system.menu.domain.SysMenuExtend;
import org.flowengine.system.menu.domain.SysMenuType;
import org.flowengine.system.menu.domain.SysMenuTypeConfig;
import org.flowengine.system.menu.mapper.SysMenuExtendMapper;
import org.flowengine.system.menu.mapper.SysMenuMapper;
import org.flowengine.system.menu.mapper.SysMenuTypeConfigMapper;
import org.flowengine.system.menu.mapper.SysMenuTypeMapper;
import org.flowengine.common.core.domain.R;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.sql.ResultSetMetaData;
import java.util.regex.Pattern;

/**
 * MenuCompatController
 * 
 * <p><b>OA 菜单体系的真实入口 Controller。前端 {@code /menu-admin/home}（菜单管理首页）以及侧栏菜单渲染，
 * 全部走本 Controller 的 {@code /fe/sys/menu/*} 接口。</b>
 * 
 * <p>dromara 原生的 {@code SysMenuController}（{@code /system/menu/*}）在本项目中<b>未被前端调用</b>，
 * 所有菜单相关请求（加载、查询、增删改、排序、密码验证、复制菜单类型等）都集中在本 Controller 内，
 * 通过 {@link JdbcTemplate} 直接拼 SQL 操作 {@code sys_menu} / {@code sys_menu_type} / {@code sys_menu_extend}。
 * 
 * <p>配套的领域模型与缓存层在：
 * <ul>
 *   <li>{@code org.flowengine.domain.model.oa.menu.aggregate.OaMenu} / {@code OaMenuType}</li>
 *   <li>{@code org.flowengine.infrastructure.cache.oa.menu.OaMenuCacheService}
 *       （L1 Caffeine + L2 Redis 多级缓存）</li>
 * </ul>
 * 
 * <p>菜单性能优化的方向：把本 Controller 中无脑 {@code SELECT *} 的读接口（{@link #getMenuByMenuType} /
 * {@link #getAllMenus} 等）改走 {@code OaMenuCacheService} 缓存层，并配合写入侧（{@link #saveMenu} /
 * {@link #delMenu} / {@link #updateSort}）做缓存失效。
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 安全加固：添加SQL注入防护输入验证
 * 原因：防止SQL注入攻击，缓解CODE-C4风险
 * 实现：验证输入是否包含SQL注入特征，拒绝可疑输入
 * 
 * Purpose: Enable new frontend (ruoyi-plus-soybean-master) to call new backend (RuoYi-Vue-Plus-5.X)
 *
 * Compatible API endpoints:
 * <ul>
 *   <li>POST /sys/menu/getMenuType              -> Get menu type list</li>
 *   <li>POST /sys/menu/v2/getMenuType          -> Get menu type list V2 (pagination format)</li>
 *   <li>POST /sys/menu/addMenuType              -> Add menu type</li>
 *   <li>POST /sys/menu/delMenuType              -> Delete menu type</li>
 *   <li>GET  /sys/menu/copyAddMenuType         -> Copy menu type</li>
 *   <li>GET  /sys/menuTypeConfig/getAllConfigs -> Get all menu type configs</li>
 *   <li>POST /sys/menuTypeConfig/saveConfigs   -> Batch save menu type configs</li>
 *   <li>GET  /menu/getMenuByMenuType          -> Get menu list by type</li>
 *   <li>GET  /menu/getMenu                   -> Get menu detail</li>
 *   <li>POST /menu/save                      -> Save menu node</li>
 *   <li>POST /menu/updateSort                -> Update menu sort</li>
 *   <li>POST /sys/menu/delMenu               -> Delete menu node</li>
 *   <li>GET  /sys/menu/verify/type           -> Get verify type</li>
 *   <li>GET  /sys/menu/verify/pwd            -> Verify password</li>
 *   <li>GET  /menu/uris/back                 -> Get back IP list</li>
 *   <li>GET  /sys/menu/getAllMenus           -> Get all menus</li>
 * </ul>
 */
@Slf4j
@RestController("feMenuCompatController")
@RequestMapping("/fe/sys")
@RequiredArgsConstructor
public class MenuCompatController {

    private final SysMenuTypeService menuTypeService;
    // 20261116-chenweihua：菜单访问弹框的判定与限次，计数落 sys_menu_popup_stat
    private final SysMenuPopupService menuPopupService;
    private final SysMenuTypeConfigMapper menuTypeConfigMapper;
    private final SysMenuMapper sysMenuMapper;
    private final SysMenuExtendMapper sysMenuExtendMapper;
    private final SysMenuTypeMapper sysMenuTypeMapper;
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbcTemplate;
    private final MenuCompatCache menuCompatCache;

    /**
     * SQL注入检测模式
     * 开发时间：2026-09-07
     * 作者：chenweihua
     */
    private static final Pattern SQL_INJECTION_PATTERN = Pattern.compile(
        "('.+--)|(;)|(\\b(SELECT|INSERT|UPDATE|DELETE|DROP|ALTER|CREATE|TRUNCATE|EXEC|UNION|OR|AND)\\b.*\\b(WHERE|FROM|INTO|SET|VALUES)\\b)",
        Pattern.CASE_INSENSITIVE
    );

    /**
     * 验证输入是否包含SQL注入特征
     * 
     * @param input 待验证的输入字符串
     * @return true表示安全，false表示包含SQL注入特征
     */
    private boolean isSqlInjectionSafe(String input) {
        if (input == null || input.trim().isEmpty()) {
            return false;
        }
        
        // 检查SQL注入模式
        if (SQL_INJECTION_PATTERN.matcher(input).find()) {
            log.warn("[Security] 检测到潜在SQL注入输入: input={}", input);
            return false;
        }
        
        // 检查特殊字符
        String[] dangerousChars = {"'", ";", "--", "/*", "*/", "xp_", "sp_"};
        for (String danger : dangerousChars) {
            if (input.contains(danger)) {
                log.warn("[Security] 检测到危险字符: char={}, input={}", danger, input);
                return false;
            }
        }
        
        return true;
    }

    /**
     * 验证数字输入安全性
     * 
     * @param input 待验证的输入字符串
     * @return 转换后的Long值，如果输入不安全则返回null
     */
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

    // ==================== Menu Type API ====================

    @PostMapping("/menu/getMenuType")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getMenuType(@RequestBody(required = false) Map<String, Object> params) {
        log.debug("[CompatAPI] POST /sys/menu/getMenuType called, params={}", params);
        Long queryId = getLong(params == null ? Collections.emptyMap() : params, "id");
        if (queryId == null) {
            queryId = getLong(params == null ? Collections.emptyMap() : params, "menuTypeId");
        }

        List<SysMenuType> types;
        if (queryId != null) {
            SysMenuType one = menuTypeService.getById(queryId);
            types = one == null ? new ArrayList<>() : new ArrayList<>(List.of(one));
        } else {
            types = menuTypeService.getNormalMenuTypes();
        }

        // 20260527-陈伟华-将实体列表转为Map并处理大数ID，避免JS精度丢失
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysMenuType type : types) {
            Map<String, Object> item = new LinkedHashMap<>();
            // 20260527-陈伟华-关键：将typeId和id都转为字符串
            String typeIdStr = type.getTypeId() == null ? null : String.valueOf(type.getTypeId());
            item.put("typeId", typeIdStr);
            item.put("id", typeIdStr);
            item.put("idStr", typeIdStr);
            item.put("name", type.getName());
            item.put("orderNum", type.getOrderNum());
            item.put("status", type.getStatus());
            item.put("isDefault", type.getIsDefault());
            // 20260527-陈伟华-设置默认菜单：前端choose字段映射到isDefault
            item.put("choose", "1".equals(type.getIsDefault()) ? 1 : 0);
            item.put("createBy", type.getCreateBy());
            item.put("createTime", type.getCreateTime());
            // 20261117-chenweihua-应用按钮：回显类型级「更多设置」配置字段（编辑弹框 addStair.vue 依赖这些字段回显）
            item.put("more", type.getMore());
            item.put("pushType", type.getPushType());
            item.put("moreCss", type.getMoreCss());
            item.put("iconLocal", type.getIconLocal());
            item.put("pointUrl", type.getPointUrl());
            item.put("windowWidth", type.getWindowWidth());
            item.put("windowHeight", type.getWindowHeight());
            result.add(item);
            log.debug("[CompatAPI] getMenuType type: id={}, name={}, isDefault={}, choose={}",
                typeIdStr, type.getName(), type.getIsDefault(), item.get("choose"));
        }
        return R.ok(result);
    }

    // =========================================================
    // 注意：GET /fe/sys/menu/type/default 已由 SysMenuTypeController#getDefaultMenuType 提供（前端走 /fe/sys/menu/type/default）
    // 为避免 mapping 冲突，本 Controller 不再重复声明该路径
    // =========================================================

    @PostMapping("/menu/v2/getMenuType")
    @SaCheckLogin
    public R<Map<String, Object>> getV2MenuType(@RequestBody(required = false) Map<String, Object> params) {
        log.debug("[CompatAPI] POST /sys/menu/v2/getMenuType called, params={}", params);
        List<SysMenuType> types = menuTypeService.getNormalMenuTypes();

        // 20260527-陈伟华-将菜单类型列表转为Map并处理大数ID
        List<Map<String, Object>> convertedTypes = new ArrayList<>();
        for (SysMenuType type : types) {
            Map<String, Object> item = new LinkedHashMap<>();
            // 20260527-陈伟华-将typeId转为字符串
            item.put("typeId", type.getTypeId() == null ? null : String.valueOf(type.getTypeId()));
            item.put("name", type.getName());
            item.put("orderNum", type.getOrderNum());
            item.put("status", type.getStatus());
            item.put("isDefault", type.getIsDefault());
            item.put("createBy", type.getCreateBy());
            item.put("createTime", type.getCreateTime());
            // 20260527-陈伟华-添加兼容字段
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
    // 20260816-性能优化-陈伟华：兼容写接口是前端"菜单类型增删改"的真实路径，绕过服务层 @CacheEvict，
    // 需在此显式失效 sysMenuType 缓存，保证 getDefaultMenuType 缓存随数据更新及时刷新。
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public R<Map<String, Object>> addMenuType(@RequestBody Map<String, Object> params) {
        log.debug("[CompatAPI] POST /sys/menu/addMenuType called, params={}", params);

        String name = getString(params, "name");
        if (name == null || name.isBlank()) {
            return R.fail("Menu type name cannot be empty");
        }

        Long editingId = getLong(params, "id");
        if (editingId == null) {
            editingId = getLong(params, "menuTypeId");
        }

        if (!menuTypeService.checkNameUnique(name, editingId)) {
            return R.fail("Menu type name already exists");
        }

        SysMenuType menuType = editingId != null ? menuTypeService.getById(editingId) : null;
        if (menuType == null) {
            menuType = new SysMenuType();
        }

        menuType.setName(name);
        menuType.setSubNameOne(getString(params, "subNameOne", menuType.getSubNameOne()));
        menuType.setSubNameTwo(getString(params, "subNameTwo", menuType.getSubNameTwo()));
        menuType.setSubNameTre(getString(params, "subNameTre", menuType.getSubNameTre()));
        menuType.setSubNameOneColor(getString(params, "subNameOneColor", menuType.getSubNameOneColor()));
        menuType.setColor(getString(params, "color", menuType.getColor()));
        menuType.setFontSize(getString(params, "fontSize", menuType.getFontSize()));
        menuType.setMenuLocal(getString(params, "menuLocal", getString(params, "position", menuType.getMenuLocal())));
        menuType.setLayout(getString(params, "layout", menuType.getLayout()));
        menuType.setMore(getString(params, "more", menuType.getMore()));
        menuType.setMoreCounts(getInt(params, "moreCounts", menuType.getMoreCounts()));
        menuType.setMoreCss(getString(params, "moreCss", menuType.getMoreCss()));
        menuType.setPushType(getString(params, "pushType", menuType.getPushType()));
        menuType.setPointUrl(getString(params, "pointUrl", menuType.getPointUrl()));
        menuType.setWindowWidth(getString(params, "windowWidth", menuType.getWindowWidth()));
        menuType.setWindowHeight(getString(params, "windowHeight", menuType.getWindowHeight()));
        menuType.setIconPath(getString(params, "iconPath", getString(params, "icon", menuType.getIconPath())));
        menuType.setIconLocal(getString(params, "iconLocal", getString(params, "iconUrl", menuType.getIconLocal())));
        menuType.setImgList(getString(params, "imgList", menuType.getImgList()));
        menuType.setDisplayType(getString(params, "displayType", menuType.getDisplayType()));
        menuType.setEffectPage(getString(params, "effectPage", menuType.getEffectPage()));
        menuType.setFloatPosition(getString(params, "floatPosition", menuType.getFloatPosition()));
        menuType.setIsMovable(getString(params, "isMovable", menuType.getIsMovable()));
        menuType.setIsCollapsed(getString(params, "isCollapsed", menuType.getIsCollapsed()));
        menuType.setContextMenuId(getString(params, "contextMenuId", menuType.getContextMenuId()));
        menuType.setOrderNum(getInt(params, "sort", getInt(params, "orderNum", menuType.getOrderNum() == null ? 1 : menuType.getOrderNum())));
        menuType.setStatus(getString(params, "status", menuType.getStatus() == null ? "1" : menuType.getStatus()));
        menuType.setIsDefault(getString(params, "isDefault", menuType.getIsDefault() == null ? "0" : menuType.getIsDefault()));

        boolean success = editingId == null ? menuTypeService.addMenuType(menuType) : menuTypeService.updateMenuType(menuType);

        // 20260519-陈伟华-菜单管理100%对齐：补齐菜单类型多配置(configs)落库，保持与旧jees-系统一致
        if (success && menuType.getTypeId() != null) {
            syncMenuTypeConfigs(menuType.getTypeId(), params);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        if (success) {
            // 20260527-陈伟华-将typeId转为字符串，避免JS精度丢失
            response.put("id", menuType.getTypeId() == null ? null : String.valueOf(menuType.getTypeId()));
            response.put("name", menuType.getName());
            response.put("code", "0");
            return R.ok(response);
        } else {
            return R.fail("Failed to save menu type");
        }
    }

    // 20260527-陈伟华-删除菜单类型接口，使用JdbcTemplate原生SQL
    @PostMapping("/menu/delMenuType")
    @SaCheckPermission("system:menu:remove")
    @Transactional(rollbackFor = Exception.class)
    // 20260816-性能优化-陈伟华：删除菜单类型可能删除的是默认类型，需失效 sysMenuType 缓存，保证默认菜单及时刷新。
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public R<Void> delMenuType(@RequestBody Map<String, Object> params) {
        log.debug("[CompatAPI] POST /sys/menu/delMenuType called, params={}", params);

        Object idObj = params.get("id");
        if (idObj == null) {
            return R.fail("Menu type ID cannot be empty");
        }

        String typeIdStr;
        if (idObj instanceof Number) {
            typeIdStr = String.valueOf(((Number) idObj).longValue());
        } else {
            typeIdStr = idObj.toString();
        }
        log.debug("[CompatAPI] typeIdStr={}", typeIdStr);

        // 开发时间：2026-09-07
        // 作者：chenweihua
        // 安全加固：验证输入防止SQL注入
        Long validatedId = validateNumericInput(typeIdStr);
        if (validatedId == null) {
            log.warn("[Security] type_id包含非法字符或格式错误: typeIdStr={}", typeIdStr);
            return R.fail("Invalid type_id format");
        }

        try {
            // 20260907-chenweihua-安全加固：参数化查询防止SQL注入，修复CODE-C4
            int rows = jdbcTemplate.update("DELETE FROM sys_menu_type WHERE type_id = ?", validatedId);
            log.debug("[CompatAPI] Delete affected rows: {}", rows);
            if (rows > 0) {
                // 20260811-重构为 L1+L2：清指定 type 的缓存 + 全菜单缓存
                menuCompatCache.evictMenuList(validatedId);
                menuCompatCache.evictAllMenus();
                log.debug("[MenuCompatCache] delMenuType evict typeId={}", validatedId);
                return R.ok();
            } else {
                return R.fail("Menu type not found");
            }
        } catch (Exception e) {
            log.error("[CompatAPI] Delete failed", e);
            return R.fail("Failed to delete menu type: " + e.getMessage());
        }
    }

    // 20260527-设置默认菜单：添加兼容接口，支持前端调用
    @PutMapping("/menu/setDefaultMenuType")
    @SaCheckPermission("system:menu:edit")
    @Transactional(rollbackFor = Exception.class)
    // 20260816-性能优化-陈伟华：切换默认菜单类型会改变 getDefaultMenuType 的结果，必须失效 sysMenuType 缓存，
    // 否则侧栏默认菜单会读到旧缓存，无法及时反映最新默认类型。
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public R<Void> setDefaultMenuType(@RequestBody Map<String, Object> params) {
        log.debug("[CompatAPI] PUT /fe/sys/menu/setDefaultMenuType called, params={}", params);

        Object idObj = params.get("id");
        if (idObj == null) {
            log.warn("[CompatAPI] id is null");
            return R.fail("Menu type ID cannot be empty");
        }

        String typeIdStr;
        if (idObj instanceof Number) {
            typeIdStr = String.valueOf(((Number) idObj).longValue());
        } else {
            typeIdStr = idObj.toString();
        }
        log.debug("[CompatAPI] typeIdStr={}", typeIdStr);

        // 开发时间：2026-09-07
        // 作者：chenweihua
        // 安全加固：验证输入防止SQL注入
        Long validatedId = validateNumericInput(typeIdStr);
        if (validatedId == null) {
            log.warn("[Security] type_id包含非法字符或格式错误: typeIdStr={}", typeIdStr);
            return R.fail("Invalid type_id format");
        }

        // 20260527-陈伟华-直接用JdbcTemplate原生SQL更新，避免MyBatis-Plus字段映射问题
        log.debug("[CompatAPI] Executing raw SQL update with JdbcTemplate");
        try {
            // 先清空所有（PostgreSQL使用双引号包裹关键字避免冲突）
            int resetRows = jdbcTemplate.update("UPDATE sys_menu_type SET \"is_default\" = '0' WHERE \"is_default\" = '1'");
            log.debug("[CompatAPI] Reset {} rows", resetRows);
            // 20260907-chenweihua-安全加固：参数化查询防止SQL注入，修复CODE-C4
            // 再设置新的默认
            int rows = jdbcTemplate.update("UPDATE sys_menu_type SET \"is_default\" = '1' WHERE type_id = ?", validatedId);
            log.debug("[CompatAPI] SQL update affected rows: {}", rows);
            if (rows > 0) {
                log.debug("[CompatAPI] Return R.ok()");
                return R.ok();
            } else {
                log.warn("[CompatAPI] No rows affected, type_id may not exist");
                return R.fail("Menu type not found");
            }
        } catch (Exception e) {
            log.error("[CompatAPI] SQL execution failed", e);
            return R.fail("Failed to set default menu type: " + e.getMessage());
        }
    }

    @GetMapping("/menu/copyAddMenuType")
    @SaCheckLogin
    @Transactional(rollbackFor = Exception.class)
    // 20260816-性能优化-陈伟华：复制菜单类型会新增一套菜单类型，需失效 sysMenuType 缓存保持一致。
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

        // 20260527-陈伟华-复制菜单类型接口，使用JdbcTemplate原生SQL，避免字段映射问题
        try {
            // 安全加固（Semgrep SQL_INJECTION）：id 为外部字符串，强制按数字型 ID 解析后再拼接，
            // 阻断 type_id = <id> 数字型 SQL 注入；非数字输入由 NumberFormatException 统一走失败分支。
            long validatedId = Long.parseLong(id);
            // 20260527-陈伟华-直接拼接ID，避免参数绑定问题
            List<Map<String, Object>> list = jdbcTemplate.queryForList(
                "SELECT * FROM sys_menu_type WHERE type_id = " + validatedId);
            if (list == null || list.isEmpty()) {
                return R.fail("Failed to copy menu type, original type not found");
            }
            Map<String, Object> sourceType = list.get(0);

            // 安全加固（Semgrep SQL_INJECTION）：名称改用 ? 占位符绑定。
            // 手工转义（单引号翻倍）在 MySQL 反斜杠转义或多字节字符集下可被绕过，参数绑定才是可靠做法。
            Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu_type WHERE name = ?", Integer.class, finalName);
            if (count != null && count > 0) {
                return R.fail("Menu type name already exists");
            }

            // 20260527-陈伟华-复制菜单类型：完整复制所有字段
            // 20261018-chenweihua-安全整改（L-1）：全部值改用 ? 占位符绑定。
            // 原实现手工把单引号翻倍拼进 SQL，在 MySQL 反斜杠转义或多字节字符集下可被绕过，
            // 且同方法里 :449/:493 已经是 ? 绑定，同一文件两套口径。列名仍取自下面的
            // 硬编码数组（标识符位置无法参数化），值一律走绑定。
            List<String> copyColumns = List.of(
                "sub_name_one", "sub_name_two", "sub_name_tre", "sub_name_one_color",
                "show_structure", "type", "layout", "structure", "level", "effect",
                "background_url", "background_colour", "multi_select", "drag_sort",
                "more", "more_counts", "more_css", "rotation", "rotation_time",
                "rotation_css", "parting_line", "parting_line_css", "parting_line_colour",
                "pound", "parting_line_length", "left_spacing", "right_spacing",
                "top_spacing", "lower_spacing", "menu_local", "icon_path", "icon_local",
                "push_type", "point_url", "window_width", "window_height", "color",
                "font_size", "img_list", "display_type", "effect_page", "float_position",
                "is_movable", "is_collapsed", "context_menu_id", "sort", "remark"
            );

            List<Object> insertArgs = new ArrayList<>(copyColumns.size() + 2);
            insertArgs.add(finalName);
            insertArgs.add(sourceType.get("create_by"));
            StringBuilder valuePlaceholders = new StringBuilder();
            for (String col : copyColumns) {
                valuePlaceholders.append(valuePlaceholders.length() == 0 ? "?" : ", ?");
                insertArgs.add(sourceType.get(col));
            }

            jdbcTemplate.update(
                "INSERT INTO sys_menu_type (name, status, is_default, create_by, create_time, "
                        + String.join(", ", copyColumns) + ") "
                        + "VALUES (?, '1', '0', ?, CURRENT_TIMESTAMP, " + valuePlaceholders + ")",
                insertArgs.toArray());

            // 20260527-陈伟华-获取新插入的菜单类型ID
            // 安全加固（Semgrep SQL_INJECTION）：同上，名称走参数绑定而非手工转义拼接。
            List<Map<String, Object>> newTypeList = jdbcTemplate.queryForList(
                "SELECT type_id FROM sys_menu_type WHERE name = ? ORDER BY type_id DESC LIMIT 1", finalName);
            Long newTypeId = newTypeList.isEmpty() ? null : ((Number) newTypeList.get(0).get("type_id")).longValue();

            // 20260527-陈伟华-复制节点菜单：将原菜单类型的菜单完整复制到新菜单类型
            List<Map<String, Object>> sourceMenus = jdbcTemplate.queryForList(
                "SELECT * FROM sys_menu WHERE del_flag = '0' AND type = " + validatedId);
            log.debug("[CompatAPI] Copy menus: found {} menus for type_id={}", sourceMenus.size(), id);

            // 用于存储旧menu_id到新menu_id的映射
            Map<Long, Long> oldNewMenuIdMap = new java.util.HashMap<>();

            for (Map<String, Object> sourceMenu : sourceMenus) {
                Long oldMenuId = ((Number) sourceMenu.get("menu_id")).longValue();
                String menuName = sourceMenu.get("menu_name") != null ? escapeSql(sourceMenu.get("menu_name").toString()) : "";
                Long parentId = sourceMenu.get("parent_id") != null ? ((Number) sourceMenu.get("parent_id")).longValue() : 0L;
                // 新的parent_id：如果原parent_id在映射表中存在，用新的id；否则保持0
                Long newParentId = oldNewMenuIdMap.containsKey(parentId) ? oldNewMenuIdMap.get(parentId) : 0L;

                // 20260527-陈伟华-构建完整的菜单INSERT语句，复制所有字段
                StringBuilder menuColumns = new StringBuilder("menu_name, parent_id, sort, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, type, href, target, is_show, del_flag, create_time");

                // 20260527-陈伟华-获取下一个序列值用于后续ID映射（使用ASSIGN_ID方式直接用雪花ID）
                Long nextMenuId = ((Number) jdbcTemplate.queryForObject(
                    "SELECT FLOOR(RANDOM() * 9007199254740992 + 9007199254740992)::bigint", Long.class)).longValue();
                log.debug("[CompatAPI] Copy menu: generated menu_id={}, name={}", nextMenuId, menuName);

                StringBuilder menuValues = new StringBuilder();
                menuValues.append("'").append(menuName).append("', ");
                menuValues.append(newParentId).append(", ");

                // sort
                if (sourceMenu.get("sort") != null) {
                    menuValues.append(sourceMenu.get("sort")).append(", ");
                } else {
                    menuValues.append("0, ");
                }

                // path
                if (sourceMenu.get("path") != null) {
                    menuValues.append("'").append(escapeSql(sourceMenu.get("path").toString())).append("', ");
                } else {
                    menuValues.append("NULL, ");
                }

                // component
                if (sourceMenu.get("component") != null) {
                    menuValues.append("'").append(escapeSql(sourceMenu.get("component").toString())).append("', ");
                } else {
                    menuValues.append("NULL, ");
                }

                // query_param
                if (sourceMenu.get("query_param") != null) {
                    menuValues.append("'").append(escapeSql(sourceMenu.get("query_param").toString())).append("', ");
                } else {
                    menuValues.append("NULL, ");
                }

                // is_frame
                if (sourceMenu.get("is_frame") != null) {
                    menuValues.append("'").append(sourceMenu.get("is_frame")).append("', ");
                } else {
                    menuValues.append("'1', ");
                }

                // is_cache
                if (sourceMenu.get("is_cache") != null) {
                    menuValues.append("'").append(sourceMenu.get("is_cache")).append("', ");
                } else {
                    menuValues.append("'0', ");
                }

                // menu_type
                if (sourceMenu.get("menu_type") != null) {
                    menuValues.append("'").append(sourceMenu.get("menu_type")).append("', ");
                } else {
                    menuValues.append("'C', ");
                }

                // visible
                if (sourceMenu.get("visible") != null) {
                    menuValues.append("'").append(sourceMenu.get("visible")).append("', ");
                } else {
                    menuValues.append("'0', ");
                }

                // status
                if (sourceMenu.get("status") != null) {
                    menuValues.append("'").append(sourceMenu.get("status")).append("', ");
                } else {
                    menuValues.append("'0', ");
                }

                // perms
                if (sourceMenu.get("perms") != null) {
                    menuValues.append("'").append(escapeSql(sourceMenu.get("perms").toString())).append("', ");
                } else {
                    menuValues.append("NULL, ");
                }

                // icon
                if (sourceMenu.get("icon") != null) {
                    menuValues.append("'").append(escapeSql(sourceMenu.get("icon").toString())).append("', ");
                } else {
                    menuValues.append("NULL, ");
                }

                // type (关联到新菜单类型)
                menuValues.append(newTypeId).append(", ");

                // href
                if (sourceMenu.get("href") != null) {
                    menuValues.append("'").append(escapeSql(sourceMenu.get("href").toString())).append("', ");
                } else {
                    menuValues.append("NULL, ");
                }

                // target
                if (sourceMenu.get("target") != null) {
                    menuValues.append("'").append(escapeSql(sourceMenu.get("target").toString())).append("', ");
                } else {
                    menuValues.append("NULL, ");
                }

                // is_show
                if (sourceMenu.get("is_show") != null) {
                    menuValues.append(sourceMenu.get("is_show")).append(", ");
                } else {
                    menuValues.append("1, ");
                }

                // del_flag
                menuValues.append("'0', ");

                // create_time
                menuValues.append("CURRENT_TIMESTAMP");

                // 20260527-陈伟华-在INSERT中指定menu_id
                jdbcTemplate.update(
                    "INSERT INTO sys_menu (menu_id, " + menuColumns + ") VALUES (" + nextMenuId + ", " + menuValues + ")");

                // 20260527-陈伟华-记录新插入的菜单ID用于父子关系映射
                oldNewMenuIdMap.put(oldMenuId, nextMenuId);

                // 20260527-陈伟华-复制菜单扩展信息（完整复制所有字段）
                List<Map<String, Object>> extendList = jdbcTemplate.queryForList(
                    "SELECT * FROM sys_menu_extend WHERE menu_id = " + oldMenuId);
                if (!extendList.isEmpty()) {
                    Map<String, Object> sourceExt = extendList.get(0);
                    StringBuilder extColumns = new StringBuilder("menu_id");
                    StringBuilder extValues = new StringBuilder(String.valueOf(nextMenuId));
                    for (String col : new String[]{
                        "verify_type", "verify_password", "verify_cache_minutes",
                        "verify_user_ids", "verify_dept_ids", "verify_role_ids",
                        "selected_color", "selected_font_size", "selected_font_weight",
                        "background_color", "font_size", "icon_type", "microscale",
                        "microscale_url", "microscale_method", "microscale_interval",
                        "badge_format", "badge_position", "context_menu_id",
                        "more_type", "more_url", "more_css", "ext_data"
                    }) {
                        extColumns.append(", ").append(col);
                        Object val = sourceExt.get(col);
                        if (val != null) {
                            extValues.append(", '").append(escapeSql(val.toString())).append("'");
                        } else {
                            extValues.append(", NULL");
                        }
                    }
                    jdbcTemplate.update(
                        "INSERT INTO sys_menu_extend (" + extColumns + ") VALUES (" + extValues + ")");
                }
            }
            log.debug("[CompatAPI] Copy menus: copied {} menus to new type_id={}", oldNewMenuIdMap.size(), newTypeId);

            Map<String, Object> response = new LinkedHashMap<>();
            // 20260527-陈伟华-将typeId转为字符串，避免JS精度丢失
            response.put("id", newTypeId == null ? null : String.valueOf(newTypeId));
            response.put("name", finalName);

            // 20260811-重构为 L1+L2：复制菜单类型后使目标 type 的列表缓存失效 + 全菜单缓存
            if (newTypeId != null) {
                menuCompatCache.evictMenuList(newTypeId);
                menuCompatCache.evictAllMenus();
                log.debug("[MenuCompatCache] copyAddMenuType evict newTypeId={}", newTypeId);
            }
            return R.ok(response);
        } catch (Exception e) {
            log.error("[CompatAPI] Copy menu type failed", e);
            return R.fail("Failed to copy menu type: " + e.getMessage());
        }
    }

    /**
     * 20260527-陈伟华-SQL注入防护：转义单引号
     */
    private String escapeSql(String value) {
        if (value == null) return "";
        return value.replace("'", "''");
    }

    // ==================== Menu Type Config API ====================

    @GetMapping("/menuTypeConfig/getAllConfigs")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getAllMenuTypeConfigs() {
        log.debug("[CompatAPI] GET /sys/menuTypeConfig/getAllConfigs called");

        List<SysMenuType> menuTypes = menuTypeService.getAllMenuTypes();
        List<Map<String, Object>> result = new ArrayList<>();

        for (SysMenuType menuType : menuTypes) {
            Map<String, Object> item = new LinkedHashMap<>();
            // 20260527-陈伟华-将typeId转为字符串，避免JS精度丢失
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
            if (typeIdObj == null) continue;

            Long typeId;
            try {
                if (typeIdObj instanceof Number) {
                    typeId = ((Number) typeIdObj).longValue();
                } else {
                    typeId = Long.parseLong(typeIdObj.toString());
                }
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

    // ==================== Menu Node API (/menu/* paths) ====================

    // 20260527-陈伟华-根据菜单类型获取菜单列表
    // 20260718-陈伟华-修复：改用 PreparedStatement 防止 SQL 注入（isShow 参数原直接拼接存在注入风险）
    // 20260730-陈伟华-性能优化：接入 MenuCompatCache Caffeine L1 缓存，命中时跳过 DB + 字段映射
    @GetMapping("/menu/getMenuByMenuType")
    @SaCheckLogin
    public R<Map<String, Object>> getMenuByMenuType(
            @RequestParam(value = "type", required = false, defaultValue = "biz-container") String type,
            @RequestParam(value = "parentId", required = false, defaultValue = "0") String parentId,
            @RequestParam(value = "isShow", required = false) String isShow) {
        long _t0 = System.currentTimeMillis();
        log.debug("[CompatAPI] GET /menu/getMenuByMenuType called, type={}, parentId={}, isShow={}", type, parentId, isShow);

        String typeValue = (type == null || type.isBlank()) ? null : type.trim();

        // 20260730-陈伟华-性能优化：parentId 固定 0、isShow 未传 时才走缓存；
        // 若带其它过滤条件，缓存意义不大，直接走 DB
        boolean cacheable = "0".equals(parentId) && (isShow == null || isShow.isBlank()) && typeValue != null;

        // 1) 缓存命中直接返回（跳过 DB + 字段映射 + JSON 序列化）
        if (cacheable) {
            java.util.Optional<List<Map<String, Object>>> cached = menuCompatCache.getMenuList(typeValue);
            if (cached.isPresent()) {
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
            // 20260718-陈伟华-使用 JdbcTemplate + PreparedStatement，避免字符串拼接导致 SQL 注入
            // 查询条件全部用 ? 占位符，由 JdbcTemplate 自动转义
            StringBuilder sql = new StringBuilder("SELECT * FROM sys_menu WHERE del_flag = '0'");
            List<Object> args = new ArrayList<>();

            if (typeValue != null) {
                // 20260718-陈伟华-精确匹配：直接用 type 的字符串值
                // 大数精度丢失时前端传 2059538178981732000，精确匹配查不到 → 配合前缀匹配兜底
                sql.append(" AND (CAST(type AS TEXT) = ?");
                args.add(typeValue);
                // 如果 type 是 16 位以上数字，同时做前缀匹配（取前 14 位）兜底精度丢失场景
                // 20261015-判定式与前缀长度改用 MenuCompatCache 的常量：缓存 key 归一（normalizeKey）
                // 与本处 SQL 兜底必须同源于同一个规则，否则二者对「同一个菜单套」的认定会漂移，
                // 又会出现按 type 清不掉缓存的脏键
                if (MenuCompatCache.isBigDecimalId(typeValue)) {
                    sql.append(" OR CAST(type AS TEXT) LIKE ?");
                    args.add(typeValue.substring(0, MenuCompatCache.BIG_ID_PREFIX_LEN) + "%");
                }
                sql.append(")");
            }
            if (isShow != null && !isShow.isBlank()) {
                // isShow 必须是纯数字才拼接，否则忽略（防止注入）
                if (isShow.trim().matches("\\d+")) {
                    sql.append(" AND is_show = ?");
                    args.add(Integer.parseInt(isShow.trim()));
                }
            }
            sql.append(" ORDER BY parent_id ASC, sort ASC, menu_id ASC");

            // 20260718-陈伟华-使用 PreparedStatement，args 顺序对应 ? 占位符，自动防注入
            final List<Object> queryArgs = args;
            List<Map<String, Object>> rawMenus = jdbcTemplate.query(
                con -> {
                    java.sql.PreparedStatement ps = con.prepareStatement(sql.toString());
                    for (int i = 0; i < queryArgs.size(); i++) {
                        ps.setObject(i + 1, queryArgs.get(i));
                    }
                    return ps;
                },
                (rs, rowNum) -> {
                    ResultSetMetaData meta = rs.getMetaData();
                    int cols = meta.getColumnCount();
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= cols; i++) {
                        String colName = meta.getColumnLabel(i);
                        Object val = rs.getObject(i);
                        // 大数 ID 字段统一转为字符串，避免 JS 精度丢失
                        if (val instanceof Number && (colName.equals("menu_id") || colName.equals("parent_id") || colName.equals("type"))) {
                            row.put(colName, String.valueOf(val));
                        } else {
                            row.put(colName, val);
                        }
                    }
                    return row;
                }
            );
            log.debug("[CompatAPI] getMenuByMenuType: found {} menus for type={}", rawMenus.size(), typeValue);

            // 统一字段别名（小写下划线 -> 小驼峰），兼容前端不同命名习惯
            List<Map<String, Object>> resultMenus = new ArrayList<>();
            for (Map<String, Object> menu : rawMenus) {
                Map<String, Object> converted = new LinkedHashMap<>(menu);
                // 补充前端习惯使用的别名
                if (converted.get("menu_id") != null) {
                    converted.put("id", converted.get("menu_id"));
                }
                if (converted.get("parent_id") != null) {
                    converted.put("parentId", converted.get("parent_id"));
                }
                if (converted.get("menu_name") != null) {
                    converted.put("name", converted.get("menu_name"));
                }
                if (converted.get("open_way") != null) {
                    converted.put("openWay", converted.get("open_way"));
                }
                // 20260831-修复：route_name → routeName 驼峰别名，
                // 前端 getNodeRouteName 读取 node.routeName，缺少此别名导致 SPA 菜单导航降级到 path 跳转，
                // 在 open_way=tab 场景下与标签页/KeepAlive 机制冲突出现骨架屏卡死。
                if (converted.get("route_name") != null) {
                    converted.put("routeName", converted.get("route_name"));
                }
                resultMenus.add(converted);
            }

            // 20260822-陈伟华-修复：列表接口合并 sys_menu_extend.ext_data 中的扩展字段。
            // 侧栏/菜单预览消费本列表接口，但 structure/structureValue 等扩展字段只保存在
            // ext_data JSON（见 save 保存逻辑），单查 getMenu 会合并、列表此前遗漏，
            // 导致“图片/图文”结构的菜单在左侧菜单/预览中拿不到结构图片而不显示图标。
            // 此处批量查询一次扩展表，再与单查 getMenu 的 buildMenuNodeResult 保持一致地回显。
            {
                List<Long> menuIdList = new ArrayList<>();
                for (Map<String, Object> row : rawMenus) {
                    // menu_id 在 ResultSet 映射时已统一转为字符串（防 JS 精度丢失），
                    // 用 toMenuIdLong 兼容 Number 和 String 两种类型
                    Long menuId = toMenuIdLong(row.get("menu_id"));
                    if (menuId != null) {
                        menuIdList.add(menuId);
                    }
                }
                if (!menuIdList.isEmpty()) {
                    Map<Long, Map<String, Object>> extDataByMenuId = new HashMap<>();
                    for (SysMenuExtend ext : sysMenuExtendMapper.selectByMenuIds(menuIdList)) {
                        if (ext != null && ext.getMenuId() != null) {
                            // 20261118-chenweihua：「更多设置」开关(more)/样式(moreCss)/指定URL(pointUrl) 存在扩展表的列上，
                            // 不在 ext_data JSON 里。顶栏应用按钮要在侧栏菜单树中判节点级开关，故并入同一份扩展数据一起下发。
                            Map<String, Object> extFields = parseExtData(ext.getExtData());
                            putIfPresent(extFields, "more", ext.getMoreType());
                            putIfPresent(extFields, "moreCss", ext.getMoreCss());
                            putIfPresent(extFields, "pointUrl", ext.getMoreUrl());
                            extDataByMenuId.put(ext.getMenuId(), extFields);
                        }
                    }
                    for (Map<String, Object> menu : resultMenus) {
                        // id 字段继承自 menu_id（字符串类型），用 toMenuIdLong 兼容解析
                        Long menuId = toMenuIdLong(menu.get("id"));
                        if (menuId == null) {
                            continue;
                        }
                        Map<String, Object> extDataMap = extDataByMenuId.get(menuId);
                        if (extDataMap == null || extDataMap.isEmpty()) {
                            continue;
                        }
                        for (String key : new String[]{
                            "pushType", "urlOpen", "openMode", "linkType", "linkHref", "showLink",
                            "showLighting", "showLightingGuize", "length", "width", "level",
                            "structure", "structureValue", "windowWidth", "windowHeight",
                            "popUpWidth", "popUpHeight", "subNameOne", "subNameTwo", "subNameThree",
                            "urlType", "urlCorresponding", "backgroundColour", "selectedIcon",
                            "menuTypeId", "sysMenuTypeUsers",
                            // 20261116-chenweihua：访问弹框配置需要随列表下发，侧栏点击时据此判断是否请求弹框判定
                            "popupEnable", "popupText", "popupUrl", "popupStrategy",
                            "popupWeekday", "popupMonthDay", "popupLimit", "popupAutoClose",
                            // 20261118-chenweihua：节点级顶栏应用按钮配置（更多设置=是 / 样式 / 指定URL / 按钮位置）
                            "more", "moreCss", "pointUrl", "appPos"
                        }) {
                            mergeIfAbsent(menu, extDataMap, key);
                        }
                    }
                }
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("menuType", type);
            result.put("menuList", resultMenus);
            result.put("bizContainerMenus", new ArrayList<>());
            long _t1 = System.currentTimeMillis();

            // 20260730-陈伟华-性能优化：DB 命中后写入缓存，下次同 type 直接命中
            if (cacheable) {
                menuCompatCache.putMenuList(typeValue, resultMenus);
                log.info("[MenuCompat] getMenuByMenuType type={} hit=DB->CACHED cost={}ms size={} cacheStats=[{}]",
                    typeValue, (_t1 - _t0), resultMenus.size(), menuCompatCache.stats());
            } else {
                log.info("[MenuCompat] getMenuByMenuType type={} hit=DB cost={}ms size={} (cacheable=false)",
                    typeValue, (_t1 - _t0), resultMenus.size());
            }
            return R.ok(result);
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
        SysMenuEntity menu = sysMenuMapper.selectById(id);
        if (menu == null) {
            return R.ok(null);
        }

        SysMenuExtend ext = sysMenuExtendMapper.selectByMenuId(id);

        // 20260519-陈伟华-菜单管理100%对齐：详情接口返回旧jees-系统字段命名，保证编辑弹窗字段完整回显
        Map<String, Object> result = toCompatMenuMap(menu, ext);
        return R.ok(result);
    }

    @PostMapping("/menu/save")
    @SaCheckPermission("system:menu:edit")
    @Transactional(rollbackFor = Exception.class)
    public R<Map<String, Object>> saveMenu(@RequestBody Map<String, Object> params) {
        log.debug("[CompatAPI] POST /menu/save called, params={}", params);

        SysMenuEntity menu = new SysMenuEntity();

        Object menuIdObj = params.get("menuId");
        if (menuIdObj == null) {
            menuIdObj = params.get("id");
        }
        if (menuIdObj != null) {
            try {
                Long menuId = menuIdObj instanceof Number
                    ? ((Number) menuIdObj).longValue()
                    : Long.parseLong(menuIdObj.toString());
                menu.setMenuId(menuId);
            } catch (NumberFormatException ignored) {
            }
        }

        menu.setMenuName(getString(params, "name", getString(params, "menuName")));
        menu.setHref(getString(params, "href", getString(params, "url")));
        menu.setIcon(getString(params, "icon"));
        menu.setPath(getString(params, "path"));
        menu.setComponent(getString(params, "component"));
        menu.setPerms(getString(params, "perms"));
        menu.setRemark(getString(params, "remark"));
        // 20260718-陈伟华-新增：打开方式，支持用户自定义菜单点击后的跳转行为（self/newPage/modal 等）
        menu.setOpenWay(getString(params, "openWay"));

        Object parentIdObj = params.get("parentId");
        if (parentIdObj == null && params.get("parent") instanceof Map<?, ?> parentMap) {
            parentIdObj = parentMap.get("id");
        }
        if (parentIdObj != null) {
            try {
                menu.setParentId(parentIdObj instanceof Number
                    ? ((Number) parentIdObj).longValue()
                    : Long.parseLong(parentIdObj.toString()));
            } catch (NumberFormatException ignored) {
            }
        }
        // 20260520-陈伟华-菜单管理排障：记录保存时父节点解析结果，定位“提交选择了上级但落库成顶级”问题
        log.debug("[MenuNodeDebug][Save] incoming parentId={}, parentObj={}, resolved parentId={}",
            params.get("parentId"), params.get("parent"), menu.getParentId());

        // 20260718-陈伟华-统一排序字段：只使用 sort（已删除 order_num 列）
        Object sortObj = params.get("sort");
        if (sortObj != null) {
            menu.setSort(sortObj instanceof Number
                ? ((Number) sortObj).intValue()
                : Integer.parseInt(sortObj.toString()));
        }

        Object typeIdObj = params.get("typeId");
        if (typeIdObj == null) {
            typeIdObj = params.get("type");
        }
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
        // 20261020-chenweihua-去掉无条件的 setCreateTime：SysMenuEntity.createTime 没有
        // @TableField(fill=...)，MP 的 updateById 会把非 null 字段全部回写，
        // 于是每次编辑菜单都把 create_time 刷成"此刻"（历史菜单的创建时间被静默篡改，
        // 按 create_time 排序/审计的地方跟着失真）。新增分支里已经单独 set，这里不需要兜底。

        Map<String, Object> response = new LinkedHashMap<>();

        // 20260527-陈伟华-确保返回的ID是字符串，避免JS精度丢失
        boolean isUpdate = menu.getMenuId() != null;
        // 20261020-chenweihua-修复缓存失效空转：oldTypeId 必须在 updateById **之前**读。
        // 原实现在 update 之后才 selectById，取回来的已经是新 typeId，
        // 于是 oldTypeId.equals(newTypeId) 恒成立，菜单从 typeA 迁到 typeB 时
        // 旧 type 的列表缓存永不清理（前端一直看脏数据直到 TTL 到期）。
        // 同类接口 updateSort 就是「先查 typeId 再更新」，此处与之对齐。
        Long oldTypeId = null;
        if (isUpdate) {
            // 20260519-陈伟华-菜单管理100%对齐：更新仅回写前端传入字段，避免覆盖历史值
            SysMenuEntity oldMenu = sysMenuMapper.selectById(menu.getMenuId());
            oldTypeId = oldMenu != null ? oldMenu.getTypeId() : null;
            menu.setUpdateTime(java.time.LocalDateTime.now());
            sysMenuMapper.updateById(menu);
            response.put("id", String.valueOf(menu.getMenuId()));
            log.debug("[CompatAPI] POST /menu/save updated menu, id={}", menu.getMenuId());
        } else {
            menu.setCreateTime(java.time.LocalDateTime.now());
            sysMenuMapper.insert(menu);
            response.put("id", String.valueOf(menu.getMenuId()));
            log.debug("[CompatAPI] POST /menu/save inserted menu, id={}", menu.getMenuId());
        }

        // 20260730-陈伟华-性能优化：菜单变更后使缓存失效，避免前端读到脏数据
        // 注意：编辑场景下若菜单从 typeA 迁移到 typeB，需要同时清两个 type 的缓存
        // 20261020-chenweihua-入参没带 typeId 说明所属分组没动，按库里读到的原 type 精确失效即可，
        // 不必再退化成 evict(null)（那会清掉全部 L1 并做一次 Redis KEYS 扫描）。
        Long evictTypeId = menu.getTypeId() != null ? menu.getTypeId() : oldTypeId;
        if (oldTypeId != null && menu.getTypeId() != null && !oldTypeId.equals(menu.getTypeId())) {
            menuCompatCache.evictMenuList(oldTypeId);
            log.debug("[MenuCompatCache] saveMenu evict oldTypeId={} (menu moved to newTypeId={})", oldTypeId, menu.getTypeId());
        }
        if (evictTypeId != null) {
            // 不必再单独调 evictAllMenus()：evictMenuList 内部已连带失效全菜单缓存（见 MenuCompatCache#evictMenuList）
            menuCompatCache.evictMenuList(evictTypeId);
            log.debug("[MenuCompatCache] saveMenu evict typeId={}", evictTypeId);
        } else {
            // 兜底：拿不到任何 type 信息（库里无此记录且入参未传 type），只能全清
            menuCompatCache.evict(null);
        }

        // 20260519-陈伟华-菜单管理100%对齐：扩展字段写入sys_menu_extend，补齐旧jees-系统新增表单字段落库
        Long savedMenuId = menu.getMenuId();
        if (savedMenuId != null) {
            // 20261020-chenweihua-合并重复查询：sys_menu_extend 的主键就是 menu_id
            // （SysMenuExtend.menuId 标了 @TableId，XML 里 selectByMenuId 也只按 menu_id 过滤），
            // 所以它和 selectById(savedMenuId) 取的是同一行，原来一次保存要查两遍。
            // 只查一次，用 extExists 记住「库里有没有这行」，末尾据此决定 update 还是 insert。
            SysMenuExtend ext = sysMenuExtendMapper.selectByMenuId(savedMenuId);
            boolean extExists = ext != null;
            if (ext == null) {
                ext = new SysMenuExtend();
                ext.setMenuId(savedMenuId);
                ext.setCreateTime(java.time.LocalDateTime.now());
            }

            ext.setSelectedColor(getString(params, "selectedColor", ext.getSelectedColor()));
            ext.setSelectedFontSize(getString(params, "selectedFontSize", ext.getSelectedFontSize()));
            ext.setFontSize(getString(params, "fontSize", ext.getFontSize()));
            ext.setBackgroundColor(getString(params, "color", ext.getBackgroundColor()));
            ext.setMicroscale(getString(params, "microscale", ext.getMicroscale()));
            ext.setMicroscaleUrl(getString(params, "microscaleUrl", ext.getMicroscaleUrl()));
            ext.setBadgeFormat(getString(params, "forma", ext.getBadgeFormat()));
            ext.setBadgePosition(getString(params, "site", ext.getBadgePosition()));
            ext.setMoreCss(getString(params, "moreCss", ext.getMoreCss()));
            ext.setMoreType(getString(params, "more", ext.getMoreType()));
            ext.setMoreUrl(getString(params, "pointUrl", ext.getMoreUrl()));
            ext.setVerifyPassword(getString(params, "pwd", ext.getVerifyPassword()));

            // 20260519-陈伟华-菜单管理100%对齐：旧版未结构化字段统一存入extData，确保字段不丢失
            Map<String, Object> extDataMap = parseExtData(ext.getExtData());
            putIfPresent(extDataMap, "urlOpen", params.get("urlOpen"));
            putIfPresent(extDataMap, "openMode", params.get("openMode"));
            putIfPresent(extDataMap, "linkType", params.get("linkType"));
            putIfPresent(extDataMap, "linkHref", params.get("linkHref"));
            putIfPresent(extDataMap, "showLink", params.get("showLink"));
            putIfPresent(extDataMap, "showLighting", params.get("showLighting"));
            putIfPresent(extDataMap, "showLightingGuize", params.get("showLightingGuize"));
            putIfPresent(extDataMap, "length", params.get("length"));
            putIfPresent(extDataMap, "width", params.get("width"));
            putIfPresent(extDataMap, "level", params.get("level"));
            putIfPresent(extDataMap, "structure", params.get("structure"));
            putIfPresent(extDataMap, "structureValue", params.get("structureValue"));
            putIfPresent(extDataMap, "windowWidth", params.get("windowWidth"));
            putIfPresent(extDataMap, "windowHeight", params.get("windowHeight"));
            // 20260519-陈伟华-菜单管理100%对齐：兼容旧版弹窗尺寸字段命名
            putIfPresent(extDataMap, "popUpWidth", params.get("popUpWidth"));
            putIfPresent(extDataMap, "popUpHeight", params.get("popUpHeight"));
            putIfPresent(extDataMap, "subNameOne", params.get("subNameOne"));
            putIfPresent(extDataMap, "subNameTwo", params.get("subNameTwo"));
            putIfPresent(extDataMap, "subNameThree", params.get("subNameThree"));
            putIfPresent(extDataMap, "urlType", params.get("urlType"));
            // 20260519-陈伟华-菜单管理100%对齐：保留旧版流程/应用/文章对应对象ID字段
            putIfPresent(extDataMap, "urlCorresponding", params.get("urlCorresponding"));
            putIfPresent(extDataMap, "backgroundColour", params.get("backgroundColour"));
            putIfPresent(extDataMap, "selectedIcon", params.get("selectedIcon"));
            putIfPresent(extDataMap, "menuTypeId", params.get("menuTypeId"));
            // 20261116-chenweihua：访问弹框配置统一存 ext_data，不改菜单表结构
            putIfPresent(extDataMap, "popupEnable", params.get("popupEnable"));
            putIfPresent(extDataMap, "popupText", params.get("popupText"));
            putIfPresent(extDataMap, "popupUrl", params.get("popupUrl"));
            putIfPresent(extDataMap, "popupStrategy", params.get("popupStrategy"));
            putIfPresent(extDataMap, "popupWeekday", params.get("popupWeekday"));
            putIfPresent(extDataMap, "popupMonthDay", params.get("popupMonthDay"));
            putIfPresent(extDataMap, "popupLimit", params.get("popupLimit"));
            putIfPresent(extDataMap, "popupAutoClose", params.get("popupAutoClose"));
            // 20261118-chenweihua：推送类型(pushType)此前只回显不下存，导致节点级「更多设置」的内容类型保存后丢失
            putIfPresent(extDataMap, "pushType", params.get("pushType"));
            // 20261118-chenweihua：节点级顶栏应用按钮位置（left=折叠按钮处 / right=头像右边），同样存 ext_data 不改表结构
            putIfPresent(extDataMap, "appPos", params.get("appPos"));
            // 20260519-陈伟华-菜单管理100%对齐：保留指定用户明细，确保编辑回显不丢失
            putIfPresent(extDataMap, "sysMenuTypeUsers", params.get("sysMenuTypeUsers"));
            ext.setExtData(writeExtData(extDataMap));

            // 20260718-陈伟华-修复：统一值域 0=密码、1=用户、2=不验证（后端删除"手机"）
            Integer vt = getInt(params, "reqType", null);
            if (vt != null) {
                ext.setVerifyType(vt);
            }

            Long contextMenuId = getLong(params, "contextMenuId");
            if (contextMenuId != null) {
                ext.setContextMenuId(contextMenuId);
            }

            ext.setUpdateTime(java.time.LocalDateTime.now());

            if (extExists) {
                sysMenuExtendMapper.updateById(ext);
            } else {
                sysMenuExtendMapper.insert(ext);
            }
        }

        return R.ok(response);
    }

    @PostMapping("/menu/updateSort")
    @SaCheckPermission("system:menu:edit")
    @Transactional(rollbackFor = Exception.class)
    public R<Void> updateSort(@RequestParam("id") Long id, @RequestParam("sortOrder") Integer sortOrder) {
        log.debug("[CompatAPI] POST /menu/updateSort called, id={}, sortOrder={}", id, sortOrder);
        // 20260730-陈伟华-性能优化：先查 typeId 用于后续缓存失效
        SysMenuEntity existing = sysMenuMapper.selectById(id);
        SysMenuEntity menu = new SysMenuEntity();
        menu.setMenuId(id);
        menu.setSort(sortOrder);
        sysMenuMapper.updateById(menu);

        // 20260811-重构为 L1+L2：排序变更后使该 type 的列表缓存失效 + 全菜单缓存
        if (existing != null && existing.getTypeId() != null) {
            menuCompatCache.evictMenuList(existing.getTypeId());
            menuCompatCache.evictAllMenus();
            log.debug("[MenuCompatCache] updateSort evict typeId={}", existing.getTypeId());
        } else {
            menuCompatCache.evict(null);
        }
        return R.ok();
    }

    // 20260527-陈伟华-删除菜单节点接口，使用JdbcTemplate原生SQL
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

        // 20260730-陈伟华-性能优化：删除前先查 typeId 用于缓存失效
        SysMenuEntity existing = sysMenuMapper.selectById(menuId);
        Long typeIdForEvict = existing != null ? existing.getTypeId() : null;

        try {
            // 20260907-chenweihua-安全加固：参数化查询防止SQL注入，修复CODE-C4
            int rows = jdbcTemplate.update("UPDATE sys_menu SET del_flag = '1' WHERE menu_id = ?", menuId);
            log.debug("[CompatAPI] Delete menu affected rows: {}", rows);

            // 20260811-重构为 L1+L2：删除后使该 type 的列表缓存失效 + 全菜单缓存
            if (typeIdForEvict != null) {
                menuCompatCache.evictMenuList(typeIdForEvict);
                menuCompatCache.evictAllMenus();
                log.debug("[MenuCompatCache] delMenu evict typeId={}", typeIdForEvict);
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

    /**
     * 20261116-chenweihua：菜单访问弹框判定。
     *
     * <p>前端访问配置了弹框的菜单时调用，后端按策略决定本次是否弹并记录次数。
     * 计数放后端是需求约束：前端本地计数换浏览器/清缓存即失真。</p>
     */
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
        // loginId 是「用户类型:用户ID」格式，不能直接转 Long；LoginHelper 取出的是纯用户ID
        Long userId = LoginHelper.getUserId();
        return R.ok(menuPopupService.check(menuId, userId));
    }

    // ==================== Verify APIs ====================

    /**
     * 20261118-chenweihua：按菜单配置返回访问验证类型，不再恒返回 needVerify=false。
     *
     * 数据源 `sys_menu_extend.verify_type`（0=无验证、1=密码、2=手机、3=用户、4=部门、5=角色），
     * 与 `verifyPassword` 的判定共用同一份配置，二者必须保持一致。
     * 现网 `sys_menu_extend` 288 条记录中 verify_type 非 0 的为 0 条，因此本次改动对现网零影响。
     */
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

    /**
     * 20261118-chenweihua：按配置做真实口令校验（原为恒返回 verified=true 的兼容桩）。
     * 仅当 verify_type=1（密码）时才校验；未配置验证的菜单直接放行，保持原有访问体验。
     */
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
            // 配了密码验证但没存口令时按“校验失败”处理，避免空口令直接放行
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

    /**
     * 20261118-chenweihua：菜单访问校验（非密码类）。
     *
     * 语义（verify_type 值域与前端 VerifyType 枚举一致）：
     * <ul>
     *   <li>0 → 无需验证，直接放行；</li>
     *   <li>1 → 需口令，needPassword=true，由 {@code /menu/verify/pwd} 校验；</li>
     *   <li>2 → 手机验证：短信通道未开通，按不放行处理并给出明确提示；</li>
     *   <li>3/4/5 → 当前登录用户的用户/部门/角色是否落在 {@code sys_menu_extend} 的准入名单内。</li>
     * </ul>
     *
     * 超管（userId=1）一律放行，避免把管理员自己锁在菜单外，与平台其余权限判定口径一致。
     */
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

    /** 判断逗号分隔的 ID 名单里是否包含指定 ID；空名单/空 ID 一律不匹配 */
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

    /** 当前用户部门：优先会话里的 deptId，历史 token 没有该 extra 时回查 sys_user */
    private Long currentDeptId(Long userId) {
        try {
            Long deptId = LoginHelper.getDeptId();
            if (deptId != null) {
                return deptId;
            }
        } catch (Exception ignored) {
            // 走下面的 DB 兜底，不放大故障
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

    /** 当前用户角色 ID 集合（关联表 sys_user_role(user_id, role_id)）；查询失败按“无角色”处理 */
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

    /** 读取菜单访问验证类型；无配置/异常一律按 0（无需验证）处理，不影响菜单打开 */
    private Integer resolveVerifyType(Long menuId) {
        SysMenuExtend extend = findMenuExtend(menuId);
        return extend == null || extend.getVerifyType() == null ? 0 : extend.getVerifyType();
    }

    /** 取菜单扩展配置（一个菜单至多一条）；查询异常只降级不抛出，避免菜单打不开 */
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
        List<String> backList = new ArrayList<>();
        return R.ok(backList);
    }

    // 20260527-陈伟华-获取所有菜单（修复大数精度问题）
    // 20260730-陈伟华-性能优化：接入 MenuCompatCache Caffeine L1 缓存
    @GetMapping("/menu/getAllMenus")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getAllMenus() {
        long _t0 = System.currentTimeMillis();
        log.debug("[CompatAPI] GET /sys/menu/getAllMenus called");

        // 1) 缓存命中直接返回
        java.util.Optional<List<Map<String, Object>>> cached = menuCompatCache.getAllMenus();
        if (cached.isPresent()) {
            long _t1 = System.currentTimeMillis();
            log.info("[MenuCompat] getAllMenus hit=CACHE cost={}ms size={}",
                (_t1 - _t0), cached.get().size());
            return R.ok(cached.get());
        }

        LambdaQueryWrapper<SysMenuEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysMenuEntity::getDelFlag, "0");
        wrapper.orderByAsc(SysMenuEntity::getSort);
        List<SysMenuEntity> menus = sysMenuMapper.selectList(wrapper);

        // 20260527-陈伟华-将实体转为Map并处理大数ID
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysMenuEntity menu : menus) {
            Map<String, Object> map = toCompatMenuMap(menu, null);
            result.add(map);
        }

        // 20260730-陈伟华-性能优化：DB 命中后写入缓存
        menuCompatCache.putAllMenus(result);
        long _t1 = System.currentTimeMillis();
        log.info("[MenuCompat] getAllMenus hit=DB->CACHED cost={}ms size={}", (_t1 - _t0), result.size());
        return R.ok(result);
    }

    // 20260519-陈伟华-菜单管理100%对齐：统一输出旧jees-系统字段别名，确保查询/详情回显字段一一对应
    private Map<String, Object> toCompatMenuMap(SysMenuEntity menu, SysMenuExtend ext) {
        Map<String, Object> result = new LinkedHashMap<>();
        Long id = menu.getMenuId();
        String idText = id == null ? null : String.valueOf(id);
        String parentIdText = menu.getParentId() == null ? null : String.valueOf(menu.getParentId());
        String typeIdText = menu.getTypeId() == null ? null : String.valueOf(menu.getTypeId());

        // 20260520-陈伟华-菜单管理100%对齐：Long主键统一按字符串输出，避免前端JS精度丢失导致树结构断裂
        result.put("id", idText);
        result.put("menuId", idText);
        result.put("idLong", id);
        result.put("name", menu.getMenuName());
        result.put("menuName", menu.getMenuName());
        result.put("parentId", parentIdText);
        result.put("parentIdLong", menu.getParentId());
        if (menu.getParentId() != null) {
            result.put("parent", Map.of("id", parentIdText));
        }
        result.put("type", typeIdText);
        result.put("typeId", typeIdText);
        result.put("typeIdLong", menu.getTypeId());
        result.put("sort", menu.getSort());
        result.put("href", menu.getHref());
        result.put("url", menu.getHref());
        result.put("path", menu.getPath());
        result.put("component", menu.getComponent());
        result.put("perms", menu.getPerms());
        result.put("remark", menu.getRemark());
        result.put("icon", menu.getIcon());
        result.put("menuType", menu.getMenuType());
        result.put("isShow", menu.getIsShow());
        result.put("status", menu.getStatus());
        result.put("visible", menu.getVisible());
        // 20260718-陈伟华-新增：打开方式字段，支持用户自定义菜单点击后的跳转行为
        result.put("openWay", menu.getOpenWay());
        result.put("createDate", menu.getCreateTime());

        if (ext != null) {
            result.put("pwd", ext.getVerifyPassword());
            result.put("color", ext.getBackgroundColor());
            result.put("backgroundColor", ext.getBackgroundColor());
            result.put("selectedColor", ext.getSelectedColor());
            result.put("selectedFontSize", ext.getSelectedFontSize());
            result.put("fontSize", ext.getFontSize());
            result.put("microscale", ext.getMicroscale());
            result.put("microscaleUrl", ext.getMicroscaleUrl());
            result.put("forma", ext.getBadgeFormat());
            result.put("site", ext.getBadgePosition());
            result.put("more", ext.getMoreType());
            result.put("moreCss", ext.getMoreCss());
            result.put("pointUrl", ext.getMoreUrl());
    // 20260718-陈伟华-修复：统一 verifyType 值域（0=无验证、1=密码、2=手机、3=用户、4=部门、5=角色），前后端共用
    // 回显：直接输出 verifyType 值
    // 保存：前端传 reqType（0-5），直接存入 verifyType
            result.put("reqType", ext.getVerifyType() == null ? null : String.valueOf(ext.getVerifyType()));
            result.put("pwd", ext.getVerifyPassword());
            result.put("contextMenuId", ext.getContextMenuId());

            // 20260519-陈伟华-菜单管理100%对齐：扩展JSON字段统一回显，保证编辑表单与旧版一致
            Map<String, Object> extDataMap = parseExtData(ext.getExtData());
            // 20260718-陈伟华-修复：pushType 存于 extData，从 extData 回显
            mergeIfAbsent(result, extDataMap, "pushType");
            mergeIfAbsent(result, extDataMap, "urlOpen");
            mergeIfAbsent(result, extDataMap, "openMode");
            mergeIfAbsent(result, extDataMap, "linkType");
            mergeIfAbsent(result, extDataMap, "linkHref");
            mergeIfAbsent(result, extDataMap, "showLink");
            mergeIfAbsent(result, extDataMap, "showLighting");
            mergeIfAbsent(result, extDataMap, "showLightingGuize");
            mergeIfAbsent(result, extDataMap, "length");
            mergeIfAbsent(result, extDataMap, "width");
            mergeIfAbsent(result, extDataMap, "level");
            mergeIfAbsent(result, extDataMap, "structure");
            mergeIfAbsent(result, extDataMap, "structureValue");
            mergeIfAbsent(result, extDataMap, "windowWidth");
            mergeIfAbsent(result, extDataMap, "windowHeight");
            // 20260519-陈伟华-菜单管理100%对齐：回显旧版弹窗尺寸字段命名
            mergeIfAbsent(result, extDataMap, "popUpWidth");
            mergeIfAbsent(result, extDataMap, "popUpHeight");
            mergeIfAbsent(result, extDataMap, "subNameOne");
            mergeIfAbsent(result, extDataMap, "subNameTwo");
            mergeIfAbsent(result, extDataMap, "subNameThree");
            mergeIfAbsent(result, extDataMap, "urlType");
            // 20260519-陈伟华-菜单管理100%对齐：回显旧版流程/应用/文章对应对象ID字段
            mergeIfAbsent(result, extDataMap, "urlCorresponding");
            mergeIfAbsent(result, extDataMap, "backgroundColour");
            mergeIfAbsent(result, extDataMap, "selectedIcon");
            mergeIfAbsent(result, extDataMap, "menuTypeId");
            // 20261116-chenweihua：访问弹框配置回显，编辑弹窗据此还原开关与策略
            mergeIfAbsent(result, extDataMap, "popupEnable");
            mergeIfAbsent(result, extDataMap, "popupText");
            mergeIfAbsent(result, extDataMap, "popupUrl");
            mergeIfAbsent(result, extDataMap, "popupStrategy");
            mergeIfAbsent(result, extDataMap, "popupWeekday");
            mergeIfAbsent(result, extDataMap, "popupMonthDay");
            mergeIfAbsent(result, extDataMap, "popupLimit");
            mergeIfAbsent(result, extDataMap, "popupAutoClose");
            // 20261118-chenweihua：节点级顶栏应用按钮位置回显（addChild.vue 的「位置」下拉）
            mergeIfAbsent(result, extDataMap, "appPos");
            // 20260519-陈伟华-菜单管理100%对齐：回显指定用户明细，恢复旧版用户选择显示
            mergeIfAbsent(result, extDataMap, "sysMenuTypeUsers");
        }

        return result;
    }

    // 20260519-陈伟华-菜单管理100%对齐：挂载菜单类型配置到configs数组
    private void attachConfigs(SysMenuType menuType) {
        if (menuType == null || menuType.getTypeId() == null) {
            return;
        }
        SysMenuTypeConfig config = menuTypeConfigMapper.selectByMenuTypeId(menuType.getTypeId());
        if (config != null) {
            menuType.setConfigs(new ArrayList<>(List.of(config)));
            if (menuType.getDisplayType() == null) menuType.setDisplayType(config.getDisplayType());
            if (menuType.getEffectPage() == null) menuType.setEffectPage(config.getEffectPage());
            if (menuType.getFloatPosition() == null) menuType.setFloatPosition(config.getFloatPosition());
            if (menuType.getIsMovable() == null) menuType.setIsMovable(config.getIsMovable());
            if (menuType.getIsCollapsed() == null) menuType.setIsCollapsed(config.getIsCollapsed());
        } else {
            menuType.setConfigs(new ArrayList<>());
        }
    }

    // 20260519-陈伟华-菜单管理100%对齐：保存菜单类型配置数组，优先取configs，兼容单字段回退
    private void syncMenuTypeConfigs(Long menuTypeId, Map<String, Object> params) {
        if (menuTypeId == null || params == null) {
            return;
        }

        List<Map<String, Object>> configList = new ArrayList<>();
        Object rawConfigs = params.get("configs");
        if (rawConfigs instanceof List<?> rawList) {
            for (Object item : rawList) {
                if (item instanceof Map<?, ?> rawMap) {
                    Map<String, Object> one = new LinkedHashMap<>();
                    rawMap.forEach((k, v) -> one.put(String.valueOf(k), v));
                    configList.add(one);
                }
            }
        }

        if (configList.isEmpty()) {
            String displayType = getString(params, "displayType");
            String effectPage = getString(params, "effectPage");
            if (displayType != null || effectPage != null) {
                Map<String, Object> fallback = new LinkedHashMap<>();
                fallback.put("displayType", displayType);
                fallback.put("effectPage", effectPage);
                fallback.put("floatPosition", getString(params, "floatPosition"));
                fallback.put("isMovable", getString(params, "isMovable"));
                fallback.put("isCollapsed", getString(params, "isCollapsed"));
                configList.add(fallback);
            }
        }

        if (configList.isEmpty()) {
            menuTypeConfigMapper.deleteByMenuTypeId(menuTypeId);
            return;
        }

        Map<String, Object> first = configList.get(0);
        SysMenuTypeConfig config = menuTypeConfigMapper.selectByMenuTypeId(menuTypeId);
        if (config == null) {
            config = new SysMenuTypeConfig();
            config.setMenuTypeId(menuTypeId);
            config.setCreateTime(java.time.LocalDateTime.now());
            config.setDelFlag("0");
        }

        config.setDisplayType(getString(first, "displayType", "hover"));
        config.setEffectPage(getString(first, "effectPage", ""));
        config.setFloatPosition(getString(first, "floatPosition", "left-center"));
        config.setIsMovable(getString(first, "isMovable", "yes"));
        config.setIsCollapsed(getString(first, "isCollapsed", "no"));
        config.setUpdateTime(java.time.LocalDateTime.now());

        if (config.getId() == null) {
            menuTypeConfigMapper.insert(config);
        } else {
            menuTypeConfigMapper.updateById(config);
        }
    }

    // ==================== Helper Methods ====================

    private void applyTypeTextEquals(QueryWrapper<?> wrapper, Object value) {
        if (wrapper == null || value == null) {
            return;
        }
        String text = String.valueOf(value).trim();
        if (text.isBlank()) {
            return;
        }
        // R3-D-04：列名固定为字面量 type，不再由变量拼接，消除动态列注入形态
        wrapper.apply("CAST(type AS TEXT) = {0}", text);
    }

    private SysMenuType findMenuTypeByTypeColumn(Long id) {
        if (id == null) return null;
        QueryWrapper<SysMenuType> wrapper = new QueryWrapper<>();
        applyTypeTextEquals(wrapper, id);
        wrapper.last("LIMIT 1");
        return sysMenuTypeMapper.selectOne(wrapper);
    }

    private SysMenuType buildCopiedMenuType(SysMenuType source, String newName) {
        SysMenuType target = new SysMenuType();
        target.setName(newName);
        target.setStatus(firstNonBlank(source.getStatus(), "1"));
        target.setIsDefault("0");
        target.setSubNameOne(source.getSubNameOne());
        target.setSubNameTwo(source.getSubNameTwo());
        target.setSubNameTre(source.getSubNameTre());
        target.setSubNameOneColor(source.getSubNameOneColor());
        target.setColor(source.getColor());
        target.setMenuLocal(source.getMenuLocal());
        target.setLayout(source.getLayout());
        target.setIconPath(source.getIconPath());
        target.setIconLocal(source.getIconLocal());
        target.setImgList(source.getImgList());
        target.setFontSize(source.getFontSize());
        target.setMore(source.getMore());
        target.setMoreCounts(source.getMoreCounts());
        target.setMoreCss(source.getMoreCss());
        target.setPushType(source.getPushType());
        target.setPointUrl(source.getPointUrl());
        target.setWindowWidth(source.getWindowWidth());
        target.setWindowHeight(source.getWindowHeight());
        target.setDisplayType(source.getDisplayType());
        target.setEffectPage(source.getEffectPage());
        target.setFloatPosition(source.getFloatPosition());
        target.setIsMovable(source.getIsMovable());
        target.setIsCollapsed(source.getIsCollapsed());
        target.setContextMenuId(source.getContextMenuId());
        target.setOrderNum(source.getOrderNum());
        target.setRemark(source.getRemark());
        target.setType(String.valueOf(System.currentTimeMillis()));
        target.setCreateBy(source.getCreateBy());
        target.setUpdateBy(source.getUpdateBy());
        target.setDelFlag("0");
        return target;
    }

    private void copyMenuNodesAndExt(Long sourceTypeId, String sourceTypeColumn, Long targetTypeId) {
        if (sourceTypeId == null && (sourceTypeColumn == null || sourceTypeColumn.isBlank())) {
            return;
        }

        QueryWrapper<SysMenuEntity> wrapper = new QueryWrapper<>();
        wrapper.eq("del_flag", "0");
        if (sourceTypeId != null) {
            applyTypeTextEquals(wrapper, sourceTypeId);
        } else {
            applyTypeTextEquals(wrapper, sourceTypeColumn);
        }
        wrapper.orderByAsc("parent_id").orderByAsc("sort");
        List<SysMenuEntity> sourceMenus = sysMenuMapper.selectList(wrapper);
        if (sourceMenus.isEmpty()) {
            return;
        }

        Map<Long, Long> idMap = new LinkedHashMap<>();
        for (SysMenuEntity sourceMenu : sourceMenus) {
            SysMenuEntity copied = new SysMenuEntity();
            copied.setMenuName(sourceMenu.getMenuName());
            copied.setParentId(sourceMenu.getParentId());
            copied.setTypeId(targetTypeId);
            copied.setSort(sourceMenu.getSort());
            copied.setPath(sourceMenu.getPath());
            copied.setComponent(sourceMenu.getComponent());
            copied.setRouteName(sourceMenu.getRouteName());
            copied.setIsFrame(sourceMenu.getIsFrame());
            copied.setIsCache(sourceMenu.getIsCache());
            copied.setMenuType(sourceMenu.getMenuType());
            copied.setVisible(sourceMenu.getVisible());
            copied.setStatus(sourceMenu.getStatus());
            copied.setPerms(sourceMenu.getPerms());
            copied.setIcon(sourceMenu.getIcon());
            copied.setDelFlag("0");
            copied.setRemark(sourceMenu.getRemark());
            copied.setHref(sourceMenu.getHref());
            copied.setTarget(sourceMenu.getTarget());
            copied.setTopMenuId(sourceMenu.getTopMenuId());
            copied.setAppIcon(sourceMenu.getAppIcon());
            copied.setIsFolding(sourceMenu.getIsFolding());
            copied.setFoldingType(sourceMenu.getFoldingType());
            copied.setMenuAddress(sourceMenu.getMenuAddress());
            copied.setMenuCategory(sourceMenu.getMenuCategory());
            copied.setIsShow(sourceMenu.getIsShow());
            copied.setHasChildren(sourceMenu.getHasChildren());
            copied.setCreateBy(sourceMenu.getCreateBy());
            copied.setUpdateBy(sourceMenu.getUpdateBy());
            copied.setCreateTime(java.time.LocalDateTime.now());
            copied.setUpdateTime(java.time.LocalDateTime.now());
            sysMenuMapper.insert(copied);
            idMap.put(sourceMenu.getMenuId(), copied.getMenuId());
        }

        for (SysMenuEntity sourceMenu : sourceMenus) {
            Long newId = idMap.get(sourceMenu.getMenuId());
            if (newId == null) continue;
            Long oldParent = sourceMenu.getParentId();
            if (oldParent != null && idMap.containsKey(oldParent)) {
                SysMenuEntity updater = new SysMenuEntity();
                updater.setMenuId(newId);
                updater.setParentId(idMap.get(oldParent));
                updater.setUpdateTime(java.time.LocalDateTime.now());
                sysMenuMapper.updateById(updater);
            }

            SysMenuExtend ext = sysMenuExtendMapper.selectByMenuId(sourceMenu.getMenuId());
            if (ext != null) {
                SysMenuExtend copiedExt = new SysMenuExtend();
                copiedExt.setMenuId(newId);
                copiedExt.setVerifyType(ext.getVerifyType());
                copiedExt.setVerifyPassword(ext.getVerifyPassword());
                copiedExt.setVerifyCacheMinutes(ext.getVerifyCacheMinutes());
                copiedExt.setVerifyUserIds(ext.getVerifyUserIds());
                copiedExt.setVerifyDeptIds(ext.getVerifyDeptIds());
                copiedExt.setVerifyRoleIds(ext.getVerifyRoleIds());
                copiedExt.setSelectedColor(ext.getSelectedColor());
                copiedExt.setSelectedFontSize(ext.getSelectedFontSize());
                copiedExt.setSelectedFontWeight(ext.getSelectedFontWeight());
                copiedExt.setBackgroundColor(ext.getBackgroundColor());
                copiedExt.setFontSize(ext.getFontSize());
                copiedExt.setIconType(ext.getIconType());
                copiedExt.setMicroscale(ext.getMicroscale());
                copiedExt.setMicroscaleUrl(ext.getMicroscaleUrl());
                copiedExt.setMicroscaleMethod(ext.getMicroscaleMethod());
                copiedExt.setMicroscaleInterval(ext.getMicroscaleInterval());
                copiedExt.setBadgeFormat(ext.getBadgeFormat());
                copiedExt.setBadgePosition(ext.getBadgePosition());
                copiedExt.setContextMenuId(ext.getContextMenuId());
                copiedExt.setMoreType(ext.getMoreType());
                copiedExt.setMoreUrl(ext.getMoreUrl());
                copiedExt.setMoreCss(ext.getMoreCss());
                copiedExt.setExtData(ext.getExtData());
                copiedExt.setCreateBy(ext.getCreateBy());
                copiedExt.setUpdateBy(ext.getUpdateBy());
                copiedExt.setCreateTime(java.time.LocalDateTime.now());
                copiedExt.setUpdateTime(java.time.LocalDateTime.now());
                sysMenuExtendMapper.insert(copiedExt);
            }
        }
    }

    private void copyMenuTypeConfig(Long sourceTypeId, Long targetTypeId) {
        if (sourceTypeId == null || targetTypeId == null) return;
        SysMenuTypeConfig sourceConfig = menuTypeConfigMapper.selectByMenuTypeId(sourceTypeId);
        if (sourceConfig == null) return;

        SysMenuTypeConfig copied = new SysMenuTypeConfig();
        copied.setMenuTypeId(targetTypeId);
        copied.setDisplayType(sourceConfig.getDisplayType());
        copied.setEffectPage(sourceConfig.getEffectPage());
        copied.setFloatPosition(sourceConfig.getFloatPosition());
        copied.setIsMovable(sourceConfig.getIsMovable());
        copied.setIsCollapsed(sourceConfig.getIsCollapsed());
        copied.setDelFlag("0");
        copied.setCreateBy(sourceConfig.getCreateBy());
        copied.setUpdateBy(sourceConfig.getUpdateBy());
        copied.setCreateTime(java.time.LocalDateTime.now());
        copied.setUpdateTime(java.time.LocalDateTime.now());
        menuTypeConfigMapper.insert(copied);
    }

    private String firstNonBlank(String first, String fallback) {
        return (first != null && !first.isBlank()) ? first : fallback;
    }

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
        if (value == null) return defaultValue;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private Long getLong(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 将菜单 ID 安全转换为 Long。
     * 兼容 Number 类型（Integer/Long）和 String 类型（数据库大数 ID 统一转为字符串防 JS 精度丢失）。
     * 转换失败返回 null，调用方需做空判断。
     */
    private Long toMenuIdLong(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long tryParseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Map<String, Object> parseExtData(String extDataJson) {
        if (extDataJson == null || extDataJson.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.readValue(extDataJson, new TypeReference<LinkedHashMap<String, Object>>() {});
        } catch (Exception e) {
            log.warn("[CompatAPI] Failed to parse extData json: {}", extDataJson, e);
            return new LinkedHashMap<>();
        }
    }

    private String writeExtData(Map<String, Object> extData) {
        try {
            return objectMapper.writeValueAsString(extData);
        } catch (Exception e) {
            log.warn("[CompatAPI] Failed to write extData json: {}", extData, e);
            return "{}";
        }
    }

    private void putIfPresent(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private void mergeIfAbsent(Map<String, Object> target, Map<String, Object> source, String key) {
        if (!target.containsKey(key) && source.containsKey(key)) {
            target.put(key, source.get(key));
        }
    }

    // 20260519-陈伟华-菜单管理100%对齐：构造兼容树形菜单（children）
    private List<Map<String, Object>> buildCompatMenuTree(List<SysMenuEntity> allMenus) {
        Map<Long, List<SysMenuEntity>> childrenMap = new LinkedHashMap<>();
        for (SysMenuEntity menu : allMenus) {
            Long pId = menu.getParentId() == null ? 0L : menu.getParentId();
            childrenMap.computeIfAbsent(pId, k -> new ArrayList<>()).add(menu);
        }
        return buildChildren(childrenMap, 1L);
    }

    private List<Map<String, Object>> buildChildren(Map<Long, List<SysMenuEntity>> childrenMap, Long parentId) {
        List<SysMenuEntity> children = childrenMap.getOrDefault(parentId, Collections.emptyList());
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysMenuEntity child : children) {
            Map<String, Object> node = toCompatMenuMap(child, null);
            List<Map<String, Object>> sub = buildChildren(childrenMap, child.getMenuId());
            node.put("children", sub);
            result.add(node);
        }
        return result;
    }

    private List<Map<String, Object>> findChildrenByParentId(List<Map<String, Object>> rootMenus, String parentId) {
        for (Map<String, Object> node : rootMenus) {
            Object id = node.get("id");
            if (id != null && parentId.equals(String.valueOf(id))) {
                Object children = node.get("children");
                if (children instanceof List<?>) {
                    List<Map<String, Object>> list = new ArrayList<>();
                    for (Object one : (List<?>) children) {
                        if (one instanceof Map<?, ?> map) {
                            Map<String, Object> copy = new LinkedHashMap<>();
                            map.forEach((k, v) -> copy.put(String.valueOf(k), v));
                            list.add(copy);
                        }
                    }
                    return list;
                }
                return new ArrayList<>();
            }
            Object children = node.get("children");
            if (children instanceof List<?>) {
                List<Map<String, Object>> childList = new ArrayList<>();
                for (Object one : (List<?>) children) {
                    if (one instanceof Map<?, ?> map) {
                        Map<String, Object> copy = new LinkedHashMap<>();
                        map.forEach((k, v) -> copy.put(String.valueOf(k), v));
                        childList.add(copy);
                    }
                }
                List<Map<String, Object>> found = findChildrenByParentId(childList, parentId);
                if (!found.isEmpty()) {
                    return found;
                }
            }
        }
        return new ArrayList<>();
    }

    // 20260527-大数ID处理辅助方法：将任何类型的ID转为Long
    protected Long parseId(Object idObj) {
        if (idObj == null) return null;
        try {
            if (idObj instanceof Number) {
                return ((Number) idObj).longValue();
            }
            String str = idObj.toString().trim();
            if (str.isEmpty()) return null;
            return Long.parseLong(str);
        } catch (NumberFormatException e) {
            log.warn("[parseId] Failed to parse id: {}", idObj);
            return null;
        }
    }

    // 20260527-大数ID处理辅助方法：将任何类型的ID转为String
    protected String parseIdStr(Object idObj) {
        if (idObj == null) return null;
        if (idObj instanceof Number) {
            return String.valueOf(((Number) idObj).longValue());
        }
        return idObj.toString().trim();
    }

    // 20260527-陈伟华-通用方法：将Map中的大数ID字段转为字符串，避免JS精度丢失
    // 适用场景：从数据库直接返回的实体Map，需要转换为JSON时使用
    @SuppressWarnings("unchecked")
    protected Map<String, Object> convertBigIntIdsToString(Map<String, Object> source) {
        if (source == null) return null;
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (value instanceof Number && (
                key.equalsIgnoreCase("menu_id") || key.equalsIgnoreCase("parent_id") ||
                key.equalsIgnoreCase("type_id") || key.equalsIgnoreCase("type") ||
                key.equalsIgnoreCase("create_by") || key.equalsIgnoreCase("update_by") ||
                key.equalsIgnoreCase("top_menu_id") || key.equalsIgnoreCase("create_dept")
            )) {
                result.put(key, String.valueOf(value));
            } else if (value instanceof Map) {
                result.put(key, convertBigIntIdsToString((Map<String, Object>) value));
            } else if (value instanceof List) {
                List<Object> list = new ArrayList<>();
                for (Object item : (List<Object>) value) {
                    if (item instanceof Map) {
                        list.add(convertBigIntIdsToString((Map<String, Object>) item));
                    } else {
                        list.add(item);
                    }
                }
                result.put(key, list);
            } else {
                result.put(key, value);
            }
        }
        return result;
    }

    // 20260527-陈伟华-通用方法：将List<Map>中的大数ID字段转为字符串
    protected List<Map<String, Object>> convertBigIntIdsToString(List<Map<String, Object>> sourceList) {
        if (sourceList == null) return null;
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> item : sourceList) {
            result.add(convertBigIntIdsToString(item));
        }
        return result;
    }
}

