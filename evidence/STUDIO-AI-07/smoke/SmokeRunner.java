import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.gateway.StudioModelGatewayClient;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.integration.ModelGatewayInvocationPort.StreamEvent;
import org.flowengine.system.integration.WorkAiModelGatewayAdapter;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.flowengine.system.mapper.SysModelUsageMapper;
import org.flowengine.system.service.impl.ModelGatewayActionService;
import org.flowengine.workai.infrastructure.ai.OpenAiCompatibleLlmGateway;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRateLimiter;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRetryExecutor;
import org.flowengine.workai.infrastructure.ai.gateway.LlmProtocolRegistry;
import org.flowengine.workai.infrastructure.ai.gateway.OpenAiCompatibleProtocol;
import org.flowengine.workai.infrastructure.ai.gateway.ResilientModelClient;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 20261227-chenweihua（STUDIO-AI-07）真实上游冒烟 runner。
 *
 * <p>放在 evidence 目录，不进入仓库测试集；使用真实 OpenAiCompatibleLlmGateway +
 * WorkAiModelGatewayAdapter + ModelGatewayActionService + StudioModelGatewayClient，
 * 密钥只从环境变量 WORKAI_AI_API_KEY 解析（经 env:// 引用），绝不打印或落盘。
 */
public class SmokeRunner {

    private static final ObjectMapper M = new ObjectMapper();
    private static final String BASE_URL = "https://token-plan.cn-beijing.maas.aliyuncs.com/compatible-mode/v1";
    private static final long TIMEOUT_MS = 120_000L;

    private static int passCount = 0;
    private static int failCount = 0;

    interface Scenario {
        void run() throws Exception;
    }

