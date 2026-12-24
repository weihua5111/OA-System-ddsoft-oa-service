package org.flowengine.workai.infrastructure.capability.handlers;

import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** 表单/超级表单与组织通讯录只读能力。 */
@Configuration
public class OaFormOrgCapabilities {

    @Bean
    WaCapabilityHandler orgFormTemplateList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"keyword\":{\"type\":\"string\",\"description\":\"表单名称关键词，可空\"},"
                + "\"limit\":{\"type\":\"integer\",\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("org.form.template.list", "组织表单设计模板列表",
                "查询当前租户可用的表单设计模板（form_design：表单ID、名称、分类、状态、更新时间）",
                "表单", "READ", schema, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    int limit = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT form_id, form_name, form_group_name, type, status, update_time "
                                    + "FROM form_design WHERE tenant_id = :t AND COALESCE(del_flag, 0) = 0 "
                                    + "AND (:kw = '' OR form_name ILIKE :like) "
                                    + "ORDER BY update_time DESC NULLS LAST, form_id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%").addValue("lim", limit), (rs, i) -> {
                                var item = OaCapabilitySupport.mapOf("formId", rs.getLong("form_id"),
                                        "formName", rs.getString("form_name"),
                                        "groupName", rs.getString("form_group_name"),
                                        "type", rs.getString("type"),
                                        "status", rs.getInt("status"),
                                        "updateTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("update_time")));
                                return item;
                            });
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler formInstanceList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"limit\":{\"type\":\"integer\","
                + "\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},\"additionalProperties\":false}";
        return new SimpleCapability("form.instance.list", "超级表单数据列表",
                "查询当前员工创建、负责或协作的超级表单实例数据（配置名称、标题、状态、创建时间）",
                "表单", "READ", schema, (ctx, args) -> {
                    int limit = OaCapabilitySupport.limit(args, 10);
                    String uid = OaCapabilitySupport.userId(ctx);
                    var rows = jdbc.query("SELECT i.id, c.config_name, i.title, i.status, i.create_time "
                                    + "FROM super_form_instance i JOIN super_form_config c ON c.id = i.config_id "
                                    + "AND COALESCE(c.del_flag, '0') = '0' WHERE i.tenant_id = :t "
                                    + "AND COALESCE(i.del_flag, '0') = '0' AND (i.create_by = :uidText OR i.owner_id = :uidText "
                                    + "OR (',' || COALESCE(i.collaborator_ids, '') || ',') LIKE :likeUid) "
                                    + "ORDER BY i.create_time DESC NULLS LAST, i.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("likeUid", "%," + uid + ",%")
                                    .addValue("lim", limit), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "instanceId", String.valueOf(rs.getLong("id")),
                                            "configName", rs.getString("config_name"),
                                            "title", rs.getString("title"),
                                            "status", rs.getString("status"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler orgDeptList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"keyword\":{\"type\":\"string\",\"description\":\"部门名称关键词，可空\"},"
                + "\"limit\":{\"type\":\"integer\",\"description\":\"最多返回条数，默认20，最大30\",\"minimum\":1,\"maximum\":30}},"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("org.dept.list", "查询部门",
                "查询当前租户的组织部门列表（部门ID、上级部门、名称、编码、负责人）",
                "组织", "READ", schema, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    int limit = OaCapabilitySupport.limit(args, 20);
                    var rows = jdbc.query("SELECT dept_id, parent_id, dept_name, dept_code, leader, order_num "
                                    + "FROM sys_dept WHERE del_flag = '0' AND tenant_id = :t "
                                    + "AND (:kw = '' OR dept_name ILIKE :like) "
                                    + "ORDER BY order_num ASC, dept_id ASC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%").addValue("lim", limit), (rs, i) -> {
                                Object leader = rs.getObject("leader");
                                return OaCapabilitySupport.mapOf("deptId", String.valueOf(rs.getLong("dept_id")),
                                        "parentId", String.valueOf(rs.getLong("parent_id")),
                                        "deptName", rs.getString("dept_name"),
                                        "deptCode", rs.getString("dept_code"),
                                        "leader", leader == null ? null : String.valueOf(leader),
                                        "orderNum", rs.getInt("order_num"));
                            });
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler orgPostList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"keyword\":{\"type\":\"string\",\"description\":\"岗位名称关键词，可空\"},"
                + "\"limit\":{\"type\":\"integer\",\"description\":\"最多返回条数，默认20，最大30\",\"minimum\":1,\"maximum\":30}},"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("org.post.list", "查询岗位",
                "查询当前租户的岗位列表（岗位ID、部门、编码、名称、状态）",
                "组织", "READ", schema, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    int limit = OaCapabilitySupport.limit(args, 20);
                    var rows = jdbc.query("SELECT post_id, dept_id, post_code, post_name, post_category, status "
                                    + "FROM sys_post WHERE tenant_id = :t AND (:kw = '' OR post_name ILIKE :like) "
                                    + "ORDER BY post_sort ASC, post_id ASC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%").addValue("lim", limit), (rs, i) -> {
                                Object deptId = rs.getObject("dept_id");
                                return OaCapabilitySupport.mapOf("postId", String.valueOf(rs.getLong("post_id")),
                                        "deptId", deptId == null ? null : String.valueOf(deptId),
                                        "postCode", rs.getString("post_code"),
                                        "postName", rs.getString("post_name"),
                                        "postCategory", rs.getString("post_category"),
                                        "status", rs.getString("status"));
                            });
                    return OaCapabilitySupport.result("items", rows);
                });
    }
}