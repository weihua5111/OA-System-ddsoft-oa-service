package org.flowengine.web.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 数据查询 AI 原生 Action 契约的执行器扩展（20261226-chenweihua）：
 * 只做参数归一化并委派确定性领域端口 {@link DataQueryActionPort}。
 */
@Component
public class DataQueryActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "dataquery.config.list", "dataquery.config.detail",
            "dataquery.query.run", "dataquery.config.status");

    private final ObjectProvider<DataQueryActionPort> port;

    public DataQueryActionExtension(ObjectProvider<DataQueryActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        DataQueryActionPort p = require(actionCode);
        return switch (actionCode) {
            case "dataquery.config.list" -> p.listConfigs(
                    optText(a, "keyword"), optInt(a, "pageNum"), optInt(a, "pageSize"));
            case "dataquery.config.detail" -> p.getConfigDetail(reqText(a, "id"));
            case "dataquery.query.run" -> p.runQuery(reqText(a, "code"), mapList(a.get("conditions")));
            case "dataquery.config.status" -> p.changeStatus(
                    reqText(a, "id"), reqText(a, "status"), optText(a, "requestKey"));
            default -> throw new IllegalArgumentException("[DATAQUERY_UNSUPPORTED_ACTION] 未支持的数据查询 action: " + actionCode);
        };
    }

    /** 条件数组归一化：仅接受对象元素，元素字段由领域服务二次校验（idx 必须为配置查询列）。 */
    private static List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> raw) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) raw;
                out.add(map);
            }
        }
        return out;
    }

    private DataQueryActionPort require(String actionCode) {
        DataQueryActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[DATAQUERY_PORT_UNAVAILABLE] 领域端口未装配: DataQueryActionPort");
        }
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[DATAQUERY_UNSUPPORTED_ACTION] 未支持的数据查询 action: " + actionCode);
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
            throw new IllegalArgumentException("[DATAQUERY_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return s;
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
            throw new IllegalArgumentException("[DATAQUERY_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }
}