    public static void main(String[] args) {
        String key = System.getenv("WORKAI_AI_API_KEY");
        if (key == null || key.isBlank()) {
            log("status=BLOCKED reason=WORKAI_AI_API_KEY_MISSING");
            System.exit(2);
        }
        log("status=START keyPresent=true (key value never printed or written)");

        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        OpenAiCompatibleProtocol protocol = new OpenAiCompatibleProtocol(props);
        LlmProtocolRegistry registry = new LlmProtocolRegistry(List.of(protocol));
        GatewayRateLimiter rateLimiter = new GatewayRateLimiter(props);
        GatewayRetryExecutor retryExecutor = GatewayRetryExecutor.from(props);
        ResilientModelClient client = new ResilientModelClient(registry, rateLimiter, retryExecutor);
        OpenAiCompatibleLlmGateway gateway = new OpenAiCompatibleLlmGateway(client, props);
        WorkAiModelGatewayAdapter adapter = new WorkAiModelGatewayAdapter(gateway);

        AtomicReference<List<SysModelEndpoint>> endpointRef = new AtomicReference<>(List.of());
        SysModelEndpointMapper endpointMapper = mapperProxy(SysModelEndpointMapper.class, "endpoint", endpointRef);
        SysModelUsageMapper usageMapper = mapperProxy(SysModelUsageMapper.class, "usage", endpointRef);
        ModelGatewayActionService service = new ModelGatewayActionService(endpointMapper, usageMapper, adapter);

        LoginUser user = new LoginUser();
        user.setUserId(1L);
        user.setTenantId("000000");
        user.setMenuPermission(Set.of("portal:layout:query", "system:config:edit"));

        String imageDataUrl;
        try {
            imageDataUrl = testImageDataUrl();
        } catch (Exception e) {
            log("status=ABORTED reason=image_generation_failed error=" + safe(e));
            System.exit(3);
            return;
        }

        try (MockedStatic<LoginHelper> login = Mockito.mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = Mockito.mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            SysModelEndpoint chatDeepseek = endpoint(6L, "dashscope-kernel-20261225085310",
                    "deepseek-v4.1-flash-1214", "[\"chat\"]", 100, BASE_URL);
            SysModelEndpoint visionDeepseek = endpoint(14L, "vision-primary-deepseek-v4.1-flash-1214",
                    "deepseek-v4.1-flash-1214", "[\"vision\"]", 200, BASE_URL);
            SysModelEndpoint visionQwen = endpoint(15L, "vision-backup-qwen3.8-flash",
                    "qwen3.8-flash", "[\"vision\"]", 100, BASE_URL);
            SysModelEndpoint visionPrimaryBroken = endpoint(114L, "vision-primary-broken-smoke",
                    "deepseek-v4.1-flash-1214", "[\"vision\"]", 200, "http://127.0.0.1:1/v1");

            final String dataUrl = imageDataUrl;

            run("1-chat-stream-json_object", () -> {
                endpointRef.set(List.of(chatDeepseek));
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("capability", "chat");
                body.put("system", "你是严格的 JSON 输出助手，只输出一个 JSON 对象，不要输出 Markdown 或多余解释。");
                body.put("messages", List.of(Map.of("role", "user",
                        "content", "只输出 JSON 对象：{\"ok\":true,\"task\":\"STUDIO-AI-07\",\"streaming\":true}")));
                body.put("responseFormat", "json_object");
                body.put("stream", true);
                body.put("maxTokens", 1024);
                body.put("temperature", 0.0);
                body.put("timeoutMs", TIMEOUT_MS);
                body.put("agentCode", "studio-ai-smoke");
                body.put("correlationId", "smoke-1");

                AtomicInteger deltaEvents = new AtomicInteger();
                StringBuilder streamed = new StringBuilder();
                Map<String, Object> out = service.invokeConversationForAgent(body, ev -> {
                    if (ev != null && "delta".equals(ev.type()) && ev.delta() != null) {
                        deltaEvents.incrementAndGet();
                        streamed.append(ev.delta());
                    }
                });
                String content = str(out.get("output"));
                boolean jsonParsed = parseJsonObject(content);
                boolean streamMatches = content.trim().equals(streamed.toString().trim());
                log("scenario=1-chat-stream-json_object status=" + (jsonParsed && deltaEvents.get() > 0 ? "PASS" : "FAIL")
                        + " endpoint=" + out.get("endpoint") + " model=" + out.get("model")
                        + " finishReason=" + out.get("finishReason") + " degraded=" + out.get("degraded")
                        + " attempts=" + out.get("attempts")
                        + " deltaEvents=" + deltaEvents.get() + " streamMatches=" + streamMatches
                        + " jsonParsed=" + jsonParsed
                        + " usage=" + out.get("usage")
                        + " contentPreview=" + preview(content));
                if (!(jsonParsed && deltaEvents.get() > 0)) {
                    throw new IllegalStateException("structured streaming expectation failed");
                }
            });

            run("2-vision-deepseek", () -> {
                endpointRef.set(List.of(visionDeepseek));
                Map<String, Object> body = visionBody(dataUrl, "只回答：左半边是什么颜色、右半边是什么颜色。");
                AtomicInteger deltas = new AtomicInteger();
                Map<String, Object> out = service.invokeConversationForAgent(body, ev -> {
                    if (ev != null && "delta".equals(ev.type())) deltas.incrementAndGet();
                });
                String content = str(out.get("output"));
                boolean colorMatch = mentionsColor(content);
                log("scenario=2-vision-deepseek status=" + (colorMatch ? "PASS" : "FAIL")
                        + " endpoint=" + out.get("endpoint") + " model=" + out.get("model")
                        + " finishReason=" + out.get("finishReason") + " degraded=" + out.get("degraded")
                        + " attempts=" + out.get("attempts") + " deltaEvents=" + deltas.get()
                        + " colorMatch=" + colorMatch + " usage=" + out.get("usage")
                        + " contentPreview=" + preview(content));
                if (!colorMatch) {
                    throw new IllegalStateException("deepseek vision did not identify image colors");
                }
            });

            run("3-vision-qwen", () -> {
                // 注意：DB 中 qwen 视觉端点为 GRAY（待 MODEL 评测门禁通过后激活）；此处用内存副本置 ACTIVE 仅验证真实连通性，不改库
                endpointRef.set(List.of(visionQwen));
                Map<String, Object> body = visionBody(dataUrl, "只回答：左半边是什么颜色、右半边是什么颜色。");
                AtomicInteger deltas = new AtomicInteger();
                Map<String, Object> out = service.invokeConversationForAgent(body, ev -> {
                    if (ev != null && "delta".equals(ev.type())) deltas.incrementAndGet();
                });
                String content = str(out.get("output"));
                boolean colorMatch = mentionsColor(content);
                log("scenario=3-vision-qwen status=" + (colorMatch ? "PASS" : "FAIL")
                        + " endpoint=" + out.get("endpoint") + " model=" + out.get("model")
                        + " finishReason=" + out.get("finishReason") + " degraded=" + out.get("degraded")
                        + " attempts=" + out.get("attempts") + " deltaEvents=" + deltas.get()
                        + " colorMatch=" + colorMatch + " usage=" + out.get("usage")
                        + " contentPreview=" + preview(content));
                if (!colorMatch) {
                    throw new IllegalStateException("qwen vision did not identify image colors");
                }
            });

            run("4-vision-primary-failover-to-qwen", () -> {
                endpointRef.set(List.of(visionPrimaryBroken, visionQwen));
                Map<String, Object> body = visionBody(dataUrl, "只回答：左半边是什么颜色、右半边是什么颜色。");
                Map<String, Object> out = service.invokeConversationForAgent(body, null);
                String content = str(out.get("output"));
                List<?> attempts = out.get("attempts") instanceof List<?> l ? l : List.of();
                boolean failoverOk = Boolean.FALSE.equals(out.get("degraded"))
                        && "vision-backup-qwen3.8-flash".equals(out.get("endpoint"))
                        && "qwen3.8-flash".equals(out.get("model"))
                        && attempts.size() >= 2
                        && String.valueOf(attempts.get(0)).startsWith("vision-primary-broken-smoke:")
                        && String.valueOf(attempts.get(attempts.size() - 1)).equals("vision-backup-qwen3.8-flash:OK")
                        && !content.isBlank();
                log("scenario=4-vision-primary-failover-to-qwen status=" + (failoverOk ? "PASS" : "FAIL")
                        + " endpoint=" + out.get("endpoint") + " model=" + out.get("model")
                        + " actualModel=" + out.get("actualModel")
                        + " finishReason=" + out.get("finishReason") + " degraded=" + out.get("degraded")
                        + " attempts=" + attempts + " usage=" + out.get("usage")
                        + " contentPreview=" + preview(content));
                if (!failoverOk) {
                    throw new IllegalStateException("vision failover to qwen backup failed");
                }
            });

            run("5-studio-model-gateway-client-json", () -> {
                endpointRef.set(List.of(chatDeepseek));
                StudioModelGatewayClient studioClient = new StudioModelGatewayClient(service);
                StudioModelGatewayClient.Call call = StudioModelGatewayClient.Call
                        .of("chat", "你是严格的 JSON 输出助手，只输出一个 JSON 对象，不要输出 Markdown 或多余解释。",
                                "只输出 JSON 对象：{\"ok\":true,\"via\":\"studio-model-gateway\"}", 1024, "json_object")
                        .withAgent("studio-ai-smoke", null, "smoke-5");
                AtomicInteger deltas = new AtomicInteger();
                StudioModelGatewayClient.Result r = studioClient.complete(call, d -> deltas.incrementAndGet(), null);
                boolean ok = parseJsonObject(r.content()) && deltas.get() > 0;
                log("scenario=5-studio-model-gateway-client-json status=" + (ok ? "PASS" : "FAIL")
                        + " endpoint=" + r.endpoint() + " model=" + r.model()
                        + " finishReason=" + r.finishReason() + " slices=" + r.slices()
                        + " deltaEvents=" + deltas.get()
                        + " promptTokens=" + r.promptTokens() + " completionTokens=" + r.completionTokens()
                        + " measured=" + r.measured() + " contentPreview=" + preview(r.content()));
                if (!ok) {
                    throw new IllegalStateException("studio unified client json path failed");
                }
            });
        }

        log("status=SUMMARY pass=" + passCount + " fail=" + failCount);
        System.exit(failCount == 0 ? 0 : 1);
    }

