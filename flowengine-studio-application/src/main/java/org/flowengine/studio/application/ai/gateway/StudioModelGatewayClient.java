package org.flowengine.studio.application.ai.gateway;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.domain.ai.AiProviderException;
import org.flowengine.system.integration.ModelGatewayInvocationPort.StreamEvent;
import org.flowengine.system.integration.ModelGatewayInvocationPort.StreamListener;
import org.flowengine.system.integration.ModelGatewayTruncationSupport;
import org.flowengine.system.service.ModelGatewayActionPort;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * 20261227-chenweihua（STUDIO-AI-07）：Studio 统一模型调用入口。
 *
 * <p>所有生成/修复/规划/视觉调用统一经平台 {@link ModelGatewayActionPort}（路由、
 * 配额、熔断、超时、取消、成本计量、审计均由平台网关承担），不再直连 studio_ai_provider。
 * 本类只做：
 * <ul>
 *   <li>请求体装配：capability（chat/vision）、system、messages（含 images）、responseFormat、tools、stream、timeoutMs；</li>
 *   <li>失败显式化：平台降级/无可用能力位端点时抛 {@link AiProviderException}，不静默退化文本模型；</li>
 *   <li>截断检测：finishReason=length/max_tokens 时追加续写消息分片重试，仍截断则抛 MODEL_OUTPUT_TRUNCATED。</li>
 * </ul>
 */
public class StudioModelGatewayClient {

    public static final String DEFAULT_AGENT_CODE = "studio-ai";
    public static final String CODE_CAPABILITY_UNAVAILABLE = "MODEL_CAPABILITY_UNAVAILABLE";
    public static final String CODE_OUTPUT_TRUNCATED = ModelGatewayTruncationSupport.CODE_OUTPUT_TRUNCATED;
    public static final int DEFAULT_MAX_CONTINUATIONS = 2;
    public static final long DEFAULT_TIMEOUT_MS = 120_000L;

    private final ModelGatewayActionPort port;

    public StudioModelGatewayClient(ModelGatewayActionPort port) {
        this.port = Objects.requireNonNull(port, "ModelGatewayActionPort 不能为空");
    }

    /** 对话消息。images 仅 user 使用，支持图片 URL 或 data:image/... data URL。 */
    public record Message(String role, String content, List<String> images, String toolCallId) {
        public static Message system(String content) {
            return new Message("system", content, null, null);
        }

        public static Message user(String content) {
            return user(content, null);
        }

        public static Message user(String content, List<String> images) {
            return new Message("user", content, images == null || images.isEmpty() ? null : List.copyOf(images), null);
        }

        public static Message assistant(String content) {
            return new Message("assistant", content, null, null);
        }

        public static Message tool(String toolCallId, String content) {
            return new Message("tool", content, null, toolCallId);
        }
    }

    /** 平台模型调用参数。capability 默认 chat；responseFormat 默认 text；agentCode 默认 studio-ai。 */
    public record Call(
            String capability,
            String system,
            List<Message> messages,
            String prompt,
            int maxTokens,
            double temperature,
            String responseFormat,
            String responseSchema,
            List<Map<String, Object>> tools,
            long timeoutMs,
            String agentCode,
            Long taskId,
            String correlationId) {

        public Call {
            capability = capability == null || capability.isBlank()
                    ? "chat" : capability.trim().toLowerCase(Locale.ROOT);
            messages = messages == null ? List.of() : List.copyOf(messages);
            responseFormat = responseFormat == null || responseFormat.isBlank()
                    ? "text" : responseFormat.trim().toLowerCase(Locale.ROOT);
            responseSchema = responseSchema == null || responseSchema.isBlank() ? null : responseSchema.trim();
            tools = tools == null ? List.of() : List.copyOf(tools);
            timeoutMs = timeoutMs > 0 ? timeoutMs : DEFAULT_TIMEOUT_MS;
            agentCode = agentCode == null || agentCode.isBlank() ? DEFAULT_AGENT_CODE : agentCode.trim();
            prompt = prompt == null ? "" : prompt;
        }

        public static Call of(String capability, String system, String prompt, int maxTokens, String responseFormat) {
            return new Call(capability, system, List.of(), prompt, maxTokens, 0.2, responseFormat,
                    null, List.of(), DEFAULT_TIMEOUT_MS, DEFAULT_AGENT_CODE, null, null);
        }

        public Call withImages(List<String> images) {
            List<Message> next = new ArrayList<>(messages);
            next.add(Message.user(prompt, images));
            return new Call(capability, system, next, prompt, maxTokens, temperature, responseFormat,
                    responseSchema, tools, timeoutMs, agentCode, taskId, correlationId);
        }

        public Call withResponseSchema(String schemaJson) {
            return new Call(capability, system, messages, prompt, maxTokens, temperature, responseFormat,
                    schemaJson, tools, timeoutMs, agentCode, taskId, correlationId);
        }

        public Call withAgent(String agentCode, Long taskId, String correlationId) {
            return new Call(capability, system, messages, prompt, maxTokens, temperature, responseFormat,
                    responseSchema, tools, timeoutMs, agentCode, taskId, correlationId);
        }
    }

