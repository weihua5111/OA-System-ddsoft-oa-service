package org.flowengine.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.system.service.ModelGatewayActionPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * IM AI 文本生成封装（摘要 / FAQ 答复起草共用）。
 * 20261227-chenweihua：
 * 1) 统一走 ModelGatewayActionPort.invokeForAgent，沿用模型网关的路由/配额/成本/审计管线；
 * 2) 仅在「真实模型调用且产出非空」时判定 live=true，桩实现或异常一律回落调用方的确定性逻辑；
 * 3) 方法内部吞掉模型异常并返回 live=false，避免模型不可用打断 IM 主流程。
 */
@Component
@RequiredArgsConstructor
public class ImAiTextGenerator {

    private static final Logger log = LoggerFactory.getLogger(ImAiTextGenerator.class);

    /** 与 ImAutonomousAgentService 共用同一智能体标识，便于模型网关成本归集 */
    private static final String AGENT = "im-ai-assistant";

    private final ModelGatewayActionPort modelGateway;

    /**
     * 模型生成结果。
     *
     * @param live  是否真实模型产出可用文本
     * @param text  生成文本（live=false 时为空串）
     * @param model 模型元信息摘要（端点/模型/耗时等，不含密钥）
     */
    public record Generated(boolean live, String text, Map<String, Object> model) {
    }

    /**
     * 调用模型生成文本。
     *
     * @param systemPrompt 系统提示词
     * @param userContent  用户内容/事实
     * @param correlationId 链路追踪 ID
     * @param maxTokens    最大输出 token
     * @param temperature  采样温度
     * @param sensitiveData 是否包含个人/会话敏感信息（强制境内路由）
     */
    public Generated generate(String systemPrompt, String userContent, String correlationId,
                              int maxTokens, double temperature, boolean sensitiveData) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("capability", "chat");
            body.put("prompt", systemPrompt + "\n" + (userContent == null ? "" : userContent));
            body.put("agentCode", AGENT);
            body.put("sensitiveData", sensitiveData);
            body.put("maxTokens", maxTokens);
            body.put("temperature", temperature);
            body.put("correlationId", correlationId);
            // 有界等待：单端点 12s 超时（含故障转移最多 2 个端点），避免模型抖动长期占用异步工作线程
            body.put("timeoutMs", 12_000L);
            Map<String, Object> res = modelGateway.invokeForAgent(body);
            String mode = res == null ? null : String.valueOf(res.get("mode"));
            boolean live = res != null
                    && "live".equals(mode)
                    && !Boolean.TRUE.equals(res.get("stub"))
                    && Boolean.TRUE.equals(res.get("measured"));
            String output = res == null ? null : str(res.get("output"));
            String text = output == null ? "" : output.trim();
            if (!live || text.isEmpty()) {
                return new Generated(false, "", summarize(res));
            }
            return new Generated(true, text, summarize(res));
        } catch (Exception ex) {
            log.warn("[IM-AI] 模型生成不可用，回落确定性逻辑: {}", ex.getMessage());
            return new Generated(false, "", Map.of("error", ex.getMessage() == null
                    ? ex.getClass().getSimpleName() : ex.getMessage()));
        }
    }

    /** 仅保留可对外展示的模型元信息字段，避免把密钥/内部配置带入响应 */
    private static Map<String, Object> summarize(Map<String, Object> res) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (res == null) {
            return out;
        }
        for (String key : List.of("endpoint", "provider", "model", "mode", "stub", "measured",
                "latencyMs", "dataRegion", "degraded")) {
            if (res.containsKey(key)) {
                out.put(key, res.get(key));
            }
        }
        return out;
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
