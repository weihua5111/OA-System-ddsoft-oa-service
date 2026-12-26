package org.flowengine.web.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * 文件管理 / 个人日历只读 Action 契约执行器扩展（20261226-chenweihua）：
 * 只做参数归一化并委派确定性领域端口 {@link FileCalendarReadActionPort}。
 *
 * <p>权限、Schema、风险、审计与幂等由 Action Gateway 闸门统一承担；
 * 本类不写 SQL、不改业务表、不吞异常、不伪造成功。
 */
@Component
public class FileCalendarReadActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "file.list", "file.detail", "calendar.event.list");

    private final ObjectProvider<FileCalendarReadActionPort> port;

    public FileCalendarReadActionExtension(ObjectProvider<FileCalendarReadActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        FileCalendarReadActionPort p = require(actionCode);
        return switch (actionCode) {
            case "file.list" -> p.listFiles(optText(a, "keyword"), optInt(a, "limit"));
            case "file.detail" -> p.getFileDetail(reqLong(a, "id"));
            case "calendar.event.list" -> p.listCalendarEvents(
                    optText(a, "startDate"), optText(a, "endDate"), optInt(a, "limit"));
            default -> throw new IllegalArgumentException("[FILECALENDAR_UNSUPPORTED_ACTION] 未支持的只读 action: " + actionCode);
        };
    }

    private FileCalendarReadActionPort require(String actionCode) {
        FileCalendarReadActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[FILECALENDAR_PORT_UNAVAILABLE] 领域端口未装配: FileCalendarReadActionPort");
        }
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[FILECALENDAR_UNSUPPORTED_ACTION] 未支持的只读 action: " + actionCode);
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
            throw new IllegalArgumentException("[FILECALENDAR_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static Long reqLong(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            throw new IllegalArgumentException("[FILECALENDAR_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[FILECALENDAR_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }
}