    /** 调用结果：聚合文本 + finishReason + 实际命中端点/模型 + 用量。 */
    public record Result(String content, String finishReason, String endpoint, String model,
                         List<Map<String, Object>> toolCalls, int promptTokens, int completionTokens,
                         boolean measured, int slices) {
    }

    /**
     * 发起一次（或截断后续写多次）模型调用。
     *
     * @param onDelta   可为 null；非空时开启流式并逐段回调增量正文
     * @param cancelled 可为 null；返回 true 时终止上游读取并抛「AI 生成已取消」
     */
    public Result complete(Call call, Consumer<String> onDelta, BooleanSupplier cancelled) {
        if (call == null) {
            throw new AiProviderException("AI 请求不能为空");
        }
        String capability = call.capability();
        List<Map<String, Object>> messages = new ArrayList<>();
        if (call.messages() != null && !call.messages().isEmpty()) {
            for (Message m : call.messages()) {
                messages.add(messageMap(m));
            }
        } else {
            messages.add(messageMap(Message.user(call.prompt())));
        }

        StringBuilder content = new StringBuilder();
        int promptTokens = 0;
        int completionTokens = 0;
        boolean measured = false;
        String finishReason = null;
        String endpoint = null;
        String model = null;
        List<Map<String, Object>> toolCalls = List.of();
        int maxSlices = 1 + Math.max(0, DEFAULT_MAX_CONTINUATIONS);
        boolean streaming = onDelta != null;
        int lastSlice = 0;

        for (int slice = 0; slice < maxSlices; slice++) {
            lastSlice = slice + 1;
            if (isCancelled(cancelled)) {
                throw new AiProviderException("AI 生成已取消");
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("agentCode", call.agentCode());
            body.put("capability", capability);
            if (call.system() != null && !call.system().isBlank()) {
                body.put("system", call.system());
            }
            body.put("messages", messages);
            body.put("prompt", call.prompt());
            body.put("maxTokens", call.maxTokens());
            body.put("temperature", call.temperature());
            body.put("responseFormat", call.responseFormat());
            if (call.responseSchema() != null) {
                body.put("responseSchema", call.responseSchema());
            }
            if (call.tools() != null && !call.tools().isEmpty()) {
                body.put("tools", call.tools());
            }
            if (call.taskId() != null) {
                body.put("taskId", call.taskId());
            }
            if (call.correlationId() != null && !call.correlationId().isBlank()) {
                body.put("correlationId", call.correlationId());
            }
            body.put("timeoutMs", call.timeoutMs());
            body.put("stream", streaming);

            StreamListener listener = null;
            if (streaming) {
                listener = new StreamListener() {
                    @Override
                    public void onEvent(StreamEvent event) {
                        if (event == null || !"delta".equals(event.type()) || event.delta() == null
                                || event.delta().isEmpty()) {
                            return;
                        }
                        if (isCancelled(cancelled)) {
                            throw new AiProviderException("AI 生成已取消");
                        }
                        onDelta.accept(event.delta());
                    }

                    @Override
                    public boolean cancelled() {
                        return isCancelled(cancelled) || Thread.currentThread().isInterrupted();
                    }
                };
            }

            Map<String, Object> response;
            try {
                response = port.invokeConversationForAgent(body, listener);
            } catch (AiProviderException e) {
                throw e;
            } catch (ServiceException e) {
                if (isCancelled(cancelled)) {
                    throw new AiProviderException("AI 生成已取消", e);
                }
                throw new AiProviderException(safeMessage(e), e);
            } catch (RuntimeException e) {
                if (isCancelled(cancelled)) {
                    throw new AiProviderException("AI 生成已取消", e);
                }
                throw new AiProviderException(safeMessage(e), e);
            }
            if (response == null) {
                throw new AiProviderException("模型网关无返回结果");
            }
            if (Boolean.TRUE.equals(response.get("degraded"))) {
                throw degradedException(response, capability);
            }

            String piece = str(response.get("output"));
            if (piece == null) {
                piece = "";
            }
            content.append(piece);
            endpoint = str(response.get("endpoint"));
            model = str(response.get("model"));
            finishReason = str(response.get("finishReason"));
            promptTokens += intOf(response.get("promptTokens"));
            completionTokens += intOf(response.get("completionTokens"));
            measured = measured || Boolean.TRUE.equals(response.get("measured"));
            List<Map<String, Object>> mappedCalls = mapToolCalls(response.get("toolCalls"));
            if (!mappedCalls.isEmpty()) {
                toolCalls = mappedCalls;
            }
            if (!ModelGatewayTruncationSupport.isTruncated(finishReason)) {
                return new Result(content.toString(), finishReason, endpoint, model, toolCalls,
                        promptTokens, completionTokens, measured, lastSlice);
            }
            if (slice < maxSlices - 1) {
                Map<String, Object> assistant = new LinkedHashMap<>();
                assistant.put("role", "assistant");
                assistant.put("content", piece);
                messages.add(assistant);
                Map<String, Object> continuation = new LinkedHashMap<>();
                continuation.put("role", "user");
                continuation.put("content", ModelGatewayTruncationSupport.CONTINUATION_PROMPT);
                messages.add(continuation);
            }
        }
        throw new AiProviderException("[" + CODE_OUTPUT_TRUNCATED + "] 模型输出在 " + lastSlice
                + " 个分片后仍被截断（finishReason=" + finishReason + "）");
    }

    private AiProviderException degradedException(Map<String, Object> response, String capability) {
        String errorCode = str(response.get("errorCode"));
        String reason = str(response.get("reason"));
        Object attemptsRaw = response.get("attempts");
        List<?> attempts = attemptsRaw instanceof List<?> l ? l : List.of();
        boolean onlyLocalFallback = attempts.size() == 1 && "local-fallback:DEGRADED".equals(String.valueOf(attempts.get(0)));
        if (CODE_CAPABILITY_UNAVAILABLE.equals(errorCode) || (attempts.isEmpty() && reason != null)
                || onlyLocalFallback) {
            return new AiProviderException("[" + CODE_CAPABILITY_UNAVAILABLE + "] 当前没有支持 capability="
                    + capability + " 的可用模型端点");
        }
        String message = str(response.get("errorMessage"));
        String detail = (errorCode == null ? "" : "[" + errorCode + "] ")
                + (message == null || message.isBlank() ? "模型调用失败" : message);
        return new AiProviderException(detail);
    }

    private Map<String, Object> messageMap(Message message) {
        Map<String, Object> m = new LinkedHashMap<>();
        String role = message.role() == null || message.role().isBlank() ? "user" : message.role().trim();
        m.put("role", role);
        if (message.content() != null) {
            m.put("content", message.content());
        }
        if (message.images() != null && !message.images().isEmpty()) {
            m.put("images", message.images());
        }
        if (message.toolCallId() != null) {
            m.put("toolCallId", message.toolCallId());
        }
        return m;
    }

    private List<Map<String, Object>> mapToolCalls(Object raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (!(raw instanceof List<?> list)) {
            return out;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            map.forEach((k, v) -> m.put(String.valueOf(k), v));
            out.add(m);
        }
        return out;
    }

    private boolean isCancelled(BooleanSupplier cancelled) {
        return (cancelled != null && cancelled.getAsBoolean()) || Thread.currentThread().isInterrupted();
    }

    private String safeMessage(RuntimeException e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            return "模型调用失败";
        }
        String cleaned = message.replaceAll("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ****");
        return cleaned.length() > 240 ? cleaned.substring(0, 240) : cleaned;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static int intOf(Object o) {
        if (o instanceof Number n) {
            return n.intValue();
        }
        if (o == null) {
            return 0;
        }
        try {
            return Integer.parseInt(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
