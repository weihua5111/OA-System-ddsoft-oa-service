package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;
import org.flowengine.studio.application.ai.catalog.StudioCatalogValidator;
import org.flowengine.studio.application.document.UiDocumentIssue;
import org.flowengine.studio.application.document.UiDocumentMapper;
import org.flowengine.studio.application.document.UiDocumentReadResult;
import org.flowengine.studio.application.document.UiDocumentValidateOptions;
import org.flowengine.studio.application.document.UiDocumentValidationSummary;
import org.flowengine.studio.application.document.UiDocumentValidator;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 默认校验端口实现：复用 {@code StudioCatalogValidator}（Catalog 类型/props 严格校验与归一）
 * 与 {@code UiDocumentMapper}/{@code UiDocumentValidator}（编译与 UI Document v2 同源校验）。
 * <p>
 * 两者均为只读调用，不修改其实现；STUDIO-AI-11 完成后由集成者替换本端口实现即可。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
@Component
@ConditionalOnProperty(prefix = "flowengine.studio.ai.generation", name = "validator-adapter",
        havingValue = "legacy")
public class DefaultGenerationValidatorAdapter implements GenerationValidatorPort {

    private final StudioCatalogValidator catalogValidator;

    public DefaultGenerationValidatorAdapter() {
        this(new StudioCatalogValidator(StudioCatalogLoader.shared()));
    }

    DefaultGenerationValidatorAdapter(StudioCatalogValidator catalogValidator) {
        this.catalogValidator = catalogValidator;
    }

    @Override
    public GenerationValidationOutcome compileAndValidate(List<AiGeneratedNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return GenerationValidationOutcome.failed(
                    List.of(GenerationValidationIssue.of("$.nodes", "EMPTY_NODES", "生成结果不包含任何节点")),
                    List.of(), null);
        }
        List<GenerationValidationIssue> issues = new ArrayList<>();
        List<AiGeneratedNode> normalized = new ArrayList<>(nodes.size());
        for (int i = 0; i < nodes.size(); i++) {
            AiGeneratedNode node = nodes.get(i);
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
            // Schema/Catalog 快照加载失败等：结构化失败，不把异常直接抛给 SSE 控制器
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
        // 20261227-chenweihua STUDIO-AI-12：数据/事件协议校验 + 编译（违规进入修复轮，不静默剥离）
        GenerationProtocolValidator.CompileResult compiled = GenerationProtocolValidator.compile(nodes, payload);
        if (!compiled.ok()) {
            return GenerationValidationOutcome.failed(compiled.issues(), nodes, null);
        }
        List<GenerationValidationIssue> issues = new ArrayList<>();
        List<AiGeneratedNode> normalized = new ArrayList<>(nodes.size());
        for (int i = 0; i < nodes.size(); i++) {
            AiGeneratedNode node = nodes.get(i);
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
            JsonNode v1Document = GenerationDocumentBuilder.buildV1Document(normalized, compiled.pageData());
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
            out.add(new GenerationValidationIssue(
                    issue.path(),
                    issue.code(),
                    GenerationSanitizer.sanitizeMessage(issue.message()),
                    hint));
        }
        return out;
    }
}
