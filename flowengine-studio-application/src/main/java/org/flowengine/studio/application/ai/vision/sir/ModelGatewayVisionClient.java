package org.flowengine.studio.application.ai.vision.sir;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.gateway.StudioModelGatewayClient;
import org.flowengine.studio.application.ai.vision.VisionConstants;
import org.flowengine.studio.application.ai.vision.VisionException;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.flowengine.system.service.ModelGatewayActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 20261227-chenweihua STUDIO-AI-21：VLM 调用实现——统一经平台 ModelGateway（VISION 能力位）。
 * <p>
 * 主备自动切换、能力位精确路由、配额/熔断/超时/审计由 {@code ModelGatewayActionService} 负责；
 * 本类只负责装配多模态消息（data URL 仅用于即时请求，绝不写入日志/摘要/异常文本）。
 */
@Slf4j
@Component
public class ModelGatewayVisionClient implements VisionVlmPort {

    private static final Pattern DATA_URL = Pattern.compile("data:image/[a-zA-Z0-9.+-]+;base64,[A-Za-z0-9+/=\\s]+");

    private final StudioModelGatewayClient client;
    private final VisionSettings settings;

    @Autowired
    public ModelGatewayVisionClient(ObjectProvider<ModelGatewayActionPort> portProvider, VisionSettings settings) {
        this(portProvider == null ? null : portProvider.getIfAvailable(), settings);
    }

    public ModelGatewayVisionClient(ModelGatewayActionPort port, VisionSettings settings) {
        this.client = port == null ? null : new StudioModelGatewayClient(port);
        this.settings = settings == null ? new VisionSettings() : settings;
    }

    @Override
    public VlmResult complete(VlmRequest request) {
        if (client == null) {
            throw new VisionException(VisionConstants.ERR_MODEL_UNAVAILABLE,
                    "未接入可用的模型网关（ModelGatewayActionPort 不可用）", false);
        }
        if (request == null) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "VLM 请求不能为空");
        }
        String capability = request.capability();
        List<StudioModelGatewayClient.Message> messages = request.imageDataUrls().isEmpty()
                ? List.of(StudioModelGatewayClient.Message.user(request.prompt()))
                : List.of(StudioModelGatewayClient.Message.user(request.prompt(), request.imageDataUrls()));
        StudioModelGatewayClient.Call call = new StudioModelGatewayClient.Call(
                capability,
                request.system(),
                messages,
                request.prompt(),
                request.maxTokens() <= 0 ? settings.getVlmMaxTokens() : request.maxTokens(),
                request.temperature(),
                "json_object",
                null,
                List.of(),
                settings.getVlmTimeoutMs(),
                "studio-ai-vision",
                null,
                request.correlationId());
        try {
            StudioModelGatewayClient.Result result = client.complete(call, null, null);
            return new VlmResult(
                    result.content(),
                    result.finishReason(),
                    result.endpoint(),
                    result.model(),
                    result.promptTokens(),
                    result.completionTokens(),
                    result.slices());
        } catch (VisionException e) {
            throw e;
        } catch (RuntimeException e) {
            throw translate(e, capability);
        }
    }

    static VisionException translate(RuntimeException error, String capability) {
        String message = sanitize(error.getMessage());
        String upper = message == null ? "" : message.toUpperCase();
        if (upper.contains(StudioModelGatewayClient.CODE_CAPABILITY_UNAVAILABLE)
                || upper.contains("NO_AVAILABLE_ENDPOINT")) {
            return new VisionException(VisionConstants.ERR_MODEL_UNAVAILABLE,
                    "当前没有支持 capability=" + capability + " 的可用模型端点", false);
        }
        if (upper.contains(StudioModelGatewayClient.CODE_OUTPUT_TRUNCATED)
                || upper.contains("MODEL_OUTPUT_TRUNCATED")) {
            return new VisionException(VisionConstants.ERR_MODEL_TRUNCATED,
                    "视觉模型输出被截断（续写后仍不完整）", true);
        }
        if (upper.contains("TIMEOUT") || message.contains("超时")) {
            return new VisionException("MODEL_TIMEOUT", "视觉模型调用超时: " + message, true);
        }
        if (upper.contains("RATE") || upper.contains("429") || message.contains("限流")) {
            return new VisionException("MODEL_RATE_LIMITED", "视觉模型调用限流: " + message, true);
        }
        return new VisionException("MODEL_UPSTREAM_ERROR", "视觉模型调用失败: " + message, true);
    }

    /** 脱敏：移除 data URL / Bearer 令牌，避免原图 base64 或密钥进入日志/异常/摘要。 */
    public static String sanitize(String message) {
        if (message == null) {
            return "模型调用失败";
        }
        String cleaned = DATA_URL.matcher(message).replaceAll("data:image/***");
        cleaned = cleaned.replaceAll("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ****");
        return cleaned.length() > 300 ? cleaned.substring(0, 300) : cleaned;
    }
}
