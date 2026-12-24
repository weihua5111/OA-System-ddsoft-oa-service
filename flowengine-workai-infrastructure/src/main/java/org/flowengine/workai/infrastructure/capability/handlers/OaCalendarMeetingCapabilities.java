package org.flowengine.workai.infrastructure.capability.handlers;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** 日程与会议中心能力：查我的日程/会议，创建个人日程/会议草稿。 */
@Configuration
public class OaCalendarMeetingCapabilities {

    @Bean
    WaCapabilityHandler calendarEventList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"startDate\":{\"type\":\"string\",\"description\":\"起始日期 yyyy-MM-dd，可空\"},"
                + "\"endDate\":{\"type\":\"string\",\"description\":\"结束日期 yyyy-MM-dd，可空\"},"
                + "\"limit\":{\"type\":\"integer\",\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},"
                + "\"additionalProperties\":false}";
        return new SimpleCapability("calendar.event.list", "我的日程",
                "查询当前员工的个人日程（标题、起止时间、地点、是否全天）",
                "日程", "READ", schema, (ctx, args) -> {
                    LocalDate start = OaCapabilitySupport.date(args, "startDate", false);
                    LocalDate end = OaCapabilitySupport.date(args, "endDate", false);
                    int limit = OaCapabilitySupport.limit(args, 10);
                    MapSqlParameterSource p = OaCapabilitySupport.params(ctx).addValue("lim", limit);
                    StringBuilder sql = new StringBuilder("SELECT id, title, content, start_time, end_time, event_type, "
                            + "location, all_day FROM fe_oa_calendar_event WHERE user_id = :uid AND del_flag = '0'");
                    if (start != null) {
                        sql.append(" AND start_time >= :start");
                        p.addValue("start", Timestamp.valueOf(start.atStartOfDay()));
                    }
                    if (end != null) {
                        sql.append(" AND start_time < :end");
                        p.addValue("end", Timestamp.valueOf(end.plusDays(1).atStartOfDay()));
                    }
                    sql.append(" ORDER BY start_time ASC, id ASC LIMIT :lim");
                    var rows = jdbc.query(sql.toString(), p, (rs, i) ->
                            OaCapabilitySupport.mapOf("eventId", String.valueOf(rs.getLong("id")),
                                    "title", rs.getString("title"),
                                    "content", rs.getString("content"),
                                    "startTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("start_time")),
                                    "endTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("end_time")),
                                    "eventType", rs.getString("event_type"),
                                    "location", rs.getString("location"),
                                    "allDay", rs.getBoolean("all_day")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler calendarEventCreate(ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"title\":{\"type\":\"string\",\"description\":\"日程标题，不超过200字\"},"
                + "\"startTime\":{\"type\":\"string\",\"description\":\"开始时间 yyyy-MM-dd HH:mm\"},"
                + "\"endTime\":{\"type\":\"string\",\"description\":\"结束时间 yyyy-MM-dd HH:mm，可空\"},"
                + "\"content\":{\"type\":\"string\",\"description\":\"日程内容，可空\"},"
                + "\"location\":{\"type\":\"string\",\"description\":\"地点，可空\"},"
                + "\"allDay\":{\"type\":\"boolean\",\"description\":\"是否全天，默认否\"}},"
                + "\"required\":[\"title\",\"startTime\"],\"additionalProperties\":false}";
        return new SimpleCapability("calendar.event.create", "创建个人日程",
                "以当前员工身份创建一条个人日程（写操作，需要审批）",
                "日程", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String title = OaCapabilitySupport.str(args, "title", true, 200);
                    LocalDateTime start = OaCapabilitySupport.dateTime(args, "startTime", true);
                    LocalDateTime end = OaCapabilitySupport.dateTime(args, "endTime", false);
                    if (end != null && !end.isAfter(start)) {
                        throw new IllegalArgumentException("endTime 必须晚于 startTime");
                    }
                    String startText = OaCapabilitySupport.str(args, "startTime", true, 32);
                    String endText = OaCapabilitySupport.str(args, "endTime", false, 32);
                    String content = OaCapabilitySupport.str(args, "content", false, 5000);
                    String location = OaCapabilitySupport.str(args, "location", false, 200);
                    boolean allDay = Boolean.parseBoolean(String.valueOf(args.getOrDefault("allDay", "false")));
                    return gateway.createCalendarEvent(ctx.tenantId(), ctx.userId(), title, startText,
                            endText.isEmpty() ? null : endText, content, location, allDay);
                });
    }

    @Bean
    WaCapabilityHandler meetingList(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"limit\":{\"type\":\"integer\","
                + "\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},\"additionalProperties\":false}";
        return new SimpleCapability("meeting.list", "我的会议",
                "查询当前员工主持或参与的会议列表（会议号、标题、状态、日期与时间）",
                "会议", "READ", schema, (ctx, args) -> {
                    int limit = OaCapabilitySupport.limit(args, 10);
                    String name = OaCapabilitySupport.userName(jdbc, ctx);
                    var rows = jdbc.query("SELECT m.id, m.code, m.title, m.type, m.status, m.use_date, "
                                    + "m.start_time, m.end_time, m.host FROM mt_meeting m "
                                    + "WHERE m.tenant_id = :t AND COALESCE(m.del_flag, '0') = '0' "
                                    + "AND (m.host = :name OR m.create_by = :uidText OR EXISTS ("
                                    + "SELECT 1 FROM mt_participant p WHERE p.meeting_id = m.id "
                                    + "AND COALESCE(p.del_flag, '0') = '0' AND p.user_id = :uid)) "
                                    + "ORDER BY m.create_time DESC NULLS LAST, m.id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("name", name)
                                    .addValue("uidText", OaCapabilitySupport.userId(ctx)).addValue("lim", limit), (rs, i) ->
                                    OaCapabilitySupport.mapOf("meetingId", String.valueOf(rs.getLong("id")),
                                            "code", rs.getString("code"),
                                            "title", rs.getString("title"),
                                            "type", rs.getString("type"),
                                            "status", rs.getString("status"),
                                            "useDate", OaCapabilitySupport.objStr(rs.getObject("use_date")),
                                            "startTime", OaCapabilitySupport.objStr(rs.getObject("start_time")),
                                            "endTime", OaCapabilitySupport.objStr(rs.getObject("end_time")),
                                            "host", rs.getString("host")));
                    return OaCapabilitySupport.result("items", rows);
                });
    }

    @Bean
    WaCapabilityHandler meetingCreate(NamedParameterJdbcTemplate jdbc, ObjectProvider<OaActionGateway> gateways) {
        String schema = "{\"type\":\"object\",\"properties\":{"
                + "\"title\":{\"type\":\"string\",\"description\":\"会议标题，不超过200字\"},"
                + "\"useDate\":{\"type\":\"string\",\"description\":\"会议日期 yyyy-MM-dd，可空\"},"
                + "\"startTime\":{\"type\":\"string\",\"description\":\"开始时间 HH:mm，可空\"},"
                + "\"endTime\":{\"type\":\"string\",\"description\":\"结束时间 HH:mm，可空\"},"
                + "\"content\":{\"type\":\"string\",\"description\":\"会议说明，可空\"},"
                + "\"type\":{\"type\":\"string\",\"description\":\"会议类型，默认 regular\"}},"
                + "\"required\":[\"title\"],\"additionalProperties\":false}";
        return new SimpleCapability("meeting.create", "创建会议",
                "以当前员工为主持人创建一场会议草稿并加入参与人（写操作，需要审批）",
                "会议", "WRITE", schema, (ctx, args) -> {
                    OaActionGateway gateway = requireGateway(gateways);
                    String title = OaCapabilitySupport.str(args, "title", true, 200);
                    LocalDate useDate = OaCapabilitySupport.date(args, "useDate", false);
                    LocalTime start = OaCapabilitySupport.time(args, "startTime", false);
                    LocalTime end = OaCapabilitySupport.time(args, "endTime", false);
                    if (start != null && end != null && !end.isAfter(start)) {
                        throw new IllegalArgumentException("endTime 必须晚于 startTime");
                    }
                    String content = OaCapabilitySupport.str(args, "content", false, 5000);
                    String type = OaCapabilitySupport.str(args, "type", false, 50);
                    if (type.isEmpty()) {
                        type = "regular";
                    }
                    return gateway.createMeeting(ctx.tenantId(), ctx.userId(),
                            OaCapabilitySupport.userName(jdbc, ctx), title,
                            useDate == null ? null : useDate.toString(),
                            start == null ? null : start.toString(),
                            end == null ? null : end.toString(), content, type);
                });
    }

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OA 写操作网关未装配，请确认部署在 server 模块");
        }
        return gateway;
    }
}