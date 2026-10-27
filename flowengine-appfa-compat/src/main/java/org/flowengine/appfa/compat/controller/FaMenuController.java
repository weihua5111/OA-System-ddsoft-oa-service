package org.flowengine.appfa.compat.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa菜单兼容端点（自 srjeeping MenuApiController / MenuController 迁移）。
 * 现有 MenuCompatController（/fe/sys/menu/**）已覆盖 PC 端，但 appfa 用的是旧路径
 * /menu/getMenuByMenuType 与 /admin/sys/menu/getMenuType 且响应口径不同（data 直接是数组），
 * 这里按旧口径在 /fa 前缀下独立实现，数据源同为 sys_menu / sys_menu_type。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa")
public class FaMenuController {

    private final JdbcTemplate jdbcTemplate;

    /**
     * 按菜单类型取菜单树：GET /fa/menu/getMenuByMenuType?type=&parentId=&isShow=
     * 旧口径 Result{data:[Menu树]}；structureValue（图标路径）来自 icon 列。
     */
    @GetMapping("/menu/getMenuByMenuType")
    public FaResult getMenuByMenuType(@RequestParam(required = false) String type,
                                      @RequestParam(required = false, defaultValue = "0") String parentId,
                                      @RequestParam(required = false) String isShow) {
        StringBuilder sql = new StringBuilder(
            "select menu_id, menu_name, parent_id, sort, href, target, icon, is_show, "
            + " CAST(type AS TEXT) as type, open_way, menu_address "
            + "from sys_menu where del_flag = '0'");
        List<Object> args = new ArrayList<>();
        if (type != null && !type.isBlank()) {
            sql.append(" and (CAST(type AS TEXT) = ?");
            args.add(type.trim());
            // 大数 ID 经 JS 精度丢失后的前缀匹配兜底（与 MenuCompatController 同规则）
            String t = type.trim();
            if (t.matches("\\d{16,}")) {
                sql.append(" or CAST(type AS TEXT) LIKE ?");
                args.add(t.substring(0, 14) + "%");
            }
            sql.append(")");
        }
        // 旧行为：不传 isShow 只取显示项；isShow=1 取全部
        if (isShow == null || isShow.isBlank() || "0".equals(isShow)) {
            sql.append(" and (is_show = 1 or visible = '0')");
        }
        sql.append(" order by sort asc, menu_id asc");

        List<Map<String, Object>> rows = jdbcTemplate.query(sql.toString(), (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(rs.getLong("menu_id")));
            m.put("parentId", String.valueOf(rs.getLong("parent_id")));
            m.put("name", rs.getString("menu_name"));
            m.put("sort", rs.getObject("sort"));
            m.put("href", rs.getString("href"));
            m.put("target", rs.getString("target"));
            m.put("icon", rs.getString("icon"));
            // appfa 右键菜单消费 structureValue（图标路径）与 structure（0=不显图标）
            m.put("structureValue", rs.getString("icon"));
            m.put("structure", rs.getString("icon") == null ? 0 : 1);
            m.put("isShow", rs.getObject("is_show"));
            m.put("type", rs.getString("type"));
            m.put("openWay", rs.getString("open_way"));
            m.put("menuAddress", rs.getString("menu_address"));
            m.put("children", new ArrayList<>());
            return m;
        }, args.toArray());

        // parentId 参数旧实现并未真正裁层（返回全树由前端扁平化），保持一致返回整树
        Map<String, Map<String, Object>> byId = new LinkedHashMap<>();
        rows.forEach(r -> byId.put(String.valueOf(r.get("id")), r));
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> node : rows) {
            Map<String, Object> parent = byId.get(String.valueOf(node.get("parentId")));
            if (parent != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> kids = (List<Map<String, Object>>) parent.get("children");
                kids.add(node);
            } else {
                roots.add(node);
            }
        }
        return FaResult.ok(roots);
    }

    /**
     * 菜单类型列表：POST /fa/admin/sys/menu/getMenuType（body 可空）
     * 旧口径 Result{data:[MenuType]}；appfa 用 item.id 匹配配置里存的类型ID。
     */
    @PostMapping("/admin/sys/menu/getMenuType")
    public FaResult getMenuType(@RequestBody(required = false) Map<String, Object> body) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select type_id, name, sub_name_one, CAST(type AS TEXT) as type, layout, structure, "
            + "level, effect, color, font_size, img_list, order_num, is_default "
            + "from sys_menu_type where del_flag = '0' order by order_num asc", (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                String idStr = String.valueOf(rs.getLong("type_id"));
                m.put("id", idStr);
                m.put("typeId", idStr);
                m.put("name", rs.getString("name"));
                m.put("subNameOne", rs.getString("sub_name_one"));
                m.put("type", rs.getString("type"));
                m.put("layout", rs.getString("layout"));
                m.put("structure", rs.getString("structure"));
                m.put("level", rs.getObject("level"));
                m.put("effect", rs.getString("effect"));
                m.put("color", rs.getString("color"));
                m.put("fontSize", rs.getString("font_size"));
                m.put("imgList", rs.getString("img_list"));
                m.put("orderNum", rs.getObject("order_num"));
                m.put("isDefault", rs.getString("is_default"));
                return m;
            });
        return FaResult.ok(rows);
    }
}
