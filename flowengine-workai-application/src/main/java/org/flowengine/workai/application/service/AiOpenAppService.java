package org.flowengine.workai.application.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.model.ai.AiModels.Run;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 开放能力：页面嵌入令牌（HMAC-SHA256 无状态）与 MCP JSON-RPC 2.0 工具服务端。 */
@Service
public class AiOpenAppService {

    private static final long TOKEN_TTL_SECONDS = 3600L;

    private final AiCapabilityExecutor executor;
    private final AiChatRepository chatRepo;

    /**
     * 嵌入令牌签名密钥。
     *
     * <p>刻意<b>不再</b>内置默认常量：旧实现写死 {@code ddsoft-oa-workai-embed-v1}，而
     * {@link #verifyEmbedToken(String)} 直接信任载荷里的 userId / tenantId——拿到源码的人即可
     * 伪造任意用户、任意租户的嵌入令牌，等同认证绕过。默认值改由 application.yml 的
     * {@code flowengine.workai.embed-token-secret} 提供（随源码分发、由 ProdSecretGuard 自检），
     * 本类只负责「读到空就明确拒绝」，绝不再回退到代码内常量。
     */
    @Value("${flowengine.workai.embed-token-secret:}")
    private String embedTokenSecret;

    public AiOpenAppService(AiCapabilityExecutor executor, AiChatRepository chatRepo) {
        this.executor = executor;
        this.chatRepo = chatRepo;
    }

    // ==================== 嵌入令牌 ====================

    public Map<String, Object> issueEmbedToken(AiContext ctx) {
        long exp = System.currentTimeMillis() + TOKEN_TTL_SECONDS * 1000L;
        String payload = ctx.userId() + "|" + ctx.tenantId() + "|" + (ctx.deptId() == null ? "" : ctx.deptId()) + "|" + exp;
        String token = b64(payload.getBytes(StandardCharsets.UTF_8)) + "." + b64(sign(payload));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("token", token);
        out.put("expiresIn", TOKEN_TTL_SECONDS);
        out.put("expiresAt", exp);
        return out;
    }

