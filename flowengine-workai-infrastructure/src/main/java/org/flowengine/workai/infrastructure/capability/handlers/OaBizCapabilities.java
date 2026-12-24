package org.flowengine.workai.infrastructure.capability.handlers;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** 业务域能力：任务、客户、项目、OKR、考勤与请假查询，以及任务/客户/OKR 创建。 */
@Configuration
public class OaBizCapabilities {

    private static final String LIMIT_SCHEMA = "{\"type\":\"object\",\"properties\":{\"limit\":{\"type\":\"integer\","
            + "\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},\"additionalProperties\":false}";

    @Bean
    WaCapabilityHandler taskList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"keyword\":{\"type\":\"string\",\"description\":\"任务标题关键词，可空\"},"
                + "\"limit\":{\"type\":\"integer\",\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("task.list", "我的任务",
                "查询当前员工负责或创建的任务（编号、标题、状态、优先级、进度、截止时间）",
                "任务", "READ", schema, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    int limit = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT id, task_no, title, description, status, priority, progress, "
                                    + "due_date, project_id, create_time FROM collab_task WHERE tenant_id = :t "
                                    + "AND del_flag = 0 AND (owner_id = :uid OR creator_id = :uid) "
                                    + "AND (:kw = '' OR title ILIKE :like) "
                                    + "ORDER BY create_time DESC NULLS LAST, id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%").addValue("lim", limit), (rs, i) -> {
                                Object projectId = rs.getObject("project_id");
                                return OaCapabilitySupport.mapOf("taskId", String.valueOf(rs.getLong("id")),
                                        "taskNo", rs.getString("task_no"),
                                        "title", rs.getString("title"),
                                        "description", rs.getString("description"),
                                        "status", rs.getInt("status"),
                                        "statusName", OaCapabilitySupport.taskStatusName(rs.getObject("status")),
                                        "priority", rs.getInt("priority"),
                                        "progress", rs.getInt("progress"),
                                        "dueDate", OaCapabilitySupport.fmtTimestamp(rs.getObject("due_date")),
                                        "projectId", projectId == null ? null : String.valueOf(projectId),
                                        "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time")));
                            });
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler crmCustomerList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"keyword\":{\"type\":\"string\",\"description\":\"客户名称关键词，可空\"},"
                + "\"limit\":{\"type\":\"integer\",\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("crm.customer.list", "客户查询",
                "查询当前员工负责的客户及公海客户（客户编号、名称、状态、星级、行业、负责人）",
                "客户", "READ", schema, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    int limit = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT id, customer_no, customer_name, status, level, industry, "
                                    + "owner_name, create_time FROM fe_crm_customer WHERE tenant_id = :t "
                                    + "AND del_flag = '0' AND COALESCE(is_trash, '0') = '0' "
                                    + "AND (owner_id = :uid OR is_public = '1') "
                                    + "AND (:kw = '' OR customer_name ILIKE :like) "
                                    + "ORDER BY create_time DESC NULLS LAST, id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%").addValue("lim", limit), (rs, i) ->
                                    OaCapabilitySupport.mapOf("customerId", String.valueOf(rs.getLong("id")),
                                            "customerNo", rs.getString("customer_no"),
                                            "customerName", rs.getString("customer_name"),
                                            "status", rs.getString("status"),
                                            "level", rs.getInt("level"),
                                            "industry", rs.getString("industry"),
                                            "ownerName", rs.getString("owner_name"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler crmCustomerCreate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"customerName\":{\"type\":\"string\",\"description\":\"客户名称，不超过200字\"},"
                + "\"customerType\":{\"type\":\"string\",\"description\":\"enterprise 或 individual，默认 enterprise\"},"
                + "\"industry\":{\"type\":\"string\",\"description\":\"所属行业，可空\"},"
                + "\"contactPhone\":{\"type\":\"string\",\"description\":\"首次联系电话，可空\"},"
                + "\"remark\":{\"type\":\"string\",\"description\":\"备注，可空\"}},"
                + "\"required\":[\"customerName\"],\"additionalProperties\":false}";
        return new SimpleCapability("crm.customer.create", "新建客户",
                "以当前员工身份新建一条私有客户资料（写操作，需要审批）",
                "客户", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String name = OaCapabilitySupport.str(args, "customerName", true, 200);
                    String type = OaCapabilitySupport.str(args, "customerType", false, 32);
                    if (type.isEmpty()) {
                        type = "enterprise";
                    }
                    if (!type.equals("enterprise") && !type.equals("individual")) {
                        throw new IllegalArgumentException("customerType 仅支持 enterprise 或 individual");
                    }
                    String industry = OaCapabilitySupport.str(args, "industry", false, 64);
                    String phone = OaCapabilitySupport.str(args, "contactPhone", false, 32);
                    String remark = OaCapabilitySupport.str(args, "remark", false, 1000);
                    return gateway.createCrmCustomer(ctx.tenantId(), ctx.userId(), name, type, industry, phone,
                            remark);
                });
    }

    @Bean
    WaCapabilityHandler projectList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"keyword\":{\"type\":\"string\",\"description\":\"项目名称关键词，可空\"},"
                + "\"limit\":{\"type\":\"integer\",\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("project.list", "项目查询",
                "查询当前员工负责或参与的项目（编号、名称、状态、进度、计划起止日期）",
                "项目", "READ", schema, (ctx, args) -> {
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    String uid = OaCapabilitySupport.userId(ctx);
                    int limit = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT p.id, p.project_code, p.project_key, p.name, p.status, p.progress, "
                                    + "p.planned_start, p.planned_end, p.manager_name FROM pm_project p "
                                    + "WHERE p.tenant_id = :t AND p.del_flag = '0' "
                                    + "AND (p.manager_id = :uid OR p.create_by = :uidText OR EXISTS ("
                                    + "SELECT 1 FROM pm_member m WHERE m.project_id = p.id AND m.user_id = :uid "
                                    + "AND m.del_flag = '0')) AND (:kw = '' OR p.name ILIKE :like) "
                                    + "ORDER BY p.create_time DESC NULLS LAST, p.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("uidText", uid).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%").addValue("lim", limit), (rs, i) ->
                                    OaCapabilitySupport.mapOf("projectId", String.valueOf(rs.getLong("id")),
                                            "projectCode", rs.getString("project_code"),
                                            "projectKey", rs.getString("project_key"),
                                            "name", rs.getString("name"),
                                            "status", rs.getString("status"),
                                            "progress", rs.getInt("progress"),
                                            "plannedStart", OaCapabilitySupport.fmtTimestamp(rs.getObject("planned_start")),
                                            "plannedEnd", OaCapabilitySupport.fmtTimestamp(rs.getObject("planned_end")),
                                            "managerName", rs.getString("manager_name")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler okrObjectiveList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"limit\":{\"type\":\"integer\","
                + "\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},\"additionalProperties\":false}";
        return new SimpleCapability("okr.objective.list", "我的 OKR 目标",
                "查询当前员工负责或公开的 OKR 目标（标题、周期、层级、进度、状态）",
                "OKR", "READ", schema, (ctx, args) -> {
                    int limit = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT o.id, o.title, o.cycle_id, c.cycle_name, o.level, o.progress, "
                                    + "o.status, o.objective_type, o.create_time FROM fe_okr_objective o "
                                    + "LEFT JOIN fe_okr_cycle c ON c.id = o.cycle_id WHERE o.tenant_id = :t "
                                    + "AND o.del_flag = '0' AND (o.owner_id = :uid OR o.is_public = '1') "
                                    + "ORDER BY o.create_time DESC NULLS LAST, o.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("lim", limit), (rs, i) ->
                                    OaCapabilitySupport.mapOf("objectiveId", String.valueOf(rs.getLong("id")),
                                            "title", rs.getString("title"),
                                            "cycleId", String.valueOf(rs.getLong("cycle_id")),
                                            "cycleName", rs.getString("cycle_name"),
                                            "level", rs.getInt("level"),
                                            "progress", rs.getInt("progress"),
                                            "status", rs.getString("status"),
                                            "objectiveType", rs.getString("objective_type"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler okrObjectiveCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"title\":{\"type\":\"string\",\"description\":\"目标标题，不超过500字\"},"
                + "\"description\":{\"type\":\"string\",\"description\":\"目标描述，可空\"},"
                + "\"cycleId\":{\"type\":\"string\",\"description\":\"OKR周期ID，不传则取当前进行中周期\"},"
                + "\"weight\":{\"type\":\"number\",\"minimum\":0,\"maximum\":100,\"description\":\"权重 0-100，默认0\"}},"
                + "\"required\":[\"title\"],\"additionalProperties\":false}";
        return new SimpleCapability("okr.objective.create", "新建 OKR 目标",
                "以当前员工身份在当前周期下创建一个草稿 OKR 目标（写操作，需要审批）",
                "OKR", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String title = OaCapabilitySupport.str(args, "title", true, 500);
                    String description = OaCapabilitySupport.str(args, "description", false, 5000);
                    Long cycleId = OaCapabilitySupport.longArg(args, "cycleId", false);
                    if (cycleId == null) {
                        List<Long> cycles = jdbc.query("SELECT id FROM fe_okr_cycle WHERE tenant_id = :t "
                                        + "AND del_flag = '0' AND status = 'active' "
                                        + "ORDER BY (is_current = '1') DESC, start_date DESC LIMIT 1",
                                OaCapabilitySupport.params(ctx), (rs, i) -> rs.getLong("id"));
                        if (cycles.isEmpty()) {
                            throw new IllegalArgumentException("未找到进行中的 OKR 周期，请先创建或传入 cycleId");
                        }
                        cycleId = cycles.get(0);
                    } else {
                        Long cnt = jdbc.queryForObject("SELECT count(*) FROM fe_okr_cycle WHERE id = :cid "
                                        + "AND tenant_id = :t AND del_flag = '0'",
                                OaCapabilitySupport.params(ctx).addValue("cid", cycleId), Long.class);
                        if (cnt == null || cnt == 0) {
                            throw new IllegalArgumentException("OKR 周期不存在或不属于当前租户：" + cycleId);
                        }
                    }
                    BigDecimal weight = weightArg(args);
                    return gateway.createOkrObjective(ctx.tenantId(), ctx.userId(), ctx.deptId(), cycleId,
                            title, description, weight);
                });
    }

    @Bean
    WaCapabilityHandler hrAttendanceList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"startDate\":{\"type\":\"string\",\"description\":\"起始日期 yyyy-MM-dd，可空\"},"
                + "\"endDate\":{\"type\":\"string\",\"description\":\"结束日期 yyyy-MM-dd，可空\"},"
                + "\"limit\":{\"type\":\"integer\",\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("hr.attendance.list", "我的考勤记录",
                "查询当前员工指定日期范围的每日考勤汇总（日期、状态、工时、迟到早退分钟）",
                "考勤", "READ", schema, (ctx, args) -> {
                    var start = OaCapabilitySupport.date(args, "startDate", false);
                    var end = OaCapabilitySupport.date(args, "endDate", false);
                    int limit = OaCapabilitySupport.limit(args, 10);
                    MapSqlParameterSource p = OaCapabilitySupport.params(ctx).addValue("lim", limit);
                    StringBuilder sql = new StringBuilder("SELECT work_date, status, work_hours, late_minutes, "
                            + "early_minutes, remark FROM hr_attendance_daily WHERE user_id = :uid "
                            + "AND tenant_id = :t AND del_flag = '0'");
                    if (start != null) {
                        sql.append(" AND work_date >= :start");
                        p.addValue("start", Date.valueOf(start));
                    }
                    if (end != null) {
                        sql.append(" AND work_date <= :end");
                        p.addValue("end", Date.valueOf(end));
                    }
                    sql.append(" ORDER BY work_date DESC LIMIT :lim");
                    var rows = jdbc.query(sql.toString(), p, (rs, i) ->
                                    OaCapabilitySupport.mapOf("workDate", OaCapabilitySupport.objStr(rs.getObject("work_date")),
                                            "status", rs.getString("status"),
                                            "workHours", rs.getBigDecimal("work_hours"),
                                            "lateMinutes", rs.getInt("late_minutes"),
                                            "earlyMinutes", rs.getInt("early_minutes"),
                                            "remark", rs.getString("remark")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler hrLeaveList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("hr.leave.list", "我的请假记录",
                "查询当前员工最近提交的请假单据（假期类型、起止时间、时长、审批状态）",
                "考勤", "READ", LIMIT_SCHEMA, (ctx, args) -> {
                    int limit = OaCapabilitySupport.limit(args, 10);
                    var rows = jdbc.query("SELECT r.id, t.name AS leave_type, r.start_time, r.end_time, r.hours, "
                                    + "r.reason, r.approval_status, r.create_time FROM hr_att_request r "
                                    + "LEFT JOIN hr_leave_type t ON t.id = r.leave_type_id WHERE r.user_id = :uid "
                                    + "AND r.tenant_id = :t AND r.del_flag = '0' AND r.kind = 'leave' "
                                    + "ORDER BY r.create_time DESC NULLS LAST, r.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("lim", limit), (rs, i) ->
                                    OaCapabilitySupport.mapOf("requestId", String.valueOf(rs.getLong("id")),
                                            "leaveType", rs.getString("leave_type"),
                                            "startTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("start_time")),
                                            "endTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("end_time")),
                                            "hours", rs.getBigDecimal("hours"),
                                            "reason", rs.getString("reason"),
                                            "approvalStatus", rs.getString("approval_status"),
                                            "createTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("create_time"))));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler hrLeaveBalanceList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"year\":{\"type\":\"integer\","
                + "\"description\":\"年度，默认当前年\",\"minimum\":2000,\"maximum\":2100}},\"additionalProperties\":false}";
        return new SimpleCapability("hr.leave.balance.list", "我的假期余额",
                "查询当前员工指定年度的假期余额（额度、已用、冻结、剩余）",
                "考勤", "READ", schema, (ctx, args) -> {
                    int year = OaCapabilitySupport.intArg(args, "year", LocalDateTime.now().getYear(), 2000, 2100);
                    var rows = jdbc.query("SELECT t.name AS leave_type, b.year, b.quota, b.used, b.frozen, "
                                    + "(b.quota - b.used - b.frozen) AS remaining FROM hr_leave_balance b "
                                    + "LEFT JOIN hr_leave_type t ON t.id = b.leave_type_id WHERE b.user_id = :uid "
                                    + "AND b.tenant_id = :t AND b.del_flag = '0' AND b.year = :yr "
                                    + "ORDER BY t.name ASC NULLS LAST, b.id ASC LIMIT 30",
                            OaCapabilitySupport.params(ctx).addValue("yr", year), (rs, i) ->
                                    OaCapabilitySupport.mapOf("leaveType", rs.getString("leave_type"),
                                            "year", rs.getInt("year"),
                                            "quota", rs.getBigDecimal("quota"),
                                            "used", rs.getBigDecimal("used"),
                                            "frozen", rs.getBigDecimal("frozen"),
                                            "remaining", rs.getBigDecimal("remaining")));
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

    /** OKR 权重：未传交给领域取默认 0；越界（不在 0-100）由领域显式拒绝，能力层不再静默钳制。 */
    private static BigDecimal weightArg(Map<String, Object> args) {
        Object v = args == null ? null : args.get("weight");
        if (v == null || String.valueOf(v).trim().isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("weight 必须是数字");
        }
    }
}