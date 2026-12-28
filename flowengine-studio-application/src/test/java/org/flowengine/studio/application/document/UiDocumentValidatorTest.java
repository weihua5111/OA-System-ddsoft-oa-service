package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UI Document v2 同源校验器单测：Schema 结构、语义规则、Catalog 对齐、theme/library 引用与选项。 */
@Tag("local")
class UiDocumentValidatorTest {

    @Test
    void baselineV1ReadsAndValidatesWithDefaultDomains() {
        UiDocumentReadResult read = UiDocumentMapper.readDocument(UiDocumentTestSupport.baselineV1(),
                UiDocumentTestSupport.catalogOff());
        assertTrue(read.ok(), "基线 v1 应读取成功: " + read.issues());
        assertEquals("v1", read.upgradedFrom());
        JsonNode doc = read.document();
        assertEquals("2.0", doc.get("version").asText());
        assertTrue(UiDocumentJson.jsonEquals(doc.get("meta"),
                UiDocumentTestSupport.parse("{\"source\":\"v1-upgrade\"}")));
        assertEquals(0, doc.get("dataSources").size());
        assertEquals(0, doc.get("variables").size());
        assertEquals(0, doc.get("events").size());
        assertEquals("light", doc.get("theme").get("mode").asText());
        assertTrue(doc.get("theme").get("tokens").isObject());
        assertTrue(UiDocumentValidator.validate(doc, UiDocumentTestSupport.catalogOff()).ok());
        assertTrue(UiDocumentValidator.validate(doc, UiDocumentTestSupport.catalogOff()).issues().isEmpty());
    }

    @Test
    void v2DocumentIsIdempotentAndInputNotMutated() {
        JsonNode base = UiDocumentTestSupport.baseV2();
        JsonNode before = UiDocumentTestSupport.clone(base);
        UiDocumentReadResult read = UiDocumentMapper.upgradeDocumentV1(base, UiDocumentTestSupport.catalogOff());
        assertTrue(read.ok());
        assertEquals("v2", read.upgradedFrom());
        assertNotSame(base, read.document());
        assertTrue(UiDocumentJson.jsonEquals(base, before), "读取不得修改入参");
        assertTrue(UiDocumentJson.jsonEquals(read.document(), base));
    }

    @Test
    void invalidDocumentsReturnStructuredErrors() {
        UiDocumentValidationSummary nonObject = UiDocumentValidator.validate(
                UiDocumentTestSupport.parse("[]"), UiDocumentTestSupport.catalogOff());
        assertFalse(nonObject.ok());
        assertEquals("INVALID_DOCUMENT", nonObject.errors().get(0).code());
        assertEquals("$", nonObject.errors().get(0).path());

        UiDocumentReadResult empty = UiDocumentMapper.readDocument("   ", UiDocumentTestSupport.catalogOff());
        assertFalse(empty.ok());
        assertEquals("INVALID_JSON", empty.errors().get(0).code());

        UiDocumentReadResult broken = UiDocumentMapper.readDocument("{\"nodes\":[",
                UiDocumentTestSupport.catalogOff());
        assertFalse(broken.ok());
        assertEquals("INVALID_JSON", broken.errors().get(0).code());
        assertEquals("$", broken.errors().get(0).path());

        // STUDIO-AI-03-R1：version=1（数字）已改为旧 v1 标记（见 UiDocumentMapperTest），此处用真正非法版本
        UiDocumentReadResult badVersion = UiDocumentMapper.readDocument(
                UiDocumentTestSupport.parse("{\"version\":\"3.0\",\"nodes\":[]}"), UiDocumentTestSupport.catalogOff());
        assertFalse(badVersion.ok());
        assertEquals("UNSUPPORTED_VERSION", badVersion.errors().get(0).code());
        assertEquals("$.version", badVersion.errors().get(0).path());

        UiDocumentReadResult missingNodes = UiDocumentMapper.readDocument("{}", UiDocumentTestSupport.catalogOff());
        assertFalse(missingNodes.ok());
        assertEquals("v1", missingNodes.upgradedFrom());
        assertIssue(missingNodes.issues(), "SCHEMA_VIOLATION", "$.nodes", "error", "type");

        JsonNode noVersion = UiDocumentTestSupport.clone(UiDocumentTestSupport.baseV2());
        ((ObjectNode) noVersion).remove("version");
        UiDocumentValidationSummary missingVersion =
                UiDocumentValidator.validate(noVersion, UiDocumentTestSupport.catalogOff());
        assertFalse(missingVersion.ok());
        assertIssue(missingVersion.issues(), "SCHEMA_VIOLATION", "$.version", "error", "required");

        assertSchemaIssue(cloneBase(mutator -> ((ObjectNode) mutator.get("nodes").get(0)).remove("width")),
                "$.nodes[0].width", "required");
        assertSchemaIssue(cloneBase(mutator -> ((ObjectNode) mutator.get("nodes").get(0).get("style"))
                .set("fill", UiDocumentTestSupport.parse("{\"type\":\"solid\"}"))),
                "$.nodes[0].style.fill", "oneOf");
        assertSchemaIssue(cloneBase(mutator -> ((ObjectNode) mutator.get("nodes").get(0))
                .set("radius", UiDocumentTestSupport.parse("[1,2]"))),
                "$.nodes[0].radius", "oneOf");
        assertSchemaIssue(cloneBase(mutator -> ((ObjectNode) mutator.get("nodes").get(0))
                .put("opacity", 2)), "$.nodes[0].opacity", "maximum");
        assertSchemaIssue(cloneBase(mutator -> ((ObjectNode) mutator.get("nodes").get(0))
                .put("type", "Bad Type!")), "$.nodes[0].type", "pattern");
    }

