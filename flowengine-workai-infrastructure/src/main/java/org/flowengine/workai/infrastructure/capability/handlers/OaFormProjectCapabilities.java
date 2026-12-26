package org.flowengine.workai.infrastructure.capability.handlers;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * 表单设计与项目管理 AI 能力。20261228-chenweihua：
 * 读写均按租户隔离；表单按创建人、项目按负责人/发起人/成员/公开可见性强制业务边界，写操作走审批。
 */
@Configuration
public class OaFormProjectCapabilities {

    private static final String LIST = "{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\","
            + "\"description\":\"关键词，可空\"},\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,"
            + "\"description\":\"最多返回条数，默认10\"}},\"additionalProperties\":false}";
    private static final String ID = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\","
            + "\"description\":\"记录数字ID\"}},\"required\":[\"id\"],\"additionalProperties\":false}";
    /** 与 spec/schema/action/project.issue.list.input.json 契约一致：projectId 必填（按项目查询问题）。 */
    private static final String PROJECT_ISSUE_LIST = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\","
            + "\"description\":\"项目ID\"},\"keyword\":{\"type\":\"string\",\"description\":\"关键词，可空\"},"
            + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,\"description\":\"最多返回条数，默认10\"}},"
            + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
    private static final String PROJECT_SCOPE = " AND (p.manager_id = :uid OR p.sponsor_id = :uid "
            + "OR p.create_by::text = :uidText OR COALESCE(p.visibility, '') IN ('public', 'PUBLIC') "
            + "OR EXISTS (SELECT 1 FROM pm_member m WHERE m.project_id = p.id AND m.user_id = :uid "
            + "AND COALESCE(m.del_flag, '0') = '0'))";

    // ==================== 表单设计 ====================

