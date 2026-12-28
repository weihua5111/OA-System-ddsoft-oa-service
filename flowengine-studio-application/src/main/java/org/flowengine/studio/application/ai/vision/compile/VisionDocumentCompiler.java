package org.flowengine.studio.application.ai.vision.compile;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.generation.GenerationValidationIssue;
import org.flowengine.studio.application.ai.generation.GenerationValidationOutcome;
import org.flowengine.studio.application.ai.generation.GenerationValidatorPort;
import org.flowengine.studio.application.ai.validation.RepairOutcome;
import org.flowengine.studio.application.ai.validation.RepairProposalPort;
import org.flowengine.studio.application.ai.validation.StudioAiOutputValidator;
import org.flowengine.studio.application.ai.validation.StudioAiRepairOrchestrator;
import org.flowengine.studio.application.ai.validation.StudioAiValidationResult;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP2：SIR 映射结果 → AI-11 校验修复 → 严格编译（Catalog + UI Document v2）。
 * <p>
 * 先直接走 {@link GenerationValidatorPort}（默认 {@code StrictGenerationValidatorAdapter}：AI-11 严格校验 +
 * Catalog 归一 + UI Document v2 编译/校验）；失败时进入 AI-11 修复编排器（最多 2 轮，错误回喂
 * {@link RepairProposalPort}），修复后重新严格编译；仍失败返回结构化错误，不静默丢弃。
 * 编译通过只产出 SIR 派生的 UI Document（节点树），不输出 HTML/脚本/代码。
 */
@Slf4j
@Component
public class VisionDocumentCompiler {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final GenerationValidatorPort validatorPort;
    private final StudioAiOutputValidator outputValidator;

    @Autowired
    public VisionDocumentCompiler(GenerationValidatorPort validatorPort) {
        this(validatorPort, StudioAiOutputValidator.defaultValidator());
    }

    public VisionDocumentCompiler(GenerationValidatorPort validatorPort, StudioAiOutputValidator outputValidator) {
        this.validatorPort = validatorPort;
        this.outputValidator = outputValidator;
    }

    public record CompileOutcome(
            boolean ok,
            List<AiGeneratedNode> nodes,
            JsonNode compiledDocument,
            List<String> errors,
            int repairRounds,
            boolean repaired,
            String failureCode,
            boolean repairProposalUnavailable
    ) {
        public static CompileOutcome success(List<AiGeneratedNode> nodes, JsonNode document,
                                             int repairRounds, boolean repaired) {
            return new CompileOutcome(true, nodes == null ? List.of() : List.copyOf(nodes), document,
                    List.of(), repairRounds, repaired, null, false);
        }

        public static CompileOutcome failed(List<String> errors, List<AiGeneratedNode> nodes, JsonNode document,
                                           int repairRounds, String failureCode, boolean unavailable) {
            return new CompileOutcome(false, nodes == null ? List.of() : List.copyOf(nodes), document,
                    errors == null ? List.of() : List.copyOf(errors), repairRounds, false, failureCode, unavailable);
        }
    }

    /**
     * 校验并编译；失败时最多进行 2 轮 AI-11 修复（错误回喂给 repairPort）。
     *
     * @param candidate  由 SIR 映射得到的节点
     * @param repairPort 修复提议端口（可为 null：不做模型修复）
     */
    public CompileOutcome compile(List<AiGeneratedNode> candidate, RepairProposalPort repairPort) {
        if (candidate == null || candidate.isEmpty()) {
            return CompileOutcome.failed(List.of("SIR 映射结果为空，无节点可编译"), List.of(), null, 0,
                    "EMPTY_NODES", false);
        }
        GenerationValidationOutcome first = validatorPort.compileAndValidate(candidate);
        if (first.ok()) {
            return CompileOutcome.success(first.normalizedNodes(), first.compiledDocument(), 0, false);
        }
        List<String> firstErrors = describe(first.issues());
        if (repairPort == null) {
            return CompileOutcome.failed(firstErrors, first.normalizedNodes(), null, 0,
                    "VALIDATION_FAILED", true);
        }
        JsonNode candidateDoc = toCandidateDocument(candidate);
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(outputValidator);
        RepairOutcome outcome;
        try {
            outcome = orchestrator.repair(candidateDoc, repairPort);
        } catch (RuntimeException e) {
            log.warn("[StudioAiVision][compile] AI-11 修复编排异常: {}", safe(e.getMessage()));
            return CompileOutcome.failed(firstErrors, first.normalizedNodes(), null, 0,
                    "VALIDATION_FAILED", true);
        }
        int rounds = outcome.roundsUsed();
        boolean proposalUnavailable = "REPAIR_PROPOSAL_UNAVAILABLE".equals(outcome.failureCode());
        if (!outcome.ok()) {
            List<String> errors = new ArrayList<>();
            StudioAiValidationResult validationResult = outcome.validation();
            if (validationResult != null && !validationResult.issues().isEmpty()) {
                validationResult.issues().forEach(issue ->
                        errors.add("[" + issue.path() + "] " + issue.code() + ": " + issue.message()));
            }
            if (errors.isEmpty()) {
                errors.addAll(firstErrors);
            }
            String code = proposalUnavailable ? "REPAIR_PROPOSAL_UNAVAILABLE" : "VALIDATION_FAILED";
            return CompileOutcome.failed(errors, first.normalizedNodes(), null, rounds, code,
                    proposalUnavailable);
        }
        JsonNode repairedDoc = outcome.validation() == null ? null
                : outcome.validation().normalizedDocument();
        List<AiGeneratedNode> repairedNodes;
        try {
            repairedNodes = toNodes(repairedDoc);
        } catch (RuntimeException e) {
            return CompileOutcome.failed(List.of("修复结果节点转换失败: " + safe(e.getMessage())),
                    first.normalizedNodes(), null, rounds, "VALIDATION_FAILED", false);
        }
        if (repairedNodes.isEmpty()) {
            return CompileOutcome.failed(firstErrors, first.normalizedNodes(), null, rounds,
                    "VALIDATION_FAILED", false);
        }
        // 20261227-chenweihua STOP-STUDIO-AI-22 R1：拒绝把大页面候选塌缩为极少节点的修复提案
        // （如 MDN 162 节点因文本触发安全校验后被模型替换成 1 个 <hr> 节点并当作成功产物）；不静默接受塌缩结果
        if (candidate.size() >= 4 && repairedNodes.size() < Math.max(2, candidate.size() / 2)) {
            log.warn("[StudioAiVision][compile] 拒绝塌缩修复提案 candidateNodes={} repairedNodes={}",
                    candidate.size(), repairedNodes.size());
            List<String> collapseErrors = new ArrayList<>(firstErrors);
            collapseErrors.add("修复结果节点数塌缩（" + candidate.size() + " → " + repairedNodes.size()
                    + "），拒绝接受该修复提案");
            return CompileOutcome.failed(collapseErrors, first.normalizedNodes(), null, rounds,
                    "REPAIR_COLLAPSED", false);
        }
        GenerationValidationOutcome second = validatorPort.compileAndValidate(repairedNodes);
        if (second.ok()) {
            return CompileOutcome.success(second.normalizedNodes(), second.compiledDocument(), rounds, true);
        }
        return CompileOutcome.failed(describe(second.issues()), second.normalizedNodes(), null, rounds,
                "VALIDATION_FAILED", false);
    }

