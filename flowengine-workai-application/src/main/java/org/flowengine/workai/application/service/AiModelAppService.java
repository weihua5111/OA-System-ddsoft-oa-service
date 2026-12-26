package org.flowengine.workai.application.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiChatSink;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.Model;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.model.ai.AiModels.Provider;
import org.flowengine.workai.domain.port.AiLlmGateway;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.springframework.stereotype.Service;

/** 模型服务：厂商账号与模型实例的增删改查、连通性测试、调试台流式试聊。 */
@Service
public class AiModelAppService {

    // 20261225-chenweihua：与方案对齐四类模型实例，RERANK/VISION 供重排与多模态场景按类型登记
    private static final List<String> MODEL_TYPES = List.of("CHAT", "EMBEDDING", "RERANK", "VISION");

    private final AiModelAgentRepository repo;
    private final AiLlmGateway gateway;

    public AiModelAppService(AiModelAgentRepository repo, AiLlmGateway gateway) {
        this.repo = repo;
        this.gateway = gateway;
    }

    // ---- 厂商 ----
    /** 可配置的模型协议类型（从网关注册表取，避免前端与后端协议清单漂移） */
    public List<Map<String, Object>> supportedProtocols() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String type : gateway.supportedProtocols()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", type);
            if ("ANTHROPIC".equalsIgnoreCase(type)) {
                item.put("label", "Anthropic Messages 原生协议");
                item.put("baseUrlHint", "https://api.anthropic.com（自动拼接 /v1/messages）");
            } else {
                item.put("label", "OpenAI 兼容协议");
                item.put("baseUrlHint", "https://api.example.com/v1（自动拼接 /chat/completions）");
            }
            out.add(item);
        }
        return out;
    }

    public List<Map<String, Object>> providers(AiContext ctx) {
        return repo.listProviders(ctx.tenantId()).stream().map(AiModelAppService::providerView).toList();
    }

    public Map<String, Object> saveProvider(AiContext ctx, Long id, Map<String, Object> body) {
        String code = AiJson.trimStr(body, "code");
        String name = AiJson.trimStr(body, "name");
        String baseUrl = AiJson.trimStr(body, "baseUrl");
        if (code.isEmpty() || !code.matches("^[A-Za-z0-9_.-]{2,32}$")) {
            throw new ServiceException("[AI_PROVIDER_001] 厂商标识需为 2-32 位字母、数字或 _ . -");
        }
        if (name.isEmpty()) {
            throw new ServiceException("[AI_PROVIDER_002] 厂商名称不能为空");
        }
        if (!validHttpUrl(baseUrl)) {
            throw new ServiceException("[AI_PROVIDER_003] 接口地址需为合法的 http/https 地址");
        }
        String type = AiJson.trimStr(body, "type").toUpperCase(Locale.ROOT);
        if (type.isEmpty()) {
            type = "OPENAI_COMPATIBLE";
        }
        // 页面（ProviderTab）发 OPENAI，协议注册表认 OPENAI_COMPATIBLE：统一按兼容协议落库，
        // 否则页面建出的厂商一连接测试就被拒（2026-12-25 实测：暂不支持的模型协议：OPENAI）。
        if ("OPENAI".equals(type)) {
            type = "OPENAI_COMPATIBLE";
        }
        if ("ANTHROPIC_MESSAGES".equals(type)) {
            type = "ANTHROPIC";
        }
        // 20261225-chenweihua：协议类型以网关注册表为准，新增原生协议无需改这里的白名单
        if (!gateway.supportedProtocols().contains(type)) {
            throw new ServiceException("[AI_PROVIDER_004] 暂不支持的模型协议：" + type
                    + "（当前支持：" + String.join(" / ", gateway.supportedProtocols()) + "）");
        }
        String status = "1".equals(AiJson.str(body, "status", "0")) ? "1" : "0";
        int timeout = Math.max(5, Math.min(300, AiJson.intVal(body, "timeoutSeconds", 60)));
        int maxOutput = Math.max(256, Math.min(32768, AiJson.intVal(body, "maxOutputTokens", 4096)));
        String apiKey = AiJson.trimStr(body, "apiKey");
        String remark = AiJson.trimStr(body, "remark");
        boolean codeExists = repo.listProviders(ctx.tenantId()).stream()
                .anyMatch(p -> p.code().equalsIgnoreCase(code) && (id == null || !p.id().equals(id)));
        if (codeExists) {
            throw new ServiceException("[AI_PROVIDER_005] 厂商标识已存在：" + code);
        }
        if (id == null) {
            Provider p = new Provider(null, code, AiRulesTruncate(name, 64), type, baseUrl, null, timeout, maxOutput,
                    status, 0, AiRulesTruncate(remark, 500));
            return providerView(repo.insertProvider(ctx.tenantId(), ctx.userId(), p, apiKey));
        }
        Provider old = repo.findProvider(ctx.tenantId(), id);
        if (old == null) {
            throw new ServiceException("[AI_PROVIDER_006] 厂商不存在或已删除");
        }
        Provider p = new Provider(id, code, AiRulesTruncate(name, 64), type, baseUrl, old.apiKeyMasked(), timeout,
                maxOutput, status, old.sort(), AiRulesTruncate(remark, 500));
        repo.updateProvider(ctx.tenantId(), ctx.userId(), p, apiKey.isEmpty() ? null : apiKey);
        return providerView(repo.findProvider(ctx.tenantId(), id));
    }

    public void deleteProvider(AiContext ctx, Long id) {
        if (repo.countModelsByProvider(ctx.tenantId(), id) > 0) {
            throw new ServiceException("[AI_PROVIDER_007] 该厂商下仍有模型实例，请先删除模型");
        }
        if (repo.deleteProvider(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_PROVIDER_006] 厂商不存在或已删除");
        }
    }

    public Map<String, Object> testProvider(AiContext ctx, Long providerId, Map<String, Object> body) {
        ModelConnection conn;
        Long modelId = AiJson.longVal(body, "modelId");
        if (modelId != null) {
            conn = repo.findConnection(ctx.tenantId(), modelId);
        } else {
            List<Model> models = repo.listModels(ctx.tenantId(), providerId, null);
            conn = models.isEmpty() ? null : repo.findConnection(ctx.tenantId(), models.get(0).id());
        }
        if (conn == null) {
            throw new ServiceException("[AI_PROVIDER_008] 请先为该厂商添加模型后再测试连通性");
        }
        return doTest(conn);
    }

    // ---- 模型 ----
    public List<Map<String, Object>> models(AiContext ctx, Long providerId, String modelType) {
        return repo.listModels(ctx.tenantId(), providerId, blankToNull(modelType)).stream()
                .map(AiModelAppService::modelView).toList();
    }

    public Map<String, Object> saveModel(AiContext ctx, Long id, Map<String, Object> body) {
        Long providerId = AiJson.longVal(body, "providerId");
        if (providerId == null && id != null) {
            Model old = repo.listModels(ctx.tenantId(), null, null).stream()
                    .filter(m -> m.id().equals(id)).findFirst().orElse(null);
            providerId = old == null ? null : old.providerId();
        }
        if (providerId == null || repo.findProvider(ctx.tenantId(), providerId) == null) {
            throw new ServiceException("[AI_MODEL_001] 请选择有效的所属厂商");
        }
        String modelKey = AiJson.trimStr(body, "modelKey");
        if (modelKey.isEmpty() || modelKey.length() > 128) {
            throw new ServiceException("[AI_MODEL_002] 模型标识不能为空且不超过 128 字");
        }
        String modelType = AiJson.trimStr(body, "modelType").toUpperCase(Locale.ROOT);
        if (modelType.isEmpty()) {
            modelType = id == null ? "CHAT" : findModel(ctx, id).modelType();
        }
        if (!MODEL_TYPES.contains(modelType)) {
            throw new ServiceException("[AI_MODEL_003] 模型类型仅支持 CHAT / EMBEDDING / RERANK / VISION");
        }
        String displayName = AiJson.trimStr(body, "displayName");
        if (displayName.isEmpty()) {
            displayName = modelKey;
        }
        int contextLength = Math.max(0, AiJson.intVal(body, "contextLength", 8192));
        int maxOutput = Math.max(0, AiJson.intVal(body, "maxOutput", 4096));
        BigDecimal inPrice = nonNegative(AiJson.decimal(body, "inputPrice", BigDecimal.ZERO));
        BigDecimal outPrice = nonNegative(AiJson.decimal(body, "outputPrice", BigDecimal.ZERO));
        Model old = id == null ? null : findModel(ctx, id);
        if (old != null && old.modelType() != null && !old.modelType().equals(modelType)) {
            modelType = old.modelType();
        }
        String isDefault = "1".equals(AiJson.str(body, "isDefault", "0")) ? "1" : "0";
        String status = "1".equals(AiJson.str(body, "status", "0")) ? "1" : "0";
        String remark = AiJson.trimStr(body, "remark");
        Model m = new Model(id, providerId, null, modelKey, AiRulesTruncate(displayName, 64), modelType, contextLength,
                maxOutput, inPrice, outPrice, isDefault, status, old == null ? 0 : old.sort(),
                AiRulesTruncate(remark, 500));
        Model saved = m;
        if (old == null) {
            saved = repo.insertModel(ctx.tenantId(), ctx.userId(), m);
        } else {
            repo.updateModel(ctx.tenantId(), ctx.userId(), m);
        }
        if ("1".equals(isDefault)) {
            repo.clearDefaultModel(ctx.tenantId(), saved.id(), modelType);
        }
        final Long sid = saved.id();
        return modelView(repo.listModels(ctx.tenantId(), providerId, null).stream()
                .filter(x -> x.id().equals(sid)).findFirst().orElse(saved));
    }

    public void deleteModel(AiContext ctx, Long id) {
        if (repo.deleteModel(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_MODEL_004] 模型不存在或已删除");
        }
    }

    public Map<String, Object> testModel(AiContext ctx, Long id) {
        ModelConnection conn = repo.findConnection(ctx.tenantId(), id);
        if (conn == null) {
            throw new ServiceException("[AI_MODEL_004] 模型不存在或已删除");
        }
        return doTest(conn);
    }

    private Map<String, Object> doTest(ModelConnection conn) {
        long t0 = System.currentTimeMillis();
        try {
            String reply = gateway.testConnection(conn);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("ok", true);
            out.put("reply", AiRulesTruncate(reply == null ? "" : reply, 200));
            out.put("durationMs", (int) (System.currentTimeMillis() - t0));
            return out;
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            throw new ServiceException("[AI_MODEL_TEST] 连接测试失败：" + org.flowengine.workai.domain.service.AiRules.maskSensitive(msg));
        }
    }

    /** 调试台：直接流式对话，不写会话/运行记录 */
    public void playground(AiContext ctx, Map<String, Object> body, AiChatSink sink) {
        Long modelId = AiJson.longVal(body, "modelId");
        if (modelId == null) {
            throw new ServiceException("[AI_MODEL_005] 请选择要调试的模型");
        }
        ModelConnection conn = repo.findConnection(ctx.tenantId(), modelId);
        if (conn == null) {
            throw new ServiceException("[AI_MODEL_004] 模型不存在或已删除");
        }
        List<ChatMessage> msgs = new ArrayList<>();
        Object raw = body.get("messages");
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?> mm) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> one = (Map<String, Object>) mm;
                    String role = AiJson.str(one, "role", "user");
                    String content = AiJson.str(one, "content", "");
                    if (content.isBlank()) {
                        continue;
                    }
                    if ("system".equals(role)) {
                        msgs.add(ChatMessage.system(content));
                    } else if ("assistant".equals(role)) {
                        msgs.add(ChatMessage.assistant(content, null, null));
                    } else {
                        msgs.add(ChatMessage.user(content));
                    }
                }
            }
        }
        if (msgs.isEmpty()) {
            String prompt = AiJson.trimStr(body, "prompt");
            if (prompt.isEmpty()) {
                throw new ServiceException("[AI_MODEL_006] 请输入调试内容");
            }
            msgs.add(ChatMessage.user(AiRulesTruncate(prompt, 8000)));
        }
        double temperature = Math.max(0, Math.min(2, AiJson.decimal(body, "temperature", new BigDecimal("0.7"))
                .doubleValue()));
        int maxTokens = Math.max(64, Math.min(8192, AiJson.intVal(body, "maxTokens", 2048)));
        gateway.stream(conn, msgs, List.of(), maxTokens, temperature, sink);
    }

    private Model findModel(AiContext ctx, Long id) {
        Model m = repo.listModels(ctx.tenantId(), null, null).stream().filter(x -> x.id().equals(id)).findFirst()
                .orElse(null);
        if (m == null) {
            throw new ServiceException("[AI_MODEL_004] 模型不存在或已删除");
        }
        return m;
    }

    private static BigDecimal nonNegative(BigDecimal v) {
        return v == null || v.signum() < 0 ? BigDecimal.ZERO : v;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String AiRulesTruncate(String s, int max) {
        return org.flowengine.workai.domain.service.AiRules.truncate(s, max);
    }

    static Map<String, Object> providerView(Provider p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(p.id()));
        m.put("code", p.code());
        m.put("name", p.name());
        m.put("type", p.type());
        m.put("baseUrl", p.baseUrl());
        m.put("apiKeyMasked", p.apiKeyMasked() == null ? "" : p.apiKeyMasked());
        m.put("hasKey", p.apiKeyMasked() != null && !p.apiKeyMasked().isBlank());
        m.put("timeoutSeconds", p.timeoutSeconds());
        m.put("maxOutputTokens", p.maxOutputTokens());
        m.put("status", p.status());
        m.put("sort", p.sort());
        m.put("remark", p.remark());
        return m;
    }

    static Map<String, Object> modelView(Model x) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(x.id()));
        m.put("providerId", String.valueOf(x.providerId()));
        m.put("providerCode", x.providerCode());
        m.put("modelKey", x.modelKey());
        m.put("displayName", x.displayName());
        m.put("modelType", x.modelType());
        m.put("contextLength", x.contextLength());
        m.put("maxOutput", x.maxOutput());
        m.put("inputPrice", x.inputPrice());
        m.put("outputPrice", x.outputPrice());
        m.put("isDefault", x.isDefault());
        m.put("status", x.status());
        m.put("sort", x.sort());
        m.put("remark", x.remark());
        return m;
    }

    private static boolean validHttpUrl(String url) {
        return url != null && url.matches("^https?://[^\\s/]+(?::\\d{1,5})?(?:/[^\\s]*)?$");
    }
}