    @Bean
    WaCapabilityHandler formDesignList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("form.design.list", "表单设计列表",
                "查询当前租户内的表单设计（编号、名称、状态、版本、发布时间）", "表单", "READ", LIST, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT form_id, form_name, form_group_name, form_version, status, "
                                    + "publish_time, create_by, create_time FROM form_design WHERE tenant_id = :t "
                                    + "AND COALESCE(del_flag, 0) = 0 AND (:admin = true OR create_by = :uidText) "
                                    + "AND (:kw = '' OR form_name ILIKE :like) "
                                    + "ORDER BY update_time DESC NULLS LAST, form_id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "formId", String.valueOf(rs.getLong("form_id")),
                                            "formName", rs.getString("form_name"),
                                            "groupName", rs.getString("form_group_name"),
                                            "version", rs.getObject("form_version"),
                                            "status", rs.getObject("status"),
                                            "publishTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("publish_time")),
                                            "createBy", rs.getString("create_by"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler formDesignDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("form.design.detail", "表单设计详情",
                "查看表单设计元数据及当前版本表单 JSON 内容", "表单", "READ", ID, (ctx, args) -> {
                    Long id = requireId(args);
                    List<Map<String, Object>> rows = jdbc.query("SELECT form_id, form_name, form_group_name, "
                                    + "form_version, status, description, remark, create_by, create_time, publish_time "
                                    + "FROM form_design WHERE form_id = :id AND tenant_id = :t "
                                    + "AND COALESCE(del_flag, 0) = 0 AND (:admin = true OR create_by = :uidText) ",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("formId", String.valueOf(rs.getLong("form_id")),
                                            "formName", rs.getString("form_name"),
                                            "groupName", rs.getString("form_group_name"),
                                            "version", rs.getObject("form_version"),
                                            "status", rs.getObject("status"),
                                            "description", rs.getString("description"),
                                            "remark", rs.getString("remark"),
                                            "createBy", rs.getString("create_by"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time")),
                                            "publishTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("publish_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("表单设计不存在或无权访问：" + id);
                    }
                    List<String> contents = jdbc.query("SELECT form_content FROM form_design_content WHERE form_id = :id "
                                    + "AND tenant_id = :t AND COALESCE(del_flag, 0) = 0 "
                                    + "ORDER BY form_version DESC NULLS LAST, content_id DESC LIMIT 1",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) -> rs.getString(1));
                    Map<String, Object> out = new LinkedHashMap<>(rows.get(0));
                    out.put("content", contents.isEmpty() ? null : OaCapabilitySupport.cut(contents.get(0), 12000));
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler formDesignCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"formName\":{\"type\":\"string\",\"description\":\"表单名称\"},"
                + "\"groupName\":{\"type\":\"string\",\"description\":\"分组名称，可空\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"说明，可空\"},"
                + "\"content\":{\"type\":\"string\",\"description\":\"表单设计 JSON 内容，默认 {}\"}},"
                + "\"required\":[\"formName\"],\"additionalProperties\":false}";
        return new SimpleCapability("form.design.create", "新建表单设计",
                "以当前用户身份创建表单设计和首版内容（写操作，需审批）", "表单", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String name = OaCapabilitySupport.str(args, "formName", true, 200);
                    String group = OaCapabilitySupport.str(args, "groupName", false, 100);
                    String desc = OaCapabilitySupport.str(args, "description", false, 2000);
                    String content = OaCapabilitySupport.str(args, "content", false, 200000);
                    return gateway.createFormDesign(ctx.tenantId(), ctx.userId(), name, group, desc, content);
                });
    }

    @Bean
    WaCapabilityHandler formDesignUpdate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"表单ID\"},"
                + "\"formName\":{\"type\":\"string\",\"description\":\"新名称，可空\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"新说明，可空\"},"
                + "\"content\":{\"type\":\"string\",\"description\":\"新版本表单 JSON，可空则仅改元数据\"}},"
                + "\"required\":[\"id\"],\"additionalProperties\":false}";
        return new SimpleCapability("form.design.update", "编辑表单设计",
                "由创建人修改表单元数据或追加新版本内容（写操作，需审批）", "表单", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    String name = OaCapabilitySupport.str(args, "formName", false, 200);
                    String desc = OaCapabilitySupport.str(args, "description", false, 2000);
                    String content = OaCapabilitySupport.str(args, "content", false, 200000);
                    return gateway.updateFormDesign(ctx.tenantId(), ctx.userId(), id, name, desc, content);
                });
    }

    @Bean
    WaCapabilityHandler formDesignPublish(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("form.design.publish", "发布表单设计",
                "由创建人发布表单设计（写操作，需审批）", "表单", "WRITE", ID, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    return gateway.publishFormDesign(ctx.tenantId(), ctx.userId(), id);
                });
    }