    public AiContext verifyEmbedToken(String token) {
        if (token == null || token.isBlank()) {
            throw new ServiceException("[AI_OPEN_001] 缺少嵌入令牌");
        }
        String[] parts = token.trim().split("\\.");
        if (parts.length != 2) {
            throw new ServiceException("[AI_OPEN_002] 嵌入令牌格式无效");
        }
        String payload;
        try {
            payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new ServiceException("[AI_OPEN_002] 嵌入令牌格式无效");
        }
        byte[] expected = sign(payload);
        byte[] actual;
        try {
            actual = Base64.getUrlDecoder().decode(parts[1]);
        } catch (Exception e) {
            throw new ServiceException("[AI_OPEN_002] 嵌入令牌格式无效");
        }
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new ServiceException("[AI_OPEN_003] 嵌入令牌签名无效");
        }
        String[] f = payload.split("\\|", -1);
        if (f.length != 4) {
            throw new ServiceException("[AI_OPEN_002] 嵌入令牌内容无效");
        }
        Long userId;
        Long deptId;
        long exp;
        try {
            userId = Long.parseLong(f[0]);
            deptId = f[2].isEmpty() ? null : Long.parseLong(f[2]);
            exp = Long.parseLong(f[3]);
        } catch (Exception e) {
            throw new ServiceException("[AI_OPEN_002] 嵌入令牌内容无效");
        }
        if (System.currentTimeMillis() > exp) {
            throw new ServiceException("[AI_OPEN_004] 嵌入令牌已过期，请刷新页面重试");
        }
        return new AiContext(f[1], userId, deptId, false, "embed");
    }

    private byte[] sign(String payload) {
        String key = embedTokenSecret == null ? null : embedTokenSecret.trim();
        if (key == null || key.isEmpty()) {
            // 留空不等于「用默认」：空密钥会让 HMAC 退化为任何人可算的常量签名，必须直接拒绝。
            throw new ServiceException("[AI_OPEN_005] 未配置 flowengine.workai.embed-token-secret"
                    + "（环境变量 WORKAI_AI_EMBED_SECRET），嵌入令牌拒绝签发与验签");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("令牌签名失败", e);
        }
    }

    private static String b64(byte[] data) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    // ==================== MCP JSON-RPC ====================

    /** 返回 null 表示 JSON-RPC 通知（无响应体） */
    public Map<String, Object> mcp(AiContext ctx, Map<String, Object> rpc) {
        Object id = rpc == null ? null : rpc.get("id");
        String method = rpc == null ? "" : AiJson.trimStr(rpc, "method");
        if (method.isEmpty()) {
            return rpcError(id, -32600, "Invalid Request");
        }
        if ("initialize".equals(method)) {
            Map<String, Object> toolsCap = new LinkedHashMap<>();
            toolsCap.put("tools", new LinkedHashMap<>());
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("name", "ddsoft-oa-ai");
            info.put("version", "1.0.0");
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("protocolVersion", "2024-11-05");
            result.put("capabilities", toolsCap);
            result.put("serverInfo", info);
            return rpcResult(id, result);
        }
        if ("notifications/initialized".equals(method) || method.startsWith("notifications/")) {
            return null;
        }
        if ("ping".equals(method)) {
            return rpcResult(id, new LinkedHashMap<>());
        }
        if ("tools/list".equals(method)) {
            List<Map<String, Object>> tools = new ArrayList<>();
            for (AiCapabilityExecutor.ToolMeta t : mcpTools(ctx)) {
                Map<String, Object> tool = new LinkedHashMap<>();
                tool.put("name", t.code().replace('.', '_'));
                tool.put("description", t.name() + "：" + t.description());
                Map<String, Object> schema = AiJson.map(t.schema());
                if (!"object".equals(schema.get("type"))) {
                    schema = new LinkedHashMap<>();
                    schema.put("type", "object");
                    schema.put("properties", new LinkedHashMap<>());
                }
                tool.put("inputSchema", schema);
                tools.add(tool);
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("tools", tools);
            return rpcResult(id, result);
        }
        if ("tools/call".equals(method)) {
            Map<String, Object> params = AiJson.map(AiJson.toJson(rpc.get("params")));
            String rawName = AiJson.trimStr(params, "name");
            String code = rawName.replace('_', '.');
            AiCapabilityExecutor.ToolMeta tool = null;
            for (AiCapabilityExecutor.ToolMeta t : mcpTools(ctx)) {
                if (t.code().replace('.', '_').equals(rawName) || t.code().equals(rawName) || t.code().equals(code)) {
                    tool = t;
                    break;
                }
            }
            Map<String, Object> result = new LinkedHashMap<>();
            List<Map<String, Object>> content = new ArrayList<>();
            if (tool == null) {
                content.add(textContent("工具不存在或当前不可用：" + rawName));
                result.put("content", content);
                result.put("isError", true);
                return rpcResult(id, result);
            }
            Map<String, Object> args = AiJson.map(AiJson.toJson(params.get("arguments")));
            String tenant = ctx.tenantId();
            long runId = AiIds.next();
            LocalDateTime now = LocalDateTime.now();
            long t0 = System.currentTimeMillis();
            chatRepo.insertRun(tenant, new Run(runId, null, null, null, null, null, null, ctx.userId(), "MCP", null,
                    "RUNNING", null, 0, 0, 0, BigDecimal.ZERO, 0, AiRules.truncate(AiJson.toJson(args), 2000), null,
                    null, now, null));
            CapabilityContext cctx = new CapabilityContext(tenant, ctx.userId(), ctx.deptId(), ctx.admin(), ctx.ip(),
                    runId, null, null);
            AiCapabilityExecutor.Outcome outcome = executor.execute(cctx, tool, args, null, null);
            String text = outcome.success() ? (outcome.resultJson() == null ? outcome.text() : outcome.resultJson())
                    : outcome.text();
            int dur = (int) (System.currentTimeMillis() - t0);
            String status = outcome.success() ? outcome.status() : "FAILED";
            chatRepo.updateRun(tenant, new Run(runId, null, null, null, null, null, null, ctx.userId(), "MCP", null,
                    status, outcome.success() ? null : text, 0, 0, 0, BigDecimal.ZERO, dur,
                    AiRules.truncate(AiJson.toJson(args), 2000), AiRules.truncate(text, 8000), null, now,
                    LocalDateTime.now()));
            content.add(textContent(AiRules.truncate(text == null ? "" : text, 8000)));
            result.put("content", content);
            result.put("isError", !outcome.success());
            return rpcResult(id, result);
        }
        return rpcError(id, -32601, "Method not found: " + method);
    }

    private List<AiCapabilityExecutor.ToolMeta> mcpTools(AiContext ctx) {
        CapabilityContext cctx = new CapabilityContext(ctx.tenantId(), ctx.userId(), ctx.deptId(), ctx.admin(),
                ctx.ip(), null, null, null);
        return executor.availableTools(cctx, List.of("*")).stream()
                .filter(t -> "READ".equalsIgnoreCase(t.sideEffect())).toList();
    }

    private static Map<String, Object> textContent(String text) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "text");
        m.put("text", text);
        return m;
    }

    private static Map<String, Object> rpcResult(Object id, Object result) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("jsonrpc", "2.0");
        out.put("id", id);
        out.put("result", result);
        return out;
    }

    private static Map<String, Object> rpcError(Object id, int code, String message) {
        Map<String, Object> err = new LinkedHashMap<>();
        err.put("code", code);
        err.put("message", message);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("jsonrpc", "2.0");
        out.put("id", id);
        out.put("error", err);
        return out;
    }
}