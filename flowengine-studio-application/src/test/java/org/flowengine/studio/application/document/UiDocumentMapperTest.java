package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UI Document v2 映射器单测：v1 升级、v1 兼容保存、preserveV2Fields、写前校验与往返等价。 */
@Tag("local")
class UiDocumentMapperTest {

    @Test
    void baselineCompileDecompileRoundTripIsExact() {
        JsonNode v1 = UiDocumentTestSupport.baselineV1();
        JsonNode v1Before = UiDocumentTestSupport.clone(v1);
        UiDocumentReadResult compiled = UiDocumentMapper.compile(v1, UiDocumentTestSupport.catalogOff());
        assertTrue(compiled.ok(), "基线 v1 应编译成功: " + compiled.errors());
        assertEquals("v1", compiled.upgradedFrom());
        assertTrue(UiDocumentJson.jsonEquals(v1, v1Before), "compile 不得修改入参");

        ObjectNode compat = UiDocumentMapper.decompile(compiled.document(), false);
        assertTrue(UiDocumentJson.jsonEquals(compat, v1), "decompile(compile(v1)) 应与原 v1 深度相等");
        assertTrue(UiDocumentJson.jsonEquals(UiDocumentMapper.toV1Compat(compiled.document(), false), v1));
        assertFalse(compat.has("version"));
        assertFalse(compat.has("dataSources"));
        assertFalse(compat.has("theme"));
        assertFalse(compat.has("meta"));
        assertFalse(compat.has("events"), "空 events 不写入 v1 兼容输出");
        assertFalse(compat.has("variables"), "空 variables 不写入 v1 兼容输出");
    }

    @Test
    void v2ToV1ToV2RoundTripAndRepeatedDecompileAreStable() {
        JsonNode doc = UiDocumentTestSupport.baseV2();
        ObjectNode v1 = UiDocumentMapper.decompile(doc, false);
        UiDocumentReadResult recompiled = UiDocumentMapper.compile(v1, UiDocumentTestSupport.catalogOff());
        assertTrue(recompiled.ok(), "v2→v1→v2 应通过校验: " + recompiled.errors());
        assertEquals("v1", recompiled.upgradedFrom());
        assertTrue(UiDocumentJson.jsonEquals(recompiled.document(), doc), "v2→v1→v2 应深度等价");

        ObjectNode twice = UiDocumentMapper.decompile(recompiled.document(), false);
        assertTrue(UiDocumentJson.jsonEquals(twice, v1), "decompile 应稳定");
    }

    @Test
    void richDocumentPreserveV2FieldsRoundTripAndDefaultDegrades() {
        JsonNode rich = sampleInput("rich-v2-validate");
        JsonNode richBefore = UiDocumentTestSupport.clone(rich);
        UiDocumentValidationSummary validation = UiDocumentValidator.validate(rich, UiDocumentTestSupport.catalogOff());
        assertTrue(validation.ok(), "rich 样本应合法: " + validation.errors());

        ObjectNode pureV1 = UiDocumentMapper.decompile(rich, false);
        assertFalse(pureV1.has("dataSources"));
        assertFalse(pureV1.has("theme"));
        assertFalse(pureV1.has("meta"));
        assertTrue(pureV1.has("events"), "非空 events 应写入");
        assertTrue(pureV1.has("variables"), "非空 variables 应写入");
        assertTrue(pureV1.has("preview"));
        assertTrue(pureV1.has("workspaceBackground"));
        assertTrue(pureV1.has("breakpoints"));
        assertTrue(pureV1.has("activeBreakpointId"));

        ObjectNode preserved = UiDocumentMapper.decompile(rich, true);
        assertTrue(preserved.has("dataSources"));
        assertTrue(preserved.has("theme"));
        assertTrue(preserved.has("meta"));
        assertTrue(UiDocumentJson.jsonEquals(rich, richBefore), "decompile 不得修改入参");

        UiDocumentReadResult restored = UiDocumentMapper.readDocument(preserved, UiDocumentTestSupport.catalogOff());
        assertTrue(restored.ok(), "preserveV2Fields 输出应可无损还原: " + restored.errors());
        assertEquals("v1", restored.upgradedFrom());
        assertTrue(UiDocumentJson.jsonEquals(restored.document(), rich),
                "preserveV2Fields 输出 readDocument 应与原 v2 深度相等");

        UiDocumentReadResult degraded = UiDocumentMapper.readDocument(pureV1, UiDocumentTestSupport.catalogOff());
        assertTrue(degraded.ok());
        assertTrue(UiDocumentJson.jsonEquals(degraded.document().get("dataSources"),
                UiDocumentJson.MAPPER.createArrayNode()));
        assertEquals("light", degraded.document().get("theme").get("mode").asText());
    }

