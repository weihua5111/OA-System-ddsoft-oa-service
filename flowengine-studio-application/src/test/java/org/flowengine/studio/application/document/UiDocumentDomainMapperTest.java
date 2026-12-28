package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UI Document v2 域映射单测：variables↔studio_variable、events↔studio_event、dataSources↔libraryJson、theme 解析。 */
@Tag("local")
class UiDocumentDomainMapperTest {

    @Test
    void themeDefaultsNormalizationAndLibraryResolution() {
        ObjectNode defaults = UiDocumentTheme.createDefaultTheme();
        assertEquals("light", defaults.get("mode").asText());
        assertEquals("light", defaults.get("colorScheme").asText());
        assertEquals(0, defaults.get("tokenCollectionIds").size());
        assertEquals(0, defaults.get("textStyleIds").size());
        assertTrue(defaults.get("tokens").isObject());

        assertTrue(UiDocumentJson.jsonEquals(UiDocumentTheme.normalizeTheme(null), defaults));
        JsonNode normalized = UiDocumentTheme.normalizeTheme(UiDocumentTestSupport.parse("{}"));
        assertEquals("light", normalized.get("mode").asText());
        assertEquals("light", normalized.get("colorScheme").asText());
        assertTrue(normalized.get("tokenCollectionIds").isArray());
        assertTrue(normalized.get("textStyleIds").isArray());
        assertTrue(normalized.get("tokens").isObject());

        JsonNode dark = UiDocumentTheme.normalizeTheme(UiDocumentTestSupport.parse("{\"mode\":\"dark\"}"));
        assertEquals("dark", dark.get("colorScheme").asText());
        JsonNode invalid = UiDocumentTheme.normalizeTheme(
                UiDocumentTestSupport.parse("{\"mode\":\"light\",\"colorScheme\":\"blue\"}"));
        assertEquals("blue", invalid.get("colorScheme").asText(), "非法 colorScheme 不应被归一化吞掉");
        JsonNode scalar = UiDocumentTheme.normalizeTheme(UiDocumentTestSupport.parse("\"bad\""));
        assertTrue(scalar.isTextual());
        assertEquals("bad", scalar.asText());

        assertTrue(UiDocumentTheme.isColorScheme("light"));
        assertTrue(UiDocumentTheme.isColorScheme("dark"));
        assertTrue(UiDocumentTheme.isColorScheme("auto"));
        assertFalse(UiDocumentTheme.isColorScheme("blue"));
        assertFalse(UiDocumentTheme.isColorScheme(null));

        JsonNode library = UiDocumentTestSupport.parse("""
                {
                  "tokens":[
                    {"id":"col_1","name":"基础","modes":[{"id":"light","name":"Light"}],
                     "tokens":[{"id":"tok_bg","name":"color/surface"}]},
                    {"id":"col_2","name":"其它","modes":[],"tokens":[]}
                  ],
                  "textStyles":[{"id":"ts_1","name":"标题"},{"id":"ts_2","name":"正文"}]
                }
                """);
        UiDocumentLibraryContext context = UiDocumentDomainMapper.libraryContextFromComponentLibrary(library);
        assertEquals(2, context.tokenCollections().size());
        assertEquals(2, context.textStyles().size());

        JsonNode theme = UiDocumentTestSupport.parse("""
                {"mode":"light","colorScheme":"light","tokenCollectionIds":["col_1"],
                 "textStyleIds":["ts_2"],"tokens":{"color.bg":"color/surface"}}
                """);
        ArrayNode collections = UiDocumentTheme.resolveThemeTokenCollections(theme, context);
        assertEquals(1, collections.size());
        assertEquals("col_1", collections.get(0).get("id").asText());
        ArrayNode styles = UiDocumentTheme.resolveThemeTextStyles(theme, context);
        assertEquals(1, styles.size());
        assertEquals("ts_2", styles.get(0).get("id").asText());
        assertEquals("color/surface", UiDocumentTheme.resolveThemeTokenAlias(theme, "color.bg"));
        assertNull(UiDocumentTheme.resolveThemeTokenAlias(theme, "missing"));
        assertNull(UiDocumentTheme.resolveThemeTokenAlias(null, "color.bg"));

        // 兼容旧 libraryJson 使用 tokenCollections 键
        JsonNode legacy = UiDocumentTestSupport.parse("""
                {"tokenCollections":[{"id":"col_1"}],"textStyles":[{"id":"ts_2"}]}
                """);
        UiDocumentLibraryContext legacyContext = UiDocumentDomainMapper.libraryContextFromLibraryJson(legacy);
        assertEquals("col_1", legacyContext.tokenCollections().get(0).get("id").asText());
        assertEquals(1, UiDocumentTheme.resolveThemeTokenCollections(theme, legacyContext).size());
        assertEquals(1, UiDocumentTheme.resolveThemeTextStyles(theme, legacyContext).size());

        // 空上下文/缺失 library 安全返回空数组
        UiDocumentLibraryContext empty = new UiDocumentLibraryContext(null, null);
        assertEquals(0, UiDocumentTheme.resolveThemeTokenCollections(theme, empty).size());
        assertEquals(0, UiDocumentTheme.resolveThemeTextStyles(theme, empty).size());
        assertEquals(0, UiDocumentTheme.resolveThemeTokenCollections(theme, null).size());
        UiDocumentLibraryContext nullContext = UiDocumentDomainMapper.libraryContextFromComponentLibrary(null);
        assertTrue(nullContext.tokenCollections().isArray());
        assertEquals(0, nullContext.tokenCollections().size());
        assertTrue(nullContext.textStyles().isArray());
        assertEquals(0, nullContext.textStyles().size());
        UiDocumentLibraryContext emptyJson = UiDocumentDomainMapper.libraryContextFromLibraryJson(
                UiDocumentTestSupport.parse("{}"));
        assertTrue(emptyJson.textStyles().isArray());
        assertEquals(0, emptyJson.textStyles().size());
    }

