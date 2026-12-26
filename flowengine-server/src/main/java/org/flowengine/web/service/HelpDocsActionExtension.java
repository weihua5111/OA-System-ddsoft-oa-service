package org.flowengine.web.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * 帮文库 AI 原生 Action 契约的执行器扩展（20261226-chenweihua）：
 * 只做参数归一化并委派确定性领域端口 {@link HelpDocsActionPort}。
 *
 * <p>权限、Schema、风险、HITL、幂等、审计与事件 Outbox 由 Action Gateway 闸门统一承担；
 * 本类不写 SQL、不改业务表、不吞异常、不伪造成功。
 */
@Component
public class HelpDocsActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "helpdocs.config.get", "helpdocs.doc.list", "helpdocs.config.save");

    private final ObjectProvider<HelpDocsActionPort> port;

    public HelpDocsActionExtension(ObjectProvider<HelpDocsActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        HelpDocsActionPort p = require(actionCode);
        return switch (actionCode) {
            case "helpdocs.config.get" -> p.getConfig();
            case "helpdocs.doc.list" -> p.listDocs(
                    optLong(a, "folderId"), optText(a, "keyword"), optText(a, "fileType"),
                    optInt(a, "pageNo"), optInt(a, "pageSize"), optInt(a, "limit"));
            case "helpdocs.config.save" -> p.saveConfig(optMap(a, "config"), optText(a, "requestKey"));
            default -> throw new IllegalArgumentException("[HELPDOCS_UNSUPPORTED_ACTION] 未支持的帮文库 action: " + actionCode);
        };
    }

    private HelpDocsActionPort require(String actionCode) {
        HelpDocsActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[HELPDOCS_PORT_UNAVAILABLE] 领域端口未装配: HelpDocsActionPort");
        }
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[HELPDOCS_UNSUPPORTED_ACTION] 未支持的帮文库 action: " + actionCode);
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
            throw new IllegalArgumentException("[HELPDOCS_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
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
            throw new IllegalArgumentException("[HELPDOCS_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> optMap(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (v instanceof Map<?, ?> raw) {
            return (Map<String, Object>) raw;
        }
        return null;
    }
}
