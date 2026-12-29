package org.flowengine.studio.application.ai.generation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.integration.ModelGatewayInvocationPort;
import org.flowengine.system.integration.ModelGatewaySecretResolver;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 生成模型端口默认实现：适配既有模型网关（{@link ModelGatewayInvocationPort}，由
 * {@code WorkAiModelGatewayAdapter} 委托 {@code OpenAiCompatibleLlmGateway}）。
 * <p>
 * 设计要点：
 * <ul>
 *   <li>不新建 HTTP 客户端、不改 ModelGateway/WorkAi 文件；只读 {@code sys_model_endpoint}
 *       ACTIVE 端点并按既有 {@code rankEndpoints} 排序后逐个调用（失败故障转移到下一端点）；</li>
 *   <li>密钥只经 {@link ModelGatewaySecretResolver}（env:// 或 secret://）解析，绝不落日志/返回值；</li>
 *   <li>取消传播：调用前后检查 {@link GenerationCancelToken}，取消立即抛
 *       {@link GenerationException.Cancelled}；</li>
 *   <li>上游异常统一归一为 {@link GenerationException.Upstream}（稳定错误码 + 脱敏消息）；
 *       {@code finishReason=length} 截断按 MODEL_TRUNCATED 失败处理，不做静默截断落库；</li>
 *   <li>STUDIO-AI-07 完成流式/多模态网关扩展后，以新 Bean（{@code @Primary}）或关闭
 *       {@code flowengine.studio.ai.generation.model-adapter} 开关替换本适配器。</li>
 * </ul>
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "flowengine.studio.ai.generation", name = "model-adapter",
        havingValue = "model-gateway", matchIfMissing = true)
public class ModelGatewayStudioGenerationModelAdapter implements StudioGenerationModelPort {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String DEFAULT_PROTOCOL = "OPENAI_COMPATIBLE";
    private static final String CAPABILITY = "chat";

    private final ModelGatewayInvocationPort invocationPort;
    private final SysModelEndpointMapper endpointMapper;

    @Autowired
    public ModelGatewayStudioGenerationModelAdapter(ObjectProvider<ModelGatewayInvocationPort> invocationProvider,
                                                    ObjectProvider<SysModelEndpointMapper> endpointProvider) {
        this(invocationProvider == null ? null : invocationProvider.getIfAvailable(),
                endpointProvider == null ? null : endpointProvider.getIfAvailable());
    }

    public ModelGatewayStudioGenerationModelAdapter(ModelGatewayInvocationPort invocationPort,
                                                    SysModelEndpointMapper endpointMapper) {
        this.invocationPort = invocationPort;
        this.endpointMapper = endpointMapper;
    }