    @Test
    void writeDocumentValidatesAndOutputsV1Compat() {
        ObjectNode valid = UiDocumentTestSupport.baseV2();
        String compatJson = UiDocumentMapper.writeDocument(valid, false, UiDocumentTestSupport.catalogOff());
        UiDocumentReadResult parsed = UiDocumentMapper.readDocument(compatJson, UiDocumentTestSupport.catalogOff());
        assertEquals("v1", parsed.upgradedFrom());
        assertTrue(parsed.ok());
        JsonNode compatNode = UiDocumentTestSupport.parse(compatJson);
        assertTrue(UiDocumentJson.jsonEquals(compatNode, UiDocumentMapper.decompile(valid, false)));

        ObjectNode invalid = UiDocumentTestSupport.clone(valid);
        ((ObjectNode) invalid.get("nodes").get(0)).remove("width");
        UiDocumentValidationException ex = assertThrows(UiDocumentValidationException.class,
                () -> UiDocumentMapper.writeDocument(invalid, false, UiDocumentTestSupport.catalogOff()));
        assertEquals("SCHEMA_VIOLATION", ex.issues().get(0).code());
        assertEquals("$.nodes[0].width", ex.issues().get(0).path());
        assertEquals("required", ex.issues().get(0).keyword());
    }

    @Test
    void writeDocumentV2RoundTripsThroughReadDocument() {
        JsonNode valid = UiDocumentTestSupport.baseV2();
        String v2Json = UiDocumentMapper.writeDocumentV2(valid, UiDocumentTestSupport.catalogOff());
        UiDocumentReadResult read = UiDocumentMapper.readDocument(v2Json, UiDocumentTestSupport.catalogOff());
        assertTrue(read.ok(), "writeDocumentV2 输出应可被 readDocument 读取: " + read.errors());
        assertEquals("v2", read.upgradedFrom());
        assertTrue(UiDocumentJson.jsonEquals(read.document(), valid));

        String serialized = UiDocumentMapper.serializeV2(valid);
        assertTrue(UiDocumentJson.jsonEquals(UiDocumentTestSupport.parse(serialized), valid));
    }

    @Test
    void readDocumentAcceptsRawStringAndRejectsTrailingTokens() {
        String baseline = UiDocumentTestSupport.BASELINE_V1_JSON;
        UiDocumentReadResult fromString = UiDocumentMapper.readDocument("  " + baseline + "\n",
                UiDocumentTestSupport.catalogOff());
        assertTrue(fromString.ok(), "readDocument 应接受 studio_page.content 原串: " + fromString.errors());
        assertEquals("v1", fromString.upgradedFrom());
        assertNotNull(fromString.document());

        UiDocumentReadResult trailing = UiDocumentMapper.readDocument(baseline + " trailing",
                UiDocumentTestSupport.catalogOff());
        assertFalse(trailing.ok());
        assertEquals("INVALID_JSON", trailing.errors().get(0).code());
    }

