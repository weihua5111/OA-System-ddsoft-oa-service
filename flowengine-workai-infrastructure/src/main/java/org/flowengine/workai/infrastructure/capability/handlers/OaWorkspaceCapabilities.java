package org.flowengine.workai.infrastructure.capability.handlers;

import java.math.BigDecimal;
import java.time.LocalDate;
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
 * 文件、设计系统、信息系统、资产管理能力。20261228-chenweihua：
 * 所有读写均在 SQL 内强制租户与业务归属边界（创建人/项目成员/资产负责人或同部门）。
 */
@Configuration
public class OaWorkspaceCapabilities {

    private static final String FILE_SCOPE = " AND (f.create_by = :uidText OR COALESCE(f.is_public, '0') = '1' "
            + "OR EXISTS (SELECT 1 FROM fe_file_manager_auth a WHERE a.file_id = f.id AND a.auth_type = '1' "
            + "AND a.auth_obj_type = 'user' AND a.auth_obj_id::text = :uidText))";
    private static final String STUDIO_SCOPE = " AND (p.create_by::text = :uidText "
            + "OR EXISTS (SELECT 1 FROM studio_member m WHERE m.project_id = p.id AND m.user_id = :uid "
            + "AND COALESCE(m.del_flag, '0') = '0'))";
    private static final String ASSET_SCOPE = " AND (a.owner_user_id = :uid OR a.user_id = :uid OR a.keeper_user_id = :uid "
            + "OR a.dept_id = (SELECT u.dept_id FROM sys_user u WHERE u.user_id = :uid LIMIT 1))";
    private static final String FILE_BRIEF = "{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\","
            + "\"description\":\"文件名关键词，可空\"},\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,"
            + "\"description\":\"最多返回条数，默认10\"}},\"additionalProperties\":false}";
    private static final String ID_SCHEMA = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\","
            + "\"description\":\"记录数字ID\"}},\"required\":[\"id\"],\"additionalProperties\":false}";

