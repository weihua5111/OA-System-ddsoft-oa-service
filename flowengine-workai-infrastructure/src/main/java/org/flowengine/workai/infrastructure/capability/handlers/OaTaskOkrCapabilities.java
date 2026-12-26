package org.flowengine.workai.infrastructure.capability.handlers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
 * 协作任务与 OKR 的 AI 读写能力。20261228-chenweihua：
 * 任务按负责人/创建人/成员、OKR 按负责人/创建人/公开/协同人过滤，写操作均需审批。
 */
@Configuration
public class OaTaskOkrCapabilities {

    private static final String LIST = "{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\","
            + "\"description\":\"关键词，可空\"},\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,"
            + "\"description\":\"最多返回条数，默认10\"}},\"additionalProperties\":false}";
    private static final String ID = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\","
            + "\"description\":\"记录数字ID\"}},\"required\":[\"id\"],\"additionalProperties\":false}";
    private static final String TASK_SCOPE = " AND (t.owner_id = :uid OR t.creator_id = :uid "
            + "OR t.create_by::text = :uidText OR EXISTS (SELECT 1 FROM collab_task_member m WHERE m.task_id = t.id "
            + "AND m.user_id = :uid AND COALESCE(m.del_flag, '0') = '0'))";
    private static final String TASK_OWNER = " AND (t.owner_id = :uid OR t.creator_id = :uid OR t.create_by::text = :uidText)";
    private static final String OKR_SCOPE = " AND (o.owner_id = :uid OR o.create_by::text = :uidText "
            + "OR COALESCE(o.is_public, '0') = '1' OR EXISTS (SELECT 1 FROM fe_okr_objective_collaborator c "
            + "WHERE c.objective_id = o.id AND c.user_id = :uid AND COALESCE(c.del_flag, '0') = '0'))";
    private static final String OKR_OWNER = " AND (o.owner_id = :uid OR o.create_by::text = :uidText)";

    // ==================== 协作任务 ====================

