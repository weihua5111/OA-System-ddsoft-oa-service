// SPDX-License-Identifier: GPL-3.0-only
package org.flowengine.sdk.ainative;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * DDSOFT OA Action Gateway Java SDK 示例（D1-03-01 / E-DOC）。
 * 面向插件 / 数字员工：统一带 request_key 幂等、按风险 handling 确认卡，不绕过 HITL 闸门。
 * 依赖仅 JDK 11+ 标准库；实际接入请替换 baseUrl 与鉴权令牌获取方式。
 */
public class ActionGatewayClient {

    private final String baseUrl;
    private final String bearerToken;
    private final HttpClient http;

    public ActionGatewayClient(String baseUrl, String bearerToken) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.bearerToken = bearerToken;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    /** 发现当前身份可用的能力目录（agent=true 只返回 agent_allowed 且非 L4 的能力）。 */
    public String discover(boolean agent, String risk) throws Exception {
        StringBuilder q = new StringBuilder("agentAllowed=").append(agent);
        if (risk != null && !risk.isBlank()) {
            q.append("&risk=").append(risk);
        }
        return get("/action/manifest?" + q);
    }

    /**
     * 调用 Action：带 request_key 幂等；若返回 PENDING_CONFIRMATION，
     * 需由用户通过确认卡确认后，携带 confirmCode 再次以相同 request_key 调用。
     */
    public String invoke(String action, Map<String, Object> args, boolean agent, String confirmCode) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", action);
        body.put("args", args == null ? Map.of() : args);
        body.put("requestKey", UUID.randomUUID().toString());
        body.put("agent", agent);
        body.put("caller", agent ? "agent" : "classic");
        if (confirmCode != null && !confirmCode.isBlank()) {
            body.put("confirmCode", confirmCode);
        }
        return post("/action/invoke", body);
    }

    /** 无副作用预演：返回校验结果与影响预览，不落业务数据、不消费 request_key。 */
    public String dryRun(String action, Map<String, Object> args) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", action);
        body.put("args", args == null ? Map.of() : args);
        body.put("requestKey", "dryrun-" + UUID.randomUUID());
        body.put("dryRun", true);
        return post("/action/invoke", body);
    }

    /** 人工审批 / 双人复核推进（decision: APPROVE / REJECT / ESCALATE）。 */
    public String confirm(long hitlId, String decision, Long approverId, boolean dualReview) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("decision", decision);
        body.put("dualReview", dualReview);
        if (approverId != null) {
            body.put("approverId", approverId);
        }
        return post("/action/hitl/" + hitlId + "/confirm", body);
    }

    private String get(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Authorization", "Bearer " + bearerToken)
                .timeout(Duration.ofSeconds(10))
                .GET().build();
        return send(req);
    }

    private String post(String path, Map<String, Object> body) throws Exception {
        String json = new ObjectMapperLite().toJson(body);
        HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Authorization", "Bearer " + bearerToken)
                .header("Content-Type", "application/json; charset=UTF-8")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8)).build();
        return send(req);
    }

    private String send(HttpRequest req) throws Exception {
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() >= 400) {
            throw new IllegalStateException("Action Gateway HTTP " + resp.statusCode() + ": " + resp.body());
        }
        return resp.body();
    }

    /** 示例用极简 JSON 序列化；生产环境请替换为 Jackson / Gson。 */
    private static final class ObjectMapperLite {
        String toJson(Map<String, Object> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<String, Object> e : map.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append('"').append(esc(e.getKey())).append("\":");
                Object v = e.getValue();
                if (v == null) {
                    sb.append("null");
                } else if (v instanceof Number || v instanceof Boolean) {
                    sb.append(v);
                } else if (v instanceof Map<?, ?>) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> nested = (Map<String, Object>) v;
                    sb.append(toJson(nested));
                } else {
                    sb.append('"').append(esc(String.valueOf(v))).append('"');
                }
            }
            return sb.append('}').toString();
        }

        private String esc(String s) {
            return s.replace("\\", "\\\\").replace("\"", "\\\"")
                    .replace("\n", "\\n").replace("\r", "\\r");
        }
    }

    /** 演示：先预演、再执行（L2+ 需确认卡）；真实调用请由业务侧传入身份令牌。 */
    public static void main(String[] args) throws Exception {
        ActionGatewayClient client = new ActionGatewayClient("https://<host>/", "<bearer-token>");
        System.out.println(client.discover(true, "L0"));
        System.out.println(client.dryRun("collab.task.create", Map.of("title", "季度复盘")));
        System.out.println(client.invoke("collab.task.create", Map.of("title", "季度复盘"), false, null));
    }
}
