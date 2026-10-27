package org.flowengine.appfa.compat.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaResult;
import org.flowengine.appfa.compat.common.FaSql;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa应用市场（自 srjeeping FormApplicationController /
 * FormApplicationGroupController 1:1 迁移）。
 * 表为新建的 form_application / form_application_group（旧 MySQL 驼峰列 → PG snake，输出经 FaSql 转回驼峰）。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa/admin/bus/application")
public class FaAppController {

    private final JdbcTemplate jdbcTemplate;

    /** 应用列表（带角标位）：GET /fa/admin/bus/application/findSubscriptAppList */
    @GetMapping("/findSubscriptAppList")
    public FaResult findSubscriptAppList(@RequestParam(required = false) String id,
                                         @RequestParam(required = false) String appName,
                                         @RequestParam(required = false) String appGroup,
                                         @RequestParam(required = false) String source) {
        StringBuilder sql = new StringBuilder(
            "select * from form_application where del_flag = '0' and app_show_status = '1'");
        List<Object> args = new ArrayList<>();
        if (id != null && !id.isBlank()) {
            sql.append(" and id = ?");
            args.add(id);
        }
        if (appName != null && !appName.isBlank()) {
            sql.append(" and app_name ilike ?");
            args.add("%" + appName + "%");
        }
        if (appGroup != null && !appGroup.isBlank()) {
            // 旧库 appGroup 是逗号分隔多分组ID，匹配方式同为子串
            sql.append(" and app_group like ?");
            args.add("%" + appGroup + "%");
        }
        if (source != null && !source.isBlank()) {
            sql.append(" and source = ?");
            args.add(source);
        }
        sql.append(" order by app_group asc, sort_no asc");
        List<Map<String, Object>> rows = jdbcTemplate.query(sql.toString(),
            (rs, i) -> FaSql.rowToCamelMap(rs), args.toArray());
        // 角标：旧实现恒 0（另有 /getBatchBadgeCount 未接），appfa 只读 num 展示，补默认值
        rows.forEach(r -> r.put("num", 0));
        return FaResult.ok(rows);
    }

    /** 应用分类树：GET /fa/admin/bus/application/group/treeData（appfa 传 typeStatus=1） */
    @GetMapping("/group/treeData")
    public FaResult groupTreeData(@RequestParam(required = false) String groupName,
                                  @RequestParam(required = false) String source,
                                  @RequestParam(required = false) String typeStatus) {
        StringBuilder sql = new StringBuilder(
            "select * from form_application_group where del_flag = '0'");
        List<Object> args = new ArrayList<>();
        if (groupName != null && !groupName.isBlank()) {
            sql.append(" and group_name ilike ?");
            args.add("%" + groupName + "%");
        }
        if (source != null && !source.isBlank()) {
            sql.append(" and source = ?");
            args.add(source);
        }
        // 旧 appShow=1 过滤对应 appfa 的 typeStatus（移动端只取 APP 可见分类）
        if ("1".equals(typeStatus)) {
            sql.append(" and app_show = '1'");
        }
        sql.append(" order by sort asc");
        List<Map<String, Object>> all = jdbcTemplate.query(sql.toString(),
            (rs, i) -> FaSql.rowToCamelMap(rs), args.toArray());

        // ProductGrid 消费 key/title/children；id 转字符串防精度，键名对齐旧 ztree 节点
        Map<String, Map<String, Object>> nodeMap = new LinkedHashMap<>();
        for (Map<String, Object> row : all) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", row.get("id"));
            node.put("key", row.get("id"));
            node.put("title", row.get("groupName"));
            node.put("name", row.get("groupName"));
            node.put("parentId", row.get("parentId"));
            node.put("icon", row.get("icon"));
            node.put("sort", row.get("sort"));
            node.put("num", 0);
            node.put("children", new ArrayList<>());
            nodeMap.put(String.valueOf(row.get("id")), node);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> node : nodeMap.values()) {
            String pid = node.get("parentId") == null ? "0" : String.valueOf(node.get("parentId"));
            Map<String, Object> parent = nodeMap.get(pid);
            if (parent != null && !pid.equals(String.valueOf(node.get("id")))) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> kids = (List<Map<String, Object>>) parent.get("children");
                kids.add(node);
            } else {
                roots.add(node);
            }
        }
        return FaResult.ok(roots);
    }
}