    @Test
    void v1UpgradePreservesOptionalPageContentFieldsAndDropsLegacyUnknownKeys() {
        ObjectNode v1 = UiDocumentTestSupport.clone(UiDocumentTestSupport.baselineV1());
        v1.set("comments", sampleInput("rich-v2-validate").get("comments").deepCopy());
        v1.set("view", sampleInput("rich-v2-validate").get("view").deepCopy());
        v1.set("background", sampleInput("rich-v2-validate").get("background").deepCopy());
        v1.set("guides", sampleInput("rich-v2-validate").get("guides").deepCopy());
        v1.set("preview", sampleInput("rich-v2-validate").get("preview").deepCopy());
        v1.set("workspaceBackground", sampleInput("rich-v2-validate").get("workspaceBackground").deepCopy());
        v1.set("breakpoints", sampleInput("rich-v2-validate").get("breakpoints").deepCopy());
        v1.set("activeBreakpointId", sampleInput("rich-v2-validate").get("activeBreakpointId").deepCopy());
        v1.put("marker", "legacy");
        v1.set("components", UiDocumentTestSupport.parse("[]"));

        UiDocumentReadResult read = UiDocumentMapper.readDocument(v1, UiDocumentTestSupport.catalogOff());
        assertTrue(read.ok(), "带历史未识别键的 v1 应升级丢弃后通过: " + read.errors());
        JsonNode doc = read.document();
        assertFalse(doc.has("marker"));
        assertFalse(doc.has("components"));
        assertTrue(doc.has("preview"));
        assertTrue(doc.has("workspaceBackground"));
        assertTrue(doc.has("breakpoints"));
        assertEquals("bp_mobile", doc.get("activeBreakpointId").asText());
        assertEquals(1, doc.get("comments").size());
        assertEquals(1.25, doc.get("view").get("zoom").asDouble());

        ObjectNode back = UiDocumentMapper.decompile(doc, false);
        assertFalse(back.has("marker"));
        assertTrue(back.has("preview"));
        assertTrue(back.has("breakpoints"));
    }

    @Test
    void r1V1NormalizationRulesApplyToLegacyShapesWithoutMutatingInput() {
        ObjectNode raw = (ObjectNode) UiDocumentTestSupport.parse("""
                {
                  "nodes": [
                    {
                      "id": "n_r1_1", "type": "shapeRect", "left": 0, "top": 0,
                      "width": 100, "height": 80, "rotate": 0, "name": "矩形",
                      "zIndex": 0, "locked": false, "hidden": false, "parentId": null,
                      "style": { "fill": { "type": "solid", "color": "#ffffff" } },
                      "radius": 0, "opacity": 1, "props": {}
                    },
                    {
                      "id": "n_r1_2", "type": "shapeRect", "left": 0, "top": 0,
                      "width": 100, "height": 80, "rotate": 0, "name": "矩形",
                      "zIndex": 1, "locked": false, "hidden": false, "groupId": "g_keep", "parentId": null,
                      "style": { "fill": { "type": "solid", "color": "#ffffff" } },
                      "radius": 0, "opacity": 1, "props": {},
                      "children": [
                        {
                          "id": "n_r1_3", "type": "shapeRect", "left": 0, "top": 0,
                          "width": 50, "height": 40, "rotate": 0, "name": "子矩形",
                          "zIndex": 0, "locked": false, "hidden": false, "parentId": "n_r1_2",
                          "style": { "fill": { "type": "solid", "color": "#ffffff" } },
                          "radius": 0, "opacity": 1, "props": {}
                        }
                      ]
                    }
                  ],
                  "background": "#f9fafb",
                  "guides": {},
                  "preview": { "layout": "center" },
                  "activeBreakpointId": null
                }
                """);
        JsonNode before = UiDocumentTestSupport.clone(raw);

        UiDocumentReadResult result = UiDocumentMapper.readDocument(raw, UiDocumentTestSupport.catalogOff());
        assertTrue(result.ok(), "R1 组合 v1 历史形态应升级通过: " + result.errors());
        assertEquals("v1", result.upgradedFrom());
        JsonNode doc = result.document();
        assertEquals("2.0", doc.get("version").asText());

        JsonNode firstNode = doc.get("nodes").get(0);
        assertTrue(firstNode.has("groupId") && firstNode.get("groupId").isNull(), "缺 groupId 节点应补 null");
        JsonNode secondNode = doc.get("nodes").get(1);
        assertEquals("g_keep", secondNode.get("groupId").asText(), "已有 groupId 不应改动");
        JsonNode childNode = secondNode.get("children").get(0);
        assertTrue(childNode.has("groupId") && childNode.get("groupId").isNull(), "嵌套 children 应递归补 groupId");

        assertEquals("solid", doc.get("background").get("type").asText());
        assertEquals("#f9fafb", doc.get("background").get("color").asText());
        assertTrue(doc.get("guides").isArray() && doc.get("guides").size() == 0, "guides {} 应归一为 []");
        assertEquals("page", doc.get("preview").get("contentMode").asText());
        assertEquals("centered", doc.get("preview").get("layout").asText());
        assertFalse(doc.has("activeBreakpointId"), "activeBreakpointId:null 应删除该键");
        assertTrue(UiDocumentJson.jsonEquals(raw, before), "归一化不得修改入参");

        ObjectNode compat = UiDocumentMapper.decompile(doc, false);
        UiDocumentReadResult again = UiDocumentMapper.readDocument(compat, UiDocumentTestSupport.catalogOff());
        assertTrue(again.ok(), "归一化后 v2→v1→v2 应通过: " + again.errors());
        assertTrue(UiDocumentJson.jsonEquals(again.document(), doc), "归一化后 v2→v1→v2 应深度等价");
    }

