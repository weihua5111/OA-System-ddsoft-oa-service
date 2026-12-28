package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-03-WP2 跨端样本一致性单测：读取共享 fixture（spec/studio/ui-document-v2.samples/document-samples.json），
 * 用 Java 校验器/UiDocumentMapper 逐条比对期望；同一 fixture 由前端 TS 脚本用 WP1 实现独立校验。
 * 匹配口径：ok、upgradedFrom、issues 集合（code|path|severity|keyword，keyword 缺省视为空）；
 * R1 起可选 expect.document 存在时对 read 成功返回的 v2 文档做深度等价比对。
 * 20261227-chenweihua
 */
@Tag("local")
class UiDocumentCrossCheckTest {

    @Test
    void javaImplementationMatchesSharedFixtureExpectations() {
        JsonNode fixture = UiDocumentTestSupport.fixture();
        JsonNode samples = fixture.get("samples");
        assertTrue(samples != null && samples.isArray() && samples.size() > 0, "fixture 缺少 samples 数组");
        assertEquals(samples.size(), fixture.get("sampleCount").asInt(), "sampleCount 与 samples 数量不一致");

        List<String> mismatches = new ArrayList<>();
        for (JsonNode sample : samples) {
            String id = UiDocumentTestSupport.text(sample, "id");
            String mode = UiDocumentTestSupport.text(sample, "mode");
            JsonNode input = sample.get("input");
            JsonNode expect = sample.get("expect");
            UiDocumentValidateOptions options = buildOptions(sample.get("options"));

            boolean actualOk;
            String actualUpgradedFrom;
            List<UiDocumentIssue> actualIssues;
            JsonNode actualDocument = null;
            if ("read".equals(mode)) {
                UiDocumentReadResult result = input != null && input.isTextual()
                        ? UiDocumentMapper.readDocument(input.textValue(), options)
                        : UiDocumentMapper.readDocument(input, options);
                actualOk = result.ok();
                actualUpgradedFrom = result.upgradedFrom();
                actualIssues = result.issues();
                actualDocument = result.ok() ? result.document() : null;
            } else if ("validate".equals(mode)) {
                UiDocumentValidationSummary summary = UiDocumentValidator.validate(input, options);
                actualOk = summary.ok();
                actualUpgradedFrom = null;
                actualIssues = summary.issues();
            } else {
                mismatches.add(id + ": 未知 mode=" + mode);
                continue;
            }

            boolean expectedOk = expect != null && expect.get("ok").asBoolean();
            String expectedUpgradedFrom = UiDocumentTestSupport.text(expect, "upgradedFrom");
            List<String> expectedIssues = UiDocumentTestSupport.expectedIssueKeys(
                    expect == null ? null : expect.get("issues"));
            List<String> actualIssueKeys = UiDocumentTestSupport.actualIssueKeys(actualIssues);

            if (expectedOk != actualOk) {
                mismatches.add(id + ": ok expected=" + expectedOk + " actual=" + actualOk
                        + " issues=" + actualIssueKeys);
            }
            String normalizedActualFrom = actualUpgradedFrom == null ? "" : actualUpgradedFrom;
            String normalizedExpectedFrom = expectedUpgradedFrom == null ? "" : expectedUpgradedFrom;
            if (!normalizedExpectedFrom.equals(normalizedActualFrom)) {
                mismatches.add(id + ": upgradedFrom expected=" + normalizedExpectedFrom
                        + " actual=" + normalizedActualFrom);
            }
            if (!expectedIssues.equals(actualIssueKeys)) {
                mismatches.add(id + ": issues expected=" + expectedIssues + " actual=" + actualIssueKeys);
            }
            // R1：可选 expect.document 深度等价比对（验证归一化结果跨端一致）
            JsonNode expectedDocument = expect == null ? null : expect.get("document");
            if (expectedDocument != null && !expectedDocument.isNull()
                    && !UiDocumentJson.jsonEquals(expectedDocument, actualDocument)) {
                mismatches.add(id + ": document expected=" + expectedDocument
                        + " actual=" + actualDocument);
            }
        }
        if (!mismatches.isEmpty()) {
            throw new AssertionError("共享样本不一致 " + mismatches.size() + "/" + samples.size()
                    + " 条:\n" + String.join("\n", mismatches));
        }
    }

    private static UiDocumentValidateOptions buildOptions(JsonNode node) {
        UiDocumentValidateOptions options = UiDocumentValidateOptions.defaults();
        if (node == null || !node.isObject()) {
            return options;
        }
        if (node.hasNonNull("schemaPath")) {
            options.schemaPath(node.get("schemaPath").asText());
        }
        if (node.hasNonNull("catalogPolicy")) {
            options.catalogPolicy(node.get("catalogPolicy").asText());
        }
        if (node.hasNonNull("catalogPath")) {
            options.catalogPath(node.get("catalogPath").asText());
        }
        JsonNode typesNode = node.get("catalogTypes");
        if (typesNode != null && typesNode.isArray()) {
            Set<String> types = new LinkedHashSet<>();
            for (JsonNode item : typesNode) {
                if (item != null && item.isTextual()) {
                    types.add(item.textValue());
                }
            }
            options.catalogTypes(types);
        }
        JsonNode propsNode = node.get("catalogProps");
        if (propsNode != null && propsNode.isObject()) {
            Map<String, Map<String, String>> props = new LinkedHashMap<>();
            for (Map.Entry<String, JsonNode> typeEntry : propsNode.properties()) {
                Map<String, String> propMap = new LinkedHashMap<>();
                JsonNode defs = typeEntry.getValue();
                if (defs != null && defs.isObject()) {
                    for (Map.Entry<String, JsonNode> propEntry : defs.properties()) {
                        if (propEntry.getValue() != null && propEntry.getValue().isTextual()) {
                            propMap.put(propEntry.getKey(), propEntry.getValue().textValue());
                        }
                    }
                }
                props.put(typeEntry.getKey(), propMap);
            }
            options.catalogProps(props);
        }
        JsonNode strict = node.get("strictReferences");
        if (strict != null && strict.isBoolean()) {
            options.strictReferences(strict.booleanValue());
        }
        JsonNode maxIssues = node.get("maxIssues");
        if (maxIssues != null && maxIssues.isIntegralNumber()) {
            options.maxIssues(maxIssues.intValue());
        }
        JsonNode library = node.get("library");
        if (library != null && library.isObject()) {
            options.library(new UiDocumentLibraryContext(
                    library.get("tokenCollections"), library.get("textStyles")));
        }
        return options;
    }
}