    @Bean
    WaCapabilityHandler taskCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"title\":{\"type\":\"string\","
                + "\"description\":\"任务标题，不超过300字\"},\"description\":{\"type\":\"string\","
                + "\"description\":\"任务描述，可空\"},\"priority\":{\"type\":\"integer\",\"minimum\":1,"
                + "\"maximum\":4,\"description\":\"优先级 1-4，默认2\"},\"ownerId\":{\"type\":\"string\","
                + "\"description\":\"负责人员工ID，可空\"},\"dueDate\":{\"type\":\"string\","
                + "\"description\":\"截止时间 yyyy-MM-dd HH:mm，可空\"},\"projectId\":{\"type\":\"string\","
                + "\"description\":\"关联项目ID，可空\"}},\"required\":[\"title\"],\"additionalProperties\":false}";
        return new SimpleCapability("task.create", "创建协作任务",
                "以当前员工身份创建协作任务（写操作，需审批）", "任务", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String title = OaCapabilitySupport.str(args, "title", true, 300);
                    String description = OaCapabilitySupport.str(args, "description", false, 5000);
                    Integer priority = args.containsKey("priority") && args.get("priority") != null
                            ? OaCapabilitySupport.intArg(args, "priority", 2, 1,4) : null;
                    Long ownerId = OaCapabilitySupport.longArg(args, "ownerId", false);
                    Long projectId = OaCapabilitySupport.longArg(args, "projectId", false);
                    String dueDate = OaCapabilitySupport.str(args, "dueDate", false, 40);
                    return gateway.createCollabTask(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), title, description, priority,
                            ownerId, dueDate, projectId);
                });
    }

    @Bean
    WaCapabilityHandler taskAssign(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"taskId\":{\"type\":\"string\","
                + "\"description\":\"任务ID\"},\"executorId\":{\"type\":\"string\",\"description\":\"执行人ID\"},"
                + "\"executorName\":{\"type\":\"string\",\"description\":\"执行人姓名，可空\"}},"
                + "\"required\":[\"taskId\",\"executorId\"],\"additionalProperties\":false}";
        return new SimpleCapability("task.assign", "分派协作任务",
                "由任务协作者分派负责人（写操作，需审批）", "任务", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long taskId = OaCapabilitySupport.longArg(args, "taskId", true);
                    Long executorId = OaCapabilitySupport.longArg(args, "executorId", true);
                    String executorName = OaCapabilitySupport.str(args, "executorName", false, 100);
                    return gateway.assignCollabTask(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), taskId, executorId, executorName);
                });
    }

    @Bean
    WaCapabilityHandler taskComplete(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"taskId\":{\"type\":\"string\","
                + "\"description\":\"任务ID\"},\"confirmed\":{\"type\":\"boolean\","
                + "\"description\":\"人工确认完成任务，必须为 true\"}},"
                + "\"required\":[\"taskId\"],\"additionalProperties\":false}";
        return new SimpleCapability("task.complete", "完成协作任务",
                "由任务协作者在人工确认后完成协作任务（写操作，需审批）", "任务", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long taskId = OaCapabilitySupport.longArg(args, "taskId", true);
                    if (!Boolean.TRUE.equals(args.get("confirmed"))) {
                        throw new IllegalArgumentException("完成协作任务必须显式人工确认（confirmed=true）");
                    }
                    return gateway.completeCollabTask(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), taskId);
                });
    }

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OA 写操作网关未装配，请确认部署在 server 模块");
        }
        return gateway;
    }

    @Bean
    WaCapabilityHandler taskDetail(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"任务ID\"}},"
                + "\"required\":[\"id\"],\"additionalProperties\":false}";
        return new SimpleCapability("task.detail", "任务详情",
                "查看可见任务详情（负责人/创建人/成员）", "任务", "READ", schema, (ctx, args) -> {
                    Long id = requireId(args);
                    List<Map<String, Object>> rows = jdbc.query("SELECT t.id, t.task_no, t.title, t.description, t.type, "
                                    + "t.status, t.priority, t.progress, t.risk_level, t.plan_start, t.plan_end, "
                                    + "t.due_date, t.project_id, t.owner_id, COALESCE(NULLIF(u.nick_name, ''), "
                                    + "u.user_name) AS owner_name, t.creator_id, t.create_time, t.update_time "
                                    + "FROM collab_task t LEFT JOIN sys_user u ON u.user_id = t.owner_id "
                                    + "WHERE t.id = :id AND t.tenant_id = :t AND COALESCE(t.del_flag, 0) = 0" + TASK_SCOPE,
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("taskId", String.valueOf(rs.getLong("id")),
                                            "taskNo", rs.getString("task_no"), "title", rs.getString("title"),
                                            "description", rs.getString("description"), "type", rs.getString("type"),
                                            "status", rs.getObject("status"),
                                            "statusName", OaCapabilitySupport.taskStatusName(rs.getObject("status")),
                                            "priority", rs.getObject("priority"),
                                            "progress", rs.getObject("progress"),
                                            "riskLevel", rs.getString("risk_level"),
                                            "planStart", OaCapabilitySupport.fmtTimestamp(rs.getObject("plan_start")),
                                            "planEnd", OaCapabilitySupport.fmtTimestamp(rs.getObject("plan_end")),
                                            "dueDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("due_date")),
                                            "projectId", OaCapabilitySupport.objStr(rs.getObject("project_id")),
                                            "ownerName", rs.getString("owner_name"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time")),
                                            "updateTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("update_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("任务不存在或无权访问：" + id);
                    }
                    return rows.get(0);
                });
    }

    @Bean
    WaCapabilityHandler taskUpdate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"任务ID\"},"
                + "\"title\":{\"type\":\"string\",\"description\":\"新标题，可空\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"新描述，可空\"},"
                + "\"status\":{\"type\":\"integer\",\"description\":\"新状态，可空\"},"
                + "\"priority\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":4,\"description\":\"优先级，可空\"},"
                + "\"progress\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":100,\"description\":\"进度，可空\"},"
                + "\"dueDate\":{\"type\":\"string\",\"description\":\"截止时间 yyyy-MM-dd HH:mm，可空\"}},"
                + "\"required\":[\"id\"],\"additionalProperties\":false}";
        return new SimpleCapability("task.update", "更新任务",
                "由负责人或创建人更新任务信息（写操作，需审批）", "任务", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    String title = OaCapabilitySupport.str(args, "title", false, 300);
                    String desc = OaCapabilitySupport.str(args, "description", false, 5000);
                    Integer status = args.containsKey("status")
                            ? OaCapabilitySupport.intArg(args, "status", 1, 0, 20) : null;
                    Integer priority = args.containsKey("priority")
                            ? OaCapabilitySupport.intArg(args, "priority", 2, 1, 4) : null;
                    Integer progress = args.containsKey("progress")
                            ? OaCapabilitySupport.intArg(args, "progress", 0, 0, 100) : null;
                    LocalDateTime due = OaCapabilitySupport.dateTime(args, "dueDate", false);
                    return gateway.updateTask(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), id, title, desc, status, priority,
                            progress, due == null ? null : due.toString());
                });
    }

    @Bean
    WaCapabilityHandler taskStatusUpdate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"任务ID\"},"
                + "\"status\":{\"type\":\"integer\",\"description\":\"目标状态（领域 9 态）：1 草稿、2 待开始、3 进行中、"
                + "4 待提交、5 待验收、6 已完成、7 已暂停、8 已取消、9 已结束(作废)\",\"minimum\":1,\"maximum\":9},"
                + "\"reason\":{\"type\":\"string\",\"description\":\"变更原因，可空\"}},"
                + "\"required\":[\"id\",\"status\"],\"additionalProperties\":false}";
        return new SimpleCapability("task.status.update", "更新任务状态",
                "按任务状态机更新任务状态（写操作，需审批）；流转合法性、完成时间与进度由领域服务处理",
                "任务", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    int status = OaCapabilitySupport.intArg(args, "status", 0, 1, 9);
                    if (status < 1 || status > 9) {
                        throw new IllegalArgumentException("status 必须是 1～9 的领域状态编码");
                    }
                    String reason = OaCapabilitySupport.str(args, "reason", false, 200);
                    Map<String, Object> out = gateway.updateTaskStatus(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), id, status,
                            reason.isEmpty() ? null : reason);
                    out.put("updated", true);
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler taskDelete(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("task.delete", "删除任务", "由创建人删除任务（写操作，需审批）", "任务",
                "WRITE", ID, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    return gateway.deleteTask(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), id);
                });
    }

    @Bean
    WaCapabilityHandler taskCommentList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("task.comment.list", "任务评论", "查询任务评论/进展记录", "任务", "READ", ID,
                (ctx, args) -> {
                    Long id = requireId(args);
                    requireTask(jdbc, ctx, id);
                    var rows = jdbc.query("SELECT id, parent_id, type, content, user_name, create_time FROM collab_task_comment "
                                    + "WHERE task_id = :id AND tenant_id = :t AND COALESCE(del_flag, 0) = 0 "
                                    + "ORDER BY create_time DESC NULLS LAST, id DESC LIMIT 50",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("commentId", String.valueOf(rs.getLong("id")),
                                            "parentId", OaCapabilitySupport.objStr(rs.getObject("parent_id")),
                                            "type", rs.getString("type"), "content", rs.getString("content"),
                                            "userName", rs.getString("user_name"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler taskCommentAdd(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"taskId\":{\"type\":\"string\",\"description\":\"任务ID\"},"
                + "\"content\":{\"type\":\"string\",\"description\":\"评论内容\"}},"
                + "\"required\":[\"taskId\",\"content\"],\"additionalProperties\":false}";
        return new SimpleCapability("task.comment.add", "添加任务评论", "在可见任务下发表评论（写操作，需审批）",
                "任务", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long taskId = OaCapabilitySupport.longArg(args, "taskId", true);
                    String content = OaCapabilitySupport.str(args, "content", true, 5000);
                    requireTask(jdbc, ctx, taskId);
                    return gateway.addTaskComment(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), taskId, content);
                });
    }

    @Bean
    WaCapabilityHandler taskChecklistList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("task.checklist.list", "任务检查项", "查询任务检查项列表", "任务", "READ", ID,
                (ctx, args) -> {
                    Long id = requireId(args);
                    requireTask(jdbc, ctx, id);
                    var rows = jdbc.query("SELECT id, title, checked, sort_order, due_date FROM collab_task_checklist "
                                    + "WHERE task_id = :id AND tenant_id = :t AND COALESCE(del_flag, 0) = 0 "
                                    + "ORDER BY sort_order NULLS LAST, id",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("itemId", String.valueOf(rs.getLong("id")),
                                            "title", rs.getString("title"), "checked", rs.getObject("checked"),
                                            "sortOrder", rs.getObject("sort_order"),
                                            "dueDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("due_date"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler taskChecklistAdd(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"taskId\":{\"type\":\"string\",\"description\":\"任务ID\"},"
                + "\"title\":{\"type\":\"string\",\"description\":\"检查项标题，不超过255字（与库列宽一致）\"},"
                + "\"subTaskId\":{\"type\":\"string\",\"description\":\"关联的直接子任务ID（必填，只能挂本任务的直接子任务）\"},"
                + "\"checkCycle\":{\"type\":\"string\",\"description\":\"检查周期 DAILY/WEEKLY/BIWEEKLY/MONTHLY/ONCE，可空，默认 WEEKLY\"},"
                + "\"dueDate\":{\"type\":\"string\",\"description\":\"截止日期 yyyy-MM-dd，可空\"}},"
                + "\"required\":[\"taskId\",\"title\",\"subTaskId\"],\"additionalProperties\":false}";
        return new SimpleCapability("task.checklist.add", "新增任务检查项",
                "为可见任务添加检查项（写操作，需审批）", "任务", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long taskId = OaCapabilitySupport.longArg(args, "taskId", true);
                    // collab_task_checklist.title 是 varchar(255)，能力层按列宽收口
                    String title = OaCapabilitySupport.str(args, "title", true, 255);
                    Long subTaskId = OaCapabilitySupport.longArg(args, "subTaskId", true);
                    String checkCycle = OaCapabilitySupport.str(args, "checkCycle", false, 20);
                    LocalDate due = OaCapabilitySupport.date(args, "dueDate", false);
                    requireTask(jdbc, ctx, taskId);
                    return gateway.addTaskCheckItem(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), taskId, title, subTaskId,
                            checkCycle.isEmpty() ? null : checkCycle, due == null ? null : due.toString());
                });
    }

    @Bean
    WaCapabilityHandler taskChecklistToggle(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"itemId\":{\"type\":\"string\",\"description\":\"检查项ID\"}},"
                + "\"required\":[\"itemId\"],\"additionalProperties\":false}";
        return new SimpleCapability("task.checklist.toggle", "切换任务检查项",
                "勾选/取消勾选任务检查项（写操作，需审批）", "任务", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long itemId = OaCapabilitySupport.longArg(args, "itemId", true);
                    return gateway.toggleTaskCheckItem(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), itemId);
                });
    }

    @Bean
    WaCapabilityHandler taskMemberList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("task.member.list", "任务成员", "查询任务成员列表", "任务", "READ", ID,
                (ctx, args) -> {
                    Long id = requireId(args);
                    requireTask(jdbc, ctx, id);
                    var rows = jdbc.query("SELECT id, user_id, user_name, role_type, create_time FROM collab_task_member "
                                    + "WHERE task_id = :id AND tenant_id = :t AND COALESCE(del_flag, 0) = 0 ORDER BY id",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("memberId", String.valueOf(rs.getLong("id")),
                                            "userId", rs.getObject("user_id"), "userName", rs.getString("user_name"),
                                            "roleType", rs.getObject("role_type"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler taskMemberAdd(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"taskId\":{\"type\":\"string\",\"description\":\"任务ID\"},"
                + "\"userId\":{\"type\":\"string\",\"description\":\"用户ID\"}},"
                + "\"required\":[\"taskId\",\"userId\"],\"additionalProperties\":false}";
        return new SimpleCapability("task.member.add", "添加任务成员",
                "由负责人或创建人添加任务成员（写操作，需审批）", "任务", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long taskId = OaCapabilitySupport.longArg(args, "taskId", true);
                    Long userId = OaCapabilitySupport.longArg(args, "userId", true);
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM collab_task t WHERE t.id = :id AND t.tenant_id = :t "
                                    + "AND COALESCE(t.del_flag, 0) = 0" + TASK_OWNER,
                            OaCapabilitySupport.params(ctx).addValue("id", taskId), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("任务不存在或仅负责人/创建人可添加成员：" + taskId);
                    }
                    List<String> names = jdbc.query("SELECT COALESCE(NULLIF(nick_name, ''), user_name) FROM sys_user "
                                    + "WHERE user_id = :u AND tenant_id = :t AND del_flag = '0'",
                            OaCapabilitySupport.params(ctx).addValue("u", userId), (rs, i) -> rs.getString(1));
                    if (names.isEmpty()) {
                        throw new IllegalArgumentException("用户不存在或不属于当前租户：" + userId);
                    }
                    Long exists = jdbc.queryForObject("SELECT count(*) FROM collab_task_member WHERE task_id = :tid "
                                    + "AND user_id = :u AND COALESCE(del_flag, 0) = 0",
                            OaCapabilitySupport.params(ctx).addValue("tid", taskId).addValue("u", userId), Long.class);
                    if (exists != null && exists > 0) {
                        return OaCapabilitySupport.mapOf("taskId", String.valueOf(taskId),
                                "userId", String.valueOf(userId), "added", false);
                    }
                    return gateway.addTaskMember(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), taskId, userId);
                });
    }

    // ==================== OKR ====================

    @Bean
    WaCapabilityHandler okrDetail(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("okr.detail", "目标详情",
                "查看当前用户可见 OKR 目标及关键结果", "OKR", "READ", ID, (ctx, args) -> {
                    Long id = requireId(args);
                    List<Map<String, Object>> rows = jdbc.query("SELECT o.id, o.cycle_id, c.cycle_name, o.objective_no, "
                                    + "o.title, o.description, o.level, o.progress, o.status, o.is_public, "
                                    + "COALESCE(NULLIF(u.nick_name, ''), u.user_name) AS owner_name, o.create_time "
                                    + "FROM fe_okr_objective o LEFT JOIN fe_okr_cycle c ON c.id = o.cycle_id "
                                    + "AND c.tenant_id = o.tenant_id LEFT JOIN sys_user u ON u.user_id = o.owner_id "
                                    + "WHERE o.id = :id AND o.tenant_id = :t AND COALESCE(o.del_flag, '0') = '0'" + OKR_SCOPE,
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("objectiveId", String.valueOf(rs.getLong("id")),
                                            "cycleId", OaCapabilitySupport.objStr(rs.getObject("cycle_id")),
                                            "cycleName", rs.getString("cycle_name"),
                                            "objectiveNo", rs.getString("objective_no"),
                                            "title", rs.getString("title"),
                                            "description", rs.getString("description"),
                                            "level", rs.getString("level"), "progress", rs.getObject("progress"),
                                            "status", rs.getString("status"), "isPublic", rs.getObject("is_public"),
                                            "ownerName", rs.getString("owner_name"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    if (rows.isEmpty()) {
                        throw new IllegalArgumentException("目标不存在或无权访问：" + id);
                    }
                    List<Map<String, Object>> krs = jdbc.query("SELECT id, kr_no, title, unit, start_value, "
                                    + "target_value, current_value, progress, confidence, status FROM fe_okr_key_result "
                                    + "WHERE objective_id = :id AND tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "ORDER BY sort_order NULLS LAST, id",
                            OaCapabilitySupport.params(ctx).addValue("id", id), (rs, i) ->
                                    OaCapabilitySupport.mapOf("krId", String.valueOf(rs.getLong("id")),
                                            "krNo", rs.getString("kr_no"), "title", rs.getString("title"),
                                            "unit", rs.getString("unit"), "startValue", rs.getObject("start_value"),
                                            "targetValue", rs.getObject("target_value"),
                                            "currentValue", rs.getObject("current_value"),
                                            "progress", rs.getObject("progress"),
                                            "confidence", rs.getObject("confidence"), "status", rs.getString("status")));
                    Map<String, Object> out = new LinkedHashMap<>(rows.get(0));
                    out.put("keyResults", krs);
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler okrUpdate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\",\"description\":\"目标ID\"},"
                + "\"title\":{\"type\":\"string\",\"description\":\"新标题，可空\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"新描述，可空\"},"
                + "\"status\":{\"type\":\"string\",\"description\":\"状态，可空\"},"
                + "\"progress\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":100,\"description\":\"进度，可空\"}},"
                + "\"required\":[\"id\"],\"additionalProperties\":false}";
        return new SimpleCapability("okr.update", "更新目标",
                "由目标负责人更新目标信息（写操作，需审批）", "OKR", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    String title = OaCapabilitySupport.str(args, "title", false, 300);
                    String desc = OaCapabilitySupport.str(args, "description", false, 5000);
                    String status = OaCapabilitySupport.str(args, "status", false, 32);
                    Integer progress = args.containsKey("progress")
                            ? OaCapabilitySupport.intArg(args, "progress", 0, 0, 100) : null;
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_okr_objective o WHERE o.id = :id "
                                    + "AND o.tenant_id = :t AND COALESCE(o.del_flag, '0') = '0'" + OKR_OWNER,
                            OaCapabilitySupport.params(ctx).addValue("id", id), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("目标不存在或仅负责人可更新：" + id);
                    }
                    return gateway.updateOkrObjective(ctx.tenantId(), ctx.userId(), id, title, desc, status, progress);
                });
    }

    @Bean
    WaCapabilityHandler okrDelete(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("okr.delete", "删除目标", "由目标负责人删除目标（写操作，需审批）", "OKR",
                "WRITE", ID, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long id = requireId(args);
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_okr_objective o WHERE o.id = :id "
                                    + "AND o.tenant_id = :t AND COALESCE(o.del_flag, '0') = '0'" + OKR_OWNER,
                            OaCapabilitySupport.params(ctx).addValue("id", id), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("目标不存在或仅负责人可删除：" + id);
                    }
                    return gateway.deleteOkrObjective(ctx.tenantId(), ctx.userId(), id);
                });
    }

    @Bean
    WaCapabilityHandler okrKeyResultList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"objectiveId\":{\"type\":\"string\",\"description\":\"目标ID\"}},"
                + "\"required\":[\"objectiveId\"],\"additionalProperties\":false}";
        return new SimpleCapability("okr.kr.list", "关键结果列表", "查询目标下的关键结果（KR）", "OKR", "READ", schema,
                (ctx, args) -> {
                    Long objectiveId = OaCapabilitySupport.longArg(args, "objectiveId", true);
                    requireObjective(jdbc, ctx, objectiveId);
                    var rows = jdbc.query("SELECT id, kr_no, title, description, metric_type, unit, start_value, "
                                    + "target_value, current_value, progress, confidence, status FROM fe_okr_key_result "
                                    + "WHERE objective_id = :oid AND tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "ORDER BY sort_order NULLS LAST, id",
                            OaCapabilitySupport.params(ctx).addValue("oid", objectiveId), (rs, i) ->
                                    OaCapabilitySupport.mapOf("krId", String.valueOf(rs.getLong("id")),
                                            "krNo", rs.getString("kr_no"), "title", rs.getString("title"),
                                            "description", rs.getString("description"),
                                            "metricType", rs.getString("metric_type"), "unit", rs.getString("unit"),
                                            "startValue", rs.getObject("start_value"),
                                            "targetValue", rs.getObject("target_value"),
                                            "currentValue", rs.getObject("current_value"),
                                            "progress", rs.getObject("progress"),
                                            "confidence", rs.getObject("confidence"), "status", rs.getString("status")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler okrKeyResultCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"objectiveId\":{\"type\":\"string\",\"description\":\"目标ID\"},"
                + "\"title\":{\"type\":\"string\",\"description\":\"KR 标题\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"说明，可空\"},"
                + "\"unit\":{\"type\":\"string\",\"description\":\"单位，可空\"},"
                + "\"startValue\":{\"type\":\"number\",\"description\":\"起始值，默认0\"},"
                + "\"targetValue\":{\"type\":\"number\",\"description\":\"目标值，默认100\"},"
                + "\"currentValue\":{\"type\":\"number\",\"description\":\"当前值，默认0\"}},"
                + "\"required\":[\"objectiveId\",\"title\"],\"additionalProperties\":false}";
        return new SimpleCapability("okr.kr.create", "新增关键结果",
                "为目标新增关键结果（写操作，需审批）", "OKR", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long objectiveId = OaCapabilitySupport.longArg(args, "objectiveId", true);
                    String title = OaCapabilitySupport.str(args, "title", true, 300);
                    String desc = OaCapabilitySupport.str(args, "description", false, 5000);
                    String unit = OaCapabilitySupport.str(args, "unit", false, 32);
                    double start = OaCapabilitySupport.numArg(args, "startValue", 0);
                    double target = OaCapabilitySupport.numArg(args, "targetValue", 100);
                    double current = OaCapabilitySupport.numArg(args, "currentValue", 0);
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_okr_objective o "
                                    + "WHERE o.id = :id AND o.tenant_id = :t AND COALESCE(o.del_flag, '0') = '0'" + OKR_OWNER,
                            OaCapabilitySupport.params(ctx).addValue("id", objectiveId), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("目标不存在或仅负责人可添加 KR：" + objectiveId);
                    }
                    return gateway.createOkrKeyResult(ctx.tenantId(), ctx.userId(), objectiveId, title, desc, unit,
                            BigDecimal.valueOf(start), BigDecimal.valueOf(target), BigDecimal.valueOf(current));
                });
    }

    @Bean
    WaCapabilityHandler okrKeyResultUpdate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"krId\":{\"type\":\"string\",\"description\":\"KR ID\"},"
                + "\"title\":{\"type\":\"string\",\"description\":\"新标题，可空\"},"
                + "\"currentValue\":{\"type\":\"number\",\"description\":\"当前值，可空\"},"
                + "\"status\":{\"type\":\"string\",\"description\":\"状态，可空\"},"
                + "\"confidence\":{\"type\":\"string\",\"enum\":[\"on_track\",\"at_risk\",\"off_track\"],"
                + "\"description\":\"信心枚举码 on_track/at_risk/off_track，可空；库列是 varchar(16)，不要传数值\"}},"
                + "\"required\":[\"krId\"],\"additionalProperties\":false}";
        return new SimpleCapability("okr.kr.update", "更新关键结果",
                "由目标负责人更新 KR 当前值、进度或状态（写操作，需审批）", "OKR", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long krId = OaCapabilitySupport.longArg(args, "krId", true);
                    String title = OaCapabilitySupport.str(args, "title", false, 300);
                    String status = OaCapabilitySupport.str(args, "status", false, 32);
                    Double cur = args.containsKey("currentValue")
                            ? OaCapabilitySupport.numArg(args, "currentValue", 0) : null;
                    String confidence = OaCapabilitySupport.str(args, "confidence", false, 16);
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_okr_key_result k "
                                    + "JOIN fe_okr_objective o ON o.id = k.objective_id AND o.tenant_id = k.tenant_id "
                                    + "WHERE k.id = :kid AND k.tenant_id = :t AND COALESCE(k.del_flag, '0') = '0' "
                                    + "AND COALESCE(o.del_flag, '0') = '0'" + OKR_OWNER,
                            OaCapabilitySupport.params(ctx).addValue("kid", krId), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("KR 不存在或仅目标负责人可更新：" + krId);
                    }
                    return gateway.updateOkrKeyResult(ctx.tenantId(), ctx.userId(), krId, title,
                            cur == null ? null : BigDecimal.valueOf(cur), status,
                            confidence.isEmpty() ? null : confidence);
                });
    }

    @Bean
    WaCapabilityHandler okrCycleList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("okr.cycle.list", "OKR 周期", "查询租户 OKR 周期及当前周期", "OKR", "READ",
                "{\"type\":\"object\",\"properties\":{},\"additionalProperties\":false}", (ctx, args) -> {
                    var rows = jdbc.query("SELECT id, cycle_name, cycle_type, start_date, end_date, status, is_current "
                                    + "FROM fe_okr_cycle WHERE tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                                    + "ORDER BY is_current DESC, start_date DESC NULLS LAST, id DESC LIMIT 30",
                            OaCapabilitySupport.params(ctx), (rs, i) -> OaCapabilitySupport.mapOf(
                                    "cycleId", String.valueOf(rs.getLong("id")),
                                    "cycleName", rs.getString("cycle_name"),
                                    "cycleType", rs.getString("cycle_type"),
                                    "startDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("start_date")),
                                    "endDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("end_date")),
                                    "status", rs.getString("status"), "isCurrent", rs.getObject("is_current")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler okrCheckinList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"objectiveId\":{\"type\":\"string\",\"description\":\"目标ID，可空\"},"
                + "\"krId\":{\"type\":\"string\",\"description\":\"KR ID，可空\"},\"limit\":{\"type\":\"integer\","
                + "\"minimum\":1,\"maximum\":30,\"description\":\"最多返回条数，默认10\"}},\"additionalProperties\":false}";
        return new SimpleCapability("okr.checkin.list", "OKR 进展记录",
                "查询目标或 KR 的打卡/进展记录", "OKR", "READ", schema, (ctx, args) -> {
                    Long oid = OaCapabilitySupport.longArg(args, "objectiveId", false);
                    Long kid = OaCapabilitySupport.longArg(args, "krId", false);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    if (oid != null) {
                        requireObjective(jdbc, ctx, oid);
                    }
                    var rows = jdbc.query("SELECT c.id, c.objective_id, c.key_result_id, c.checkin_date, c.current_value, "
                                    + "c.confidence, c.progress_desc, COALESCE(NULLIF(u.nick_name, ''), u.user_name) AS owner_name "
                                    + "FROM fe_okr_checkin c LEFT JOIN sys_user u ON u.user_id = c.owner_id "
                                    + "WHERE c.tenant_id = :t AND COALESCE(c.del_flag, '0') = '0' "
                                    + "AND EXISTS (SELECT 1 FROM fe_okr_objective o WHERE o.id = c.objective_id "
                                    + "AND o.tenant_id = :t AND COALESCE(o.del_flag, '0') = '0'" + OKR_SCOPE + ") "
                                    // 显式 CAST：oid/kid 可空时 JDBC 绑定 NULL 无类型，PostgreSQL 会报
                                    // 「could not determine data type of parameter」，必须给出目标类型。
                                    + "AND (CAST(:oid AS BIGINT) IS NULL OR c.objective_id = :oid) "
                                    + "AND (CAST(:kid AS BIGINT) IS NULL OR c.key_result_id = :kid) "
                                    + "ORDER BY c.checkin_date DESC NULLS LAST, c.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("oid", oid).addValue("kid", kid).addValue("lim", lim),
                            (rs, i) -> OaCapabilitySupport.mapOf("checkinId", String.valueOf(rs.getLong("id")),
                                    "objectiveId", OaCapabilitySupport.objStr(rs.getObject("objective_id")),
                                    "krId", OaCapabilitySupport.objStr(rs.getObject("key_result_id")),
                                    "checkinDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("checkin_date")),
                                    "currentValue", rs.getObject("current_value"),
                                    "confidence", rs.getObject("confidence"),
                                    "progressDesc", rs.getString("progress_desc"),
                                    "ownerName", rs.getString("owner_name")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler okrCheckinCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"krId\":{\"type\":\"string\",\"description\":\"KR ID\"},"
                + "\"currentValue\":{\"type\":\"number\",\"description\":\"当前值\"},"
                + "\"confidence\":{\"type\":\"string\",\"enum\":[\"on_track\",\"at_risk\",\"off_track\"],"
                + "\"description\":\"信心枚举码 on_track/at_risk/off_track，可空，缺省 on_track；库列是 varchar(16)，不要传数值\"},"
                + "\"progressDesc\":{\"type\":\"string\",\"description\":\"进展说明，可空\"},"
                + "\"planId\":{\"type\":\"string\",\"description\":\"关联行动计划ID，可空；该 KR 下已有计划时必填\"},"
                + "\"taskId\":{\"type\":\"string\",\"description\":\"关联任务ID，可空\"}},"
                + "\"required\":[\"krId\",\"currentValue\"],\"additionalProperties\":false}";
        return new SimpleCapability("okr.checkin.create", "新增 OKR 进展",
                "为本人负责的 KR 记录进展并同步当前值与进度（写操作，需审批）", "OKR", "WRITE", schema,
                (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long krId = OaCapabilitySupport.longArg(args, "krId", true);
                    double cur = OaCapabilitySupport.numArg(args, "currentValue", 0);
                    String confidence = OaCapabilitySupport.str(args, "confidence", false, 16);
                    String desc = OaCapabilitySupport.str(args, "progressDesc", false, 2000);
                    Long planId = OaCapabilitySupport.longArg(args, "planId", false);
                    Long taskId = OaCapabilitySupport.longArg(args, "taskId", false);
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_okr_key_result k JOIN fe_okr_objective o "
                                    + "ON o.id = k.objective_id AND o.tenant_id = k.tenant_id WHERE k.id = :kid "
                                    + "AND k.tenant_id = :t AND COALESCE(k.del_flag, '0') = '0' "
                                    + "AND COALESCE(o.del_flag, '0') = '0'" + OKR_OWNER,
                            OaCapabilitySupport.params(ctx).addValue("kid", krId), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("KR 不存在或仅目标负责人可打卡：" + krId);
                    }
                    return gateway.createOkrCheckin(ctx.tenantId(), ctx.userId(), krId,
                            BigDecimal.valueOf(cur), confidence.isEmpty() ? null : confidence, desc, planId, taskId);
                });
    }

    @Bean
    WaCapabilityHandler okrReviewList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("okr.review.list", "OKR 复盘", "查询本人或共享的 OKR 复盘记录", "OKR", "READ",
                LIST, (ctx, args) -> {
                    String kw = OaCapabilitySupport.str(args, "keyword", false, 100);
                    int lim = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT r.id, r.cycle_id, r.objective_id, r.title, r.summary, "
                                    + "r.good_points, r.bad_points, r.status, r.is_shared, r.create_time "
                                    + "FROM fe_okr_review r WHERE r.tenant_id = :t AND COALESCE(r.del_flag, '0') = '0' "
                                    + "AND (r.owner_id = :uid OR r.create_by::text = :uidText OR COALESCE(r.is_shared, '0') = '1') "
                                    + "AND (:kw = '' OR r.title ILIKE :like) ORDER BY r.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", kw).addValue("like", "%" + kw + "%")
                                    .addValue("lim", lim), (rs, i) -> OaCapabilitySupport.mapOf(
                                            "reviewId", String.valueOf(rs.getLong("id")),
                                            "cycleId", OaCapabilitySupport.objStr(rs.getObject("cycle_id")),
                                            "objectiveId", OaCapabilitySupport.objStr(rs.getObject("objective_id")),
                                            "title", rs.getString("title"), "summary", rs.getString("summary"),
                                            "goodPoints", rs.getString("good_points"),
                                            "badPoints", rs.getString("bad_points"),
                                            "status", rs.getString("status"), "isShared", rs.getObject("is_shared"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler okrPlanList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"objectiveId\":{\"type\":\"string\",\"description\":\"目标ID\"}},"
                + "\"required\":[\"objectiveId\"],\"additionalProperties\":false}";
        return new SimpleCapability("okr.plan.list", "OKR 行动计划", "查询目标下的行动计划", "OKR", "READ", schema,
                (ctx, args) -> {
                    Long oid = OaCapabilitySupport.longArg(args, "objectiveId", true);
                    requireObjective(jdbc, ctx, oid);
                    // fe_okr_plan 实表没有 status / progress 列（计划表的列见 DDL：id, kr_id, objective_id,
                    // cycle_id, title, description, start_date, end_date, owner_id, dept_id, sort_order ...），
                    // 旧 SQL 选了不存在的列导致 PostgreSQL 直接报 column does not exist。
                    var rows = jdbc.query("SELECT p.id, p.kr_id, p.title, p.description, p.start_date, p.end_date, "
                                    + "p.owner_id FROM fe_okr_plan p WHERE p.objective_id = :oid "
                                    + "AND p.tenant_id = :t AND COALESCE(p.del_flag, '0') = '0' ORDER BY p.sort_order NULLS LAST, p.id",
                            OaCapabilitySupport.params(ctx).addValue("oid", oid), (rs, i) ->
                                    OaCapabilitySupport.mapOf("planId", String.valueOf(rs.getLong("id")),
                                            "krId", OaCapabilitySupport.objStr(rs.getObject("kr_id")),
                                            "title", rs.getString("title"), "description", rs.getString("description"),
                                            "startDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("start_date")),
                                            "endDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("end_date")),
                                            "ownerId", OaCapabilitySupport.objStr(rs.getObject("owner_id"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler okrPlanCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{\"objectiveId\":{\"type\":\"string\",\"description\":\"目标ID\"},"
                + "\"krId\":{\"type\":\"string\",\"description\":\"关联 KR ID（必填，计划必须挂在关键结果下）\"},"
                + "\"title\":{\"type\":\"string\",\"description\":\"行动计划标题，不超过200字\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"说明，可空，不超过1000字\"},"
                + "\"startDate\":{\"type\":\"string\",\"description\":\"开始日期 yyyy-MM-dd，可空\"},"
                + "\"endDate\":{\"type\":\"string\",\"description\":\"结束日期 yyyy-MM-dd，可空\"},"
                + "\"tasks\":{\"type\":\"array\",\"minItems\":1,\"description\":\"支撑任务，至少一条\","
                + "\"items\":{\"type\":\"object\",\"properties\":{\"title\":{\"type\":\"string\",\"description\":\"任务标题\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"任务描述，可空\"},"
                + "\"ownerId\":{\"type\":\"string\",\"description\":\"负责人员工ID，可空（缺省取 KR 负责人）\"},"
                + "\"deptId\":{\"type\":\"string\",\"description\":\"部门ID，可空（缺省取 KR 部门）\"},"
                + "\"planStart\":{\"type\":\"string\",\"description\":\"计划开始 yyyy-MM-dd HH:mm，可空\"},"
                + "\"planEnd\":{\"type\":\"string\",\"description\":\"计划结束 yyyy-MM-dd HH:mm，可空\"},"
                + "\"projectId\":{\"type\":\"string\",\"description\":\"关联项目ID，可空\"}},"
                + "\"required\":[\"title\"],\"additionalProperties\":false}}},"
                + "\"required\":[\"objectiveId\",\"krId\",\"title\",\"tasks\"],\"additionalProperties\":false}";
        return new SimpleCapability("okr.plan.create", "新增行动计划",
                "为目标新增行动计划（写操作，需审批）", "OKR", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    Long oid = OaCapabilitySupport.longArg(args, "objectiveId", true);
                    Long krId = OaCapabilitySupport.longArg(args, "krId", true);
                    // 与库列宽对齐：fe_okr_plan.title varchar(200)、description varchar(1000)。
                    // 能力层放得更宽只会让超长内容先过 schema、再被领域拒绝，错误信息晚一层。
                    String title = OaCapabilitySupport.str(args, "title", true, 200);
                    String desc = OaCapabilitySupport.str(args, "description", false, 1000);
                    LocalDate start = OaCapabilitySupport.date(args, "startDate", false);
                    LocalDate end = OaCapabilitySupport.date(args, "endDate", false);
                    Object rawTasks = args.get("tasks");
                    if (!(rawTasks instanceof List<?> rawList) || rawList.isEmpty()) {
                        throw new IllegalArgumentException("tasks 至少需要一条支撑任务");
                    }
                    List<Map<String, Object>> tasks = new ArrayList<>();
                    for (Object raw : rawList) {
                        if (!(raw instanceof Map<?, ?> rawMap)) {
                            throw new IllegalArgumentException("tasks 的每一项必须是对象");
                        }
                        Map<String, Object> task = new LinkedHashMap<>();
                        for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                            task.put(String.valueOf(entry.getKey()), entry.getValue());
                        }
                        OaCapabilitySupport.str(task, "title", true, 300);
                        tasks.add(task);
                    }
                    Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_okr_objective o "
                                    + "WHERE o.id = :id AND o.tenant_id = :t AND COALESCE(o.del_flag, '0') = '0'" + OKR_OWNER,
                            OaCapabilitySupport.params(ctx).addValue("id", oid), Long.class);
                    if (cnt == null || cnt == 0) {
                        throw new IllegalArgumentException("目标不存在或仅负责人可添加行动计划：" + oid);
                    }
                    return gateway.createOkrPlan(ctx.tenantId(), ctx.userId(), oid, krId, title, desc,
                            start == null ? null : start.toString(), end == null ? null : end.toString(), tasks);
                });
    }

    private static void requireTask(NamedParameterJdbcTemplate jdbc, CapabilityContext ctx, Long taskId) {
        Long cnt = jdbc.queryForObject("SELECT count(*) FROM collab_task t WHERE t.id = :id AND t.tenant_id = :t "
                        + "AND COALESCE(t.del_flag, 0) = 0" + TASK_SCOPE,
                OaCapabilitySupport.params(ctx).addValue("id", taskId), Long.class);
        if (cnt == null || cnt == 0) {
            throw new IllegalArgumentException("任务不存在或无权访问：" + taskId);
        }
    }

    private static void requireObjective(NamedParameterJdbcTemplate jdbc, CapabilityContext ctx, Long objectiveId) {
        Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_okr_objective o WHERE o.id = :id AND o.tenant_id = :t "
                        + "AND COALESCE(o.del_flag, '0') = '0'" + OKR_SCOPE,
                OaCapabilitySupport.params(ctx).addValue("id", objectiveId), Long.class);
        if (cnt == null || cnt == 0) {
            throw new IllegalArgumentException("目标不存在或无权访问：" + objectiveId);
        }
    }

    private static Long requireId(Map<String, Object> args) {
        Long id = OaCapabilitySupport.longArg(args, "id", true);
        if (id == null) {
            throw new IllegalArgumentException("id 不能为空");
        }
        return id;
    }
}