    @Override
    public GenerateResult generate(GenerateRequest request) {
        if (request == null) {
            throw new GenerationException.Upstream("MODEL_REQUEST_INVALID", "模型请求不能为空", false);
        }
        checkCancelled(request);
        if (invocationPort == null || endpointMapper == null) {
            throw new GenerationException.Upstream("MODEL_GATEWAY_UNAVAILABLE",
                    "未接入可用的模型网关（ModelGatewayInvocationPort/端点注册不可用）", false);
        }
        long startedNanos = System.nanoTime();
        List<SysModelEndpoint> candidates = loadCandidates(request);
        if (candidates.isEmpty()) {
            throw new GenerationException.Upstream("MODEL_GATEWAY_UNAVAILABLE",
                    "未登记可用的 ACTIVE 模型端点（capability=" + CAPABILITY + "）", false);
        }
        List<SysModelEndpoint> ordered = rank(candidates, request);
        String prompt = composePrompt(request.systemPrompt(), request.userPrompt());
        String lastCode = "MODEL_UPSTREAM_ERROR";
        String lastMessage = "模型调用失败";
        boolean lastRetryable = true;
        for (SysModelEndpoint endpoint : ordered) {
            checkCancelled(request);
            String apiKey;
            try {
                apiKey = ModelGatewaySecretResolver.resolve(endpoint.getApiKeyRef());
            } catch (RuntimeException e) {
                lastCode = "MODEL_SECRET_RESOLVE_FAILED";
                lastMessage = GenerationSanitizer.sanitizeMessage(e.getMessage());
                lastRetryable = false;
                continue;
            }
            String baseUrl = resolveBaseUrl(endpoint);
            if (baseUrl == null) {
                lastCode = "MODEL_BASE_URL_MISSING";
                lastMessage = "端点缺少上游地址: " + endpoint.getCode();
                lastRetryable = false;
                continue;
            }
            String protocol = resolveProtocol(endpoint);
            // 20261228-AI16：流式首 token —— 以 stream=true + StreamListener 调网关，把模型增量实时转给
            // request.onDelta（此前走 13 参旧构造，网关仍以 SSE 读取但增量被丢弃，首 token 只能等整段返回）。
            final java.util.concurrent.atomic.AtomicBoolean deltaEmitted =
                    new java.util.concurrent.atomic.AtomicBoolean(false);
            try {
                ModelGatewayInvocationPort.StreamListener listener = new ModelGatewayInvocationPort.StreamListener() {
                    @Override
                    public void onEvent(ModelGatewayInvocationPort.StreamEvent event) {
                        if (event == null || !"delta".equals(event.type())) {
                            return;
                        }
                        String fragment = event.delta();
                        if (fragment == null || fragment.isEmpty()) {
                            return;
                        }
                        deltaEmitted.set(true);
                        if (request.onDelta() != null) {
                            request.onDelta().accept(fragment);
                        }
                    }

                    @Override
                    public boolean cancelled() {
                        GenerationCancelToken token = request.cancelToken();
                        return (token != null && token.isCancelled()) || Thread.currentThread().isInterrupted();
                    }
                };
                ModelGatewayInvocationPort.InvocationRequest invocation =
                        new ModelGatewayInvocationPort.InvocationRequest(
                                endpoint.getEndpointId(),
                                endpoint.getCode(),
                                endpoint.getProvider(),
                                endpoint.getPriority() == null ? 0 : endpoint.getPriority(),
                                endpoint.getWeight() == null ? 100 : endpoint.getWeight(),
                                baseUrl,
                                protocol,
                                apiKey,
                                endpoint.getModel(),
                                CAPABILITY,
                                prompt,
                                request.maxOutputTokens(),
                                request.temperature(),
                                null, null, "text", null, null, true, 0L);
                ModelGatewayInvocationPort.InvocationResult result = invocationPort.invoke(invocation, listener);
                checkCancelled(request);
                reportHealth(endpoint.getCode(), true);
                String content = result == null || result.content() == null ? "" : result.content();
                if (content.isBlank()) {
                    if (deltaEmitted.get()) {
                        throw new GenerationException.Upstream("MODEL_EMPTY_OUTPUT",
                                "模型流已输出片段但最终内容为空", false);
                    }
                    lastCode = "MODEL_EMPTY_OUTPUT";
                    lastMessage = "模型返回空内容";
                    lastRetryable = true;
                    continue;
                }
                if ("length".equalsIgnoreCase(result.finishReason())) {
                    if (deltaEmitted.get()) {
                        // 已经下发过增量：换端点重放会把两段内容拼在一起，直接按截断失败返回
                        throw new GenerationException.Upstream("MODEL_TRUNCATED",
                                "模型输出达到长度上限被截断（已下发流式增量，不重放到下一端点）", false);
                    }
                    lastCode = "MODEL_TRUNCATED";
                    lastMessage = "模型输出达到长度上限被截断";
                    lastRetryable = true;
                    continue;
                }
                long latencyMs = (System.nanoTime() - startedNanos) / 1_000_000L;
                String modelKey = endpoint.getCode() + ":" + endpoint.getModel();
                return new GenerateResult(
                        content,
                        modelKey,
                        Math.max(0, result.promptTokens()),
                        Math.max(0, result.completionTokens()),
                        latencyMs,
                        result.finishReason(),
                        null);
            } catch (GenerationException.Cancelled cancelled) {
                throw cancelled;
            } catch (GenerationException.Upstream upstream) {
                reportHealth(endpoint.getCode(), false);
                throw upstream;
            } catch (RuntimeException e) {
                // 20261228-AI16：流中取消时网关抛出 WaChatException.aborted()（RuntimeException），
                // 必须在归类上游错误前把取消映射为 Cancelled，否则 run 会被误记为 FAILED/MODEL_UPSTREAM_ERROR。
                checkCancelled(request);
                reportHealth(endpoint.getCode(), false);
                lastCode = classify(e);
                lastMessage = GenerationSanitizer.sanitizeMessage(e.getMessage());
                if (deltaEmitted.get()) {
                    // 注意：若已向客户端下发模型增量，不得再切换下一端点重放（否则输出重复）
                    throw new GenerationException.Upstream(lastCode, lastMessage, false);
                }
                lastRetryable = !"MODEL_CONFIG_ERROR".equals(lastCode) && !"MODEL_GATEWAY_UNAVAILABLE".equals(lastCode);
            }
        }
        throw new GenerationException.Upstream(lastCode, lastMessage, lastRetryable);
    }