    private static Map<String, Object> visionBody(String dataUrl, String prompt) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "user");
        message.put("content", prompt);
        message.put("images", List.of(dataUrl));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("capability", "vision");
        body.put("messages", List.of(message));
        body.put("maxTokens", 256);
        body.put("temperature", 0.0);
        body.put("timeoutMs", TIMEOUT_MS);
        body.put("agentCode", "studio-ai-smoke");
        return body;
    }

    private static SysModelEndpoint endpoint(long id, String code, String model, String capabilities,
                                             int priority, String baseUrl) {
        SysModelEndpoint e = new SysModelEndpoint();
        e.setEndpointId(id);
        e.setTenantId("000000");
        e.setCode(code);
        e.setProvider("aliyun-dashscope");
        e.setModel(model);
        e.setCapabilities(capabilities);
        e.setPriority(priority);
        e.setWeight(100);
        e.setStatus("ACTIVE");
        e.setApiKeyRef("env://WORKAI_AI_API_KEY");
        e.setBaseUrl(baseUrl);
        e.setQuotaTokens(200000);
        e.setCostPer1k(new BigDecimal("0.01"));
        e.setDataRegion("CN");
        return e;
    }

    private static void run(String name, Scenario scenario) {
        try {
            scenario.run();
            passCount++;
        } catch (Throwable t) {
            failCount++;
            log("scenario=" + name + " status=FAIL error=" + safe(t));
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T mapperProxy(Class<T> type, String kind, AtomicReference<List<SysModelEndpoint>> endpointRef) {
        InvocationHandler handler = (proxy, method, args) -> {
            String n = method.getName();
            if ("selectList".equals(n)) {
                return "endpoint".equals(kind) ? new ArrayList<>(endpointRef.get()) : new ArrayList<>();
            }
            if ("insert".equals(n) || "updateById".equals(n)) {
                return 1;
            }
            if ("selectCount".equals(n)) {
                return 0L;
            }
            if ("toString".equals(n)) {
                return kind + "MapperProxy";
            }
            if ("hashCode".equals(n)) {
                return System.identityHashCode(proxy);
            }
            if ("equals".equals(n)) {
                return proxy == args[0];
            }
            Class<?> rt = method.getReturnType();
            if (rt == boolean.class) return false;
            if (rt == int.class) return 0;
            if (rt == long.class) return 0L;
            if (rt == double.class) return 0d;
            if (rt.isPrimitive()) return 0;
            return null;
        };
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    private static String testImageDataUrl() throws Exception {
        BufferedImage img = new BufferedImage(48, 48, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 48; y++) {
            for (int x = 0; x < 48; x++) {
                img.setRGB(x, y, x < 24 ? 0xFF0000 : 0x0000FF);
            }
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bos);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(bos.toByteArray());
    }

    private static boolean parseJsonObject(String content) {
        if (content == null || content.isBlank()) return false;
        try {
            JsonNode n = M.readTree(content.trim());
            return n != null && n.isObject();
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean mentionsColor(String content) {
        if (content == null) return false;
        String c = content.toLowerCase();
        boolean red = c.contains("红") || c.contains("red");
        boolean blue = c.contains("蓝") || c.contains("blue");
        return red && blue;
    }

    private static String preview(String content) {
        if (content == null) return "\"\"";
        String oneLine = content.replace("\r", " ").replace("\n", " ").trim();
        if (oneLine.length() > 200) oneLine = oneLine.substring(0, 200) + "...";
        return "\"" + oneLine.replace("\"", "'") + "\"";
    }

    private static String safe(Throwable t) {
        String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        msg = msg.replace("\r", " ").replace("\n", " ");
        return t.getClass().getSimpleName() + "(" + (msg.length() > 300 ? msg.substring(0, 300) : msg) + ")";
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static void log(String s) {
        System.out.println("[SMOKE] " + s);
    }
}