    @Test
    void variableValueStringifyAndParseFollowPersistBridgeSemantics() {
        assertEquals("true", UiDocumentDomainMapper.stringifyVariableValue(
                UiDocumentTestSupport.parse("true")));
        assertEquals("false", UiDocumentDomainMapper.stringifyVariableValue(
                UiDocumentTestSupport.parse("false")));
        assertEquals("12", UiDocumentDomainMapper.stringifyVariableValue(
                UiDocumentTestSupport.parse("12")));
        assertEquals("1.5", UiDocumentDomainMapper.stringifyVariableValue(
                UiDocumentTestSupport.parse("1.5")));
        assertEquals("文本", UiDocumentDomainMapper.stringifyVariableValue(
                UiDocumentTestSupport.parse("\"文本\"")));
        assertEquals("", UiDocumentDomainMapper.stringifyVariableValue(null));

        JsonNode emptyNumber = UiDocumentDomainMapper.parseVariableValue("", "number");
        assertTrue(emptyNumber.isNumber());
        assertEquals(0d, emptyNumber.asDouble());
        assertEquals(16d, UiDocumentDomainMapper.parseVariableValue("0x10", "number").asDouble());
        assertEquals(-3.5d, UiDocumentDomainMapper.parseVariableValue("-3.5", "number").asDouble());
        assertEquals(0d, UiDocumentDomainMapper.parseVariableValue("not-a-number", "number").asDouble());

        assertTrue(UiDocumentDomainMapper.parseVariableValue("true", "boolean").booleanValue());
        assertTrue(UiDocumentDomainMapper.parseVariableValue("1", "boolean").booleanValue());
        assertFalse(UiDocumentDomainMapper.parseVariableValue("false", "boolean").booleanValue());
        assertFalse(UiDocumentDomainMapper.parseVariableValue("0", "boolean").booleanValue());
        assertEquals("", UiDocumentDomainMapper.parseVariableValue(null, "text").asText());
        assertEquals("#fff", UiDocumentDomainMapper.parseVariableValue("#fff", "color").asText());
    }

