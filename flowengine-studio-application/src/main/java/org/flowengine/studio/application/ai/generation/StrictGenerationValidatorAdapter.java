package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;
import org.flowengine.studio.application.ai.catalog.StudioCatalogValidator;
import org.flowengine.studio.application.ai.validation.StudioAiOutputValidator;
import org.flowengine.studio.application.ai.validation.StudioAiValidationIssue;
import org.flowengine.studio.application.ai.validation.StudioAiValidationResult;
import org.flowengine.studio.application.document.UiDocumentIssue;
import org.flowengine.studio.application.document.UiDocumentMapper;
import org.flowengine.studio.application.document.UiDocumentReadResult;
import org.flowengine.studio.application.document.UiDocumentValidateOptions;
import org.flowengine.studio.application.document.UiDocumentValidationSummary;
import org.flowengine.studio.application.document.UiDocumentValidator;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua（集成者接线：STUDIO-AI-08 编排 × STUDIO-AI-11 严格校验）
 * <p>
 * 生成编排默认校验端口，先经 STUDIO-AI-11 {@link StudioAiOutputValidator} 做服务端严格校验与确定性归一化
 * （安全扫描 / URL 白名单 / ECharts option 白名单 / 引用完整 / 几何 / 质量阻断 / autoLayout 子节点坐标归一），
 * 再复用 {@link StudioCatalogValidator} 与 {@link UiDocumentMapper}/{@link UiDocumentValidator} 编译并校验
 * UI Document v2。校验规则以 Catalog 与白名单为准，不在此放宽。
 * <p>
 * 注册为 {@code @Primary}：{@link DefaultGenerationValidatorAdapter} 仅在配置
 * {@code flowengine.studio.ai.generation.validator-adapter=legacy} 时启用，默认走本实现。
 */
@Component
@Primary
public class StrictGenerationValidatorAdapter implements GenerationValidatorPort {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final StudioCatalogValidator catalogValidator;
    private final StudioAiOutputValidator outputValidator;

    public StrictGenerationValidatorAdapter() {
        this(new StudioCatalogValidator(StudioCatalogLoader.shared()), StudioAiOutputValidator.defaultValidator());
    }

    StrictGenerationValidatorAdapter(StudioCatalogValidator catalogValidator, StudioAiOutputValidator outputValidator) {
        this.catalogValidator = catalogValidator;
        this.outputValidator = outputValidator;
    }

