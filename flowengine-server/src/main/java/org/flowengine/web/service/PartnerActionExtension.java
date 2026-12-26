package org.flowengine.web.service;

import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 伙伴域 AI 原生 Action 契约的执行器扩展（伙伴主档 / 准入审核 / 状态流转）：
 * 只做参数归一化并委派确定性领域端口 {@link PartnerActionPort}。
 *
 * <p>约束：
 * <ul>
 *   <li>权限、Schema、风险、HITL、幂等、审计与事件 Outbox 均由 Action Gateway 闸门统一承担；</li>
 *   <li>本类不写 SQL、不改业务表、不吞异常、不伪造成功，领域服务返回值原样透传；</li>
 *   <li>读动作返回 {@code {items, count, pageNum, pageSize}} 包装。</li>
 * </ul>
 */
@Component
public class PartnerActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "partner.info.list", "partner.info.detail", "partner.info.stats",
            "partner.admission.list", "partner.admission.review", "partner.info.status.transit");

    private final ObjectProvider<PartnerActionPort> port;

    public PartnerActionExtension(ObjectProvider<PartnerActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        PartnerActionPort p = require(actionCode);
        return switch (actionCode) {
            case "partner.info.list" -> p.listPartners(
                    optText(a, "keyword"), optText(a, "status"), optText(a, "role"), optText(a, "grade"),
                    optText(a, "scope"), optLong(a, "ownerId"), optLong(a, "deptId"),
                    optText(a, "sort"), optText(a, "orderDirection"),
                    optInt(a, "pageNum"), optInt(a, "pageSize"));
            case "partner.info.detail" -> p.getPartnerDetail(reqLong(a, "id"));
            case "partner.info.stats" -> p.getPartnerStats(optText(a, "scope"));
            case "partner.admission.list" -> p.listAdmissions(
                    optLong(a, "partnerId"), optText(a, "keyword"), optText(a, "status"),
                    optText(a, "roleType"), optText(a, "source"), optText(a, "scope"),
                    optText(a, "sort"), optText(a, "orderDirection"),
                    optInt(a, "pageNum"), optInt(a, "pageSize"));
            case "partner.admission.review" -> p.reviewAdmission(
                    reqLong(a, "id"), reqBool(a, "approved"), reqText(a, "opinion"), requestKey(a));
            case "partner.info.status.transit" -> p.transitPartnerStatus(
                    reqLong(a, "id"), reqText(a, "status"), reqText(a, "reason"),
                    optText(a, "reasonCode"), requestKey(a));
            default -> throw new IllegalArgumentException("[PARTNER_UNSUPPORTED_ACTION] 未支持的伙伴域 action: " + actionCode);
        };
    }

    private PartnerActionPort require(String actionCode) {
        PartnerActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[PARTNER_PORT_UNAVAILABLE] 领域端口未装配: PartnerActionPort");
        }
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[PARTNER_UNSUPPORTED_ACTION] 未支持的伙伴域 action: " + actionCode);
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
            throw new IllegalArgumentException("[PARTNER_PARAM_REQUIRED] 缺少必填参数: " + key);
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
            throw new IllegalArgumentException("[PARTNER_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static Long reqLong(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            throw new IllegalArgumentException("[PARTNER_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return optLong(a, key);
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
            throw new IllegalArgumentException("[PARTNER_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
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
        throw new IllegalArgumentException("[PARTNER_PARAM_INVALID] 字段必须为布尔值: " + key);
    }

    private static Boolean reqBool(Map<String, Object> a, String key) {
        Boolean v = optBool(a, key);
        if (v == null) {
            throw new IllegalArgumentException("[PARTNER_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return v;
    }

    private static String requestKey(Map<String, Object> a) {
        return optText(a, "requestKey");
    }
}