    @Test
    void ruleErrorsCoverGraphDomainsAndReferences() {
        UiDocumentValidateOptions opts = UiDocumentTestSupport.catalogOff();

        List<UiDocumentIssue> duplicateNode = UiDocumentRules.validate(
                UiDocumentTestSupport.parse("{\"nodes\":[{\"id\":\"a\"},{\"id\":\"a\"}]}"), opts);
        assertIssue(duplicateNode, "DUPLICATE_NODE_ID", "$.nodes[1].id", "error", null);

        assertIssue(UiDocumentRules.validate(
                UiDocumentTestSupport.parse("{\"nodes\":[{\"id\":\"a\",\"parentId\":\"a\"}]}"), opts),
                "SELF_PARENT_ID", "$.nodes[0].parentId", "error", null);
        assertIssue(UiDocumentRules.validate(
                UiDocumentTestSupport.parse("{\"nodes\":[{\"id\":\"a\",\"parentId\":\"missing\"}]}"), opts),
                "DANGLING_PARENT_ID", "$.nodes[0].parentId", "error", null);
        assertIssue(UiDocumentRules.validate(
                UiDocumentTestSupport.parse("{\"nodes\":[{\"id\":\"a\",\"children\":[{\"id\":\"b\",\"parentId\":\"x\"}]}]}"), opts),
                "DANGLING_PARENT_ID", "$.nodes[0].children[0].parentId", "error", null);

        List<UiDocumentIssue> cycle = UiDocumentRules.validate(UiDocumentTestSupport.parse(
                "{\"nodes\":[{\"id\":\"a\",\"parentId\":\"b\"},{\"id\":\"b\",\"parentId\":\"a\"}]}"), opts);
        assertIssue(cycle, "PARENT_CYCLE", "$.nodes[0].parentId", "error", null);
        assertIssue(cycle, "PARENT_CYCLE", "$.nodes[1].parentId", "error", null);

        assertIssue(UiDocumentRules.validate(UiDocumentTestSupport.parse(
                        "{\"dataSources\":[{\"id\":\"d\"},{\"id\":\"d\"}]}"), opts),
                "DUPLICATE_DATASOURCE_ID", "$.dataSources[1].id", "error", null);

        List<UiDocumentIssue> variableIssues = UiDocumentRules.validate(UiDocumentTestSupport.parse("""
                {"variables":[
                  {"id":"v","name":"x","type":"number","scope":"page","defaultValue":"oops"},
                  {"id":"v","name":"x","type":"number","scope":"page","defaultValue":1}
                ]}
                """), opts);
        assertIssue(variableIssues, "DUPLICATE_VARIABLE_ID", "$.variables[1].id", "error", null);
        assertIssue(variableIssues, "DUPLICATE_VARIABLE_NAME", "$.variables[1].name", "error", null);
        assertIssue(variableIssues, "VARIABLE_DEFAULT_TYPE_MISMATCH", "$.variables[0].defaultValue", "error", null);

        assertIssue(UiDocumentRules.validate(UiDocumentTestSupport.parse(
                        "{\"events\":[{\"id\":\"e\"},{\"id\":\"e\"}]}"), opts),
                "DUPLICATE_EVENT_ID", "$.events[1].id", "error", null);

        String nestedRef = "{\"events\":[{\"id\":\"e1\",\"actions\":[{\"id\":\"a1\",\"type\":\"conditional\","
                + "\"conditions\":[{\"actions\":[{\"id\":\"a2\",\"type\":\"setVariable\","
                + "\"variable\":{\"id\":\"missing\"}}]}]}]}]}";
        List<UiDocumentIssue> tolerate = UiDocumentRules.validate(UiDocumentTestSupport.parse(nestedRef), opts);
        assertIssue(tolerate, "UNKNOWN_VARIABLE_REF",
                "$.events[0].actions[0].conditions[0].actions[0].variable.id", "warning", null);
        List<UiDocumentIssue> strict = UiDocumentRules.validate(UiDocumentTestSupport.parse(nestedRef),
                UiDocumentTestSupport.catalogOff().strictReferences(true));
        assertIssue(strict, "UNKNOWN_VARIABLE_REF",
                "$.events[0].actions[0].conditions[0].actions[0].variable.id", "error", null);

        List<UiDocumentIssue> knownRef = UiDocumentRules.validate(UiDocumentTestSupport.parse(
                "{\"variables\":[{\"id\":\"v1\",\"name\":\"x\",\"type\":\"text\",\"scope\":\"page\",\"defaultValue\":\"a\"}],"
                        + "\"events\":[{\"id\":\"e1\",\"actions\":[{\"id\":\"a1\",\"type\":\"setVariable\","
                        + "\"variable\":{\"id\":\"v1\"}}]}]}"), opts);
        assertFalse(hasCode(knownRef, "UNKNOWN_VARIABLE_REF"));

        String connector = "{\"nodes\":[{\"id\":\"n1\",\"from\":{\"id\":\"missing\"}}]}";
        assertIssue(UiDocumentRules.validate(UiDocumentTestSupport.parse(connector), opts),
                "DANGLING_NODE_REFERENCE", "$.nodes[0].from.id", "warning", null);
        assertIssue(UiDocumentRules.validate(UiDocumentTestSupport.parse(connector),
                        UiDocumentTestSupport.catalogOff().strictReferences(true)),
                "DANGLING_NODE_REFERENCE", "$.nodes[0].from.id", "error", null);
    }

