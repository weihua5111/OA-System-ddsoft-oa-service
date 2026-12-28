package org.flowengine.studio.application.ai.vision.sir;

import java.util.List;

/**
 * 20261227-chenweihua STUDIO-AI-21：VLM 多模态调用窄端口（单测可替换 Fake）。
 * 生产实现 {@link ModelGatewayVisionClient} 统一经 ModelGateway（capability=vision/chat）。
 */
public interface VisionVlmPort {

    record VlmRequest(
            String capability,
            String system,
            String prompt,
            List<String> imageDataUrls,
            int maxTokens,
            double temperature,
            String correlationId
    ) {
        public VlmRequest {
            capability = capability == null || capability.isBlank() ? "vision" : capability.trim().toLowerCase();
            system = system == null ? "" : system;
            prompt = prompt == null ? "" : prompt;
            imageDataUrls = imageDataUrls == null ? List.of() : List.copyOf(imageDataUrls);
        }
    }

    record VlmResult(
            String content,
            String finishReason,
            String endpoint,
            String model,
            int promptTokens,
            int completionTokens,
            int slices
    ) {
        public boolean truncated() {
            return finishReason != null && (finishReason.toLowerCase().contains("length")
                    || finishReason.toLowerCase().contains("max_tokens"));
        }

        public String modelKey() {
            if (endpoint == null && model == null) {
                return null;
            }
            return (endpoint == null ? "" : endpoint) + ":" + (model == null ? "" : model);
        }
    }

    VlmResult complete(VlmRequest request);
}