    @Test
    void r1V1EmptyBreakpointsArrayIsOmittedForRoundTrip() {
        ObjectNode raw = (ObjectNode) UiDocumentTestSupport.parse("""
                {
                  "nodes": [
                    {
                      "id": "n_r1_1", "type": "shapeRect", "left": 0, "top": 0,
                      "width": 100, "height": 80, "rotate": 0, "name": "矩形",
                      "zIndex": 0, "locked": false, "hidden": false, "groupId": null, "parentId": null,
                      "style": { "fill": { "type": "solid", "color": "#ffffff" } },
                      "radius": 0, "opacity": 1, "props": {}
                    }
                  ],
                  "breakpoints": []
                }
                """);
        UiDocumentReadResult result = UiDocumentMapper.readDocument(raw, UiDocumentTestSupport.catalogOff());
        assertTrue(result.ok(), "空 breakpoints 的 v1 应读取通过: " + result.errors());
        JsonNode doc = result.document();
        assertFalse(doc.has("breakpoints"), "空 breakpoints 数组应归一化为省略");
        ObjectNode compat = UiDocumentMapper.decompile(doc, false);
        assertFalse(compat.has("breakpoints"));
        UiDocumentReadResult again = UiDocumentMapper.readDocument(compat, UiDocumentTestSupport.catalogOff());
        assertTrue(again.ok());
        assertTrue(UiDocumentJson.jsonEquals(again.document(), doc), "空 breakpoints 归一化后往返应等价");
    }

    @Test
    void r1V1LeavesNonNormalizableShapesToSchema() {
        ObjectNode badBackground = (ObjectNode) UiDocumentTestSupport.parse("""
                {
                  "nodes": [
                    {
                      "id": "n_r1_1", "type": "shapeRect", "left": 0, "top": 0,
                      "width": 100, "height": 80, "rotate": 0, "name": "矩形",
                      "zIndex": 0, "locked": false, "hidden": false, "groupId": null, "parentId": null,
                      "style": { "fill": { "type": "solid", "color": "#ffffff" } },
                      "radius": 0, "opacity": 1, "props": {}
                    }
                  ],
                  "background": 123,
                  "guides": { "guide-x": 1 }
                }
                """);
        UiDocumentReadResult rejected = UiDocumentMapper.readDocument(badBackground, UiDocumentTestSupport.catalogOff());
        assertFalse(rejected.ok());
        assertEquals("v1", rejected.upgradedFrom());
        assertTrue(hasIssue(rejected.errors(), "$.background", "anyOf"), "非字符串 background 应原样交 Schema 报错");
        assertTrue(hasIssue(rejected.errors(), "$.guides", "type"), "非空 guides 对象应原样交 Schema 报错");

        ObjectNode unknownPreview = (ObjectNode) UiDocumentTestSupport.parse("""
                {
                  "nodes": [
                    {
                      "id": "n_r1_1", "type": "shapeRect", "left": 0, "top": 0,
                      "width": 100, "height": 80, "rotate": 0, "name": "矩形",
                      "zIndex": 0, "locked": false, "hidden": false, "groupId": null, "parentId": null,
                      "style": { "fill": { "type": "solid", "color": "#ffffff" } },
                      "radius": 0, "opacity": 1, "props": {}
                    }
                  ],
                  "preview": { "contentMode": "page", "layout": "centered", "legacyFlag": true }
                }
                """);
        UiDocumentReadResult previewRejected = UiDocumentMapper.readDocument(unknownPreview,
                UiDocumentTestSupport.catalogOff());
        assertFalse(previewRejected.ok());
        assertTrue(hasIssue(previewRejected.errors(), "$.preview.legacyFlag", "additionalProperties"),
                "preview 未知字段应保留交 Schema 报错，不得静默删除");
    }