    @Test
    void catalogPoliciesAlignTypesPropsAndUnavailableSnapshot() {
        UiDocumentValidateOptions tolerantTypes = UiDocumentTestSupport.catalogOff()
                .catalogPolicy(UiDocumentValidateOptions.CATALOG_POLICY_TOLERANT)
                .catalogTypes(Set.of("shapeRect"));
        UiDocumentValidationSummary tolerated = UiDocumentValidator.validate(UiDocumentTestSupport.baseV2(), tolerantTypes);
        assertTrue(tolerated.ok());
        assertIssue(tolerated.issues(), "CATALOG_TYPE_NOT_LISTED", "$.nodes[2].type", "warning", null);

        UiDocumentValidateOptions strictTypes = UiDocumentTestSupport.catalogOff()
                .catalogPolicy(UiDocumentValidateOptions.CATALOG_POLICY_STRICT)
                .catalogTypes(Set.of("shapeRect"));
        UiDocumentValidationSummary rejected = UiDocumentValidator.validate(UiDocumentTestSupport.baseV2(), strictTypes);
        assertFalse(rejected.ok());
        assertIssue(rejected.errors(), "CATALOG_TYPE_NOT_LISTED", "$.nodes[2].type", "error", null);

        UiDocumentValidationSummary off = UiDocumentValidator.validate(UiDocumentTestSupport.baseV2(),
                UiDocumentTestSupport.catalogOff().catalogTypes(Set.of("shapeRect")));
        assertTrue(off.ok());
        assertTrue(off.issues().isEmpty());

        ObjectNode propsDoc = UiDocumentTestSupport.clone(UiDocumentTestSupport.baseV2());
        ObjectNode textNode = (ObjectNode) propsDoc.get("nodes").get(2);
        textNode.set("props", UiDocumentTestSupport.parse("{\"text\":123,\"extraKey\":true}"));
        UiDocumentValidateOptions propsOpts = UiDocumentTestSupport.catalogOff()
                .catalogPolicy(UiDocumentValidateOptions.CATALOG_POLICY_TOLERANT)
                .catalogTypes(Set.of("shapeRect", "text"))
                .catalogProps(Map.of("text", Map.of("text", "string")));
        UiDocumentValidationSummary propsSummary = UiDocumentValidator.validate(propsDoc, propsOpts);
        assertTrue(propsSummary.ok());
        assertIssue(propsSummary.issues(), "CATALOG_PROP_TYPE_MISMATCH",
                "$.nodes[2].props.text", "warning", null);
        assertIssue(propsSummary.issues(), "CATALOG_PROP_UNKNOWN",
                "$.nodes[2].props.extraKey", "warning", null);

        String missingCatalog = "C:/__studio_ai_03_missing__/catalog.json";
        UiDocumentValidationSummary unavailableTolerated = UiDocumentValidator.validate(
                UiDocumentTestSupport.baseV2(), UiDocumentTestSupport.catalogOff()
                        .catalogPolicy(UiDocumentValidateOptions.CATALOG_POLICY_TOLERANT)
                        .catalogPath(missingCatalog));
        assertTrue(unavailableTolerated.ok());
        assertIssue(unavailableTolerated.issues(), "CATALOG_UNAVAILABLE", "$", "warning", null);

        UiDocumentValidationSummary unavailableStrict = UiDocumentValidator.validate(
                UiDocumentTestSupport.baseV2(), UiDocumentTestSupport.catalogOff()
                        .catalogPolicy(UiDocumentValidateOptions.CATALOG_POLICY_STRICT)
                        .catalogPath(missingCatalog));
        assertFalse(unavailableStrict.ok());
        assertIssue(unavailableStrict.errors(), "CATALOG_UNAVAILABLE", "$", "error", null);

        UiDocumentValidationSummary unavailableOff = UiDocumentValidator.validate(
                UiDocumentTestSupport.baseV2(), UiDocumentTestSupport.catalogOff()
                        .catalogPath(missingCatalog));
        assertTrue(unavailableOff.ok());
        assertTrue(unavailableOff.issues().isEmpty());

        // 真实 Catalog 快照（默认路径）下基线类型均在册
        UiDocumentValidationSummary realCatalog = UiDocumentValidator.validate(UiDocumentTestSupport.baseV2(),
                UiDocumentValidateOptions.defaults().catalogPolicy(UiDocumentValidateOptions.CATALOG_POLICY_TOLERANT));
        assertTrue(realCatalog.ok());
        assertTrue(realCatalog.issues().isEmpty(), "真实 Catalog 快照应包含 shapeRect/text 且基线无 props 告警: "
                + UiDocumentTestSupport.actualIssueKeys(realCatalog.issues()));
    }