    @Test
    void variablesMapBetweenDocumentAndStudioVariableRows() {
        JsonNode global = UiDocumentTestSupport.parse(
                "{\"id\":\"v1\",\"name\":\"flag\",\"type\":\"boolean\",\"scope\":\"global\",\"defaultValue\":true}");
        StudioVariableRow globalRow = UiDocumentDomainMapper.variableDefToStudioRecord(global,
                UiDocumentDomainMapper.VariableRecordContext.of("p1", "pg"));
        assertEquals("v1", globalRow.id());
        assertEquals("p1", globalRow.projectId());
        assertNull(globalRow.pageId(), "global 变量 pageId=null");
        assertEquals("global", globalRow.scope());
        assertEquals("flag", globalRow.name());
        assertEquals("true", globalRow.value());
        assertEquals("boolean", globalRow.valueType());
        assertEquals(0, globalRow.sortNo());

        JsonNode local = UiDocumentTestSupport.parse(
                "{\"id\":\"v2\",\"name\":\"count\",\"type\":\"number\",\"scope\":\"local\",\"defaultValue\":5}");
        StudioVariableRow localRow = UiDocumentDomainMapper.variableDefToStudioRecord(local,
                new UiDocumentDomainMapper.VariableRecordContext("p1", "pg", "id_override", 7, 3));
        assertEquals("id_override", localRow.id());
        assertEquals("page", localRow.scope(), "local 落库映射降级为 page");
        assertEquals("pg", localRow.pageId());
        assertEquals("5", localRow.value());
        assertEquals(7, localRow.sortNo());
        assertEquals(3, localRow.revision());

        JsonNode numberDef = UiDocumentDomainMapper.studioRecordToVariableDef(
                new StudioVariableRow("v2", "p1", "pg", "page", "count", "42", "number", 1, 0));
        assertEquals("number", numberDef.get("type").asText());
        assertEquals("page", numberDef.get("scope").asText());
        assertTrue(numberDef.get("defaultValue").isNumber());
        assertEquals(42d, numberDef.get("defaultValue").asDouble());

        JsonNode boolDef = UiDocumentDomainMapper.studioRecordToVariableDef(
                new StudioVariableRow("v3", "p1", null, "global", "flag", "false", "boolean", 2, 0));
        assertEquals("global", boolDef.get("scope").asText());
        assertFalse(boolDef.get("defaultValue").booleanValue());

        JsonNode illegalType = UiDocumentDomainMapper.studioRecordToVariableDef(
                new StudioVariableRow("v4", "p1", "pg", "local", "raw", "abc", "json", 3, 0));
        assertEquals("text", illegalType.get("type").asText());
        assertEquals("page", illegalType.get("scope").asText());
        assertEquals("abc", illegalType.get("defaultValue").asText());

        JsonNode doc = UiDocumentTestSupport.parse("""
                {"variables":[
                  {"id":"v1","name":"flag","type":"boolean","scope":"global","defaultValue":true},
                  {"id":"v2","name":"title","type":"text","scope":"page","defaultValue":"hello"}
                ]}
                """);
        List<StudioVariableRow> rows = UiDocumentDomainMapper.documentVariablesToStudioRecords(doc, "p1", "pg");
        assertEquals(2, rows.size());
        assertNull(rows.get(0).pageId());
        assertEquals("pg", rows.get(1).pageId());
        assertEquals("hello", rows.get(1).value());
        assertEquals(1, rows.get(1).sortNo());
    }

    @Test
    void eventsMapBetweenDocumentAndStudioEventRows() {
        JsonNode pageEvent = UiDocumentTestSupport.parse("""
                {"id":"e1","trigger":"pageLoad","triggerParam":3,
                 "actions":[{"id":"a1","type":"toast","params":{"text":"ok"}}],"enabled":false}
                """);
        StudioEventRow pageRow = UiDocumentDomainMapper.studioEventToRecord(pageEvent,
                UiDocumentDomainMapper.EventRecordContext.of("p1", "pg"));
        assertEquals("e1", pageRow.id());
        assertEquals("p1", pageRow.projectId());
        assertEquals("pg", pageRow.pageId());
        assertEquals("page", pageRow.scope());
        assertEquals("", pageRow.nodeId());
        assertEquals("pageLoad", pageRow.trigger());
        assertEquals("3", pageRow.triggerParam());
        assertTrue(pageRow.actions().contains("\"type\":\"toast\""));
        assertEquals("0", pageRow.enabled());

        StudioEventRow nodeRow = UiDocumentDomainMapper.studioEventToRecord(
                UiDocumentTestSupport.parse("{\"id\":\"e2\",\"trigger\":\"click\",\"actions\":[]}"),
                new UiDocumentDomainMapper.EventRecordContext("p1", "pg", "n1", null, "id_override", 5, 2));
        assertEquals("id_override", nodeRow.id());
        assertEquals("component", nodeRow.scope());
        assertEquals("n1", nodeRow.nodeId());
        assertEquals("1", nodeRow.enabled());
        assertNull(nodeRow.triggerParam());
        assertEquals(5, nodeRow.sortNo());
        assertEquals(2, nodeRow.revision());

        ObjectNode recordToEvent = UiDocumentDomainMapper.studioRecordToEvent(
                new StudioEventRow("e1", "p1", "pg", "", "page", "pageLoad", null,
                        "[{\"id\":\"a1\",\"type\":\"toast\"}]", 0, "1", 0));
        assertEquals("e1", recordToEvent.get("id").asText());
        assertEquals("pageLoad", recordToEvent.get("trigger").asText());
        assertEquals(1, recordToEvent.get("actions").size());
        assertEquals("toast", recordToEvent.get("actions").get(0).get("type").asText());
        assertTrue(recordToEvent.get("enabled").booleanValue());
        assertFalse(recordToEvent.has("triggerParam"));

        ObjectNode badActions = UiDocumentDomainMapper.studioRecordToEvent(
                new StudioEventRow("e2", "p1", "pg", "n1", "component", "click", "abc",
                        "{not-json", 0, "0", 0));
        assertEquals(0, badActions.get("actions").size());
        assertFalse(badActions.get("enabled").booleanValue());
        assertEquals("abc", badActions.get("triggerParam").asText());

        ObjectNode numericParam = UiDocumentDomainMapper.studioRecordToEvent(
                new StudioEventRow("e3", "p1", "pg", "", "page", "delay", "42", "[]", 0, "1", 0));
        assertTrue(numericParam.get("triggerParam").isNumber());
        assertEquals(42d, numericParam.get("triggerParam").asDouble());

        ObjectNode paddedParam = UiDocumentDomainMapper.studioRecordToEvent(
                new StudioEventRow("e4", "p1", "pg", "", "page", "delay", "042", "[]", 0, "1", 0));
        assertTrue(paddedParam.get("triggerParam").isTextual(), "非规范数值文本不应被转成数字");
        assertEquals("042", paddedParam.get("triggerParam").asText());

        JsonNode doc = UiDocumentTestSupport.parse("""
                {
                  "events":[{"id":"e_page","trigger":"pageLoad","actions":[]}],
                  "nodes":[{
                    "id":"n1",
                    "events":[{"id":"e_n1","trigger":"click","actions":[]}],
                    "children":[{
                      "id":"n2",
                      "events":[{"id":"e_n2","trigger":"dblclick","actions":[]}]
                    }]
                  }]
                }
                """);
        List<StudioEventRow> rows = UiDocumentDomainMapper.documentEventsToStudioRecords(doc, "p1", "pg");
        assertEquals(3, rows.size());
        assertEquals("e_page", rows.get(0).id());
        assertEquals("page", rows.get(0).scope());
        assertEquals("", rows.get(0).nodeId());
        assertEquals("e_n1", rows.get(1).id());
        assertEquals("component", rows.get(1).scope());
        assertEquals("n1", rows.get(1).nodeId());
        assertEquals("e_n2", rows.get(2).id());
        assertEquals("component", rows.get(2).scope());
        assertEquals("n2", rows.get(2).nodeId());
        assertEquals("p1", rows.get(2).projectId());
        assertEquals("pg", rows.get(2).pageId());
    }