    @Bean
    WaCapabilityHandler fileList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("file.list", "文件列表", "查询当前用户可见的文件（本人创建、公开或已授权）",
                "文件", "READ", FILE_BRIEF, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT f.id, f.file_name, f.file_size, f.file_type, f.file_suffix, "
                                    + "f.file_parent_path, f.is_public, f.create_by, f.update_time "
                                    + "FROM fe_file_manager f WHERE f.tenant_id = :t AND COALESCE(f.del_flag, '0') = '0' "
                                    + "AND COALESCE(f.recycle_flag, '0') = '0'" + FILE_SCOPE
                                    + " AND (:kw = '' OR f.file_name ILIKE :like) "
                                    + "ORDER BY f.update_time DESC NULLS LAST, f.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "fileId", String.valueOf(rs.getLong("id")),
                                            "fileName", rs.getString("file_name"),
                                            "fileSize", rs.getObject("file_size"),
                                            "fileType", rs.getString("file_type"),
                                            "suffix", rs.getString("file_suffix"),
                                            "path", rs.getString("file_parent_path"),
                                            "public", "1".equals(rs.getString("is_public")),
                                            "createBy", rs.getString("create_by"),
                                            "updateTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("update_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler fileDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("file.detail", "文件详情", "查看单个可见文件的元数据", "文件", "READ", ID_SCHEMA,
                (ctx, args) -> {
                    Long id = requireId(args);
                    List<Map<String, Object>> rows = jdbc.query("SELECT f.id, f.file_name, f.file_size, f.file_type, "
                                    + "f.file_suffix, f.file_href, f.file_parent_path, f.description, f.tags, "
                                    + "f.is_public, f.create_by, f.create_time, f.download, f.browse_count "
                                    + "FROM fe_file_manager f WHERE f.tenant_id = :t AND f.id = :id "
                                    + "AND COALESCE(f.del_flag, '0') = '0'" + FILE_SCOPE,
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("fileId", String.valueOf(rs.getLong("id")),
                                            "fileName", rs.getString("file_name"),
                                            "fileSize", rs.getObject("file_size"),
                                            "fileType", rs.getString("file_type"),
                                            "suffix", rs.getString("file_suffix"),
                                            "href", rs.getString("file_href"),
                                            "path", rs.getString("file_parent_path"),
                                            "description", rs.getString("description"),
                                            "tags", rs.getString("tags"),
                                            "public", "1".equals(rs.getString("is_public")),
                                            "downloads", rs.getObject("download"),
                                            "browseCount", rs.getObject("browse_count"),
                                            "createBy", rs.getString("create_by"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("文件不存在或无权访问：" + id);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler fileFolderCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"folderName\":{\"type\":\"string\","
                + "\"description\":\"文件夹名称，不超过200字\"},\"parentId\":{\"type\":\"string\","
                + "\"description\":\"父目录ID，可空表示根目录\"}},\"required\":[\"folderName\"],"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("file.folder.create", "新建文件夹", "以当前用户身份创建文件夹（写操作，需审批）",
                "文件", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String name = OaCapabilitySupport.str(args, "folderName", true, 200);
                    Long parentId = OaCapabilitySupport.longArg(args, "parentId", false);
                    // 领域 createFolder 不校验父目录归属，授权判断仍留在能力侧（只读校验，不是写操作）
                    if (parentId != null) {
                        Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_file_manager f WHERE f.id = :id "
                                        + "AND f.tenant_id = :t AND COALESCE(f.del_flag, '0') = '0'" + FILE_SCOPE,
                                OaCapabilitySupport.params(ctx).addValue("id", parentId), Long.class);
                        if (cnt == null || cnt == 0) {
                            throw new IllegalArgumentException("父目录不存在或无权访问：" + parentId);
                        }
                    }
                    return gateway.createFileFolder(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), name, parentId);
                });
    }

    @Bean
    WaCapabilityHandler fileMove(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"文件ID\"},"
                + "\"parentId\":{\"type\":\"string\",\"description\":\"目标目录ID，空字符串表示根目录\"}},"
                + "\"required\":[\"id\",\"parentId\"],\"additionalProperties\":false}";
        return new SimpleCapability("file.move", "移动文件", "将本人创建的文件移动到本人可见目录（写操作，需审批）",
                "文件", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    Long parentId = OaCapabilitySupport.longArg(args, "parentId", false);
                    // 领域 moveFile 只做归属与防环校验，目标目录可见性仍由能力侧预检
                    if (parentId != null) {
                        Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_file_manager f WHERE f.id = :id "
                                        + "AND f.tenant_id = :t AND COALESCE(f.del_flag, '0') = '0'" + FILE_SCOPE,
                                OaCapabilitySupport.params(ctx).addValue("id", parentId), Long.class);
                        if (cnt == null || cnt == 0) {
                            throw new IllegalArgumentException("目标目录不存在或无权访问：" + parentId);
                        }
                        if (parentId.equals(id)) {
                            throw new IllegalArgumentException("不能移动到自身");
                        }
                    }
                    Map<String, Object> out = gateway.moveFile(ctx.tenantId(), ctx.userId(), id, parentId);
                    if (!Boolean.TRUE.equals(out.get("moved"))) {
                        throw new IllegalArgumentException("文件不存在或仅创建人可移动：" + id);
                    }
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler fileRename(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"文件ID\"},"
                + "\"fileName\":{\"type\":\"string\",\"description\":\"新文件名\"}},\"required\":[\"id\",\"fileName\"],"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("file.rename", "文件重命名", "重命名本人创建的文件（写操作，需审批）",
                "文件", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    String name = OaCapabilitySupport.str(args, "fileName", true, 200);
                    Map<String, Object> out = gateway.renameFile(ctx.tenantId(), ctx.userId(), id, name);
                    if (!Boolean.TRUE.equals(out.get("updated"))) {
                        throw new IllegalArgumentException("文件不存在或仅创建人可重命名：" + id);
                    }
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler fileDelete(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("file.delete", "删除文件", "删除本人创建的文件至回收站（写操作，需审批）",
                "文件", "WRITE", ID_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    // 领域 deleteOwnFile 走回收站口径且不校验可见性，FILE_SCOPE 授权预检仍留在能力侧（只读）
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_file_manager f WHERE f.id = :id "
                                    + "AND f.tenant_id = :t AND COALESCE(f.del_flag, '0') = '0'" + FILE_SCOPE,
                            OaCapabilitySupport.params(ctx).addValue("id", id), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("文件不存在或无权访问：" + id);
                    }
                    Map<String, Object> out = gateway.deleteFile(ctx.tenantId(), ctx.userId(), id);
                    if (!Boolean.TRUE.equals(out.get("deleted"))) {
                        throw new IllegalArgumentException("文件不存在或仅创建人可删除：" + id);
                    }
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler studioProjectList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("studio.project.list", "设计项目列表", "查询当前用户创建或参与的设计项目",
                "设计系统", "READ", FILE_BRIEF, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT p.id, p.project_name, p.project_type, p.canvas_width, "
                                    + "p.canvas_height, p.status, p.revision, p.create_time FROM studio_project p "
                                    + "WHERE p.tenant_id = :t AND COALESCE(p.del_flag, '0') = '0'" + STUDIO_SCOPE
                                    + " AND (:kw = '' OR p.project_name ILIKE :like) "
                                    + "ORDER BY p.update_time DESC NULLS LAST, p.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "projectId", String.valueOf(rs.getLong("id")),
                                            "projectName", rs.getString("project_name"),
                                            "projectType", rs.getString("project_type"),
                                            "width", rs.getObject("canvas_width"),
                                            "height", rs.getObject("canvas_height"),
                                            "status", rs.getString("status"),
                                            "revision", rs.getObject("revision"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler studioProjectDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("studio.project.detail", "设计项目详情", "查看当前用户有权限的设计项目详情",
                "设计系统", "READ", ID_SCHEMA, (ctx, args) -> {
                    Long id = requireId(args);
                    List<Map<String, Object>> rows = jdbc.query("SELECT p.id, p.project_name, p.project_type, "
                                    + "p.description, p.canvas_width, p.canvas_height, p.cover_url, p.status, "
                                    + "p.revision, p.create_by, p.create_time FROM studio_project p "
                                    + "WHERE p.tenant_id = :t AND p.id = :id "
                                    + "AND COALESCE(p.del_flag, '0') = '0'" + STUDIO_SCOPE,
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("projectId", String.valueOf(rs.getLong("id")),
                                            "projectName", rs.getString("project_name"),
                                            "projectType", rs.getString("project_type"),
                                            "description", rs.getString("description"),
                                            "width", rs.getObject("canvas_width"),
                                            "height", rs.getObject("canvas_height"),
                                            "coverUrl", rs.getString("cover_url"),
                                            "status", rs.getString("status"),
                                            "revision", rs.getObject("revision"),
                                            "createBy", rs.getString("create_by"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("设计项目不存在或无权访问：" + id);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler studioProjectCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectName\":{\"type\":\"string\","
                + "\"description\":\"项目名称，不超过200字\"},\"projectType\":{\"type\":\"string\","
                + "\"description\":\"项目类型，可空，不超过32字\"},\"description\":{\"type\":\"string\","
                + "\"description\":\"描述，可空，不超过1000字\"}},"
                + "\"required\":[\"projectName\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.project.create", "创建设计项目", "以当前用户身份新建设计项目（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String name = OaCapabilitySupport.str(args, "projectName", true, 200);
                    String type = OaCapabilitySupport.str(args, "projectType", false, 32);
                    String desc = OaCapabilitySupport.str(args, "description", false, 1000);
                    return gateway.createStudioProject(ctx.tenantId(), ctx.userId(), name, type, desc);
                });
    }

    @Bean
    WaCapabilityHandler studioPageList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\","
                + "\"description\":\"设计项目ID\"},\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.page.list", "设计页面列表", "查询指定设计项目下的页面（校验项目成员权限）",
                "设计系统", "READ", schema, (ctx, args) -> {
                    Long projectId = requireProjectId(args);
                    int lim = OaCapabilitySupport.limit(args, 20);
                    requireStudioProject(jdbc, ctx, projectId);
                    var rows = jdbc.query("SELECT id, page_name, sort_order, width, height, revision, update_time "
                                    + "FROM studio_page WHERE project_id = :pid AND tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0' ORDER BY sort_order NULLS LAST, id LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("pid", projectId).addValue("lim", lim),
                            (rs, i) -> OaCapabilitySupport.mapOf("pageId", String.valueOf(rs.getLong("id")),
                                    "pageName", rs.getString("page_name"), "sortOrder", rs.getObject("sort_order"),
                                    "width", rs.getObject("width"), "height", rs.getObject("height"),
                                    "revision", rs.getObject("revision"),
                                    "updateTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("update_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler studioPageDetail(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\"}},\"required\":[\"projectId\",\"pageId\"],"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("studio.page.detail", "设计页面详情",
                "查看指定设计项目下页面的配置与内容（校验项目成员权限）", "设计系统", "READ", schema, (ctx, args) -> {
                    Long projectId = requireProjectId(args);
                    Long pageId = OaCapabilitySupport.longArg(args, "pageId", true);
                    if (pageId == null) {
                        throw new IllegalArgumentException("pageId 不能为空");
                    }
                    requireStudioProject(jdbc, ctx, projectId);
                    List<Map<String, Object>> rows = jdbc.query("SELECT id, page_name, sort_order, width, height, "
                                    + "background, content, revision, create_by, update_time FROM studio_page "
                                    + "WHERE id = :id AND project_id = :pid AND tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0'",
                            OaCapabilitySupport.params(ctx).addValue("id", pageId).addValue("pid", projectId),
                            (rs, i) -> OaCapabilitySupport.mapOf("pageId", String.valueOf(rs.getLong("id")),
                                    "pageName", rs.getString("page_name"), "sortOrder", rs.getObject("sort_order"),
                                    "width", rs.getObject("width"), "height", rs.getObject("height"),
                                    "background", rs.getString("background"),
                                    "content", OaCapabilitySupport.cut(rs.getString("content"), 6000),
                                    "revision", rs.getObject("revision"), "createBy", rs.getString("create_by"),
                                    "updateTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("update_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("页面不存在或无权访问：" + pageId);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler studioPageCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\",\"description\":\"设计项目ID\"},"
                + "\"pageName\":{\"type\":\"string\",\"description\":\"页面名称\"},"
                + "\"width\":{\"type\":\"integer\",\"description\":\"宽度，默认1280\"},"
                + "\"height\":{\"type\":\"integer\",\"description\":\"高度，默认800\"}},"
                + "\"required\":[\"projectId\",\"pageName\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.page.create", "新建设计页面",
                "在有权访问的设计项目中新建页面（写操作，需审批）", "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long projectId = requireProjectId(args);
                    String name = OaCapabilitySupport.str(args, "pageName", true, 200);
                    int width = OaCapabilitySupport.intArg(args, "width", 1280, 100, 20000);
                    int height = OaCapabilitySupport.intArg(args, "height", 800, 100, 20000);
                    requireStudioProject(jdbc, ctx, projectId);
                    return gateway.createStudioPage(ctx.tenantId(), ctx.userId(), projectId, name, width, height);
                });
    }

    @Bean
    WaCapabilityHandler infoArticleUpdate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"文章ID\"},"
                + "\"title\":{\"type\":\"string\",\"description\":\"新标题，可空，不超过200字\"},"
                + "\"content\":{\"type\":\"string\",\"description\":\"新正文，可空\"}},"
                + "\"required\":[\"id\"],\"additionalProperties\":false}";
        return new SimpleCapability("info.article.update", "编辑信息文章", "编辑本人创建的文章（写操作，需审批）",
                "信息系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    String title = OaCapabilitySupport.str(args, "title", false, 200);
                    String content = OaCapabilitySupport.str(args, "content", false, 50000);
                    if (title.isEmpty() && content.isEmpty()) {
                        throw new IllegalArgumentException("title 与 content 至少填写一项");
                    }
                    return gateway.updateInfoArticle(ctx.tenantId(), ctx.userId(), id, title, content);
                });
    }

    @Bean
    WaCapabilityHandler assetUpdateInfo(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"资产ID\"},"
                + "\"status\":{\"type\":\"string\",\"description\":\"资产状态，可空\"},"
                + "\"useStatus\":{\"type\":\"string\",\"description\":\"使用状态，可空\"},"
                + "\"locationPath\":{\"type\":\"string\",\"description\":\"存放位置，可空\"},"
                + "\"remark\":{\"type\":\"string\",\"description\":\"备注，可空\"}},"
                + "\"required\":[\"id\"],\"additionalProperties\":false}";
        return new SimpleCapability("asset.info.update", "更新资产信息",
                "由资产负责人或保管人更新状态/位置/备注（写操作，需审批）", "资产", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    String status = OaCapabilitySupport.str(args, "status", false, 64);
                    String useStatus = OaCapabilitySupport.str(args, "useStatus", false, 64);
                    String location = OaCapabilitySupport.str(args, "locationPath", false, 300);
                    String remark = OaCapabilitySupport.str(args, "remark", false, 1000);
                    return gateway.updateAssetInfo(ctx.tenantId(), ctx.userId(), id, status, useStatus,
                            location, remark);
                });
    }

    @Bean
    WaCapabilityHandler assetPurchaseOrderDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("asset.purchase_order.detail", "资产采购单详情",
                "查看本人创建的资产采购单详情", "资产", "READ", ID_SCHEMA, (ctx, args) -> {
                    Long id = requireId(args);
                    List<Map<String, Object>> rows = jdbc.query("SELECT id, order_no, supplier_id, supplier_name, "
                                    + "contract_no, total_amount, order_date, expected_date, status, remark, create_time "
                                    + "FROM fe_asset_purchase_order WHERE id = :id AND tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0' AND create_by::text = :uidText",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("orderId", String.valueOf(rs.getLong("id")),
                                            "orderNo", rs.getString("order_no"),
                                            "supplierName", rs.getString("supplier_name"),
                                            "contractNo", rs.getString("contract_no"),
                                            "totalAmount", rs.getObject("total_amount"),
                                            "orderDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("order_date")),
                                            "expectedDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("expected_date")),
                                            "status", rs.getString("status"), "remark", rs.getString("remark"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("采购单不存在或无权访问：" + id);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler assetInventoryTaskDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("asset.inventory_task.detail", "资产盘点任务详情",
                "查看本人负责或创建的盘点任务详情", "资产", "READ", ID_SCHEMA, (ctx, args) -> {
                    Long id = requireId(args);
                    List<Map<String, Object>> rows = jdbc.query("SELECT id, task_no, plan_no, plan_name, owner_name, "
                                    + "scope_text, method, status, due_date, check_count, diff_count, remark, create_time "
                                    + "FROM fe_asset_inventory_task WHERE id = :id AND tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0' AND (owner_id = :uid OR create_by::text = :uidText)",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("taskId", String.valueOf(rs.getLong("id")),
                                            "taskNo", rs.getString("task_no"), "planNo", rs.getString("plan_no"),
                                            "planName", rs.getString("plan_name"),
                                            "ownerName", rs.getString("owner_name"),
                                            "scope", rs.getString("scope_text"), "method", rs.getObject("method"),
                                            "status", rs.getObject("status"),
                                            "dueDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("due_date")),
                                            "checkCount", rs.getObject("check_count"),
                                            "diffCount", rs.getObject("diff_count"), "remark", rs.getString("remark"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("盘点任务不存在或无权访问：" + id);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler studioComponentList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("studio.component.list", "设计组件列表", "查询指定设计项目的组件（校验项目成员权限）",
                "设计系统", "READ", PAGE_SCHEMA, (ctx, args) -> {
                    Long projectId = requireProjectId(args);
                    int lim = OaCapabilitySupport.limit(args, 20);
                    requireStudioProject(jdbc, ctx, projectId);
                    var rows = jdbc.query("SELECT id, component_name, description, set_id, update_time FROM studio_component "
                                    + "WHERE project_id = :pid AND tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "ORDER BY update_time DESC NULLS LAST, id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("pid", projectId).addValue("lim", lim),
                            (rs, i) -> OaCapabilitySupport.mapOf("componentId", String.valueOf(rs.getLong("id")),
                                    "componentName", rs.getString("component_name"),
                                    "description", rs.getString("description"), "setId", rs.getObject("set_id"),
                                    "updateTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("update_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler studioAssetList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("studio.asset.list", "设计素材列表", "查询指定设计项目的素材（校验项目成员权限）",
                "设计系统", "READ", PAGE_SCHEMA, (ctx, args) -> {
                    Long projectId = requireProjectId(args);
                    int lim = OaCapabilitySupport.limit(args, 20);
                    requireStudioProject(jdbc, ctx, projectId);
                    var rows = jdbc.query("SELECT id, asset_name, asset_type, mime_type, file_size, create_time "
                                    + "FROM studio_asset WHERE project_id = :pid AND tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0' ORDER BY create_time DESC NULLS LAST, id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("pid", projectId).addValue("lim", lim),
                            (rs, i) -> OaCapabilitySupport.mapOf("assetId", String.valueOf(rs.getLong("id")),
                                    "assetName", rs.getString("asset_name"), "assetType", rs.getString("asset_type"),
                                    "mimeType", rs.getString("mime_type"), "fileSize", rs.getObject("file_size"),
                                    "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler studioVersionList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("studio.version.list", "设计版本列表", "查询指定设计项目的版本记录（校验项目成员权限）",
                "设计系统", "READ", PAGE_SCHEMA, (ctx, args) -> {
                    Long projectId = requireProjectId(args);
                    int lim = OaCapabilitySupport.limit(args, 20);
                    requireStudioProject(jdbc, ctx, projectId);
                    var rows = jdbc.query("SELECT id, version_label, page_id, node_count, create_by, create_time "
                                    + "FROM studio_version WHERE project_id = :pid AND tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0' ORDER BY create_time DESC NULLS LAST, id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("pid", projectId).addValue("lim", lim),
                            (rs, i) -> OaCapabilitySupport.mapOf("versionId", String.valueOf(rs.getLong("id")),
                                    "versionLabel", rs.getString("version_label"),
                                    "pageId", rs.getObject("page_id") == null ? null : String.valueOf(rs.getObject("page_id")),
                                    "nodeCount", rs.getObject("node_count"), "createBy", rs.getString("create_by"),
                                    "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler infoArticleList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\",\"description\":\"标题关键词，可空\"},"
                + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30}},\"additionalProperties\":false}";
        return new SimpleCapability("info.article.list", "信息文章列表",
                "查询已发布的信息文章或本人创建的文章（租户内）", "信息系统", "READ", schema, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT id, article_title, user_name, status, audit_status, read_count, "
                                    + "create_time FROM article_info WHERE tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0' "
                                    + "AND (user_id = :uid OR COALESCE(status::text, '1') NOT IN ('0', 'draft', 'DRAFT')) "
                                    + "AND (:kw = '' OR article_title ILIKE :like) "
                                    + "ORDER BY create_time DESC NULLS LAST, id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "articleId", String.valueOf(rs.getLong("id")),
                                            "title", rs.getString("article_title"),
                                            "author", rs.getString("user_name"),
                                            "status", rs.getObject("status"),
                                            "auditStatus", rs.getObject("audit_status"),
                                            "readCount", rs.getObject("read_count"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler infoArticleDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("info.article.detail", "信息文章详情", "查看单篇可见的文章内容", "信息系统", "READ",
                ID_SCHEMA, (ctx, args) -> {
                    Long id = requireId(args);
                    List<Map<String, Object>> rows = jdbc.query("SELECT id, article_title, article_content, user_name, "
                                    + "status, audit_status, read_count, create_time FROM article_info "
                                    + "WHERE id = :id AND tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "AND (user_id = :uid OR COALESCE(status::text, '1') NOT IN ('0', 'draft', 'DRAFT'))",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("articleId", String.valueOf(rs.getLong("id")),
                                            "title", rs.getString("article_title"),
                                            "content", OaCapabilitySupport.cut(rs.getString("article_content"), 4000),
                                            "author", rs.getString("user_name"), "status", rs.getObject("status"),
                                            "auditStatus", rs.getObject("audit_status"),
                                            "readCount", rs.getObject("read_count"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("文章不存在或无权访问：" + id);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler infoArticleCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"title\":{\"type\":\"string\",\"description\":\"标题，不超过200字\"},"
                + "\"content\":{\"type\":\"string\",\"description\":\"正文内容\"}},\"required\":[\"title\",\"content\"],"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("info.article.create", "发布信息文章", "以当前用户身份创建一篇信息文章（写操作，需审批）",
                "信息系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String title = OaCapabilitySupport.str(args, "title", true, 200);
                    String content = OaCapabilitySupport.str(args, "content", true, 50000);
                    return gateway.createInfoArticle(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), title, content);
                });
    }

    @Bean
    WaCapabilityHandler assetList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("asset.list", "资产列表",
                "查询当前用户负责、保管或本部门的资产（编号、名称、状态、位置）", "资产", "READ", FILE_BRIEF, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT a.id, a.asset_no, a.asset_name, a.category_path, a.status, "
                                    + "a.use_status, a.location_path, a.owner_user_id, a.dept_id, a.create_time "
                                    + "FROM fe_asset_info a WHERE a.tenant_id = :t AND COALESCE(a.del_flag, '0') = '0'" + ASSET_SCOPE
                                    + " AND (:kw = '' OR a.asset_name ILIKE :like OR a.asset_no ILIKE :like) "
                                    + "ORDER BY a.create_time DESC NULLS LAST, a.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "assetId", String.valueOf(rs.getLong("id")),
                                            "assetNo", rs.getString("asset_no"),
                                            "assetName", rs.getString("asset_name"),
                                            "categoryPath", rs.getString("category_path"),
                                            "status", rs.getObject("status"),
                                            "useStatus", rs.getObject("use_status"),
                                            "location", rs.getString("location_path"),
                                            "ownerUserId", rs.getObject("owner_user_id"),
                                            "deptId", rs.getObject("dept_id"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler assetDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("asset.detail", "资产详情", "查看当前用户有权限的资产详情", "资产", "READ", ID_SCHEMA,
                (ctx, args) -> {
                    Long id = requireId(args);
                    List<Map<String, Object>> rows = jdbc.query("SELECT a.id, a.asset_no, a.asset_name, a.category_path, "
                                    + "a.external_system, a.external_no, a.dept_id, a.owner_user_id, a.keeper_user_id, "
                                    + "a.location_path, a.status, a.use_status, a.purchase_date, a.enable_date, a.remark "
                                    + "FROM fe_asset_info a WHERE a.tenant_id = :t AND a.id = :id "
                                    + "AND COALESCE(a.del_flag, '0') = '0'" + ASSET_SCOPE,
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("assetId", String.valueOf(rs.getLong("id")),
                                            "assetNo", rs.getString("asset_no"),
                                            "assetName", rs.getString("asset_name"),
                                            "categoryPath", rs.getString("category_path"),
                                            "externalSystem", rs.getString("external_system"),
                                            "externalNo", rs.getString("external_no"),
                                            "location", rs.getString("location_path"),
                                            "status", rs.getObject("status"), "useStatus", rs.getObject("use_status"),
                                            "purchaseDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("purchase_date")),
                                            "enableDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("enable_date")),
                                            "remark", rs.getString("remark")));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("资产不存在或无权访问：" + id);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler assetCategoryList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("asset.category.list", "资产分类", "查询租户内资产分类树（只读目录）", "资产", "READ",
                FILE_BRIEF, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 30);
                    var rows = jdbc.query("SELECT id, category_code, category_name, parent_id, level, is_leaf, status "
                                    + "FROM fe_asset_category WHERE tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "AND (:kw = '' OR category_name ILIKE :like) ORDER BY sort_order NULLS LAST, id LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "categoryId", String.valueOf(rs.getLong("id")),
                                            "code", rs.getString("category_code"),
                                            "name", rs.getString("category_name"),
                                            "parentId", rs.getObject("parent_id") == null ? null
                                                    : String.valueOf(rs.getObject("parent_id")),
                                            "level", rs.getObject("level"), "leaf", rs.getObject("is_leaf"),
                                            "status", rs.getObject("status")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler assetSupplierList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("asset.supplier.list", "资产供应商", "查询租户内资产供应商目录", "资产", "READ",
                FILE_BRIEF, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT id, supplier_code, supplier_name, supplier_type, contact_name, "
                                    + "contact_phone, status FROM fe_asset_supplier WHERE tenant_id = :t "
                                    + "AND COALESCE(del_flag, '0') = '0' AND (:kw = '' OR supplier_name ILIKE :like) "
                                    + "ORDER BY id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "supplierId", String.valueOf(rs.getLong("id")),
                                            "code", rs.getString("supplier_code"),
                                            "name", rs.getString("supplier_name"),
                                            "type", rs.getString("supplier_type"),
                                            "contactName", rs.getString("contact_name"),
                                            "contactPhone", rs.getString("contact_phone"),
                                            "status", rs.getObject("status")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler assetPurchaseOrderList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("asset.purchase_order.list", "资产采购单",
                "查询当前用户创建的资产采购单", "资产", "READ", FILE_BRIEF, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT id, order_no, supplier_name, contract_no, total_amount, order_date, "
                                    + "expected_date, status, create_time FROM fe_asset_purchase_order "
                                    + "WHERE tenant_id = :t AND COALESCE(del_flag, '0') = '0' AND create_by::text = :uidText "
                                    + "AND (:kw = '' OR order_no ILIKE :like OR supplier_name ILIKE :like) "
                                    + "ORDER BY create_time DESC NULLS LAST, id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "orderId", String.valueOf(rs.getLong("id")),
                                            "orderNo", rs.getString("order_no"),
                                            "supplierName", rs.getString("supplier_name"),
                                            "contractNo", rs.getString("contract_no"),
                                            "totalAmount", rs.getObject("total_amount"),
                                            "orderDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("order_date")),
                                            "expectedDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("expected_date")),
                                            "status", rs.getString("status"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler assetPurchaseOrderCreate(NamedParameterJdbcTemplate jdbc,
                                                 ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"supplierId\":{\"type\":\"string\",\"description\":\"供应商ID，可空\"},"
                + "\"contractNo\":{\"type\":\"string\",\"description\":\"合同号，可空\"},"
                + "\"totalAmount\":{\"type\":\"number\",\"description\":\"采购总金额\"},"
                + "\"orderDate\":{\"type\":\"string\",\"description\":\"下单日期 yyyy-MM-dd，默认今天\"},"
                + "\"expectedDate\":{\"type\":\"string\",\"description\":\"期望到货日期 yyyy-MM-dd，可空\"},"
                + "\"remark\":{\"type\":\"string\",\"description\":\"备注，可空\"}},\"additionalProperties\":false}";
        return new SimpleCapability("asset.purchase_order.create", "新建资产采购单",
                "以当前用户身份创建资产采购单（写操作，需审批）", "资产", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long supplierId = OaCapabilitySupport.longArg(args, "supplierId", false);
                    String contractNo = OaCapabilitySupport.str(args, "contractNo", false, 100);
                    double amount = OaCapabilitySupport.numArg(args, "totalAmount", 0d);
                    LocalDate orderDate = OaCapabilitySupport.date(args, "orderDate", false);
                    LocalDate expected = OaCapabilitySupport.date(args, "expectedDate", false);
                    String remark = OaCapabilitySupport.str(args, "remark", false, 1000);
                    // 领域 createDraft 会再次校验供应商，能力侧保留只读预检给出统一提示
                    if (supplierId != null) {
                        Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_asset_supplier WHERE id = :id "
                                        + "AND tenant_id = :t AND COALESCE(del_flag, '0') = '0'",
                                OaCapabilitySupport.params(ctx).addValue("id", supplierId), Long.class);
                        if (cnt == null || cnt == 0) {
                            throw new IllegalArgumentException("供应商不存在或不属于当前租户：" + supplierId);
                        }
                    }
                    return gateway.createAssetPurchaseOrder(ctx.tenantId(), ctx.userId(), supplierId, contractNo,
                            BigDecimal.valueOf(amount),
                            orderDate == null ? null : orderDate.toString(),
                            expected == null ? null : expected.toString(), remark);
                });
    }

    @Bean
    WaCapabilityHandler assetInventoryTaskList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("asset.inventory_task.list", "资产盘点任务",
                "查询当前用户负责或创建的资产盘点任务", "资产", "READ", FILE_BRIEF, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT id, task_no, plan_name, scope_text, method, status, due_date, "
                                    + "check_count, diff_count, create_time FROM fe_asset_inventory_task "
                                    + "WHERE tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "AND (owner_id = :uid OR create_by::text = :uidText) "
                                    + "AND (:kw = '' OR task_no ILIKE :like OR plan_name ILIKE :like) "
                                    + "ORDER BY create_time DESC NULLS LAST, id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "taskId", String.valueOf(rs.getLong("id")),
                                            "taskNo", rs.getString("task_no"),
                                            "planName", rs.getString("plan_name"),
                                            "scope", rs.getString("scope_text"),
                                            "method", rs.getObject("method"), "status", rs.getObject("status"),
                                            "dueDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("due_date")),
                                            "checkCount", rs.getObject("check_count"),
                                            "diffCount", rs.getObject("diff_count"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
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

    private static Long requireProjectId(Map<String, Object> args) {
        Long id = OaCapabilitySupport.longArg(args, "projectId", true);
        if (id == null) {
            throw new IllegalArgumentException("projectId 不能为空");
        }
        return id;
    }

    private static void requireStudioProject(NamedParameterJdbcTemplate jdbc, CapabilityContext ctx, Long projectId) {
        Long cnt = jdbc.queryForObject("SELECT count(*) FROM studio_project p WHERE p.tenant_id = :t "
                        + "AND p.id = :id AND COALESCE(p.del_flag, '0') = '0'" + STUDIO_SCOPE,
                OaCapabilitySupport.params(ctx).addValue("id", projectId), Long.class);
        if (cnt == null || cnt == 0) {
            throw new IllegalArgumentException("设计项目不存在或无权访问：" + projectId);
        }
    }

    private static final String PAGE_SCHEMA = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\","
            + "\"description\":\"设计项目ID\"},\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30}},"
            + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
}