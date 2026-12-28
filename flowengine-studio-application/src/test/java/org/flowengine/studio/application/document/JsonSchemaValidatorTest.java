package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 轻量 JSON Schema 解释器单测：关键字覆盖、路径、显式不支持关键字报错。 */
@Tag("local")
class JsonSchemaValidatorTest {

    private static final String MINI_SCHEMA = """
            {
              "$defs": {
                "item": {
                  "type": "object",
                  "required": ["id"],
                  "properties": {
                    "id": { "type": "string", "pattern": "^[a-z]+$" },
                    "n": { "type": "number", "minimum": 1, "maximum": 10 }
                  },
                  "additionalProperties": false
                }
              },
              "type": "object",
              "required": ["kind", "items"],
              "properties": {
                "kind": { "enum": ["a", "b"] },
                "mode": { "const": "x" },
                "label": { "type": "string", "minLength": 2 },
                "items": {
                  "type": "array",
                  "maxItems": 2,
                  "uniqueItems": true,
                  "items": { "$ref": "#/$defs/item" }
                },
                "either": { "anyOf": [{ "type": "string" }, { "type": "number" }] },
                "pick": { "oneOf": [{ "type": "string" }, { "type": "number" }] },
                "whole": { "type": "integer", "exclusiveMinimum": 0 },
                "banned": { "not": { "type": "string" } }
              },
              "additionalProperties": false
            }
            """;

    @Test
    void validatesSupportedKeywordsAndReportsKeywordPaths() {
        JsonNode schema = UiDocumentTestSupport.parse(MINI_SCHEMA);
        JsonNode valid = UiDocumentTestSupport.parse("""
                {"kind":"a","mode":"x","label":"ok","items":[{"id":"abc","n":3}],"either":1,"pick":"s","whole":2,"banned":1}
                """);
        assertEquals(List.of(), JsonSchemaValidator.validate(valid, schema));

        JsonNode invalid = UiDocumentTestSupport.parse("""
                {
                  "kind":"c","mode":"y","label":"z",
                  "items":[{"id":"ABC","n":99},{"id":"abc","extra":true},{"id":"abc","extra":true}],
                  "either":true,"pick":null,"whole":1.5,"banned":"text","unknown":1
                }
                """);
        List<JsonSchemaValidator.JsonSchemaIssue> issues = JsonSchemaValidator.validate(invalid, schema);
        Set<String> keys = new HashSet<>();
        for (JsonSchemaValidator.JsonSchemaIssue issue : issues) {
            keys.add(issue.path() + "|" + issue.keyword());
        }
        assertTrue(keys.contains("$.kind|enum"));
        assertTrue(keys.contains("$.mode|const"));
        assertTrue(keys.contains("$.label|minLength"));
        assertTrue(keys.contains("$.items|maxItems"));
        assertTrue(keys.contains("$.items[0].id|pattern"));
        assertTrue(keys.contains("$.items[0].n|maximum"));
        assertTrue(keys.contains("$.items[1].extra|additionalProperties"));
        assertTrue(keys.contains("$.items[2]|uniqueItems"));
        assertTrue(keys.contains("$.either|anyOf"));
        assertTrue(keys.contains("$.pick|oneOf"));
        assertTrue(keys.contains("$.whole|type"));
        assertTrue(keys.contains("$.banned|not"));
        assertTrue(keys.contains("$.unknown|additionalProperties"));
        assertFalse(keys.contains("$.items[1].id|required"));

        JsonNode missing = UiDocumentTestSupport.parse("{\"kind\":\"a\"}");
        List<JsonSchemaValidator.JsonSchemaIssue> missingIssues = JsonSchemaValidator.validate(missing, schema);
        assertTrue(missingIssues.stream().anyMatch(i -> "$.items".equals(i.path()) && "required".equals(i.keyword())));
        JsonNode wrongArrayItem = UiDocumentTestSupport.parse("{\"kind\":\"b\",\"items\":[\"x\"]}");
        List<JsonSchemaValidator.JsonSchemaIssue> wrongIssues =
                JsonSchemaValidator.validate(wrongArrayItem, schema);
        assertTrue(wrongIssues.stream().anyMatch(i -> "$.items[0]".equals(i.path()) && "type".equals(i.keyword())));
    }

    @Test
    void supportsTypeArraysBooleanSchemasAndNonIdentifierKeyPaths() {
        JsonNode schema = UiDocumentTestSupport.parse("""
                {
                  "type": "object",
                  "properties": {
                    "v": { "type": ["string", "null", "integer"] },
                    "color.bg": { "type": "string", "minLength": 1 },
                    "never": false
                  },
                  "additionalProperties": true
                }
                """);
        JsonNode ok = UiDocumentTestSupport.parse("{\"v\":null,\"color.bg\":\"#fff\",\"other\":[1,2]}");
        assertEquals(List.of(), JsonSchemaValidator.validate(ok, schema));
        assertEquals(List.of(), JsonSchemaValidator.validate(UiDocumentTestSupport.parse("{\"v\":3}"), schema));

        JsonNode bad = UiDocumentTestSupport.parse("{\"v\":1.5,\"color.bg\":\"\"}");
        List<JsonSchemaValidator.JsonSchemaIssue> issues = JsonSchemaValidator.validate(bad, schema);
        assertTrue(issues.stream().anyMatch(i -> "$.v".equals(i.path()) && "type".equals(i.keyword())));
        assertTrue(issues.stream().anyMatch(i ->
                "$[\"color.bg\"]".equals(i.path()) && "minLength".equals(i.keyword())));

        List<JsonSchemaValidator.JsonSchemaIssue> forbidden =
                JsonSchemaValidator.validate(UiDocumentTestSupport.parse("{\"never\":1}"), schema);
        assertTrue(forbidden.stream().anyMatch(i -> "$.never".equals(i.path()) && "false".equals(i.keyword())));
    }

    @Test
    void unknownKeywordThrowsExplicitlyInsteadOfBeingSilentlySkipped() {
        JsonNode schemaWithIf = UiDocumentTestSupport.parse(
                "{\"type\":\"object\",\"if\":{\"type\":\"string\"},\"then\":{\"minLength\":1}}");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> JsonSchemaValidator.validateSchemaKeywords(schemaWithIf));
        assertTrue(ex.getMessage().contains("不支持的关键字: if"));

        JsonNode schemaWithPrefixItems = UiDocumentTestSupport.parse(
                "{\"type\":\"array\",\"prefixItems\":[{\"type\":\"string\"}]}");
        IllegalArgumentException ex2 = assertThrows(IllegalArgumentException.class,
                () -> JsonSchemaValidator.validate(UiDocumentTestSupport.parse("[]"), schemaWithPrefixItems));
        assertTrue(ex2.getMessage().contains("不支持的关键字: prefixItems"));

        JsonNode schemaWithBadType = UiDocumentTestSupport.parse(
                "{\"type\":\"object\",\"properties\":{\"x\":{\"type\":\"date\"}}}");
        JsonNode instance = UiDocumentTestSupport.parse("{\"x\":\"2026-12-27\"}");
        IllegalArgumentException ex3 = assertThrows(IllegalArgumentException.class,
                () -> JsonSchemaValidator.validate(instance, schemaWithBadType));
        assertTrue(ex3.getMessage().contains("不支持的 type 取值: date"));
    }
}