    @Test
    void dataSourcesReadWriteLibraryJsonWithoutMutatingInput() {
        String libraryJson = "{\"tokens\":[{\"id\":\"c1\"}],\"textStyles\":[{\"id\":\"ts1\"}],"
                + "\"dataSources\":[{\"id\":\"ds1\",\"name\":\"远程\",\"type\":\"http\","
                + "\"url\":\"https://example.com/api\"}]}";
        ArrayNode extracted = UiDocumentDomainMapper.extractDataSourcesFromLibraryJson(libraryJson);
        assertEquals(1, extracted.size());
        assertEquals("ds1", extracted.get(0).get("id").asText());

        assertEquals(1, UiDocumentDomainMapper.extractDataSourcesFromLibraryJson(
                UiDocumentTestSupport.parse(libraryJson)).size());
        assertEquals(0, UiDocumentDomainMapper.extractDataSourcesFromLibraryJson((String) null).size());
        assertEquals(0, UiDocumentDomainMapper.extractDataSourcesFromLibraryJson("  ").size());
        assertEquals(0, UiDocumentDomainMapper.extractDataSourcesFromLibraryJson("{broken").size());
        assertEquals(0, UiDocumentDomainMapper.extractDataSourcesFromLibraryJson("[]").size());
        assertEquals(0, UiDocumentDomainMapper.extractDataSourcesFromLibraryJson(
                UiDocumentTestSupport.parse("{\"tokens\":[]}")).size());

        ObjectNode library = (ObjectNode) UiDocumentTestSupport.parse(libraryJson);
        JsonNode before = UiDocumentTestSupport.clone(library);
        JsonNode nextDs = UiDocumentTestSupport.parse(
                "[{\"id\":\"ds2\",\"name\":\"静态\",\"type\":\"static\",\"staticData\":[1]}]");
        ObjectNode attached = UiDocumentDomainMapper.attachDataSourcesToLibraryJson(library, nextDs);
        assertTrue(UiDocumentJson.jsonEquals(library, before), "回写不得原地修改入参");
        assertEquals(1, attached.get("tokens").size());
        assertEquals(1, attached.get("textStyles").size());
        assertEquals("ds2", attached.get("dataSources").get(0).get("id").asText());

        ObjectNode cleared = UiDocumentDomainMapper.attachDataSourcesToLibraryJson(library,
                UiDocumentTestSupport.parse("[]"));
        assertFalse(cleared.has("dataSources"), "空数组应移除 dataSources 键");
        assertEquals(1, cleared.get("tokens").size());

        ObjectNode fromString = UiDocumentDomainMapper.attachDataSourcesToLibraryJson(
                "{\"tokens\":[{\"id\":\"c1\"}]}", nextDs);
        assertEquals("ds2", fromString.get("dataSources").get(0).get("id").asText());

        ObjectNode fromNull = UiDocumentDomainMapper.attachDataSourcesToLibraryJson((String) null, nextDs);
        assertEquals(1, fromNull.get("dataSources").size());
        assertNotNull(fromNull.get("dataSources"));
    }
}
