package org.flowengine.web.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * 个人日历写 Action 契约的执行器扩展（20261227-chenweihua）：
 * 只做参数归一化并委派确定性领域端口 {@link CalendarWriteActionPort}；
 * 权限、Schema、HITL、幂等、审计与 Outbox 由 Action Gateway 闸门统一承担。
 */
@Component
public class CalendarWriteActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of("calendar.event.update", "calendar.event.delete");

    private final ObjectProvider<CalendarWriteActionPort> port;

    public CalendarWriteActionExtension(ObjectProvider<CalendarWriteActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        CalendarWriteActionPort p = require(actionCode);
        return switch (actionCode) {
            case "calendar.event.update" -> p.updateEvent(
                    reqText(a, "eventId"), reqText(a, "title"), reqText(a, "startTime"),
                    optText(a, "endTime"), optText(a, "content"), optText(a, "location"),
                    optBool(a, "allDay"), optText(a, "eventType"), optText(a, "color"),
                    optInt(a, "remindMinutes"), optText(a, "recurrenceRule"));
            case "calendar.event.delete" -> p.deleteEvent(reqText(a, "eventId"));
            default -> throw new IllegalArgumentException("[CALENDAR_UNSUPPORTED_ACTION] 未支持的日历 action: " + actionCode);
        };
    }

    private CalendarWriteActionPort require(String actionCode) {
        CalendarWriteActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[CALENDAR_PORT_UNAVAILABLE] 领域端口未装配: CalendarWriteActionPort");
        }
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[CALENDAR_UNSUPPORTED_ACTION] 未支持的日历 action: " + actionCode);
        }
        return target;
    }

    private static boolean isMissing(Object v) {
        return v == null || (v instanceof String s && s.isBlank());
    }

    private static String optText(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static String reqText(Map<String, Object> a, String key) {
        String s = optText(a, key);
        if (s == null) {
            throw new IllegalArgumentException("[CALENDAR_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return s;
    }

    private static Boolean optBool(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        return Boolean.parseBoolean(String.valueOf(v).trim());
    }

    private static Integer optInt(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[CALENDAR_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }
}