    @Bean
    WaCapabilityHandler formDesignDelete(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("form.design.delete", "删除表单设计",
                "由创建人删除表单设计（写操作，需审批）", "表单", "WRITE", ID, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    return gateway.deleteFormDesign(ctx.tenantId(), ctx.userId(), id);
                });
    }

    @Bean
    WaCapabilityHandler formVersionList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("form.design.version.list", "表单设计版本",
                "查询表单设计的各版本内容摘要", "表单", "READ", ID, (ctx, args) -> {
                    Long id = requireId(args);
                    var rows = jdbc.query("SELECT content_id, form_version, update_by, update_time FROM form_design_content c "
                                    + "WHERE c.form_id = :id AND c.tenant_id = :t AND COALESCE(c.del_flag, 0) = 0 "
                                    + "AND (:admin = true OR EXISTS (SELECT 1 FROM form_design fd WHERE fd.form_id = c.form_id "
                                    + "AND fd.tenant_id = :t AND fd.create_by = :uidText)) "
                                    + "ORDER BY c.form_version DESC NULLS LAST LIMIT 50",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("contentId", String.valueOf(rs.getLong("content_id")),
                                            "version", rs.getObject("form_version"),
                                            "updateBy", rs.getString("update_by"),
                                            "updateTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("update_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler formFieldVersionList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("form.field.version.list", "表单字段版本",
                "查询表单字段属性版本记录", "表单", "READ", ID, (ctx, args) -> {
                    String formId = OaCapabilitySupport.str(args, "id", true, 20);
                    var rows = jdbc.query("SELECT id, form_id, field_prop, version_no, version_name, content_length, "
                                    + "create_by_name, create_time FROM form_field_version fv WHERE fv.form_id = :fid "
                                    + "AND fv.tenant_id = :t AND COALESCE(fv.del_flag, 0) = 0 "
                                    + "AND (:admin = true OR EXISTS (SELECT 1 FROM form_design fd WHERE fd.form_id::text = fv.form_id "
                                    + "AND fd.tenant_id = :t AND fd.create_by = :uidText)) "
                                    + "ORDER BY fv.version_no DESC LIMIT 50",
                            OaCapabilitySupport.params(ctx).addValue("fid", formId), (rs, i) ->
                                    OaCapabilitySupport.mapOf("fieldVersionId", String.valueOf(rs.getLong("id")),
                                            "formId", rs.getString("form_id"), "fieldProp", rs.getString("field_prop"),
                                            "versionNo", rs.getObject("version_no"),
                                            "versionName", rs.getString("version_name"),
                                            "contentLength", rs.getObject("content_length"),
                                            "createByName", rs.getString("create_by_name"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler formFieldVersionCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"formId\":{\"type\":\"string\",\"description\":\"表单ID\"},"
                + "\"fieldProp\":{\"type\":\"string\",\"description\":\"字段属性标识\"},"
                + "\"versionName\":{\"type\":\"string\",\"description\":\"版本名称，可空\"},"
                + "\"fieldContent\":{\"type\":\"string\",\"description\":\"字段配置 JSON\"}},"
                + "\"required\":[\"formId\",\"fieldProp\",\"fieldContent\"],\"additionalProperties\":false}";
        return new SimpleCapability("form.field.version.create", "新增表单字段版本",
                "为表单字段属性追加新版本（写操作，需审批）", "表单", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String uidText = OaCapabilitySupport.userId(ctx);
                    String formId = OaCapabilitySupport.str(args, "formId", true, 20);
                    String prop = OaCapabilitySupport.str(args, "fieldProp", true, 100);
                    String name = OaCapabilitySupport.str(args, "versionName", false, 100);
                    String content = OaCapabilitySupport.str(args, "fieldContent", true, 200000);
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM form_design WHERE form_id = :fid "
                                    + "AND tenant_id = :t AND COALESCE(del_flag, 0) = 0 "
                                    + "AND (:admin = true OR create_by = :uidText)",
                            OaCapabilitySupport.params(ctx).addValue("fid", parseLong(formId)), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("表单不存在：" + formId);
                    }
                    return gateway.createFormFieldVersion(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), ctx.admin(), formId, prop, name, content);
                });
    }

    @Bean
    WaCapabilityHandler projectFormTemplateList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("project.form.template.list", "项目表单模板列表",
                "查询租户内项目表单模板目录（fe_form_template）", "表单", "READ", LIST, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT id, name, description, publish_status, status, use_count, create_time "
                                    + "FROM fe_form_template WHERE tenant_id = :t AND COALESCE(del_flag, 0) = 0 "
                                    + "AND (:kw = '' OR name ILIKE :like) ORDER BY id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "templateId", String.valueOf(rs.getLong("id")),
                                            "name", rs.getString("name"), "description", rs.getString("description"),
                                            "publishStatus", rs.getString("publish_status"),
                                            "status", rs.getString("status"), "useCount", rs.getObject("use_count"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler formTableDocList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("form.table.list", "表单数据表文档",
                "查询租户内表单数据表文档", "表单", "READ", LIST, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT id, doc_name, doc_type, create_by, create_time FROM fe_form_table_doc "
                                    + "WHERE tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "AND (:admin = true OR create_by = :uidText) "
                                    + "AND (:kw = '' OR doc_name ILIKE :like) ORDER BY id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "docId", String.valueOf(rs.getLong("id")),
                                            "docName", rs.getString("doc_name"), "docType", rs.getString("doc_type"),
                                            "createBy", rs.getString("create_by"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler formTableDocCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"docName\":{\"type\":\"string\",\"description\":\"文档名称\"},"
                + "\"docType\":{\"type\":\"string\",\"description\":\"文档类型，默认 form\"},"
                + "\"content\":{\"type\":\"string\",\"description\":\"文档内容\"}},"
                + "\"required\":[\"docName\"],\"additionalProperties\":false}";
        return new SimpleCapability("form.table.create", "新建表单数据表文档",
                "创建表单数据表文档及内容（写操作，需审批）", "表单", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String name = OaCapabilitySupport.str(args, "docName", true, 200);
                    String type = OaCapabilitySupport.str(args, "docType", false, 50);
                    String content = OaCapabilitySupport.str(args, "content", false, 200000);
                    return gateway.createFormTableDoc(ctx.tenantId(), ctx.userId(), name, type, content);
                });
    }

    // ==================== 项目管理 ====================

    @Bean
    WaCapabilityHandler projectDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("project.detail", "项目详情",
                "查看当前用户可见项目详情（负责人/发起人/成员/创建人或公开项目）", "项目", "READ", ID,
                (ctx, args) -> {
                    Long id = requireId(args);
                    List<Map<String, Object>> rows = jdbc.query("SELECT p.id, p.project_code, p.project_key, p.name, "
                                    + "p.status, p.priority, p.visibility, p.health, p.description, p.objectives, "
                                    + "p.scope, p.planned_start, p.planned_end, p.progress, p.budget_total, "
                                    // version 必须输出：project.update 走领域乐观锁，强制要传当前版本号，
                                    // 详情不返回它，模型就拿不到 version，这条更新链路是断的。
                                    + "p.version, "
                                    + "p.manager_name, p.sponsor_name, p.create_time FROM pm_project p "
                                    + "WHERE p.id = :id AND p.tenant_id = :t AND COALESCE(p.del_flag, '0') = '0'"
                                    + PROJECT_SCOPE,
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("projectId", String.valueOf(rs.getLong("id")),
                                            "code", rs.getString("project_code"), "key", rs.getString("project_key"),
                                            "name", rs.getString("name"), "status", rs.getString("status"),
                                            "priority", rs.getString("priority"),
                                            "visibility", rs.getString("visibility"),
                                            "health", rs.getString("health"),
                                            "description", rs.getString("description"),
                                            "objectives", rs.getString("objectives"), "scope", rs.getString("scope"),
                                            "plannedStart", OaCapabilitySupport.fmtTimestamp(rs.getObject("planned_start")),
                                            "plannedEnd", OaCapabilitySupport.fmtTimestamp(rs.getObject("planned_end")),
                                            "progress", rs.getObject("progress"),
                                            "version", rs.getObject("version"),
                                            "budgetTotal", rs.getObject("budget_total"),
                                            "managerName", rs.getString("manager_name"),
                                            "sponsorName", rs.getString("sponsor_name"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("项目不存在或无权访问：" + id);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler projectCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\",\"description\":\"项目名称\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"项目描述，可空\"},"
                + "\"plannedStart\":{\"type\":\"string\",\"description\":\"计划开始日期 yyyy-MM-dd，可空\"},"
                + "\"plannedEnd\":{\"type\":\"string\",\"description\":\"计划结束日期 yyyy-MM-dd，可空\"},"
                + "\"visibility\":{\"type\":\"string\",\"description\":\"可见性，默认 private\"},"
                + "\"typeId\":{\"type\":\"string\",\"description\":\"项目类型ID，必填，须为当前租户已存在的项目类型\"}},"
                + "\"required\":[\"name\",\"typeId\"],\"additionalProperties\":false}";
        return new SimpleCapability("project.create", "新建项目",
                "以当前用户为项目经理创建项目并加入成员表（写操作，需审批）", "项目", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String name = OaCapabilitySupport.str(args, "name", true, 200);
                    String desc = OaCapabilitySupport.str(args, "description", false, 5000);
                    LocalDate start = OaCapabilitySupport.date(args, "plannedStart", false);
                    LocalDate end = OaCapabilitySupport.date(args, "plannedEnd", false);
                    String vis = OaCapabilitySupport.str(args, "visibility", false, 32);
                    Long typeId = OaCapabilitySupport.longArg(args, "typeId", true);
                    return gateway.createProject(ctx.tenantId(), ctx.userId(), name, desc,
                            start == null ? null : start.toString(), end == null ? null : end.toString(), vis, typeId);
                });
    }

    @Bean
    WaCapabilityHandler projectUpdate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"项目ID\"},"
                + "\"name\":{\"type\":\"string\",\"description\":\"新名称，可空\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"新描述，可空\"},"
                + "\"version\":{\"type\":\"integer\",\"minimum\":0,"
                + "\"description\":\"乐观锁版本号，必填（须与项目当前 version 一致，不匹配将被拒绝；"
                + "当前版本号可先调 project.detail 获取）\"}},"
                + "\"required\":[\"id\",\"version\"],\"additionalProperties\":false}";
        return new SimpleCapability("project.update", "更新项目",
                "由项目经理/发起人/创建人更新项目基本信息（写操作，需审批）。"
                        + "不支持修改项目状态与进度：状态须走立项评审/启动/取消/归档等专用流程，"
                        + "进度由领域维护，通用更新不接受这两个字段",
                "项目", "WRITE",
                schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    // 显式拒绝而不是静默忽略：收下参数却返回 updated=true 是假成功，
                    // 模型会以为状态/进度已改。宁可报错，也不要让它以为改成了。
                    if (args.get("status") != null || args.get("progress") != null) {
                        throw new IllegalArgumentException(
                                "project.update 不支持修改 status / progress：项目状态须走立项评审、启动、取消、归档等专用流程，"
                                        + "进度由领域维护。请去掉这两个参数后重试");
                    }
                    String name = OaCapabilitySupport.str(args, "name", false, 200);
                    String desc = OaCapabilitySupport.str(args, "description", false, 5000);
                    String versionText = OaCapabilitySupport.str(args, "version", true, 10);
                    if (!versionText.matches("\\d{1,9}")) {
                        throw new IllegalArgumentException("version 必须是非负整数");
                    }
                    int version = Integer.parseInt(versionText);
                    return gateway.updateProject(ctx.tenantId(), ctx.userId(), id, name, desc, version);
                });
    }

    @Bean
    WaCapabilityHandler projectMemberList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("project.member.list", "项目成员",
                "查询项目成员列表", "项目", "READ", ID, (ctx, args) -> {
                    Long id = requireId(args);
                    requireProject(jdbc, ctx, id);
                    var rows = jdbc.query("SELECT user_id, user_name, role_code, allocation, joined_at FROM pm_member "
                                    + "WHERE project_id = :id AND tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "ORDER BY joined_at NULLS LAST, id",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("userId", rs.getObject("user_id"),
                                            "userName", rs.getString("user_name"), "roleCode", rs.getString("role_code"),
                                            "allocation", rs.getObject("allocation"),
                                            "joinedAt", OaCapabilitySupport.fmtTimestamp(rs.getObject("joined_at"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler projectMemberAdd(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\",\"description\":\"项目ID\"},"
                + "\"userId\":{\"type\":\"string\",\"description\":\"用户ID\"},"
                + "\"roleCode\":{\"type\":\"string\",\"description\":\"项目角色，默认 member\"}},"
                + "\"required\":[\"projectId\",\"userId\"],\"additionalProperties\":false}";
        return new SimpleCapability("project.member.add", "添加项目成员",
                "由项目经理/创建人添加项目成员（写操作，需审批）", "项目", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long projectId = OaCapabilitySupport.longArg(args, "projectId", true);
                    Long userId = OaCapabilitySupport.longArg(args, "userId", true);
                    String role = OaCapabilitySupport.str(args, "roleCode", false, 50);
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM pm_project p WHERE p.id = :id AND p.tenant_id = :t "
                                    + "AND COALESCE(p.del_flag, '0') = '0' AND (p.manager_id = :uid OR p.create_by::text = :uidText)",
                            OaCapabilitySupport.params(ctx).addValue("id", projectId), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("项目不存在或无权管理：" + projectId);
                    }
                    // 领域对「已是成员」与「用户不存在」都按跳过处理，added=false 区分不了两者。
                    // 这里补一条只读存在性预检把「用户不存在」挑出来报错，
                    // 剩下的 added=false 就只可能意味着「已经是成员」（领域幂等），语义不再含糊。
                    Long userCnt = jdbc.queryForObject("SELECT count(*) FROM sys_user WHERE user_id = :u "
                                    + "AND tenant_id = :t AND del_flag = '0'",
                            OaCapabilitySupport.params(ctx).addValue("u", userId), Long.class);
                    if (userCnt == null || userCnt == 0) {
                        throw new IllegalArgumentException("用户不存在或不属于当前租户：" + userId);
                    }
                    return gateway.addProjectMember(ctx.tenantId(), ctx.userId(), projectId, userId,
                            role.isEmpty() ? "member" : role);
                });
    }

    @Bean
    WaCapabilityHandler projectStageList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("project.stage.list", "项目阶段", "查询项目阶段列表", "项目", "READ", ID,
                (ctx, args) -> {
                    Long id = requireId(args);
                    requireProject(jdbc, ctx, id);
                    var rows = jdbc.query("SELECT id, name, sort_no, planned_start, planned_end, actual_start, "
                                    + "actual_end, status FROM pm_stage WHERE project_id = :id AND tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0' ORDER BY sort_no NULLS LAST, id",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("stageId", String.valueOf(rs.getLong("id")),
                                            "name", rs.getString("name"), "sortNo", rs.getObject("sort_no"),
                                            "plannedStart", OaCapabilitySupport.fmtTimestamp(rs.getObject("planned_start")),
                                            "plannedEnd", OaCapabilitySupport.fmtTimestamp(rs.getObject("planned_end")),
                                            "actualStart", OaCapabilitySupport.fmtTimestamp(rs.getObject("actual_start")),
                                            "actualEnd", OaCapabilitySupport.fmtTimestamp(rs.getObject("actual_end")),
                                            "status", rs.getString("status")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler projectMilestoneList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("project.milestone.list", "项目里程碑", "查询项目里程碑列表", "项目", "READ", ID,
                (ctx, args) -> {
                    Long id = requireId(args);
                    requireProject(jdbc, ctx, id);
                    var rows = jdbc.query("SELECT id, name, planned_date, actual_date, owner_name, deliverable, "
                                    + "acceptance_status, description FROM pm_milestone WHERE project_id = :id "
                                    + "AND tenant_id = :t AND COALESCE(del_flag, '0') = '0' ORDER BY planned_date NULLS LAST, id",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("milestoneId", String.valueOf(rs.getLong("id")),
                                            "name", rs.getString("name"),
                                            "plannedDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("planned_date")),
                                            "actualDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("actual_date")),
                                            "ownerName", rs.getString("owner_name"),
                                            "deliverable", rs.getString("deliverable"),
                                            "acceptanceStatus", rs.getString("acceptance_status"),
                                            "description", rs.getString("description")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler projectIssueList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("project.issue.list", "项目问题", "查询项目问题列表", "项目", "READ", PROJECT_ISSUE_LIST,
                (ctx, args) -> {
                    Long id = OaCapabilitySupport.longArg(args, "projectId", true);
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    requireProject(jdbc, ctx, id);
                    var rows = jdbc.query("SELECT id, issue_code, title, issue_type, priority, owner_name, status, "
                                    + "target_date, create_time FROM pm_issue WHERE project_id = :id AND tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0' AND (:kw = '' OR title ILIKE :like) "
                                    + "ORDER BY create_time DESC NULLS LAST, id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("id", id).addValue("kw", kw)
                                    .addValue("like", "%" + kw + "%").addValue("lim", lim), (rs, i) ->
                                    OaCapabilitySupport.mapOf("issueId", String.valueOf(rs.getLong("id")),
                                            "issueCode", rs.getString("issue_code"), "title", rs.getString("title"),
                                            "type", rs.getString("issue_type"), "priority", rs.getString("priority"),
                                            "ownerName", rs.getString("owner_name"), "status", rs.getString("status"),
                                            "targetDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("target_date")),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler projectIssueCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\",\"description\":\"项目ID\"},"
                + "\"title\":{\"type\":\"string\",\"description\":\"问题标题\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"问题描述，可空\"},"
                + "\"issueType\":{\"type\":\"string\",\"description\":\"问题类型，只接受 general / change_request / "
                + "nonconformity，默认 general\"},"
                + "\"priority\":{\"type\":\"string\",\"description\":\"优先级，只接受 P0 / P1 / P2 / P3，默认 P2\"},"
                + "\"targetDate\":{\"type\":\"string\",\"description\":\"目标解决日期 yyyy-MM-dd，必填\"}},"
                + "\"required\":[\"projectId\",\"title\",\"targetDate\"],\"additionalProperties\":false}";
        return new SimpleCapability("project.issue.create", "新建项目问题", "在可见项目中创建问题（写操作，需审批）",
                "项目", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long projectId = OaCapabilitySupport.longArg(args, "projectId", true);
                    String title = OaCapabilitySupport.str(args, "title", true, 300);
                    String desc = OaCapabilitySupport.str(args, "description", false, 5000);
                    String type = OaCapabilitySupport.str(args, "issueType", false, 50);
                    String priority = OaCapabilitySupport.str(args, "priority", false, 32);
                    LocalDate target = OaCapabilitySupport.date(args, "targetDate", true);
                    requireProject(jdbc, ctx, projectId);
                    return gateway.createProjectIssue(ctx.tenantId(), ctx.userId(), projectId, title, desc,
                            type.isEmpty() ? "general" : type, priority.isEmpty() ? "P2" : priority,
                            target.toString());
                });
    }

    @Bean
    WaCapabilityHandler projectRiskList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("project.risk.list", "项目风险", "查询项目风险列表", "项目", "READ", ID,
                (ctx, args) -> {
                    Long id = requireId(args);
                    requireProject(jdbc, ctx, id);
                    var rows = jdbc.query("SELECT id, risk_code, description, category, probability, impact, score, "
                                    + "level, strategy, owner_name, status FROM pm_risk WHERE project_id = :id "
                                    + "AND tenant_id = :t AND COALESCE(del_flag, '0') = '0' ORDER BY id DESC LIMIT 50",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("riskId", String.valueOf(rs.getLong("id")),
                                            "riskCode", rs.getString("risk_code"),
                                            "description", rs.getString("description"),
                                            "category", rs.getString("category"),
                                            "probability", rs.getObject("probability"),
                                            "impact", rs.getObject("impact"), "score", rs.getObject("score"),
                                            "level", rs.getString("level"), "strategy", rs.getString("strategy"),
                                            "ownerName", rs.getString("owner_name"), "status", rs.getString("status")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    private static void requireProject(NamedParameterJdbcTemplate jdbc, CapabilityContext ctx, Long projectId) {
        Long cnt = jdbc.queryForObject("SELECT count(*) FROM pm_project p WHERE p.id = :id AND p.tenant_id = :t "
                        + "AND COALESCE(p.del_flag, '0') = '0'" + PROJECT_SCOPE,
                OaCapabilitySupport.params(ctx).addValue("id", projectId), Long.class);
        if (cnt == null || cnt == 0) {
            throw new IllegalArgumentException("项目不存在或无权访问：" + projectId);
        }
    }

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OA 写操作网关未装配，请确认部署在 server 模块");
        }
        return gateway;
    }

    private static Long requireId(Map<String, Object> args) {
        Long id = OaCapabilitySupport.longArg(args, "id", true);
        if (id == null) {
            throw new IllegalArgumentException("id 不能为空");
        }
        return id;
    }

    private static Long parseLong(String s) {
        if (s == null || !s.matches("\\d{1,18}")) {
            throw new IllegalArgumentException("表单 ID 必须是数字：" + s);
        }
        return Long.parseLong(s);
    }
}