package org.flowengine.web.service;

import org.flowengine.domain.app.port.AppAdminActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 应用管理 AI 原生 Action 契约的执行器扩展（APP-ADMIN）。
 *
 * <p>只做参数归一化并委派确定性领域端口 {@link AppAdminActionPort}。
 * 权限、Schema、风险、HITL、幂等、审计与事件由 Action Gateway 闸门与领域服务承担；
 * 本类不写 SQL、不改业务表、不吞异常、不伪造成功。
 */
@Component
public class AppAdminActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "app.list", "app.detail", "app.create", "app.update", "app.delete", "app.status",
            "app.classify.list", "app.classify.save", "app.classify.delete");

    private final ObjectProvider<AppAdminActionPort> port;

    public AppAdminActionExtension(ObjectProvider<AppAdminActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        AppAdminActionPort p = require(actionCode);
        return switch (actionCode) {
            case "app.list" -> p.listApps(
                    optText(a, "appName"), optText(a, "appGroup"),
                    optInt(a, "appShowStatus"), optText(a, "order"));
            case "app.detail" -> p.getApp(reqText(a, "id"));
            case "app.create" -> {
                Map<String, Object> payload = payload(a);
                if (payload.get("id") != null && !String.valueOf(payload.get("id")).isBlank()) {
                    throw new IllegalArgumentException("[APP_ADMIN_PARAM_INVALID] app.create 不接受 id");
                }
                yield p.saveApp(payload, optText(a, "requestKey"), false);
            }
            case "app.update" -> {
                Map<String, Object> payload = payload(a);
                payload.put("id", reqText(a, "id"));
                yield p.saveApp(payload, optText(a, "requestKey"), false);
            }
            case "app.delete" -> {
                List<String> ids = idList(a, "ids");
                if (ids.isEmpty()) {
                    throw new IllegalArgumentException("[APP_ADMIN_PARAM_REQUIRED] 缺少必填参数: ids");
                }
                yield p.deleteApps(ids, optText(a, "requestKey"), false);
            }
            case "app.status" -> p.updateAppStatus(
                    reqText(a, "id"), reqInt(a, "appShowStatus"), optText(a, "requestKey"), false);
            case "app.classify.list" -> Boolean.FALSE.equals(optBool(a, "tree"))
                    ? p.listClassifies() : p.getClassifyTree();
            case "app.classify.save" -> p.saveClassify(
                    payload(a), optText(a, "requestKey"), false);
            case "app.classify.delete" -> p.deleteClassify(
                    reqLong(a, "id"), optText(a, "requestKey"), false);
            default -> throw new IllegalArgumentException("[APP_ADMIN_UNSUPPORTED_ACTION] 未支持的应用管理 action: " + actionCode);
        };
    }

    private AppAdminActionPort require(String actionCode) {
        AppAdminActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[APP_ADMIN_PORT_UNAVAILABLE] 领域端口未装配: AppAdminActionPort");
        }
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[APP_ADMIN_UNSUPPORTED_ACTION] 未支持的应用管理 action: " + actionCode);
        }
        return target;
    }

    private static Map<String, Object> payload(Map<String, Object> a) {
        Map<String, Object> out = new LinkedHashMap<>(a);
        out.remove("requestKey");
        return out;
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
            throw new IllegalArgumentException("[APP_ADMIN_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return s;
    }

    private static Long optLong(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[APP_ADMIN_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static Long reqLong(Map<String, Object> a, String key) {
        Long value = optLong(a, key);
        if (value == null) {
            throw new IllegalArgumentException("[APP_ADMIN_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return value;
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
            throw new IllegalArgumentException("[APP_ADMIN_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static Integer reqInt(Map<String, Object> a, String key) {
        Integer value = optInt(a, key);
        if (value == null) {
            throw new IllegalArgumentException("[APP_ADMIN_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return value;
    }

    private static Boolean optBool(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        String s = String.valueOf(v).trim().toLowerCase();
        if ("true".equals(s) || "1".equals(s)) {
            return Boolean.TRUE;
        }
        if ("false".equals(s) || "0".equals(s)) {
            return Boolean.FALSE;
        }
        throw new IllegalArgumentException("[APP_ADMIN_PARAM_INVALID] 字段必须为布尔值: " + key);
    }

    private static List<String> idList(Map<String, Object> a, String key) {
        Object v = a.get(key);
        List<String> out = new ArrayList<>();
        if (v instanceof List<?> raw) {
            for (Object item : raw) {
                if (item == null) {
                    continue;
                }
                String s = String.valueOf(item).trim();
                if (!s.isEmpty()) {
                    out.add(s);
                }
            }
        } else if (v != null) {
            String s = String.valueOf(v).trim();
            if (!s.isEmpty()) {
                out.add(s);
            }
        }
        return out;
    }
}
