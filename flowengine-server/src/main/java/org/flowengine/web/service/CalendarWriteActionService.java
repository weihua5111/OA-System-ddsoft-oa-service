package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.oa.project.dto.CalendarEventSaveRequest;
import org.flowengine.admin.application.oa.project.dto.CalendarEventVO;
import org.flowengine.admin.application.oa.project.service.OaCalendarAppService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.impl.D2ActionSupport;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 个人日历写 Action 领域服务（20261227-chenweihua）：
 * - calendar.event.update / calendar.event.delete 委派 OaCalendarAppService（与 /fe/oa/calendar/events 同源同结果）；
 * - 幂等投影落 sys_d2_ai_projection（按 action + 参数摘要派生投影键，避免跨动作撞键）；
 * - Outbox 事件 D2ScheduleUpdated / D2ScheduleDeleted 由 Action Gateway 按 Manifest 声明统一发布，
 *   本服务不再重复 appendEvent，避免同一请求写入两条 Outbox。
 */
@Service
@RequiredArgsConstructor
public class CalendarWriteActionService implements CalendarWriteActionPort {

    private static final String PERM_WRITE = "task:schedule:edit";
    private static final String ACTION_UPDATE = "calendar.event.update";
    private static final String ACTION_DELETE = "calendar.event.delete";

    private final OaCalendarAppService calendarAppService;
    private final D2ActionSupport support;

    @Override
    public Map<String, Object> updateEvent(String eventId, String title, String startTime, String endTime,
                                           String content, String location, Boolean allDay, String eventType,
                                           String color, Integer remindMinutes, String recurrenceRule) {
        String tenantId = support.requirePermission(PERM_WRITE);
        if (eventId == null || eventId.isBlank()) {
            throw new ServiceException("[CALENDAR_PARAM_REQUIRED] 缺少必填参数: eventId");
        }
        if (title == null || title.isBlank()) {
            throw new ServiceException("[CALENDAR_PARAM_REQUIRED] 缺少必填参数: title");
        }
        if (startTime == null || startTime.isBlank()) {
            throw new ServiceException("[CALENDAR_PARAM_REQUIRED] 缺少必填参数: startTime");
        }
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("eventId", eventId.trim());
        args.put("title", title.trim());
        args.put("startTime", startTime.trim());
        args.put("endTime", endTime);
        args.put("content", content);
        args.put("location", location);
        args.put("allDay", allDay);
        args.put("eventType", eventType);
        args.put("color", color);
        args.put("remindMinutes", remindMinutes);
        args.put("recurrenceRule", recurrenceRule);
        String key = deriveKey(ACTION_UPDATE, args);
        SysD2AiProjection replay = support.findReplay(tenantId, key);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        CalendarEventSaveRequest request = new CalendarEventSaveRequest();
        request.setTitle(title.trim());
        request.setStartTime(startTime.trim());
        request.setEndTime(blankToNull(endTime));
        request.setContent(blankToNull(content));
        request.setLocation(blankToNull(location));
        request.setAllDay(Boolean.TRUE.equals(allDay));
        request.setEventType(blankToNull(eventType));
        request.setColor(blankToNull(color));
        request.setRemindMinutes(remindMinutes);
        request.setRecurrenceRule(blankToNull(recurrenceRule));
        CalendarEventVO saved = calendarAppService.updateEvent(support.actorId(), eventId.trim(), request);
        if (saved == null) {
            throw new ServiceException("[CALENDAR_UPDATE_FAILED] 日程编辑未返回结果: " + eventId);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("eventId", saved.getId());
        result.put("title", saved.getTitle());
        result.put("startTime", saved.getStartTime());
        result.put("endTime", saved.getEndTime());
        result.put("updated", true);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION_UPDATE,
                String.valueOf(saved.getId()), support.writeJson(result), key);
        return support.result(result, row, false);
    }

    @Override
    public Map<String, Object> deleteEvent(String eventId) {
        String tenantId = support.requirePermission(PERM_WRITE);
        if (eventId == null || eventId.isBlank()) {
            throw new ServiceException("[CALENDAR_PARAM_REQUIRED] 缺少必填参数: eventId");
        }
        Map<String, Object> args = Map.of("eventId", eventId.trim());
        String key = deriveKey(ACTION_DELETE, args);
        SysD2AiProjection replay = support.findReplay(tenantId, key);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        calendarAppService.deleteEvent(support.actorId(), eventId.trim());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("eventId", eventId.trim());
        result.put("deleted", true);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION_DELETE,
                eventId.trim(), support.writeJson(result), key);
        return support.result(result, row, false);
    }

    // ==================== 内部工具 ====================

    /** 投影幂等键：action + 参数摘要，确保同一动作同参数重放命中、不同动作互不干扰。 */
    private static String deriveKey(String action, Map<String, Object> args) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(String.valueOf(args).getBytes(StandardCharsets.UTF_8));
            return "ai:" + action + ":" + HexFormat.of().formatHex(digest).substring(0, 24);
        } catch (Exception e) {
            throw new ServiceException("[CALENDAR_KEY_DERIVE_FAILED] 幂等键派生失败");
        }
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