    private List<SysModelEndpoint> loadCandidates(GenerateRequest request) {
        String tenantId = request.tenantId() == null || request.tenantId().isBlank() ? "000000" : request.tenantId();
        List<SysModelEndpoint> all = endpointMapper.selectList(new LambdaQueryWrapper<SysModelEndpoint>()
                .eq(SysModelEndpoint::getTenantId, tenantId)
                .eq(SysModelEndpoint::getStatus, "ACTIVE")
                .orderByDesc(SysModelEndpoint::getPriority));
        List<SysModelEndpoint> out = new ArrayList<>();
        if (all == null) {
            return out;
        }
        for (SysModelEndpoint endpoint : all) {
            if (endpoint != null && capabilities(endpoint).contains(CAPABILITY)) {
                out.add(endpoint);
            }
        }
        return out;
    }

    private List<SysModelEndpoint> rank(List<SysModelEndpoint> candidates, GenerateRequest request) {
        List<SysModelEndpoint> pool = new ArrayList<>(candidates);
        String requestedModel = request.modelKey();
        if (requestedModel != null && !requestedModel.isBlank()) {
            String hint = requestedModel.trim().toLowerCase(Locale.ROOT);
            pool.sort((a, b) -> Boolean.compare(matches(a, hint), matches(b, hint)));
        }
        if (pool.size() <= 1) {
            return pool;
        }
        try {
            List<ModelGatewayInvocationPort.InvocationRequest> rankInput = new ArrayList<>(pool.size());
            for (SysModelEndpoint e : pool) {
                rankInput.add(new ModelGatewayInvocationPort.InvocationRequest(
                        e.getEndpointId(), e.getCode(), e.getProvider(),
                        e.getPriority() == null ? 0 : e.getPriority(),
                        e.getWeight() == null ? 100 : e.getWeight(),
                        e.getBaseUrl() == null ? "" : e.getBaseUrl(), resolveProtocol(e), "",
                        e.getModel(), CAPABILITY, "", request.maxOutputTokens(), request.temperature()));
            }
            List<String> order = invocationPort.rankEndpoints(rankInput);
            if (order == null || order.isEmpty()) {
                return pool;
            }
            Map<String, SysModelEndpoint> byCode = new LinkedHashMap<>();
            for (SysModelEndpoint e : pool) {
                byCode.put(e.getCode(), e);
            }
            List<SysModelEndpoint> sorted = new ArrayList<>(pool.size());
            for (String code : order) {
                SysModelEndpoint match = byCode.remove(code);
                if (match != null) {
                    sorted.add(match);
                }
            }
            sorted.addAll(byCode.values());
            return sorted;
        } catch (RuntimeException e) {
            return pool;
        }
    }

