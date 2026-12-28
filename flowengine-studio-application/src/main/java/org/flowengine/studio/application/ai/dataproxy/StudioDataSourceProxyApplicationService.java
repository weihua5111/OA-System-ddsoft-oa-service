package org.flowengine.studio.application.ai.dataproxy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.ai.generation.GenerationProtocolActions;
import org.flowengine.studio.application.ai.generation.StudioGenerationPagePort;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 20261227-chenweihua STUDIO-AI-12 WP2：受管 DataSource 后端代理应用服务。
 * <p>
 * 预览/发布取数统一经本服务：先按显式身份加载页面文档，再从文档 {@code dataSources} 中定位数据源：
 * <ul>
 *   <li>{@code type=static}（含编译后的 mock）：直接返回文档定义数据，不发任何网络请求；</li>
 *   <li>{@code type=http}：仅当 {@code params.action} 属于生成协议只读/受治理写白名单时，
 *       经既有 Action 网关执行（HITL/Policy/Schema/审计由网关强制）；</li>
 *   <li>含 {@code url} 字段、http 且无受管 action、未知类型、非白名单 Action 一律拒绝
 *       （{@code DATASOURCE_FETCH_FORBIDDEN} / 明确业务失败），绝不直连任意外部 URL。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class StudioDataSourceProxyApplicationService {

    public static final String PROXY_ACTION = "studio.data.source.resolve";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_REQUEST_KEY_LENGTH = 128;

    private final StudioGenerationPagePort pagePort;
    private final StudioDataSourceActionInvoker actionInvoker;

    /**
     * 解析指定页面数据源并返回取数结果。
     *
     * @param tenantId     租户 id
     * @param userId       当前员工 id
     * @param admin        是否管理员
     * @param pageId       页面 id
     * @param dataSourceId 页面文档中声明的 dataSources[].id
     * @param argsJson     调用方附加入参（JSON 字符串，可空）
     * @param confirmCode  受治理写 Action 的 HITL 确认码（可空，未确认时返回 PENDING_CONFIRMATION）
     * @param requestKey   幂等键（可空）
     */
    public Map<String, Object> resolveOwned(String tenantId, Long userId, boolean admin, Long pageId,
                                            String dataSourceId, String argsJson, String confirmCode,
                                            String requestKey) {
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (pageId == null) {
            throw new ServiceException("pageId 不能为空");
        }
        if (dataSourceId == null || dataSourceId.isBlank()) {
            throw new ServiceException("dataSourceId 不能为空");
        }
        String dsId = dataSourceId.trim();
        StudioGenerationPagePort.PageSnapshot snapshot;
        try {
            snapshot = pagePort.loadPage(tenantId, userId, admin, pageId).orElse(null);
        } catch (RuntimeException e) {
            throw new ServiceException("页面不存在或无权访问");
        }
        if (snapshot == null) {
            throw new ServiceException("页面不存在或无权访问");
        }
        JsonNode document = parseDocument(snapshot.content());
        JsonNode dataSource = findDataSource(document, dsId);
        if (dataSource == null) {
            throw new ServiceException("数据源不存在或未在页面文档中声明: " + dsId);
        }
        String type = text(dataSource.get("type"));
        if (type == null) {
            throw new ServiceException("数据源类型无效: " + dsId);
        }
        switch (type) {
            case "static" -> {
                return staticResult(dsId, dataSource);
            }
            case "mock" -> {
                return staticResult(dsId, dataSource);
            }
            case "http" -> {
                return resolveActionDataSource(dsId, dataSource, userId, argsJson, confirmCode, requestKey);
            }
            case "action" -> {
                // 兼容未编译的协议原始形状（仅白名单 Action，经网关执行）
                String actionCode = text(dataSource.get("actionCode"));
                Map<String, Object> storedArgs = argsObject(dataSource.get("args"));
                return invokeAction(dsId, actionCode, storedArgs, userId, argsJson, confirmCode, requestKey);
            }
            default -> throw new ServiceException("不支持的数据源类型: " + type + "（仅允许 static/mock/action）");
        }
    }

    private Map<String, Object> staticResult(String dsId, JsonNode dataSource) {
        JsonNode data;
        String kind;
        if (dataSource.has("staticData") && !dataSource.get("staticData").isNull()) {
            data = dataSource.get("staticData");
            kind = "static";
        } else if (dataSource.has("mock") && !dataSource.get("mock").isNull()) {
            data = dataSource.get("mock");
            kind = "mock";
        } else {
            data = null;
            kind = "static";
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataSourceId", dsId);
        out.put("type", "static");
        out.put("kind", kind);
        out.put("status", "OK");
        out.put("data", data == null ? null : MAPPER.convertValue(data, Object.class));
        return out;
    }

    private Map<String, Object> resolveActionDataSource(String dsId, JsonNode dataSource, Long userId,
                                                        String argsJson, String confirmCode,
                                                        String requestKey) {
        // 最小底线：数据源绝对不携带 url（甚至不允许 http 数据源直连任意外部地址）
        if (dataSource.has("url") && !dataSource.get("url").isNull()
                && !dataSource.get("url").asText("").isBlank()) {
            throw new ServiceException("[DATASOURCE_FETCH_FORBIDDEN] 数据源禁止直连外部 URL: " + dsId);
        }
        JsonNode params = dataSource.get("params");
        String actionCode = params != null && params.isObject()
                ? text(params.get("action")) : null;
        if (actionCode == null || actionCode.isBlank()) {
            throw new ServiceException("[DATASOURCE_FETCH_FORBIDDEN] 数据源缺少受管 Action 绑定，禁止直连外部数据源: " + dsId);
        }
        Map<String, Object> storedArgs = params.hasNonNull("args") && params.get("args").isTextual()
                ? parseArgsJson(params.get("args").textValue(), true) : Map.of();
        return invokeAction(dsId, actionCode, storedArgs, userId, argsJson, confirmCode, requestKey);
    }

    private Map<String, Object> invokeAction(String dsId, String actionCode, Map<String, Object> storedArgs,
                                             Long userId, String argsJson, String confirmCode,
                                             String requestKey) {
        if (actionCode == null || actionCode.isBlank()) {
            throw new ServiceException("[DATASOURCE_FETCH_FORBIDDEN] 数据源缺少受管 Action 绑定: " + dsId);
        }
        if (!GenerationProtocolActions.isProxyAllowedAction(actionCode)) {
            throw new ServiceException("[DATASOURCE_ACTION_FORBIDDEN] 数据源 Action 不在白名单内: " + actionCode);
        }
        Map<String, Object> merged = new LinkedHashMap<>(storedArgs == null ? Map.of() : storedArgs);
        if (argsJson != null && !argsJson.isBlank()) {
            merged.putAll(parseArgsJson(argsJson, true));
        }
        String key = buildRequestKey(userId, requestKey);
        String confirm = confirmCode == null || confirmCode.isBlank() ? null : confirmCode.trim();
        Map<String, Object> outcome = actionInvoker.invoke(actionCode, merged, key, confirm);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataSourceId", dsId);
        out.put("type", "action");
        out.put("kind", "action");
        out.put("actionCode", actionCode);
        if (outcome == null) {
            out.put("status", "FAILED");
            out.put("message", "Action 网关无返回结果");
            return out;
        }
        String status = outcome.get("status") == null ? "FAILED" : String.valueOf(outcome.get("status"));
        out.put("status", status);
        out.put("invocationId", outcome.get("invocationId"));
        if ("SUCCESS".equals(status)) {
            out.put("data", outcome.get("result"));
        } else if ("PENDING_CONFIRMATION".equals(status)) {
            out.put("hitlId", outcome.get("hitlId"));
            out.put("confirmCode", outcome.get("confirmCode"));
            out.put("message", outcome.get("message") == null
                    ? "需要人工确认后执行（写操作默认 HITL/审批）" : outcome.get("message"));
        } else {
            out.put("message", outcome.get("message"));
        }
        return out;
    }

    private static JsonNode parseDocument(String content) {
        if (content == null || content.isBlank()) {
            return MAPPER.createObjectNode();
        }
        try {
            JsonNode root = MAPPER.readTree(content);
            return root != null && root.isObject() ? root : MAPPER.createObjectNode();
        } catch (Exception e) {
            throw new ServiceException("页面内容无法解析，无法加载数据源定义");
        }
    }

    private static JsonNode findDataSource(JsonNode document, String dataSourceId) {
        JsonNode array = document == null ? null : document.get("dataSources");
        if (array == null || !array.isArray()) {
            return null;
        }
        for (JsonNode item : array) {
            if (item != null && item.isObject() && dataSourceId.equals(text(item.get("id")))) {
                return item;
            }
        }
        return null;
    }

    private static Map<String, Object> argsObject(JsonNode args) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (args == null || args.isNull()) {
            return out;
        }
        if (args.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = args.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                out.put(entry.getKey(), MAPPER.convertValue(entry.getValue(), Object.class));
            }
            return out;
        }
        if (args.isTextual()) {
            return parseArgsJson(args.textValue(), true);
        }
        return out;
    }

    private static Map<String, Object> parseArgsJson(String raw, boolean strict) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        try {
            JsonNode node = MAPPER.readTree(raw);
            if (node != null && node.isObject()) {
                Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
                while (fields.hasNext()) {
                    Map.Entry<String, JsonNode> entry = fields.next();
                    out.put(entry.getKey(), MAPPER.convertValue(entry.getValue(), Object.class));
                }
                return out;
            }
        } catch (Exception e) {
            if (strict) {
                throw new ServiceException("数据源 args 不是合法 JSON 对象");
            }
        }
        if (strict) {
            throw new ServiceException("数据源 args 必须是 JSON 对象字符串");
        }
        return out;
    }

    private static String buildRequestKey(Long userId, String externalKey) {
        String prefix = "studio-ds:" + userId + ":";
        String suffix = externalKey == null || externalKey.isBlank()
                ? UUID.randomUUID().toString() : externalKey.trim();
        String key = prefix + suffix;
        if (key.length() <= MAX_REQUEST_KEY_LENGTH) {
            return key;
        }
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(suffix.getBytes(StandardCharsets.UTF_8)));
            return prefix + hash;
        } catch (Exception e) {
            return prefix + UUID.randomUUID();
        }
    }

    private static String text(JsonNode value) {
        if (value == null || value.isNull() || !value.isTextual()) {
            return null;
        }
        String text = value.textValue().trim();
        return text.isEmpty() ? null : text;
    }
}
