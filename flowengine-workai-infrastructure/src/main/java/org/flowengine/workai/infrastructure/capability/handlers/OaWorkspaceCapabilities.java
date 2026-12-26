package org.flowengine.workai.infrastructure.capability.handlers;

import java.math.BigDecimal;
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
 * 文件、设计系统、信息系统、资产管理能力。20261228-chenweihua：
 * 所有读写均在 SQL 内强制租户与业务归属边界（创建人/项目成员/资产负责人或同部门）。
 */
@Configuration
public class OaWorkspaceCapabilities {

    private static final String FILE_SCOPE = " AND (f.create_by = :uidText OR COALESCE(f.is_public, '0') = '1' "
            + "OR EXISTS (SELECT 1 FROM fe_file_manager_auth a WHERE a.file_id = f.id AND a.auth_type = '1' "
            + "AND a.auth_obj_type = 'user' AND a.auth_obj_id::text = :uidText))";
    private static final String ASSET_SCOPE = " AND (a.owner_user_id = :uid OR a.user_id = :uid OR a.keeper_user_id = :uid "
            + "OR a.dept_id = (SELECT u.dept_id FROM sys_user u WHERE u.user_id = :uid LIMIT 1))";
    private static final String FILE_BRIEF = "{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\","
            + "\"description\":\"文件名关键词，可空\"},\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,"
            + "\"description\":\"最多返回条数，默认10\"}},\"additionalProperties\":false}";
    private static final String ID_SCHEMA = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\","
            + "\"description\":\"记录数字ID\"}},\"required\":[\"id\"],\"additionalProperties\":false}";
    private static final String STUDIO_IDS_SCHEMA = "{\"type\":\"object\",\"properties\":{\"ids\":{\"type\":\"array\","
            + "\"items\":{\"type\":\"string\"},\"description\":\"待操作记录ID数组\"}},\"required\":[\"ids\"],"
            + "\"additionalProperties\":false}";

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
    WaCapabilityHandler studioProjectList(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.project.list", "设计项目列表", "查询当前用户创建或参与的设计项目",
                "设计系统", "READ", FILE_BRIEF, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    return gateway.listStudioProjects(ctx.tenantId(), ctx.userId(), kw, lim);
                });
    }

    @Bean
    WaCapabilityHandler studioProjectDetail(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.project.detail", "设计项目详情", "查看当前用户有权限的设计项目详情",
                "设计系统", "READ", ID_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    return gateway.getStudioProjectDetail(ctx.tenantId(), ctx.userId(), ctx.admin(), id);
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
    WaCapabilityHandler studioPageList(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\","
                + "\"description\":\"设计项目ID\"},\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.page.list", "设计页面列表", "查询指定设计项目下的页面（校验项目成员权限）",
                "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long projectId = requireProjectId(args);
                    int lim = OaCapabilitySupport.limit(args, 20);
                    return gateway.listStudioPages(ctx.tenantId(), ctx.userId(), ctx.admin(), projectId, lim);
                });
    }

    @Bean
    WaCapabilityHandler studioPageDetail(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\"}},\"required\":[\"projectId\",\"pageId\"],"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("studio.page.detail", "设计页面详情",
                "查看指定设计项目下页面的配置与内容（校验项目成员权限）", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long projectId = requireProjectId(args);
                    Long pageId = OaCapabilitySupport.longArg(args, "pageId", true);
                    if (pageId == null) {
                        throw new IllegalArgumentException("pageId 不能为空");
                    }
                    return gateway.getStudioPageDetail(ctx.tenantId(), ctx.userId(), ctx.admin(), projectId, pageId);
                });
    }

    @Bean
    WaCapabilityHandler studioPageCreate(ObjectProvider<OaActionGateway> gateways) {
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
                    return gateway.createStudioPage(ctx.tenantId(), ctx.userId(), projectId, name, width, height);
                });
    }

    @Bean
    WaCapabilityHandler studioProjectUpdate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"revision\":{\"type\":\"integer\",\"minimum\":0},\"projectName\":{\"type\":\"string\",\"maxLength\":200},"
                + "\"projectType\":{\"type\":\"string\",\"maxLength\":32},\"description\":{\"type\":\"string\",\"maxLength\":1000},"
                + "\"coverUrl\":{\"type\":\"string\",\"maxLength\":500}},"
                + "\"required\":[\"projectId\",\"revision\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.project.update", "更新设计项目", "更新设计项目名称、类型、描述或封面（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.updateStudioProject(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), requireIntArg(args, "revision", 0, Integer.MAX_VALUE),
                            presentText(args, "projectName", 200), presentText(args, "projectType", 32),
                            presentText(args, "description", 1000), presentText(args, "coverUrl", 500));
                });
    }

    @Bean
    WaCapabilityHandler studioPageUpdate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"pageId\":{\"type\":\"string\"},"
                + "\"revision\":{\"type\":\"integer\",\"minimum\":0},\"pageName\":{\"type\":\"string\",\"maxLength\":200},"
                + "\"width\":{\"type\":\"integer\",\"minimum\":100,\"maximum\":20000},"
                + "\"height\":{\"type\":\"integer\",\"minimum\":100,\"maximum\":20000},"
                + "\"background\":{\"type\":\"string\",\"maxLength\":255},\"content\":{\"type\":\"string\"}},"
                + "\"required\":[\"pageId\",\"revision\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.page.update", "保存设计页面", "保存页面名称、尺寸、背景或完整内容（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.updateStudioPage(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "pageId"), requireIntArg(args, "revision", 0, Integer.MAX_VALUE),
                            presentText(args, "pageName", 200), presentIntArg(args, "width", 100, 20000),
                            presentIntArg(args, "height", 100, 20000), presentText(args, "background", 255),
                            presentText(args, "content", 1_400_000));
                });
    }

    @Bean
    WaCapabilityHandler studioPagePatch(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"pageId\":{\"type\":\"string\"},"
                + "\"revision\":{\"type\":\"integer\",\"minimum\":0},\"upserts\":{\"type\":\"array\",\"items\":{\"type\":\"object\"}},"
                + "\"deletes\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"view\":{\"type\":\"object\"}},"
                + "\"required\":[\"pageId\",\"revision\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.page.patch", "差量保存设计页面", "按节点 id 合并页面补丁（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.patchStudioPage(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "pageId"), requireIntArg(args, "revision", 0, Integer.MAX_VALUE),
                            mapListValue(args, "upserts"), stringListValue(args, "deletes"), mapValue(args, "view"));
                });
    }

    @Bean
    WaCapabilityHandler studioVersionCreate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\"},\"versionLabel\":{\"type\":\"string\",\"maxLength\":255}},"
                + "\"required\":[\"projectId\",\"pageId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.version.create", "保存设计版本快照", "为当前页面内容创建版本快照（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.createStudioVersion(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), requireLongArg(args, "pageId"),
                            presentText(args, "versionLabel", 255));
                });
    }

    @Bean
    WaCapabilityHandler studioVersionRestore(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"versionId\":{\"type\":\"string\"}},"
                + "\"required\":[\"versionId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.version.restore", "恢复设计版本", "将页面内容恢复到指定版本（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.restoreStudioVersion(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "versionId"));
                });
    }

    @Bean
    WaCapabilityHandler studioCanvasList(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.canvas.list", "设计画布列表", "查询指定设计项目的画布（校验项目成员权限）",
                "设计系统", "READ", PAGE_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long projectId = requireProjectId(args);
                    int lim = OaCapabilitySupport.limit(args, 20);
                    return gateway.listStudioCanvases(ctx.tenantId(), ctx.userId(), ctx.admin(), projectId, lim);
                });
    }

    @Bean
    WaCapabilityHandler studioCanvasCreate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"canvasName\":{\"type\":\"string\",\"maxLength\":200},\"width\":{\"type\":\"integer\","
                + "\"minimum\":100,\"maximum\":20000},\"height\":{\"type\":\"integer\",\"minimum\":100,"
                + "\"maximum\":20000},\"background\":{\"type\":\"string\",\"maxLength\":10000}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.canvas.create", "新建设计画布", "在有权访问的设计项目中新建画布（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.createStudioCanvas(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireProjectId(args), presentText(args, "canvasName", 200),
                            presentIntArg(args, "width", 100, 20000), presentIntArg(args, "height", 100, 20000),
                            presentText(args, "background", 10000));
                });
    }

    @Bean
    WaCapabilityHandler studioCanvasUpdate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"canvasId\":{\"type\":\"string\"},"
                + "\"revision\":{\"type\":\"integer\",\"minimum\":0},\"canvasName\":{\"type\":\"string\","
                + "\"maxLength\":200},\"width\":{\"type\":\"integer\",\"minimum\":100,\"maximum\":20000},"
                + "\"height\":{\"type\":\"integer\",\"minimum\":100,\"maximum\":20000},\"background\":{\"type\":\"string\","
                + "\"maxLength\":10000}},\"required\":[\"canvasId\",\"revision\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.canvas.update", "更新设计画布", "更新画布名称、尺寸或背景（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.updateStudioCanvas(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "canvasId"), requireIntArg(args, "revision", 0, Integer.MAX_VALUE),
                            presentText(args, "canvasName", 200), presentIntArg(args, "width", 100, 20000),
                            presentIntArg(args, "height", 100, 20000), presentText(args, "background", 10000));
                });
    }

    @Bean
    WaCapabilityHandler studioCanvasSort(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"orders\":{\"type\":\"array\",\"items\":"
                + "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\"},\"sortOrder\":{\"type\":\"integer\"}},"
                + "\"required\":[\"id\",\"sortOrder\"]}}},\"required\":[\"orders\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.canvas.sort", "调整设计画布排序", "批量调整画布顺序（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    List<Map<String, Object>> orders = mapListValue(args, "orders");
                    if (orders == null || orders.isEmpty()) {
                        throw new IllegalArgumentException("orders 不能为空");
                    }
                    return gateway.sortStudioCanvas(ctx.tenantId(), ctx.userId(), ctx.admin(), orders);
                });
    }

    @Bean
    WaCapabilityHandler studioCanvasDelete(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.canvas.delete", "删除设计画布", "将画布移入回收站（写操作，需审批）",
                "设计系统", "WRITE", STUDIO_IDS_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.deleteStudioCanvas(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireStudioIds(args));
                });
    }

    @Bean
    WaCapabilityHandler studioComponentDetail(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"componentId\":{\"type\":\"string\"}},"
                + "\"required\":[\"componentId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.component.detail", "设计组件详情", "查看组件定义详情（校验项目成员权限）",
                "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.getStudioComponentDetail(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "componentId"));
                });
    }

    @Bean
    WaCapabilityHandler studioComponentCreate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"componentName\":{\"type\":\"string\",\"maxLength\":200},\"mainNodeId\":{\"type\":\"string\","
                + "\"maxLength\":64},\"description\":{\"type\":\"string\",\"maxLength\":1000},"
                + "\"variantValues\":{\"type\":\"string\",\"maxLength\":4000},\"propDefs\":{\"type\":\"string\","
                + "\"maxLength\":100000}},\"required\":[\"projectId\",\"componentName\",\"mainNodeId\"],"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("studio.component.create", "创建设计组件", "登记主组件定义（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.createStudioComponent(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireProjectId(args), OaCapabilitySupport.str(args, "componentName", true, 200),
                            OaCapabilitySupport.str(args, "mainNodeId", true, 64),
                            presentText(args, "description", 1000), presentText(args, "variantValues", 4000),
                            presentText(args, "propDefs", 100000));
                });
    }

    @Bean
    WaCapabilityHandler studioComponentUpdate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"componentId\":{\"type\":\"string\"},"
                + "\"componentName\":{\"type\":\"string\",\"maxLength\":200},\"mainNodeId\":{\"type\":\"string\","
                + "\"maxLength\":64},\"description\":{\"type\":\"string\",\"maxLength\":1000},"
                + "\"variantValues\":{\"type\":\"string\",\"maxLength\":4000},\"propDefs\":{\"type\":\"string\","
                + "\"maxLength\":100000}},\"required\":[\"componentId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.component.update", "更新设计组件", "更新组件名称、关联节点或定义（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.updateStudioComponent(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "componentId"), presentText(args, "componentName", 200),
                            presentText(args, "mainNodeId", 64), presentText(args, "description", 1000),
                            presentText(args, "variantValues", 4000), presentText(args, "propDefs", 100000));
                });
    }

    @Bean
    WaCapabilityHandler studioComponentDelete(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.component.delete", "删除设计组件", "逻辑删除组件定义（写操作，需审批）",
                "设计系统", "WRITE", STUDIO_IDS_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.deleteStudioComponent(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireStudioIds(args));
                });
    }

    @Bean
    WaCapabilityHandler studioAssetRegister(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"assetName\":{\"type\":\"string\",\"maxLength\":255},\"assetType\":{\"type\":\"string\","
                + "\"enum\":[\"image\",\"video\",\"font\",\"other\"]},\"mimeType\":{\"type\":\"string\","
                + "\"maxLength\":128},\"fileUrl\":{\"type\":\"string\",\"maxLength\":1000},"
                + "\"fileSize\":{\"type\":\"integer\",\"minimum\":0},\"width\":{\"type\":\"integer\","
                + "\"minimum\":0,\"maximum\":100000},\"height\":{\"type\":\"integer\",\"minimum\":0,"
                + "\"maximum\":100000}},\"required\":[\"projectId\",\"assetName\",\"fileUrl\"],"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("studio.asset.register", "登记设计素材", "登记素材引用元信息（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.registerStudioAsset(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireProjectId(args), OaCapabilitySupport.str(args, "assetName", true, 255),
                            presentText(args, "assetType", 16), presentText(args, "mimeType", 128),
                            OaCapabilitySupport.str(args, "fileUrl", true, 1000),
                            presentLongArg(args, "fileSize"), presentIntArg(args, "width", 0, 100000),
                            presentIntArg(args, "height", 0, 100000));
                });
    }

    @Bean
    WaCapabilityHandler studioAssetDelete(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.asset.delete", "删除设计素材", "逻辑删除素材登记（写操作，需审批）",
                "设计系统", "WRITE", STUDIO_IDS_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.deleteStudioAsset(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireStudioIds(args));
                });
    }

    @Bean
    WaCapabilityHandler studioTemplateList(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"scope\":{\"type\":\"string\",\"enum\":[\"page\",\"component\"]},"
                + "\"keyword\":{\"type\":\"string\",\"maxLength\":100},\"limit\":{\"type\":\"integer\","
                + "\"minimum\":1,\"maximum\":30}},\"additionalProperties\":false}";
        return new SimpleCapability("studio.template.list", "设计模板列表", "查询本地模板（租户级）",
                "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.listStudioTemplates(ctx.tenantId(), ctx.userId(),
                            presentText(args, "scope", 16), presentText(args, "keyword", 100),
                            OaCapabilitySupport.limit(args, 20));
                });
    }

    @Bean
    WaCapabilityHandler studioTemplateCreate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\",\"maxLength\":200},"
                + "\"scope\":{\"type\":\"string\",\"enum\":[\"page\",\"component\"]},"
                + "\"description\":{\"type\":\"string\",\"maxLength\":500},\"cover\":{\"type\":\"string\","
                + "\"maxLength\":500},\"content\":{\"type\":\"string\",\"maxLength\":1400000}},"
                + "\"required\":[\"name\",\"scope\",\"content\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.template.create", "另存设计模板", "将页面或组件内容另存为本地模板（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.createStudioTemplate(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            OaCapabilitySupport.str(args, "name", true, 200),
                            OaCapabilitySupport.str(args, "scope", true, 16),
                            presentText(args, "description", 500), presentText(args, "cover", 500),
                            OaCapabilitySupport.str(args, "content", true, 1_400_000));
                });
    }

    @Bean
    WaCapabilityHandler studioTemplateDelete(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.template.delete", "删除设计模板", "批量删除本地模板（写操作，需审批）",
                "设计系统", "WRITE", STUDIO_IDS_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.deleteStudioTemplate(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireStudioIds(args));
                });
    }

    @Bean
    WaCapabilityHandler studioTokenCollectionList(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.token.collection.list", "变量集合列表",
                "查询指定设计项目的变量集合（校验项目成员权限）", "设计系统", "READ", PAGE_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.listStudioTokenCollections(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireProjectId(args), OaCapabilitySupport.limit(args, 20));
                });
    }

    @Bean
    WaCapabilityHandler studioTokenCollectionCreate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"collectionName\":{\"type\":\"string\",\"maxLength\":200},\"modes\":{\"type\":\"string\","
                + "\"maxLength\":524288},\"tokens\":{\"type\":\"string\",\"maxLength\":524288}},"
                + "\"required\":[\"projectId\",\"collectionName\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.token.collection.create", "创建变量集合",
                "在有权访问的设计项目中创建变量集合（写操作，需审批）", "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.createStudioTokenCollection(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireProjectId(args), OaCapabilitySupport.str(args, "collectionName", true, 200),
                            presentText(args, "modes", 524288), presentText(args, "tokens", 524288));
                });
    }

    @Bean
    WaCapabilityHandler studioTokenCollectionUpdate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"collectionId\":{\"type\":\"string\"},"
                + "\"collectionName\":{\"type\":\"string\",\"maxLength\":200},\"modes\":{\"type\":\"string\","
                + "\"maxLength\":524288},\"tokens\":{\"type\":\"string\",\"maxLength\":524288}},"
                + "\"required\":[\"collectionId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.token.collection.update", "更新变量集合",
                "更新变量集合名称、模式或变量（写操作，需审批）", "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.updateStudioTokenCollection(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "collectionId"), presentText(args, "collectionName", 200),
                            presentText(args, "modes", 524288), presentText(args, "tokens", 524288));
                });
    }

    @Bean
    WaCapabilityHandler studioTokenCollectionDelete(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.token.collection.delete", "删除变量集合",
                "逻辑删除变量集合，内置只读集合拒绝删除（写操作，需审批）", "设计系统", "WRITE", STUDIO_IDS_SCHEMA,
                (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.deleteStudioTokenCollection(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireStudioIds(args));
                });
    }

    @Bean
    WaCapabilityHandler studioVariableList(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\",\"description\":\"可空；为空查询项目全局变量\"},"
                + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.variable.list", "设计变量列表",
                "查询项目全局变量或指定页面变量（校验项目成员权限）", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.listStudioVariables(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireProjectId(args), OaCapabilitySupport.longArg(args, "pageId", false),
                            OaCapabilitySupport.limit(args, 30));
                });
    }

    @Bean
    WaCapabilityHandler studioVariableSave(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\"},\"upserts\":{\"type\":\"array\",\"items\":{\"type\":\"object\"}},"
                + "\"deleteIds\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.variable.save", "批量保存设计变量",
                "批量新增、更新或删除变量（写操作，需审批）", "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.saveStudioVariables(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireProjectId(args), OaCapabilitySupport.longArg(args, "pageId", false),
                            mapListValue(args, "upserts"), stringListValue(args, "deleteIds"));
                });
    }

    @Bean
    WaCapabilityHandler studioEventList(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\",\"description\":\"可空；为空查询项目下全部事件\"},"
                + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.event.list", "设计事件列表",
                "查询项目或指定页面事件（校验项目成员权限）", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.listStudioEvents(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireProjectId(args), OaCapabilitySupport.longArg(args, "pageId", false),
                            OaCapabilitySupport.limit(args, 30));
                });
    }

    @Bean
    WaCapabilityHandler studioEventSave(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\"},\"upserts\":{\"type\":\"array\",\"items\":{\"type\":\"object\"}},"
                + "\"deleteIds\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}}},"
                + "\"required\":[\"projectId\",\"pageId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.event.save", "批量保存设计事件",
                "批量新增、更新或删除页面/组件事件（写操作，需审批）", "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.saveStudioEvents(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireProjectId(args), requireLongArg(args, "pageId"),
                            mapListValue(args, "upserts"), stringListValue(args, "deleteIds"));
                });
    }

    @Bean
    WaCapabilityHandler studioAiDraftList(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"pageId\":{\"type\":\"string\"},"
                + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":50}},"
                + "\"required\":[\"pageId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.ai.draft.list", "AI 生成草稿列表",
                "查询指定页面最近的 AI 生成草稿（校验项目成员权限）", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.listStudioAiDrafts(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "pageId"), OaCapabilitySupport.limit(args, 20));
                });
    }

    @Bean
    WaCapabilityHandler studioAiDraftDetail(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"draftId\":{\"type\":\"string\"}},"
                + "\"required\":[\"draftId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.ai.draft.detail", "AI 生成草稿详情",
                "查看 AI 草稿、结构化结果与差异预览", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.getStudioAiDraft(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "draftId"));
                });
    }

    @Bean
    WaCapabilityHandler studioAiDraftApply(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"draftId\":{\"type\":\"string\"},"
                + "\"revision\":{\"type\":\"integer\",\"minimum\":0},\"versionLabel\":{\"type\":\"string\","
                + "\"maxLength\":255}},\"required\":[\"draftId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.ai.draft.apply", "应用 AI 生成草稿",
                "人工确认后把草稿补丁应用到页面，并创建应用前后版本快照（写操作，需审批）",
                "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.applyStudioAiDraft(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "draftId"), presentIntArg(args, "revision", 0, Integer.MAX_VALUE),
                            presentText(args, "versionLabel", 255));
                });
    }

    @Bean
    WaCapabilityHandler studioAiDraftRollback(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"draftId\":{\"type\":\"string\"}},"
                + "\"required\":[\"draftId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.ai.draft.rollback", "回退 AI 生成草稿",
                "把已应用的 AI 草稿回退到应用前版本快照（写操作，需审批）", "设计系统", "WRITE", schema,
                (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.rollbackStudioAiDraft(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "draftId"));
                });
    }

    @Bean
    WaCapabilityHandler studioCommentList(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\",\"description\":\"页面ID，可空表示全项目评论\"}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.comment.list", "设计评论列表",
                "查询项目的评论与回复（校验项目成员权限）", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.listStudioComments(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), presentLongArg(args, "pageId"));
                });
    }

    @Bean
    WaCapabilityHandler studioCommentAdd(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\"},\"parentId\":{\"type\":\"string\"},"
                + "\"nodeId\":{\"type\":\"string\"},\"content\":{\"type\":\"string\",\"maxLength\":2000},"
                + "\"posX\":{\"type\":\"number\"},\"posY\":{\"type\":\"number\"},"
                + "\"resolved\":{\"type\":\"string\",\"enum\":[\"0\",\"1\"]}},"
                + "\"required\":[\"projectId\",\"pageId\",\"content\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.comment.add", "新增设计评论",
                "在页面上新增评论或回复（写操作，需审批）", "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.addStudioComment(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), requireLongArg(args, "pageId"),
                            presentLongArg(args, "parentId"), presentText(args, "nodeId", 64),
                            OaCapabilitySupport.str(args, "content", true, 2000),
                            decimalArg(args, "posX"), decimalArg(args, "posY"),
                            presentText(args, "resolved", 1));
                });
    }

    @Bean
    WaCapabilityHandler studioCommentUpdate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"commentId\":{\"type\":\"string\"},"
                + "\"content\":{\"type\":\"string\",\"maxLength\":2000},"
                + "\"resolved\":{\"type\":\"string\",\"enum\":[\"0\",\"1\"]}},"
                + "\"required\":[\"commentId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.comment.update", "更新设计评论",
                "修改评论内容或标记已解决（写操作，需审批）", "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.updateStudioComment(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "commentId"), presentText(args, "content", 2000),
                            presentText(args, "resolved", 1));
                });
    }

    @Bean
    WaCapabilityHandler studioCommentDelete(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"ids\":{\"type\":\"array\","
                + "\"items\":{\"type\":\"string\"},\"minItems\":1,\"maxItems\":100}},"
                + "\"required\":[\"ids\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.comment.delete", "删除设计评论",
                "批量删除评论，顶层评论会连带其回复（写操作，需审批）", "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.deleteStudioComments(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            longIdList(args, "ids"));
                });
    }

    @Bean
    WaCapabilityHandler studioCollabMemberList(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.collab.member.list", "设计协作成员列表",
                "查询项目成员及其协作角色（不暴露令牌/哈希）", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.listStudioCollabMembers(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"));
                });
    }

    @Bean
    WaCapabilityHandler studioCollabMemberRole(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"targetUserId\":{\"type\":\"string\"},"
                + "\"role\":{\"type\":\"string\",\"enum\":[\"editor\",\"commenter\",\"viewer\"]}},"
                + "\"required\":[\"projectId\",\"targetUserId\",\"role\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.collab.member.role", "修改协作成员角色",
                "修改项目成员协作角色，仅项目所有者/管理员可执行（写操作，需审批）", "设计系统", "WRITE", schema,
                (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.setStudioCollabMemberRole(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), OaCapabilitySupport.str(args, "targetUserId", true, 64),
                            OaCapabilitySupport.str(args, "role", true, 16));
                });
    }

    @Bean
    WaCapabilityHandler studioCollabShare(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"permission\":{\"type\":\"string\",\"enum\":[\"editor\",\"commenter\",\"viewer\"]}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.collab.share", "生成设计分享链接",
                "生成或重置项目分享令牌，仅项目所有者/管理员可执行（写操作，需审批）", "设计系统", "WRITE", schema,
                (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.createStudioShareLink(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), presentText(args, "permission", 16));
                });
    }

    @Bean
    WaCapabilityHandler studioViewGet(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\"}},"
                + "\"required\":[\"projectId\",\"pageId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.view.get", "读取设计视口",
                "读取当前员工在指定页面的视口位置与缩放（默认 0,0,1）", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.getStudioViewSession(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), requireLongArg(args, "pageId"));
                });
    }

    @Bean
    WaCapabilityHandler studioViewSave(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"pageId\":{\"type\":\"string\"},\"x\":{\"type\":\"number\"},\"y\":{\"type\":\"number\"},"
                + "\"zoom\":{\"type\":\"number\"}},"
                + "\"required\":[\"projectId\",\"pageId\",\"zoom\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.view.save", "保存设计视口",
                "保存当前员工的视口位置与缩放（写操作，需审批）", "设计系统", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.saveStudioViewSession(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), requireLongArg(args, "pageId"),
                            decimalArg(args, "x"), decimalArg(args, "y"), decimalArg(args, "zoom"));
                });
    }

    @Bean
    WaCapabilityHandler studioPreferenceUserList(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{},\"additionalProperties\":false}";
        return new SimpleCapability("studio.preference.user.list", "读取个人设计偏好",
                "读取当前员工的个人设计偏好（按租户与用户隔离）", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.listStudioUserPreferences(ctx.tenantId(), ctx.userId());
                });
    }

    @Bean
    WaCapabilityHandler studioPreferenceUserSave(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"preferences\":{\"type\":\"object\","
                + "\"additionalProperties\":{\"type\":\"string\"}}},"
                + "\"required\":[\"preferences\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.preference.user.save", "保存个人设计偏好",
                "增量保存当前员工的个人设计偏好，值为 null 表示删除（写操作，需审批）", "设计系统", "WRITE", schema,
                (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.saveStudioUserPreferences(ctx.tenantId(), ctx.userId(),
                            stringMapArg(args, "preferences"));
                });
    }

    @Bean
    WaCapabilityHandler studioPreferenceProjectList(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.preference.project.list", "读取项目设计偏好",
                "读取项目级设计偏好（校验项目成员权限）", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.listStudioProjectPreferences(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"));
                });
    }

    @Bean
    WaCapabilityHandler studioPreferenceProjectSave(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"preferences\":{\"type\":\"object\",\"additionalProperties\":{\"type\":\"string\"}}},"
                + "\"required\":[\"projectId\",\"preferences\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.preference.project.save", "保存项目设计偏好",
                "增量保存项目级设计偏好，值为 null 表示删除（写操作，需审批）", "设计系统", "WRITE", schema,
                (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.saveStudioProjectPreferences(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), stringMapArg(args, "preferences"));
                });
    }

    @Bean
    WaCapabilityHandler studioReleaseList(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"kind\":{\"type\":\"string\",\"enum\":[\"PUBLISH\",\"EXPORT\"]},"
                + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":50}},"
                + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.release.list", "设计发布/导出记录",
                "查询项目的发布与导出审计记录（不含快照大字段）", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.listStudioReleases(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), presentText(args, "kind", 16),
                            OaCapabilitySupport.limit(args, 20));
                });
    }

    @Bean
    WaCapabilityHandler studioReleaseDetail(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"releaseId\":{\"type\":\"string\"}},"
                + "\"required\":[\"releaseId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.release.detail", "设计发布/导出详情",
                "查看单条发布/导出记录及页面快照内容", "设计系统", "READ", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.getStudioRelease(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "releaseId"));
                });
    }

    @Bean
    WaCapabilityHandler studioReleaseCreate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\"},"
                + "\"kind\":{\"type\":\"string\",\"enum\":[\"PUBLISH\",\"EXPORT\"]},"
                + "\"releaseLabel\":{\"type\":\"string\",\"maxLength\":255},"
                + "\"pageId\":{\"type\":\"string\"}},"
                + "\"required\":[\"projectId\",\"kind\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.release.create", "创建设计发布/导出",
                "把项目页面快照固化为发布或导出记录并写入内容摘要与审计（写操作，需审批）", "设计系统", "WRITE", schema,
                (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.createStudioRelease(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "projectId"), OaCapabilitySupport.str(args, "kind", true, 16),
                            presentText(args, "releaseLabel", 255), presentLongArg(args, "pageId"));
                });
    }

    @Bean
    WaCapabilityHandler studioReleaseRollback(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"releaseId\":{\"type\":\"string\"}},"
                + "\"required\":[\"releaseId\"],\"additionalProperties\":false}";
        return new SimpleCapability("studio.release.rollback", "回退设计发布版本",
                "恢复到指定发布快照，回退前自动保存页面版本快照并追加审计记录（写操作，需审批）", "设计系统", "WRITE",
                schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    return gateway.rollbackStudioRelease(ctx.tenantId(), ctx.userId(), ctx.admin(),
                            requireLongArg(args, "releaseId"));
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
    WaCapabilityHandler studioComponentList(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.component.list", "设计组件列表", "查询指定设计项目的组件（校验项目成员权限）",
                "设计系统", "READ", PAGE_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long projectId = requireProjectId(args);
                    int lim = OaCapabilitySupport.limit(args, 20);
                    return gateway.listStudioComponents(ctx.tenantId(), ctx.userId(), ctx.admin(), projectId, lim);
                });
    }

    @Bean
    WaCapabilityHandler studioAssetList(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.asset.list", "设计素材列表", "查询指定设计项目的素材（校验项目成员权限）",
                "设计系统", "READ", PAGE_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long projectId = requireProjectId(args);
                    int lim = OaCapabilitySupport.limit(args, 20);
                    return gateway.listStudioAssets(ctx.tenantId(), ctx.userId(), ctx.admin(), projectId, lim);
                });
    }

    @Bean
    WaCapabilityHandler studioVersionList(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("studio.version.list", "设计版本列表", "查询指定设计项目的版本记录（校验项目成员权限）",
                "设计系统", "READ", PAGE_SCHEMA, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long projectId = requireProjectId(args);
                    int lim = OaCapabilitySupport.limit(args, 20);
                    return gateway.listStudioVersions(ctx.tenantId(), ctx.userId(), ctx.admin(), projectId, lim);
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
                                    + "AND (user_id = :uidText OR COALESCE(status::text, '1') NOT IN ('0', 'draft', 'DRAFT')) "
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

    private static java.math.BigDecimal decimalArg(Map<String, Object> args, String key) {
        Object raw = args == null ? null : args.get(key);
        if (raw == null || String.valueOf(raw).trim().isEmpty()) {
            return null;
        }
        try {
            java.math.BigDecimal value = new java.math.BigDecimal(String.valueOf(raw).trim());
            if (value.abs().compareTo(new java.math.BigDecimal("1000000000")) > 0) {
                throw new IllegalArgumentException(key + " 超出合理范围");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " 必须是数字");
        }
    }

    private static Map<String, String> stringMapArg(Map<String, Object> args, String key) {
        Object raw = args == null ? null : args.get(key);
        if (!(raw instanceof Map<?, ?> map) || map.isEmpty()) {
            throw new IllegalArgumentException(key + " 必须是非空对象");
        }
        if (map.size() > 100) {
            throw new IllegalArgumentException(key + " 最多 100 项");
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String k = String.valueOf(entry.getKey()).trim();
            if (k.isEmpty() || k.length() > 100) {
                throw new IllegalArgumentException(key + " 的键长度需在 1~100 之间");
            }
            Object v = entry.getValue();
            if (v == null) {
                out.put(k, null);
            } else {
                String text = String.valueOf(v);
                if (text.length() > 4000) {
                    throw new IllegalArgumentException(key + " 的值长度不能超过 4000");
                }
                out.put(k, text);
            }
        }
        return out;
    }

    private static List<Long> longIdList(Map<String, Object> args, String key) {
        Object raw = args == null ? null : args.get(key);
        if (!(raw instanceof List<?> list) || list.isEmpty() || list.size() > 100) {
            throw new IllegalArgumentException(key + " 必须是 1~100 个 ID 的数组");
        }
        List<Long> out = new java.util.ArrayList<>(list.size());
        for (Object item : list) {
            String text = item == null ? "" : String.valueOf(item).trim();
            if (!text.matches("\\d{1,20}")) {
                throw new IllegalArgumentException(key + " 包含非法 ID");
            }
            out.add(Long.parseLong(text));
        }
        return out;
    }

    private static Long requireLongArg(Map<String, Object> args, String key) {
        Long value = OaCapabilitySupport.longArg(args, key, true);
        if (value == null) {
            throw new IllegalArgumentException(key + " 不能为空");
        }
        return value;
    }

    private static int requireIntArg(Map<String, Object> args, String key, int min, int max) {
        Integer value = presentIntArg(args, key, min, max);
        if (value == null) {
            throw new IllegalArgumentException(key + " 不能为空");
        }
        return value;
    }

    private static String presentText(Map<String, Object> args, String key, int max) {
        if (args == null || !args.containsKey(key) || args.get(key) == null) {
            return null;
        }
        return OaCapabilitySupport.str(args, key, false, max);
    }

    private static Integer presentIntArg(Map<String, Object> args, String key, int min, int max) {
        if (args == null || !args.containsKey(key) || args.get(key) == null) {
            return null;
        }
        Object raw = args.get(key);
        int value;
        if (raw instanceof Number number) {
            value = number.intValue();
        } else {
            String text = String.valueOf(raw).trim();
            if (!text.matches("-?\\d+")) {
                throw new IllegalArgumentException(key + " 必须是整数");
            }
            try {
                value = Integer.parseInt(text);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(key + " 超出整数范围");
            }
        }
        if (value < min || value > max) {
            throw new IllegalArgumentException(key + " 必须在 " + min + " 到 " + max + " 之间");
        }
        return value;
    }

    private static java.util.List<Map<String, Object>> mapListValue(Map<String, Object> args, String key) {
        Object raw = args == null ? null : args.get(key);
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof java.util.List<?> list)) {
            throw new IllegalArgumentException(key + " 必须是数组");
        }
        java.util.List<Map<String, Object>> out = new java.util.ArrayList<>(list.size());
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException(key + " 的元素必须是对象");
            }
            Map<String, Object> copy = new java.util.LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                copy.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            out.add(copy);
        }
        return out;
    }

    private static java.util.List<String> stringListValue(Map<String, Object> args, String key) {
        Object raw = args == null ? null : args.get(key);
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof java.util.List<?> list)) {
            throw new IllegalArgumentException(key + " 必须是数组");
        }
        java.util.List<String> out = new java.util.ArrayList<>(list.size());
        for (Object item : list) {
            if (item == null || String.valueOf(item).isBlank()) {
                throw new IllegalArgumentException(key + " 的元素不能为空");
            }
            out.add(String.valueOf(item).trim());
        }
        return out;
    }

    private static Map<String, Object> mapValue(Map<String, Object> args, String key) {
        Object raw = args == null ? null : args.get(key);
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException(key + " 必须是对象");
        }
        Map<String, Object> copy = new java.util.LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            copy.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return copy;
    }

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OA 写操作网关未装配，请确认部署在 server 模块");
        }
        return gateway;
    }

    private static Long presentLongArg(Map<String, Object> args, String key) {
        if (args == null || !args.containsKey(key) || args.get(key) == null) {
            return null;
        }
        Object raw = args.get(key);
        if (raw instanceof Number number) {
            return number.longValue();
        }
        String text = String.valueOf(raw).trim();
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " 必须是整数");
        }
    }

    private static List<String> requireStudioIds(Map<String, Object> args) {
        List<String> ids = stringListValue(args, "ids");
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("ids 不能为空");
        }
        return ids;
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

    private static final String PAGE_SCHEMA = "{\"type\":\"object\",\"properties\":{\"projectId\":{\"type\":\"string\","
            + "\"description\":\"设计项目ID\"},\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30}},"
            + "\"required\":[\"projectId\"],\"additionalProperties\":false}";
}