package org.flowengine.web.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.system.menu.controller.MenuCompatCache;
import org.flowengine.system.menu.domain.SysMenuEntity;
import org.flowengine.system.menu.domain.SysMenuExtend;
import org.flowengine.system.menu.domain.SysMenuType;
import org.flowengine.system.menu.domain.SysMenuTypeConfig;
import org.flowengine.system.menu.mapper.SysMenuExtendMapper;
import org.flowengine.system.menu.mapper.SysMenuMapper;
import org.flowengine.system.menu.mapper.SysMenuTypeConfigMapper;
import org.flowengine.system.menu.service.SysMenuTypeService;
import org.flowengine.system.service.MenuAdminActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSetMetaData;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 菜单管理 Action 领域服务（MENU-ADMIN / MENU-ADMIN-01）。
 *
 * <p>为菜单类型（sys_menu_type / sys_menu_type_config）与菜单节点（sys_menu / sys_menu_extend）
 * 提供唯一业务语义入口：传统 Controller 与 AI Action Mesh 共用本实现。
 * 写操作在 {@code @Transactional} 内追加 {@code ai_outbox_event}（MenuTypeSaved /
 * MenuTypeDeleted / MenuTypeDefaultChanged / MenuTypeCopied / MenuNodeSaved /
 * MenuNodeDeleted / MenuNodeSortChanged），权限与租户上下文在领域侧 fail-closed 校验。</p>
 *
 * <p>读操作保留原 {@code /fe/sys/menu/**} 返回体字段别名与 ext_data 合并口径，保证菜单管理页
 * 与侧栏渲染行为兼容。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MenuAdminActionService implements MenuAdminActionPort {

    private static final ObjectMapper OUTBOX_MAPPER = new ObjectMapper().registerModule(new JavaTimeModule());

    private static final String PERM_LIST = "system:menu:list";
    private static final String PERM_ADD = "system:menu:add";
    private static final String PERM_EDIT = "system:menu:edit";
    private static final String PERM_REMOVE = "system:menu:remove";

    private final SysMenuTypeService menuTypeService;
    private final SysMenuTypeConfigMapper menuTypeConfigMapper;
    private final SysMenuMapper sysMenuMapper;
    private final SysMenuExtendMapper sysMenuExtendMapper;
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectProvider<AiEventOutbox> outboxProvider;

    // ==================== QUERY ====================

    @Override
    public List<SysMenuType> listMenuTypes(Long typeId, boolean enabledOnly) {
        requireReader();
        if (typeId != null) {
            SysMenuType one = menuTypeService.getById(typeId);
            return one == null ? new ArrayList<>() : new ArrayList<>(List.of(one));
        }
        return enabledOnly ? menuTypeService.getNormalMenuTypes() : menuTypeService.getAllMenuTypes();
    }

    @Override
    public SysMenuType getDefaultMenuType() {
        requireReader();
        return menuTypeService.getDefaultMenuType();
    }

    @Override
    public Map<String, Object> queryMenuNodes(String type, String parentId, String isShow) {
        requireReader();
        String typeValue = (type == null || type.isBlank()) ? null : type.trim();
        try {
            // JdbcTemplate + PreparedStatement，避免字符串拼接导致 SQL 注入
            StringBuilder sql = new StringBuilder("SELECT * FROM sys_menu WHERE del_flag = '0'");
            List<Object> args = new ArrayList<>();

            if (typeValue != null) {
                // 大数精度丢失时前端传 2059538178981732000，精确匹配查不到 → 配合前缀匹配兜底
                sql.append(" AND (CAST(type AS TEXT) = ?");
                args.add(typeValue);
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
            if (parentId != null && !parentId.isBlank()) {
                // 20261228 修复：契约 menu.node.list 声明 parentId 过滤（0 表示根节点），此前方法体完全未使用该入参
                String pid = parentId.trim();
                if (pid.matches("\\d+")) {
                    if ("0".equals(pid)) {
                        // 根节点：旧 RuoYi 菜单 parent_id=0，默认菜单等新菜单套根节点 parent_id=1
                        sql.append(" AND CAST(parent_id AS TEXT) IN ('0', '1')");
                    } else {
                        // 用文本比较避免大数 ID 的 JS 精度丢失（与 type 过滤同口径）
                        sql.append(" AND CAST(parent_id AS TEXT) = ?");
                        args.add(pid);
                    }
                }
            }
            sql.append(" ORDER BY parent_id ASC, sort ASC, menu_id ASC");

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

            // 统一字段别名（小写下划线 -> 小驼峰），兼容前端不同命名习惯
            List<Map<String, Object>> resultMenus = new ArrayList<>();
            for (Map<String, Object> menu : rawMenus) {
                Map<String, Object> converted = new LinkedHashMap<>(menu);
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
                if (converted.get("route_name") != null) {
                    converted.put("routeName", converted.get("route_name"));
                }
                resultMenus.add(converted);
            }

            // 列表接口合并 sys_menu_extend.ext_data 中的扩展字段（与单查 getMenu 的
            // buildMenuNodeResult 保持一致地回显）。
            {
                List<Long> menuIdList = new ArrayList<>();
                for (Map<String, Object> row : rawMenus) {
                    Long menuId = toMenuIdLong(row.get("menu_id"));
                    if (menuId != null) {
                        menuIdList.add(menuId);
                    }
                }
                if (!menuIdList.isEmpty()) {
                    Map<Long, Map<String, Object>> extDataByMenuId = new HashMap<>();
                    for (SysMenuExtend ext : sysMenuExtendMapper.selectByMenuIds(menuIdList)) {
                        if (ext != null && ext.getMenuId() != null) {
                            Map<String, Object> extFields = parseExtData(ext.getExtData());
                            putIfPresent(extFields, "more", ext.getMoreType());
                            putIfPresent(extFields, "moreCss", ext.getMoreCss());
                            putIfPresent(extFields, "pointUrl", ext.getMoreUrl());
                            extDataByMenuId.put(ext.getMenuId(), extFields);
                        }
                    }
                    for (Map<String, Object> menu : resultMenus) {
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
                            "popupEnable", "popupText", "popupUrl", "popupStrategy",
                            "popupWeekday", "popupMonthDay", "popupLimit", "popupAutoClose",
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
            return result;
        } catch (Exception e) {
            throw new ServiceException("[MENU_QUERY_FAILED] Failed to get menus: " + e.getMessage());
        }
    }

    @Override
    public List<SysMenuEntity> listMenuNodes() {
        requireReader();
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysMenuEntity> wrapper =
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(SysMenuEntity::getDelFlag, "0");
        wrapper.orderByAsc(SysMenuEntity::getSort);
        return sysMenuMapper.selectList(wrapper);
    }

    @Override
    public List<SysMenuEntity> listMenuNodesByParent(Long parentId) {
        requireReader();
        return sysMenuMapper.selectByParentId(parentId == null ? 0L : parentId);
    }

    @Override
    public SysMenuEntity getMenuNode(Long menuId) {
        requireReader();
        if (menuId == null) {
            return null;
        }
        return sysMenuMapper.selectById(menuId);
    }

    @Override
    public Map<String, Object> getMenuNodeCompat(Long menuId) {
        requireReader();
        if (menuId == null) {
            return null;
        }
        SysMenuEntity menu = sysMenuMapper.selectById(menuId);
        if (menu == null) {
            return null;
        }
        SysMenuExtend ext = sysMenuExtendMapper.selectByMenuId(menuId);
        return toCompatMenuMap(menu, ext);
    }

    @Override
    public List<Map<String, Object>> listAllMenuNodesCompat() {
        requireReader();
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysMenuEntity> wrapper =
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(SysMenuEntity::getDelFlag, "0");
        wrapper.orderByAsc(SysMenuEntity::getSort);
        List<SysMenuEntity> menus = sysMenuMapper.selectList(wrapper);
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysMenuEntity menu : menus) {
            result.add(toCompatMenuMap(menu, null));
        }
        return result;
    }

    // ==================== COMMAND ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveMenuType(Map<String, Object> params) {
        Operator op = requireWriter(PERM_ADD, PERM_EDIT);
        Map<String, Object> p = params == null ? Collections.emptyMap() : params;

        String name = getString(p, "name");
        if (name == null || name.isBlank()) {
            throw new ServiceException("[MENU_TYPE_NAME_REQUIRED] Menu type name cannot be empty");
        }

        Long editingId = getLong(p, "id");
        if (editingId == null) {
            editingId = getLong(p, "menuTypeId");
        }

        if (!menuTypeService.checkNameUnique(name, editingId)) {
            throw new ServiceException("[MENU_TYPE_NAME_DUPLICATE] Menu type name already exists");
        }

        SysMenuType menuType = editingId != null ? menuTypeService.getById(editingId) : null;
        if (menuType == null) {
            menuType = new SysMenuType();
        }

        menuType.setName(name);
        menuType.setSubNameOne(getString(p, "subNameOne", menuType.getSubNameOne()));
        menuType.setSubNameTwo(getString(p, "subNameTwo", menuType.getSubNameTwo()));
        menuType.setSubNameTre(getString(p, "subNameTre", menuType.getSubNameTre()));
        menuType.setSubNameOneColor(getString(p, "subNameOneColor", menuType.getSubNameOneColor()));
        menuType.setColor(getString(p, "color", menuType.getColor()));
        menuType.setFontSize(getString(p, "fontSize", menuType.getFontSize()));
        menuType.setMenuLocal(getString(p, "menuLocal", getString(p, "position", menuType.getMenuLocal())));
        menuType.setLayout(getString(p, "layout", menuType.getLayout()));
        menuType.setMore(getString(p, "more", menuType.getMore()));
        menuType.setMoreCounts(getInt(p, "moreCounts", menuType.getMoreCounts()));
        menuType.setMoreCss(getString(p, "moreCss", menuType.getMoreCss()));
        menuType.setPushType(getString(p, "pushType", menuType.getPushType()));
        menuType.setPointUrl(getString(p, "pointUrl", menuType.getPointUrl()));
        menuType.setWindowWidth(getString(p, "windowWidth", menuType.getWindowWidth()));
        menuType.setWindowHeight(getString(p, "windowHeight", menuType.getWindowHeight()));
        menuType.setIconPath(getString(p, "iconPath", getString(p, "icon", menuType.getIconPath())));
        menuType.setIconLocal(getString(p, "iconLocal", getString(p, "iconUrl", menuType.getIconLocal())));
        menuType.setImgList(getString(p, "imgList", menuType.getImgList()));
        menuType.setDisplayType(getString(p, "displayType", menuType.getDisplayType()));
        menuType.setEffectPage(getString(p, "effectPage", menuType.getEffectPage()));
        menuType.setFloatPosition(getString(p, "floatPosition", menuType.getFloatPosition()));
        menuType.setIsMovable(getString(p, "isMovable", menuType.getIsMovable()));
        menuType.setIsCollapsed(getString(p, "isCollapsed", menuType.getIsCollapsed()));
        menuType.setContextMenuId(getString(p, "contextMenuId", menuType.getContextMenuId()));
        menuType.setOrderNum(getInt(p, "sort", getInt(p, "orderNum", menuType.getOrderNum() == null ? 1 : menuType.getOrderNum())));
        menuType.setStatus(getString(p, "status", menuType.getStatus() == null ? "1" : menuType.getStatus()));
        menuType.setIsDefault(getString(p, "isDefault", menuType.getIsDefault() == null ? "0" : menuType.getIsDefault()));

        boolean created = editingId == null;
        boolean success = created ? menuTypeService.addMenuType(menuType) : menuTypeService.updateMenuType(menuType);
        if (!success) {
            throw new ServiceException("[MENU_TYPE_SAVE_FAILED] Failed to save menu type");
        }

        // 补齐菜单类型多配置(configs)落库，保持与旧jees-系统一致
        if (menuType.getTypeId() != null) {
            syncMenuTypeConfigs(menuType.getTypeId(), p);
        }

        Long typeId = menuType.getTypeId();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("typeId", typeId == null ? null : String.valueOf(typeId));
        data.put("name", menuType.getName());
        data.put("status", menuType.getStatus());
        data.put("isDefault", menuType.getIsDefault());
        data.put("orderNum", menuType.getOrderNum());
        data.put("created", created);
        appendOutbox("MenuTypeSaved", "MenuType", typeId == null ? "-" : String.valueOf(typeId), op,
                typeId == null ? "menu-type:unknown" : "menu-type:" + typeId, data);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("id", typeId == null ? null : String.valueOf(typeId));
        result.put("typeId", typeId);
        result.put("name", menuType.getName());
        result.put("created", created);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteMenuType(Long typeId) {
        Operator op = requireWriter(PERM_REMOVE);
        if (typeId == null) {
            throw new ServiceException("[MENU_TYPE_ID_REQUIRED] Menu type ID cannot be empty");
        }
        SysMenuType existing = menuTypeService.getById(typeId);
        if (existing == null) {
            throw new ServiceException("[MENU_TYPE_NOT_FOUND] Menu type not found");
        }
        boolean ok = menuTypeService.deleteMenuType(typeId);
        if (!ok) {
            throw new ServiceException("[MENU_TYPE_DELETE_FAILED] Failed to delete menu type");
        }
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("typeId", String.valueOf(typeId));
        snapshot.put("name", existing.getName());
        snapshot.put("status", existing.getStatus());
        snapshot.put("isDefault", existing.getIsDefault());
        snapshot.put("delFlag", "1");
        appendOutbox("MenuTypeDeleted", "MenuType", String.valueOf(typeId), op,
                "menu-type:" + typeId, snapshot);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("deleted", true);
        result.put("typeId", typeId);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> setDefaultMenuType(Long typeId) {
        Operator op = requireWriter(PERM_EDIT);
        if (typeId == null) {
            throw new ServiceException("[MENU_TYPE_ID_REQUIRED] Menu type ID cannot be empty");
        }
        SysMenuType existing = menuTypeService.getById(typeId);
        if (existing == null) {
            throw new ServiceException("[MENU_TYPE_NOT_FOUND] Menu type not found");
        }
        SysMenuType previousDefault = menuTypeService.getDefaultMenuType();
        boolean ok = menuTypeService.setDefault(typeId);
        if (!ok) {
            throw new ServiceException("[MENU_TYPE_NOT_FOUND] Menu type not found");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("typeId", String.valueOf(typeId));
        data.put("name", existing.getName());
        data.put("previousDefaultTypeId", previousDefault == null || previousDefault.getId() == null
                ? null : String.valueOf(previousDefault.getId()));
        data.put("isDefault", "1");
        appendOutbox("MenuTypeDefaultChanged", "MenuType", String.valueOf(typeId), op,
                "menu-type:" + typeId, data);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("typeId", typeId);
        result.put("isDefault", "1");
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> copyMenuType(Long sourceTypeId, String newName) {
        Operator op = requireWriter(PERM_ADD, PERM_EDIT);
        if (newName == null || newName.isBlank()) {
            throw new ServiceException("[MENU_TYPE_NAME_REQUIRED] New name cannot be empty");
        }
        if (sourceTypeId == null) {
            throw new ServiceException("[MENU_TYPE_NOT_FOUND] Failed to copy menu type, original type not found");
        }
        String finalName = newName;
        try {
            long validatedId = sourceTypeId;
            List<Map<String, Object>> list = jdbcTemplate.queryForList(
                "SELECT * FROM sys_menu_type WHERE type_id = " + validatedId);
            if (list == null || list.isEmpty()) {
                throw new ServiceException("[MENU_TYPE_NOT_FOUND] Failed to copy menu type, original type not found");
            }
            Map<String, Object> sourceType = list.get(0);

            Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu_type WHERE name = ?", Integer.class, finalName);
            if (count != null && count > 0) {
                throw new ServiceException("[MENU_TYPE_NAME_DUPLICATE] Menu type name already exists");
            }

            // 完整复制所有字段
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

            List<Map<String, Object>> newTypeList = jdbcTemplate.queryForList(
                "SELECT type_id FROM sys_menu_type WHERE name = ? ORDER BY type_id DESC LIMIT 1", finalName);
            Long newTypeId = newTypeList.isEmpty() ? null : ((Number) newTypeList.get(0).get("type_id")).longValue();

            // 将原菜单类型的菜单完整复制到新菜单类型
            List<Map<String, Object>> sourceMenus = jdbcTemplate.queryForList(
                "SELECT * FROM sys_menu WHERE del_flag = '0' AND type = " + validatedId);
            log.debug("[MenuAdmin] Copy menus: found {} menus for type_id={}", sourceMenus.size(), validatedId);

            Map<Long, Long> oldNewMenuIdMap = new HashMap<>();
            for (Map<String, Object> sourceMenu : sourceMenus) {
                Long oldMenuId = ((Number) sourceMenu.get("menu_id")).longValue();
                String menuName = sourceMenu.get("menu_name") != null ? escapeSql(sourceMenu.get("menu_name").toString()) : "";
                Long parentId = sourceMenu.get("parent_id") != null ? ((Number) sourceMenu.get("parent_id")).longValue() : 0L;
                Long newParentId = oldNewMenuIdMap.containsKey(parentId) ? oldNewMenuIdMap.get(parentId) : 0L;

                StringBuilder menuColumns = new StringBuilder("menu_name, parent_id, sort, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, type, href, target, is_show, del_flag, create_time");

                Long nextMenuId = jdbcTemplate.queryForObject(
                    "SELECT FLOOR(RANDOM() * 9007199254740992 + 9007199254740992)::bigint", Long.class);

                StringBuilder menuValues = new StringBuilder();
                menuValues.append("'").append(menuName).append("', ");
                menuValues.append(newParentId).append(", ");
                menuValues.append(sourceMenu.get("sort") != null ? sourceMenu.get("sort") : 0).append(", ");
                menuValues.append(sqlLiteral(sourceMenu.get("path"))).append(", ");
                menuValues.append(sqlLiteral(sourceMenu.get("component"))).append(", ");
                menuValues.append(sqlLiteral(sourceMenu.get("query_param"))).append(", ");
                menuValues.append(sqlQuoted(sourceMenu.get("is_frame"), "'1'")).append(", ");
                menuValues.append(sqlQuoted(sourceMenu.get("is_cache"), "'0'")).append(", ");
                menuValues.append(sqlQuoted(sourceMenu.get("menu_type"), "'C'")).append(", ");
                menuValues.append(sqlQuoted(sourceMenu.get("visible"), "'0'")).append(", ");
                menuValues.append(sqlQuoted(sourceMenu.get("status"), "'0'")).append(", ");
                menuValues.append(sqlLiteral(sourceMenu.get("perms"))).append(", ");
                menuValues.append(sqlLiteral(sourceMenu.get("icon"))).append(", ");
                menuValues.append(newTypeId).append(", ");
                menuValues.append(sqlLiteral(sourceMenu.get("href"))).append(", ");
                menuValues.append(sqlLiteral(sourceMenu.get("target"))).append(", ");
                menuValues.append(sourceMenu.get("is_show") != null ? sourceMenu.get("is_show") : 1).append(", ");
                menuValues.append("'0', CURRENT_TIMESTAMP");

                jdbcTemplate.update(
                    "INSERT INTO sys_menu (menu_id, " + menuColumns + ") VALUES (" + nextMenuId + ", " + menuValues + ")");

                oldNewMenuIdMap.put(oldMenuId, nextMenuId);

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

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("sourceTypeId", String.valueOf(sourceTypeId));
            data.put("newTypeId", newTypeId == null ? null : String.valueOf(newTypeId));
            data.put("name", finalName);
            data.put("copiedMenus", oldNewMenuIdMap.size());
            appendOutbox("MenuTypeCopied", "MenuType",
                    newTypeId == null ? String.valueOf(sourceTypeId) : String.valueOf(newTypeId), op,
                    "menu-type:" + newTypeId, data);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("id", newTypeId == null ? null : String.valueOf(newTypeId));
            result.put("typeId", newTypeId);
            result.put("name", finalName);
            result.put("copiedMenus", oldNewMenuIdMap.size());
            return result;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("[MENU_TYPE_COPY_FAILED] Failed to copy menu type: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveMenuNode(Map<String, Object> params) {
        Operator op = requireWriter(PERM_EDIT, PERM_ADD);
        Map<String, Object> p = params == null ? Collections.emptyMap() : params;

        SysMenuEntity menu = new SysMenuEntity();

        Object menuIdObj = p.get("menuId");
        if (menuIdObj == null) {
            menuIdObj = p.get("id");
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

        menu.setMenuName(getString(p, "name", getString(p, "menuName")));
        menu.setHref(getString(p, "href", getString(p, "url")));
        menu.setIcon(getString(p, "icon"));
        menu.setPath(getString(p, "path"));
        menu.setComponent(getString(p, "component"));
        menu.setPerms(getString(p, "perms"));
        menu.setRemark(getString(p, "remark"));
        menu.setOpenWay(getString(p, "openWay"));

        Object parentIdObj = p.get("parentId");
        if (parentIdObj == null && p.get("parent") instanceof Map<?, ?> parentMap) {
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

        Object sortObj = p.get("sort");
        if (sortObj != null) {
            menu.setSort(sortObj instanceof Number
                ? ((Number) sortObj).intValue()
                : Integer.parseInt(sortObj.toString()));
        }

        Object typeIdObj = p.get("typeId");
        if (typeIdObj == null) {
            typeIdObj = p.get("type");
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
        menu.setStatus(getString(p, "status", "0"));
        menu.setIsShow(getInt(p, "isShow", 1));
        menu.setIsFrame(getString(p, "isFrame", "1"));
        menu.setIsCache(getString(p, "isCache", "0"));
        menu.setMenuType(getString(p, "menuType", "C"));
        menu.setVisible(getString(p, "visible", "0"));

        // 管理侧 SysMenuSaveDTO 扩展字段（仅入参存在时写入，兼容菜单管理页旧调用）
        if (p.containsKey("routeName")) {
            menu.setRouteName(getString(p, "routeName"));
        }
        if (p.containsKey("target")) {
            menu.setTarget(getString(p, "target"));
        }
        if (p.containsKey("topMenuId")) {
            menu.setTopMenuId(getLong(p, "topMenuId"));
        }
        if (p.containsKey("appIcon")) {
            menu.setAppIcon(getString(p, "appIcon"));
        }
        if (p.containsKey("isFolding")) {
            menu.setIsFolding(getString(p, "isFolding"));
        }
        if (p.containsKey("foldingType")) {
            menu.setFoldingType(getInt(p, "foldingType", 0));
        }
        if (p.containsKey("menuAddress")) {
            menu.setMenuAddress(getString(p, "menuAddress"));
        }
        if (p.containsKey("menuCategory")) {
            menu.setMenuCategory(getString(p, "menuCategory"));
        }

        boolean isUpdate = menu.getMenuId() != null;
        Long oldTypeId = null;
        if (isUpdate) {
            SysMenuEntity oldMenu = sysMenuMapper.selectById(menu.getMenuId());
            oldTypeId = oldMenu != null ? oldMenu.getTypeId() : null;
            menu.setUpdateTime(LocalDateTime.now());
            sysMenuMapper.updateById(menu);
        } else {
            menu.setCreateTime(LocalDateTime.now());
            sysMenuMapper.insert(menu);
        }

        Long savedMenuId = menu.getMenuId();
        if (savedMenuId != null) {
            SysMenuExtend ext = sysMenuExtendMapper.selectByMenuId(savedMenuId);
            boolean extExists = ext != null;
            if (ext == null) {
                ext = new SysMenuExtend();
                ext.setMenuId(savedMenuId);
                ext.setCreateTime(LocalDateTime.now());
            }

            ext.setSelectedColor(getString(p, "selectedColor", ext.getSelectedColor()));
            ext.setSelectedFontSize(getString(p, "selectedFontSize", ext.getSelectedFontSize()));
            ext.setFontSize(getString(p, "fontSize", ext.getFontSize()));
            ext.setBackgroundColor(getString(p, "color", ext.getBackgroundColor()));
            ext.setMicroscale(getString(p, "microscale", ext.getMicroscale()));
            ext.setMicroscaleUrl(getString(p, "microscaleUrl", ext.getMicroscaleUrl()));
            ext.setBadgeFormat(getString(p, "forma", ext.getBadgeFormat()));
            ext.setBadgePosition(getString(p, "site", ext.getBadgePosition()));
            ext.setMoreCss(getString(p, "moreCss", ext.getMoreCss()));
            ext.setMoreType(getString(p, "more", ext.getMoreType()));
            ext.setMoreUrl(getString(p, "pointUrl", ext.getMoreUrl()));
            ext.setVerifyPassword(getString(p, "pwd", ext.getVerifyPassword()));

            Map<String, Object> extDataMap = parseExtData(ext.getExtData());
            for (String key : new String[]{
                "urlOpen", "openMode", "linkType", "linkHref", "showLink", "showLighting",
                "showLightingGuize", "length", "width", "level", "structure", "structureValue",
                "windowWidth", "windowHeight", "popUpWidth", "popUpHeight", "subNameOne",
                "subNameTwo", "subNameThree", "urlType", "urlCorresponding", "backgroundColour",
                "selectedIcon", "menuTypeId", "popupEnable", "popupText", "popupUrl", "popupStrategy",
                "popupWeekday", "popupMonthDay", "popupLimit", "popupAutoClose", "pushType",
                "appPos", "sysMenuTypeUsers"
            }) {
                putIfPresent(extDataMap, key, p.get(key));
            }
            ext.setExtData(writeExtData(extDataMap));

            Integer vt = getInt(p, "reqType", null);
            if (vt != null) {
                ext.setVerifyType(vt);
            }

            Long contextMenuId = getLong(p, "contextMenuId");
            if (contextMenuId != null) {
                ext.setContextMenuId(contextMenuId);
            }

            ext.setUpdateTime(LocalDateTime.now());
            if (extExists) {
                sysMenuExtendMapper.updateById(ext);
            } else {
                sysMenuExtendMapper.insert(ext);
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("menuId", savedMenuId == null ? null : String.valueOf(savedMenuId));
        data.put("menuName", menu.getMenuName());
        data.put("parentId", menu.getParentId() == null ? null : String.valueOf(menu.getParentId()));
        data.put("typeId", menu.getTypeId() == null ? null : String.valueOf(menu.getTypeId()));
        data.put("created", !isUpdate);
        appendOutbox("MenuNodeSaved", "MenuNode",
                savedMenuId == null ? "-" : String.valueOf(savedMenuId), op,
                savedMenuId == null ? "menu:unknown" : "menu:" + savedMenuId, data);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("id", savedMenuId == null ? null : String.valueOf(savedMenuId));
        result.put("menuId", savedMenuId);
        result.put("created", !isUpdate);
        result.put("typeId", menu.getTypeId());
        result.put("oldTypeId", oldTypeId);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteMenuNode(Long menuId, boolean checkReferences) {
        Operator op = requireWriter(PERM_REMOVE);
        if (menuId == null) {
            throw new ServiceException("[MENU_NODE_ID_REQUIRED] Menu ID cannot be empty");
        }
        SysMenuEntity existing = sysMenuMapper.selectById(menuId);
        if (checkReferences) {
            if (existing == null) {
                throw new ServiceException("[MENU_NODE_NOT_FOUND] 菜单不存在");
            }
            if (sysMenuMapper.hasChildByMenuId(menuId) > 0) {
                throw new ServiceException("[MENU_NODE_HAS_CHILDREN] 存在子菜单，不能删除");
            }
            if (sysMenuMapper.checkMenuExistRole(menuId) > 0) {
                throw new ServiceException("[MENU_NODE_IN_USE] 菜单已被角色使用，不能删除");
            }
        }
        Long typeIdForEvict = existing != null ? existing.getTypeId() : null;
        int rows = jdbcTemplate.update("UPDATE sys_menu SET del_flag = '1' WHERE menu_id = ?", menuId);
        if (rows > 0) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("menuId", String.valueOf(menuId));
            data.put("menuName", existing != null ? existing.getMenuName() : null);
            data.put("typeId", typeIdForEvict == null ? null : String.valueOf(typeIdForEvict));
            data.put("parentId", existing == null || existing.getParentId() == null
                    ? null : String.valueOf(existing.getParentId()));
            data.put("delFlag", "1");
            appendOutbox("MenuNodeDeleted", "MenuNode", String.valueOf(menuId), op,
                    "menu:" + menuId, data);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("deleted", rows > 0);
        result.put("menuId", menuId);
        result.put("typeId", typeIdForEvict);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> sortMenuNode(Long menuId, Integer sortOrder) {
        Operator op = requireWriter(PERM_EDIT);
        if (menuId == null) {
            throw new ServiceException("[MENU_NODE_ID_REQUIRED] Menu node ID cannot be empty");
        }
        SysMenuEntity existing = sysMenuMapper.selectById(menuId);
        SysMenuEntity menu = new SysMenuEntity();
        menu.setMenuId(menuId);
        menu.setSort(sortOrder);
        sysMenuMapper.updateById(menu);

        Long typeId = existing != null ? existing.getTypeId() : null;
        if (existing != null) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("menuId", String.valueOf(menuId));
            data.put("sort", sortOrder);
            data.put("previousSort", existing.getSort());
            data.put("typeId", typeId == null ? null : String.valueOf(typeId));
            appendOutbox("MenuNodeSortChanged", "MenuNode", String.valueOf(menuId), op,
                    "menu:" + menuId, data);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("menuId", menuId);
        result.put("sort", sortOrder);
        result.put("typeId", typeId);
        return result;
    }

    // ==================== 内部工具 ====================

    private Operator requireReader() {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[MENU_UNAUTHENTICATED] 未登录用户不能访问菜单管理能力");
        }
        return new Operator(user.getUserId(), TenantHelper.getTenantIdOrDefault());
    }

    private Operator requireWriter(String... permissions) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[MENU_UNAUTHENTICATED] 未登录用户不能执行菜单管理写操作");
        }
        boolean allowed = LoginHelper.isSuperAdmin(user.getUserId());
        if (!allowed && user.getMenuPermission() != null) {
            for (String permission : permissions) {
                if (user.getMenuPermission().contains(permission)) {
                    allowed = true;
                    break;
                }
            }
        }
        if (!allowed) {
            throw new ServiceException("[MENU_FORBIDDEN] 缺少权限: " + String.join("|", permissions));
        }
        return new Operator(user.getUserId(), TenantHelper.getTenantIdOrDefault());
    }

    private void appendOutbox(String eventType, String aggregateType, String aggregateId, Operator op,
                              String partitionKey, Map<String, Object> data) {
        AiEventOutbox outbox = outboxProvider == null ? null : outboxProvider.getIfAvailable();
        if (outbox == null) {
            // 20261228 修复：与 CAROUSEL/APP_ADMIN/SETTINGS 同口径 fail-closed，Outbox 缺失时拒绝写操作，避免事件静默丢失
            throw new ServiceException("[MENU_ADMIN_OUTBOX_UNAVAILABLE] Outbox 未装配，写操作拒绝提交");
        }
        String eventId = UUID.randomUUID().toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", eventId);
        payload.put("event", eventType);
        payload.put("occurredAt", Instant.now().toString());
        payload.put("tenantId", op.tenantId());
        payload.put("aggregateId", aggregateId);
        payload.put("operatorId", op.userId());
        payload.put("operatorTenantId", op.tenantId());
        payload.put("correlationId", UUID.randomUUID().toString());
        if (data != null) {
            payload.putAll(data);
        }
        String json;
        try {
            json = OUTBOX_MAPPER.writeValueAsString(payload);
        } catch (Exception e) {
            throw new ServiceException("[MENU_OUTBOX_SERIALIZE_FAILED] 菜单事件序列化失败: " + eventType);
        }
        outbox.append(new AiEventOutbox.OutboxMessage(eventId, eventType, aggregateType, aggregateId,
                op.tenantId(), partitionKey, json));
    }

    // 保存菜单类型配置数组，优先取configs，兼容单字段回退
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
            config.setCreateTime(LocalDateTime.now());
            config.setDelFlag("0");
        }
        config.setDisplayType(getString(first, "displayType", "hover"));
        config.setEffectPage(getString(first, "effectPage", ""));
        config.setFloatPosition(getString(first, "floatPosition", "left-center"));
        config.setIsMovable(getString(first, "isMovable", "yes"));
        config.setIsCollapsed(getString(first, "isCollapsed", "no"));
        config.setUpdateTime(LocalDateTime.now());
        if (config.getId() == null) {
            menuTypeConfigMapper.insert(config);
        } else {
            menuTypeConfigMapper.updateById(config);
        }
    }

    // 统一输出旧jees-系统字段别名，确保查询/详情回显字段一一对应
    private Map<String, Object> toCompatMenuMap(SysMenuEntity menu, SysMenuExtend ext) {
        Map<String, Object> result = new LinkedHashMap<>();
        Long id = menu.getMenuId();
        String idText = id == null ? null : String.valueOf(id);
        String parentIdText = menu.getParentId() == null ? null : String.valueOf(menu.getParentId());
        String typeIdText = menu.getTypeId() == null ? null : String.valueOf(menu.getTypeId());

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
            result.put("reqType", ext.getVerifyType() == null ? null : String.valueOf(ext.getVerifyType()));
            result.put("contextMenuId", ext.getContextMenuId());

            Map<String, Object> extDataMap = parseExtData(ext.getExtData());
            for (String key : new String[]{
                "pushType", "urlOpen", "openMode", "linkType", "linkHref", "showLink",
                "showLighting", "showLightingGuize", "length", "width", "level", "structure",
                "structureValue", "windowWidth", "windowHeight", "popUpWidth", "popUpHeight",
                "subNameOne", "subNameTwo", "subNameThree", "urlType", "urlCorresponding",
                "backgroundColour", "selectedIcon", "menuTypeId", "popupEnable", "popupText",
                "popupUrl", "popupStrategy", "popupWeekday", "popupMonthDay", "popupLimit",
                "popupAutoClose", "appPos", "sysMenuTypeUsers"
            }) {
                mergeIfAbsent(result, extDataMap, key);
            }
        }
        return result;
    }

    private Map<String, Object> parseExtData(String extDataJson) {
        if (extDataJson == null || extDataJson.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.readValue(extDataJson, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception e) {
            log.warn("[MenuAdmin] Failed to parse extData json: {}", extDataJson, e);
            return new LinkedHashMap<>();
        }
    }

    private String writeExtData(Map<String, Object> extData) {
        try {
            return objectMapper.writeValueAsString(extData);
        } catch (Exception e) {
            log.warn("[MenuAdmin] Failed to write extData json", e);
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

    private String escapeSql(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("'", "''");
    }

    private String sqlQuoted(Object value, String fallbackLiteral) {
        if (value == null) {
            return fallbackLiteral;
        }
        return "'" + String.valueOf(value) + "'";
    }

    private String sqlLiteral(Object value) {
        if (value == null) {
            return "NULL";
        }
        return "'" + escapeSql(String.valueOf(value)) + "'";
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

    private Long toMenuIdLong(Object value) {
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

    private record Operator(Long userId, String tenantId) {
    }
}
