package org.flowengine.web.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * 信息门户 AI 原生 Action 契约的执行器扩展（20261226-chenweihua）：
 * 只做参数归一化并委派确定性领域端口 {@link InfoPortalActionPort}。
 */
@Component
public class InfoPortalActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "infoportal.article.list", "infoportal.article.detail", "infoportal.article.publish",
            "infoportal.article.update");

    private final ObjectProvider<InfoPortalActionPort> port;

    public InfoPortalActionExtension(ObjectProvider<InfoPortalActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        InfoPortalActionPort p = require(actionCode);
        return switch (actionCode) {
            case "infoportal.article.list" -> p.listArticles(
                    optText(a, "keyword"), optText(a, "columnId"), optText(a, "classId"),
                    optText(a, "readFlag"), optText(a, "collectFlag"), optText(a, "expiredFlag"),
                    optInt(a, "pageNo"), optInt(a, "pageSize"));
            case "infoportal.article.detail" -> p.getArticleDetail(reqLong(a, "id"));
            case "infoportal.article.publish" -> p.publishArticle(
                    reqText(a, "articleTitle"), reqText(a, "articleContent"),
                    optText(a, "columnId"), optText(a, "classId"), optText(a, "description"),
                    optText(a, "image"), optText(a, "keywords"), optText(a, "special"),
                    optText(a, "bannerFlag"), optText(a, "needAudit"), optText(a, "requestKey"));
            case "infoportal.article.update" -> p.updateArticle(
                    reqLong(a, "id"), reqText(a, "articleTitle"), reqText(a, "articleContent"),
                    optText(a, "columnId"), optText(a, "classId"), optText(a, "description"),
                    optText(a, "image"), optText(a, "keywords"), optText(a, "special"),
                    optText(a, "bannerFlag"), optText(a, "needAudit"), optText(a, "requestKey"));
            default -> throw new IllegalArgumentException("[INFOPORTAL_UNSUPPORTED_ACTION] 未支持的信息门户 action: " + actionCode);
        };
    }

    private InfoPortalActionPort require(String actionCode) {
        InfoPortalActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[INFOPORTAL_PORT_UNAVAILABLE] 领域端口未装配: InfoPortalActionPort");
        }
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[INFOPORTAL_UNSUPPORTED_ACTION] 未支持的信息门户 action: " + actionCode);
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
            throw new IllegalArgumentException("[INFOPORTAL_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return s;
    }

    private static Long reqLong(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            throw new IllegalArgumentException("[INFOPORTAL_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[INFOPORTAL_PARAM_INVALID] 字段必须为数字: " + key, e);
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
            throw new IllegalArgumentException("[INFOPORTAL_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }
}