    @Test
    void themeAndTokenBindingsAreCheckedOnlyWithLibraryContext() {
        JsonNode library = UiDocumentTestSupport.parse("""
                {
                  "tokenCollections":[{"id":"col_1","tokens":[{"id":"tok_bg"},{"id":"tok_text"}]}],
                  "textStyles":[{"id":"ts_1"}]
                }
                """);
        UiDocumentLibraryContext context = new UiDocumentLibraryContext(
                library.get("tokenCollections"), library.get("textStyles"));

        ObjectNode bad = UiDocumentTestSupport.clone(UiDocumentTestSupport.baseV2());
        bad.set("theme", UiDocumentTestSupport.parse("""
                {"mode":"light","colorScheme":"light","tokenCollectionIds":["col_missing"],
                 "textStyleIds":["ts_missing"],"tokens":{}}
                """));
        ((ObjectNode) bad.get("nodes").get(0)).set("tokenBindings",
                UiDocumentTestSupport.parse("{\"fillTokenId\":\"tok_missing\",\"textTokenId\":\"tok_text\"}"));
        UiDocumentValidationSummary withLibrary = UiDocumentValidator.validate(bad,
                UiDocumentTestSupport.catalogOff().library(context));
        assertFalse(withLibrary.ok());
        assertIssue(withLibrary.errors(), "THEME_TOKEN_COLLECTION_NOT_FOUND",
                "$.theme.tokenCollectionIds[0]", "error", null);
        assertIssue(withLibrary.errors(), "THEME_TEXT_STYLE_NOT_FOUND",
                "$.theme.textStyleIds[0]", "error", null);
        assertIssue(withLibrary.errors(), "TOKEN_BINDING_NOT_FOUND",
                "$.nodes[0].tokenBindings.fillTokenId", "error", null);

        UiDocumentValidationSummary withoutLibrary = UiDocumentValidator.validate(bad,
                UiDocumentTestSupport.catalogOff());
        assertTrue(withoutLibrary.ok(), "未提供 library 上下文时不校验 theme/token 引用");

        ObjectNode good = UiDocumentTestSupport.clone(UiDocumentTestSupport.baseV2());
        good.set("theme", UiDocumentTestSupport.parse("""
                {"mode":"light","colorScheme":"light","tokenCollectionIds":["col_1"],
                 "textStyleIds":["ts_1"],"tokens":{}}
                """));
        ((ObjectNode) good.get("nodes").get(0)).set("tokenBindings",
                UiDocumentTestSupport.parse("{\"fillTokenId\":\"tok_bg\",\"textTokenId\":\"tok_text\"}"));
        assertTrue(UiDocumentValidator.validate(good, UiDocumentTestSupport.catalogOff().library(context)).ok());
    }