    @Test
    void r1NumericVersionOneAcceptedAndV2DocumentsAreNotNormalized() {
        ObjectNode legacy = (ObjectNode) UiDocumentTestSupport.parse(
                "{\"version\":1,\"marker\":\"legacy\",\"nodes\":[]}");
        JsonNode before = UiDocumentTestSupport.clone(legacy);
        UiDocumentReadResult result = UiDocumentMapper.readDocument(legacy, UiDocumentTestSupport.catalogOff());
        assertTrue(result.ok(), "version=1 数字应视为旧 v1 标记升级通过: " + result.errors());
        assertEquals("v1", result.upgradedFrom());
        JsonNode doc = result.document();
        assertEquals("2.0", doc.get("version").asText());
        assertFalse(doc.has("marker"), "未识别历史键不保留");
        assertTrue(UiDocumentJson.jsonEquals(legacy, before), "升级不得修改入参");

        for (String bad : new String[]{
                "{\"version\":\"3.0\",\"nodes\":[]}",
                "{\"version\":null,\"nodes\":[]}",
                "{\"version\":2,\"nodes\":[]}"}) {
            UiDocumentReadResult rejected = UiDocumentMapper.readDocument(
                    UiDocumentTestSupport.parse(bad), UiDocumentTestSupport.catalogOff());
            assertFalse(rejected.ok(), "非法 version 应被拒绝: " + bad);
            assertEquals("UNSUPPORTED_VERSION", rejected.errors().get(0).code());
            assertEquals("$.version", rejected.errors().get(0).path());
        }

        // v2 文档节点缺 groupId：不归一化，仍报 required
        ObjectNode v2 = UiDocumentTestSupport.baseV2();
        ((ObjectNode) v2.get("nodes").get(0)).remove("groupId");
        UiDocumentReadResult v2Rejected = UiDocumentMapper.readDocument(v2, UiDocumentTestSupport.catalogOff());
        assertFalse(v2Rejected.ok());
        assertEquals("v2", v2Rejected.upgradedFrom());
        assertTrue(hasIssue(v2Rejected.errors(), "$.nodes[0].groupId", "required"),
                "v2 文档节点缺 groupId 不得归一化");

        // v2 文档携带全部历史形态：均不归一化，严格 Schema 逐项报错
        ObjectNode v2Legacy = UiDocumentTestSupport.baseV2();
        ((ObjectNode) v2Legacy.get("nodes").get(0)).remove("groupId");
        v2Legacy.put("background", "#f9fafb");
        v2Legacy.set("guides", UiDocumentTestSupport.parse("{}"));
        v2Legacy.set("preview", UiDocumentTestSupport.parse("{\"layout\":\"center\"}"));
        v2Legacy.putNull("activeBreakpointId");
        UiDocumentValidationSummary legacySummary = UiDocumentValidator.validate(v2Legacy,
                UiDocumentTestSupport.catalogOff());
        assertFalse(legacySummary.ok());
        List<String> paths = legacySummary.errors().stream().map(UiDocumentIssue::path).toList();
        for (String path : new String[]{
                "$.nodes[0].groupId", "$.background", "$.guides",
                "$.preview.contentMode", "$.preview.layout", "$.activeBreakpointId"}) {
            assertTrue(paths.contains(path), "v2 文档历史形态不应被归一化，缺少报错路径: " + path);
        }
    }

    private static boolean hasIssue(List<UiDocumentIssue> issues, String path, String keyword) {
        return issues.stream().anyMatch(issue -> "SCHEMA_VIOLATION".equals(issue.code())
                && path.equals(issue.path()) && keyword.equals(issue.keyword()));
    }

    private static JsonNode sampleInput(String id) {
        JsonNode samples = UiDocumentTestSupport.fixture().get("samples");
        for (JsonNode sample : samples) {
            if (id.equals(UiDocumentTestSupport.text(sample, "id"))) {
                return sample.get("input");
            }
        }
        throw new IllegalStateException("fixture 缺少样本: " + id);
    }
}