    private static JsonNode toCandidateDocument(List<AiGeneratedNode> nodes) {
        Map<String, Object> root = new LinkedHashMap<>();
        List<Map<String, Object>> list = new ArrayList<>();
        for (AiGeneratedNode node : nodes) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", node.id());
            map.put("type", node.type());
            map.put("parentId", node.parentId());
            map.put("name", node.name());
            map.put("left", node.left());
            map.put("top", node.top());
            map.put("width", node.width());
            map.put("height", node.height());
            map.put("rotate", node.rotate());
            map.put("style", node.style());
            map.put("props", node.props());
            list.add(map);
        }
        root.put("nodes", list);
        return MAPPER.valueToTree(root);
    }

    /** 从 AI-11 归一化文档（{nodes:[...]} 或节点数组）还原领域节点。 */
    public static List<AiGeneratedNode> toNodes(JsonNode document) {
        JsonNode nodesNode = document;
        if (document != null && document.isObject()) {
            nodesNode = document.get("nodes");
        }
        List<AiGeneratedNode> out = new ArrayList<>();
        if (nodesNode == null || !nodesNode.isArray()) {
            return out;
        }
        for (JsonNode item : nodesNode) {
            if (item == null || !item.isObject()) {
                continue;
            }
            JsonNode parent = item.get("parentId");
            String parentId = parent == null || parent.isNull() || !parent.isTextual()
                    || parent.textValue().isBlank() ? null : parent.textValue();
            out.add(new AiGeneratedNode(
                    text(item, "id"),
                    text(item, "type"),
                    parentId,
                    text(item, "name"),
                    number(item, "left"),
                    number(item, "top"),
                    number(item, "width"),
                    number(item, "height"),
                    number(item, "rotate"),
                    toMap(item.get("style")),
                    toMap(item.get("props"))));
        }
        return out;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() || !value.isTextual() ? null : value.textValue();
    }

    private static double number(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.isNumber() ? value.doubleValue() : 0d;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> toMap(JsonNode node) {
        if (node == null || !node.isObject()) {
            return Map.of();
        }
        Map<String, Object> raw = MAPPER.convertValue(node, LinkedHashMap.class);
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                out.put(entry.getKey(), entry.getValue());
            }
        }
        return out;
    }

    private static List<String> describe(List<GenerationValidationIssue> issues) {
        List<String> out = new ArrayList<>();
        if (issues == null) {
            return out;
        }
        int limit = Math.min(issues.size(), 30);
        for (int i = 0; i < limit; i++) {
            GenerationValidationIssue issue = issues.get(i);
            if (issue == null) {
                continue;
            }
            String line = "[" + issue.path() + "] " + issue.code() + ": " + issue.message();
            if (issue.hint() != null && !issue.hint().isBlank()) {
                line = line + "（建议: " + issue.hint() + "）";
            }
            out.add(line);
        }
        if (issues.size() > limit) {
            out.add("…共 " + issues.size() + " 个校验错误");
        }
        return out;
    }

    private static String safe(String message) {
        if (message == null) {
            return "unknown";
        }
        return message.length() > 160 ? message.substring(0, 160) : message;
    }
}