    @Test
    void maxIssuesCapsMergedIssues() {
        ObjectNode bad = UiDocumentTestSupport.clone(UiDocumentTestSupport.baseV2());
        ((ObjectNode) bad.get("nodes").get(0)).remove("width");
        ((ObjectNode) bad.get("nodes").get(1)).put("opacity", 2);
        ((ObjectNode) bad.get("nodes").get(2)).put("type", "Bad Type!");
        UiDocumentValidationSummary summary = UiDocumentValidator.validate(bad,
                UiDocumentTestSupport.catalogOff().maxIssues(2));
        assertFalse(summary.ok());
        assertEquals(2, summary.issues().size());
    }

    private static ObjectNode cloneBase(java.util.function.Consumer<ObjectNode> mutator) {
        ObjectNode doc = UiDocumentTestSupport.clone(UiDocumentTestSupport.baseV2());
        mutator.accept(doc);
        return doc;
    }

    private static void assertSchemaIssue(JsonNode doc, String path, String keyword) {
        UiDocumentValidationSummary summary = UiDocumentValidator.validate(doc, UiDocumentTestSupport.catalogOff());
        assertFalse(summary.ok(), "应校验失败: " + path);
        assertIssue(summary.issues(), "SCHEMA_VIOLATION", path, "error", keyword);
    }

    private static void assertIssue(List<UiDocumentIssue> issues, String code, String path,
                                    String severity, String keyword) {
        for (UiDocumentIssue issue : issues) {
            if (code.equals(issue.code()) && path.equals(issue.path())
                    && severity.equals(issue.severity())
                    && (keyword == null ? issue.keyword() == null : keyword.equals(issue.keyword()))) {
                return;
            }
        }
        throw new AssertionError("未找到期望问题 " + code + "|" + path + "|" + severity + "|" + keyword
                + "，实际=" + UiDocumentTestSupport.actualIssueKeys(issues));
    }

    private static boolean hasCode(List<UiDocumentIssue> issues, String code) {
        for (UiDocumentIssue issue : issues) {
            if (code.equals(issue.code())) {
                return true;
            }
        }
        return false;
    }
}
