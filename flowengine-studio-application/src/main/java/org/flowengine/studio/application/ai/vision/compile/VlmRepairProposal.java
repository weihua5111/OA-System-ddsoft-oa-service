package org.flowengine.studio.application.ai.vision.compile;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.validation.RepairFeedback;
import org.flowengine.studio.application.ai.validation.RepairProposalPort;
import org.flowengine.studio.application.ai.validation.StudioAiValidationIssue;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.flowengine.studio.application.ai.vision.sir.SirParser;
import org.flowengine.studio.application.ai.vision.sir.VisionPromptBuilder;
import org.flowengine.studio.application.ai.vision.sir.VisionVlmPort;

import java.util.ArrayList;
import java.util.List;

/**
 * 20261227-chenweihua STUDIO-AI-21：AI-11 校验修复轮的模型修复提议（经 ModelGateway VISION 能力位）。
 * <p>
 * 只把候选节点与结构化错误回喂给 VLM，要求返回同形修正文档；返回 null 表示本轮无法修复，
 * 编排器会按失败分类结束（不静默吞错）。
 */
@Slf4j
public class VlmRepairProposal implements RepairProposalPort {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final VisionVlmPort vlmPort;
    private final VisionSettings settings;
    private final List<String> imageDataUrls;
    private final String correlationId;
    private final String capability;

    public VlmRepairProposal(VisionVlmPort vlmPort, VisionSettings settings,
                             List<String> imageDataUrls, String correlationId, String capability) {
        this.vlmPort = vlmPort;
        this.settings = settings;
        this.imageDataUrls = imageDataUrls == null ? List.of() : List.copyOf(imageDataUrls);
        this.correlationId = correlationId;
        this.capability = capability == null || capability.isBlank() ? "vision" : capability;
    }

    @Override
    public JsonNode propose(RepairFeedback feedback) {
        if (feedback == null || feedback.candidate() == null) {
            return null;
        }
        try {
            List<String> messages = new ArrayList<>();
            for (StudioAiValidationIssue issue : feedback.errors()) {
                String msg = "[" + issue.path() + "] " + issue.code() + ": " + issue.message();
                if (issue.hint() != null && !issue.hint().isBlank()) {
                    msg = msg + "（建议: " + issue.hint() + "）";
                }
                messages.add(msg);
            }
            String candidateJson = MAPPER.writeValueAsString(feedback.candidate());
            String prompt = VisionPromptBuilder.nodeRepairPrompt(candidateJson, messages)
                    + "\n\n" + feedback.toPromptText();
            VisionVlmPort.VlmRequest request = new VisionVlmPort.VlmRequest(
                    capability,
                    VisionPromptBuilder.SYSTEM_PROMPT,
                    prompt,
                    imageDataUrls,
                    Math.max(1024, Math.min(settings.getVlmMaxTokens(), 8192)),
                    0.1d,
                    correlationId);
            VisionVlmPort.VlmResult result = vlmPort.complete(request);
            if (result == null || result.content() == null || result.content().isBlank()) {
                return null;
            }
            if (result.truncated()) {
                log.warn("[StudioAiVision][repair] 修复轮输出被截断，放弃本轮修复");
                return null;
            }
            String json = SirParser.extractJson(result.content());
            JsonNode node = MAPPER.readTree(json);
            return node == null || node.isNull() || node.isMissingNode() ? null : node;
        } catch (Exception e) {
            log.warn("[StudioAiVision][repair] 修复提议失败: {}", safe(e.getMessage()));
            return null;
        }
    }

    private static String safe(String message) {
        if (message == null) {
            return "unknown";
        }
        String cleaned = message.replaceAll("data:image/[a-zA-Z0-9.+-]+;base64,[A-Za-z0-9+/=]+", "[image]");
        return cleaned.length() > 160 ? cleaned.substring(0, 160) : cleaned;
    }
}