    private static boolean matches(SysModelEndpoint endpoint, String hint) {
        return (endpoint.getCode() != null && endpoint.getCode().toLowerCase(Locale.ROOT).contains(hint))
                || (endpoint.getModel() != null && endpoint.getModel().toLowerCase(Locale.ROOT).contains(hint));
    }

    private void checkCancelled(GenerateRequest request) {
        GenerationCancelToken token = request.cancelToken();
        if (token != null && token.isCancelled()) {
            throw new GenerationException.Cancelled("生成已取消");
        }
        if (Thread.currentThread().isInterrupted()) {
            throw new GenerationException.Cancelled("生成已取消");
        }
    }

    private void reportHealth(String endpointCode, boolean success) {
        try {
            invocationPort.reportEndpointHealth(endpointCode, success);
        } catch (RuntimeException ignored) {
            // 健康上报为尽力而为，不影响主流程错误分类
        }
    }

    private static String composePrompt(String systemPrompt, String userPrompt) {
        String system = systemPrompt == null ? "" : systemPrompt.trim();
        String user = userPrompt == null ? "" : userPrompt.trim();
        if (system.isEmpty()) {
            return user;
        }
        if (user.isEmpty()) {
            return system;
        }
        return system + "\n\n" + user;
    }

    private static List<String> capabilities(SysModelEndpoint endpoint) {
        String raw = endpoint.getCapabilities();
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        try {
            JsonNode node = MAPPER.readTree(raw);
            if (node.isArray()) {
                List<String> caps = new ArrayList<>();
                for (JsonNode item : node) {
                    if (item.isTextual()) {
                        caps.add(item.asText().trim().toLowerCase(Locale.ROOT));
                    }
                }
                return caps;
            }
        } catch (Exception ignored) {
            // 兼容非标准存储：退化为包含匹配
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        List<String> fallback = new ArrayList<>();
        if (lower.contains("\"chat\"") || lower.matches(".*\\bchat\\b.*")) {
            fallback.add("chat");
        }
        if (lower.contains("\"vision\"") || lower.matches(".*\\bvision\\b.*")) {
            fallback.add("vision");
        }
        return fallback;
    }

    private static String resolveBaseUrl(SysModelEndpoint endpoint) {
        if (endpoint.getBaseUrl() != null && !endpoint.getBaseUrl().isBlank()) {
            return endpoint.getBaseUrl().trim();
        }
        String code = envCode(endpoint.getCode());
        for (String key : List.of("MODEL_ENDPOINT_" + code + "_BASE_URL", code + "_BASE_URL")) {
            String value = System.getenv(key);
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private static String resolveProtocol(SysModelEndpoint endpoint) {
        String code = envCode(endpoint.getCode());
        String protocol = System.getenv("MODEL_ENDPOINT_" + code + "_PROTOCOL");
        return protocol == null || protocol.isBlank() ? DEFAULT_PROTOCOL : protocol.trim();
    }

    private static String envCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
    }

    /** 上游异常分类：沿用网关稳定错误码约定（AI_TIMEOUT / AI_BUSY / MODEL_GATEWAY_UNAVAILABLE 等）。 */
    static String classify(RuntimeException error) {
        String message = error.getMessage() == null ? "" : error.getMessage();
        String upper = message.toUpperCase(Locale.ROOT);
        if (upper.contains("AI_TIMEOUT") || upper.contains("TIMEOUT") || message.contains("超时")) {
            return "MODEL_TIMEOUT";
        }
        if (upper.contains("AI_BUSY") || upper.contains("RATE") || upper.contains("429") || message.contains("限流")) {
            return "MODEL_RATE_LIMITED";
        }
        if (upper.contains("MODEL_GATEWAY_UNAVAILABLE")) {
            return "MODEL_GATEWAY_UNAVAILABLE";
        }
        if (upper.contains("AI_PROVIDER_UNCONFIGURED") || upper.contains("协议") || upper.contains("UNSUPPORTED")) {
            return "MODEL_CONFIG_ERROR";
        }
        return "MODEL_UPSTREAM_ERROR";
    }
}