    @Override
    public GenerationValidationOutcome compileAndValidate(List<AiGeneratedNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$.nodes", "EMPTY_NODES", "生成结果不包含任何节点")),
                    List.of(), null);
        }
        // 1) STUDIO-AI-11 严格校验 + 确定性归一化（输入即模型原始输出，安全扫描先于任何剥离）
        StudioAiValidationResult validation;
        try {
            validation = outputValidator.validateNodes(nodes);
        } catch (RuntimeException e) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$", "VALIDATOR_UNAVAILABLE",
                            GenerationSanitizer.sanitizeMessage(e.getMessage()))),
                    List.of(), null);
        }
        if (!validation.ok()) {
            return GenerationValidationOutcome.failed(mapValidationErrors(validation.errors()), nodes, null);
        }

        // 2) 归一化后的文档节点还原为领域节点（AI-11 只做剥离/归零，不改节点数量与顺序）
        List<AiGeneratedNode> fromValidation = new ArrayList<>(nodes.size());
        JsonNode normalizedDocument = validation.normalizedDocument();
        JsonNode normalizedNodesNode = normalizedDocument == null ? null : normalizedDocument.get("nodes");
        try {
            if (normalizedNodesNode != null && normalizedNodesNode.isArray()) {
                for (JsonNode item : normalizedNodesNode) {
                    fromValidation.add(toNode(item));
                }
            }
        } catch (RuntimeException e) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$.nodes", "NODE_CONVERSION_FAILED",
                            GenerationSanitizer.sanitizeMessage(e.getMessage()))),
                    nodes, null);
        }
        if (fromValidation.size() != nodes.size()) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$.nodes", "NODE_CONVERSION_FAILED",
                            "归一化结果节点数量与输入不一致")),
                    nodes, null);
        }

        // 3) Catalog 校验 + 编译器 + UI Document v2 同源校验（与 DefaultGenerationValidatorAdapter 同口径）
        List<GenerationValidationIssue> issues = new ArrayList<>();
        List<AiGeneratedNode> normalized = new ArrayList<>(fromValidation.size());
        for (int i = 0; i < fromValidation.size(); i++) {
            AiGeneratedNode node = fromValidation.get(i);
            try {
                normalized.add(catalogValidator.validateAndNormalize(node));
            } catch (RuntimeException e) {
                issues.add(GenerationValidationIssue.of("nodes[" + i + "]",
                        "CATALOG_INVALID", GenerationSanitizer.sanitizeMessage(e.getMessage()),
                        "type 必须取自 Catalog generatable=true 类型，props 仅使用 propsSchema 字段且类型匹配"));
            }
        }
        if (!issues.isEmpty()) {
            return GenerationValidationOutcome.failed(issues, normalized, null);
        }
        JsonNode compiledDocument;
        try {
            UiDocumentValidateOptions options = UiDocumentValidateOptions.defaults();
            JsonNode v1Document = GenerationDocumentBuilder.buildV1Document(normalized);
            UiDocumentReadResult compiled = UiDocumentMapper.compile(v1Document, options);
            if (!compiled.ok()) {
                return GenerationValidationOutcome.failed(mapIssues(compiled.errors()), normalized, null);
            }
            compiledDocument = compiled.document();
            UiDocumentValidationSummary summary = UiDocumentValidator.validate(compiledDocument, options);
            if (!summary.ok()) {
                return GenerationValidationOutcome.failed(mapIssues(summary.errors()), normalized, compiledDocument);
            }
        } catch (RuntimeException e) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$", "VALIDATOR_UNAVAILABLE",
                            GenerationSanitizer.sanitizeMessage(e.getMessage()))),
                    normalized, null);
        }
        return GenerationValidationOutcome.success(normalized, compiledDocument);
    }

    @Override
    public GenerationValidationOutcome compileAndValidate(List<AiGeneratedNode> nodes,
                                                          GenerationProtocolPayload payload) {
        if (nodes == null || nodes.isEmpty()) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$.nodes", "EMPTY_NODES", "生成结果不包含任何节点")),
                    List.of(), null);
        }
        if (payload == null || !payload.hasAny()) {
            return compileAndValidate(nodes);
        }
        // 0) 20261227-chenweihua STUDIO-AI-12：数据/事件协议白名单校验 + 确定性编译
        GenerationProtocolValidator.CompileResult compiled = GenerationProtocolValidator.compile(nodes, payload);
        if (!compiled.ok()) {
            return GenerationValidationOutcome.failed(compiled.issues(), nodes, null);
        }
        // 1) AI-11 严格校验 + 归一化（完整候选文档：nodes + dataSources/variables/events + 节点扩展）
        JsonNode candidate;
        StudioAiValidationResult validation;
        try {
            candidate = GenerationDocumentBuilder.buildV1Document(nodes, compiled.pageData());
            validation = outputValidator.validate(candidate);
        } catch (RuntimeException e) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$", "VALIDATOR_UNAVAILABLE",
                            GenerationSanitizer.sanitizeMessage(e.getMessage()))),
                    nodes, null);
        }
        if (!validation.ok()) {
            return GenerationValidationOutcome.failed(mapValidationErrors(validation.errors()), nodes, null);
        }
        JsonNode normalizedDocument = validation.normalizedDocument();
        JsonNode normalizedNodesNode = normalizedDocument == null ? null : normalizedDocument.get("nodes");
        List<AiGeneratedNode> fromValidation = new ArrayList<>(nodes.size());
        try {
            if (normalizedNodesNode != null && normalizedNodesNode.isArray()) {
                for (JsonNode item : normalizedNodesNode) {
                    fromValidation.add(toNode(item, true));
                }
            }
        } catch (RuntimeException e) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$.nodes", "NODE_CONVERSION_FAILED",
                            GenerationSanitizer.sanitizeMessage(e.getMessage()))),
                    nodes, null);
        }
        if (fromValidation.size() != nodes.size()) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$.nodes", "NODE_CONVERSION_FAILED",
                            "归一化结果节点数量与输入不一致")),
                    nodes, null);
        }
        // 2) Catalog 校验 + 归一化（props.validation 由扩展数据重新注入，避免被 Catalog 白名单剥离）
        List<GenerationValidationIssue> issues = new ArrayList<>();
        List<AiGeneratedNode> normalized = new ArrayList<>(fromValidation.size());
        for (int i = 0; i < fromValidation.size(); i++) {
            AiGeneratedNode node = fromValidation.get(i);
            try {
                normalized.add(catalogValidator.validateAndNormalize(node));
            } catch (RuntimeException e) {
                issues.add(GenerationValidationIssue.of("nodes[" + i + "]",
                        "CATALOG_INVALID", GenerationSanitizer.sanitizeMessage(e.getMessage()),
                        "type 必须取自 Catalog generatable=true 类型，props 仅使用 propsSchema 字段且类型匹配"));
            }
        }
        if (!issues.isEmpty()) {
            return GenerationValidationOutcome.failed(issues, normalized, null);
        }
        JsonNode compiledDocument;
        try {
            UiDocumentValidateOptions options = UiDocumentValidateOptions.defaults();
            GeneratedPageData normalizedData = GeneratedPageData.fromCompiledDocument(normalizedDocument);
            JsonNode v1Document = GenerationDocumentBuilder.buildV1Document(normalized, normalizedData);
            UiDocumentReadResult compiledDoc = UiDocumentMapper.compile(v1Document, options);
            if (!compiledDoc.ok()) {
                return GenerationValidationOutcome.failed(mapIssues(compiledDoc.errors()), normalized, null);
            }
            compiledDocument = compiledDoc.document();
            UiDocumentValidationSummary summary = UiDocumentValidator.validate(compiledDocument, options);
            if (!summary.ok()) {
                return GenerationValidationOutcome.failed(mapIssues(summary.errors()), normalized, compiledDocument);
            }
        } catch (RuntimeException e) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$", "VALIDATOR_UNAVAILABLE",
                            GenerationSanitizer.sanitizeMessage(e.getMessage()))),
                    normalized, null);
        }
        return GenerationValidationOutcome.success(normalized, compiledDocument);
    }

    private static List<GenerationValidationIssue> mapValidationErrors(List<StudioAiValidationIssue> errors) {
        List<GenerationValidationIssue> out = new ArrayList<>();
        if (errors == null) {
            return out;
        }
        for (StudioAiValidationIssue issue : errors) {
            if (issue == null) {
                continue;
            }
            out.add(new GenerationValidationIssue(issue.path(), issue.code(),
                    GenerationSanitizer.sanitizeMessage(issue.message()), issue.hint()));
        }
        return out;
    }

    private static List<GenerationValidationIssue> mapIssues(List<UiDocumentIssue> issues) {
        List<GenerationValidationIssue> out = new ArrayList<>();
        if (issues == null) {
            return out;
        }
        for (UiDocumentIssue issue : issues) {
            if (issue == null) {
                continue;
            }
            String hint = UiDocumentIssue.SEVERITY_ERROR.equals(issue.severity()) ? null : "警告级规则问题";
            out.add(new GenerationValidationIssue(issue.path(), issue.code(),
                    GenerationSanitizer.sanitizeMessage(issue.message()), hint));
        }
        return out;
    }

    private static AiGeneratedNode toNode(JsonNode node) {
        return toNode(node, false);
    }

    /**
     * 20261227-chenweihua STUDIO-AI-12：{@code dropReservedProps=true} 时剥离 props.validation
     * （由 {@link GeneratedPageData} 从归一化文档的节点扩展重新注入，避免被 Catalog propsSchema 白名单丢弃）。
     */
    private static AiGeneratedNode toNode(JsonNode node, boolean dropReservedProps) {
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException("归一化节点不是对象");
        }
        JsonNode parent = node.get("parentId");
        String parentId = parent == null || parent.isNull() || !parent.isTextual() || parent.textValue().isBlank()
                ? null : parent.textValue();
        Map<String, Object> props = toMap(node.get("props"));
        if (dropReservedProps && props.containsKey("validation")) {
            Map<String, Object> filtered = new LinkedHashMap<>(props);
            filtered.remove("validation");
            props = filtered;
        }
        return new AiGeneratedNode(
                text(node, "id"),
                text(node, "type"),
                parentId,
                text(node, "name"),
                doubleValue(node, "left"),
                doubleValue(node, "top"),
                doubleValue(node, "width"),
                doubleValue(node, "height"),
                doubleValue(node, "rotate"),
                toMap(node.get("style")),
                props);
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() || !value.isTextual() ? null : value.textValue();
    }

    private static double doubleValue(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isNumber()) {
            throw new IllegalArgumentException("节点字段 " + field + " 不是数值");
        }
        return value.doubleValue();
    }

    /** JSON 对象转 Map：过滤 null 值，避免 AiGeneratedNode 的 Map.copyOf 对 null 值抛错。 */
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
}
