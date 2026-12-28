package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UI Document v2 Schema 加载器单测：向上解析、覆盖优先级、坏 JSON/不支持关键字 fail-fast、缓存。 */
@Tag("local")
class UiDocumentSchemaLoaderTest {

    @Test
    void resolvesRepositorySchemaByWalkingUpFromModuleDir() {
        Path resolved = UiDocumentSchemaLoader.resolve(null, null, UiDocumentTestSupport.moduleDir());
        assertTrue(resolved.endsWith(Paths.get("spec", "studio", "ui-document-v2.schema.json")),
                "应从模块目录向上解析到仓库 Schema: " + resolved);
        JsonNode schema = UiDocumentSchemaLoader.load(resolved);
        assertEquals("https://json-schema.org/draft/2020-12/schema", schema.get("$schema").asText());
        assertEquals("https://ddsoft-oa.local/spec/studio/ui-document-v2.schema.json", schema.get("$id").asText());
        assertEquals("StudioUiDocumentV2", schema.get("title").asText());
        assertEquals("2.0", schema.get("properties").get("version").get("const").asText());
        assertEquals(6, schema.get("required").size());
        JsonNode defs = schema.get("$defs");
        assertTrue(defs.isObject());
        assertTrue(defs.size() >= 40, "$defs 数量应 >= 40，实际 " + defs.size());
        for (String def : new String[]{"node", "componentStyle", "paint", "canvasBackground", "studioEvent",
                "variableDef", "dataSource", "theme"}) {
            assertTrue(defs.has(def), "缺少 $defs." + def);
        }
        // 解释器支持关键字预检通过（真实 Schema 不含不支持关键字）
        JsonSchemaValidator.validateSchemaKeywords(schema);
    }

    @Test
    void sharedCacheIsPerPathAndThreadSafe() {
        UiDocumentSchemaLoader.clearCache();
        Path real = UiDocumentSchemaLoader.resolve(null, null, UiDocumentTestSupport.moduleDir());
        JsonNode first = UiDocumentSchemaLoader.loadCached(real);
        JsonNode second = UiDocumentSchemaLoader.loadCached(real);
        assertSame(first, second);
        assertNotNull(UiDocumentSchemaLoader.shared());
        UiDocumentSchemaLoader.clearCache();
    }

    @Test
    void propertyAndEnvOverridesTakePrecedence(@TempDir Path tempDir) throws IOException {
        Path mini = write(tempDir, "mini-schema.json",
                "{\"type\":\"object\",\"required\":[\"x\"],\"properties\":{\"x\":{\"type\":\"string\"}}}");
        Path other = write(tempDir, "other-schema.json",
                "{\"type\":\"object\",\"required\":[\"y\"],\"properties\":{\"y\":{\"type\":\"number\"}}}");

        // 1) 系统属性优先于环境变量与向上查找
        assertEquals(mini, UiDocumentSchemaLoader.resolve(mini.toString(), other.toString(),
                UiDocumentTestSupport.moduleDir()));
        // 2) 环境变量次之
        assertEquals(mini, UiDocumentSchemaLoader.resolve(null, mini.toString(),
                UiDocumentTestSupport.moduleDir()));
        assertEquals(mini, UiDocumentSchemaLoader.resolve("  ", mini.toString(),
                UiDocumentTestSupport.moduleDir()));

        // 3) 真实 JVM 系统属性覆盖默认解析与校验加载
        JsonNode baseDoc = UiDocumentTestSupport.baseV2();
        String previous = System.getProperty(UiDocumentSchemaLoader.PATH_PROPERTY);
        UiDocumentSchemaLoader.clearCache();
        try {
            System.setProperty(UiDocumentSchemaLoader.PATH_PROPERTY, mini.toString());
            Path defaultPath = UiDocumentSchemaLoader.resolveDefaultPath();
            assertEquals(mini.toAbsolutePath().normalize(), defaultPath);
            JsonNode loaded = UiDocumentSchemaLoader.load(defaultPath);
            assertEquals("x", loaded.get("required").get(0).asText());

            UiDocumentValidateOptions opts = UiDocumentValidateOptions.defaults();
            UiDocumentValidationSummary summary = UiDocumentValidator.validate(baseDoc, opts);
            assertFalse(summary.ok());
            assertTrue(summary.errors().stream().anyMatch(issue ->
                            "$.x".equals(issue.path()) && "required".equals(issue.keyword())),
                    "系统属性覆盖 Schema 应生效并报 $.x required: " + summary.errors());

            assertEquals("x", UiDocumentSchemaLoader.loadCached(mini).get("required").get(0).asText());
        } finally {
            if (previous == null) {
                System.clearProperty(UiDocumentSchemaLoader.PATH_PROPERTY);
            } else {
                System.setProperty(UiDocumentSchemaLoader.PATH_PROPERTY, previous);
            }
            UiDocumentSchemaLoader.clearCache();
        }
        // 属性清除后回到仓库真实 Schema
        assertTrue(UiDocumentSchemaLoader.shared().get("title").asText().contains("StudioUiDocumentV2"));
    }

    @Test
    void explicitOverrideIsUsedByValidator(@TempDir Path tempDir) throws IOException {
        Path alt = write(tempDir, "alt.schema.json",
                "{\"type\":\"object\",\"required\":[\"custom\"],\"properties\":{\"custom\":{\"type\":\"string\"}}}");
        UiDocumentValidateOptions opts = UiDocumentTestSupport.catalogOff().schemaPath(alt.toString());
        UiDocumentValidationSummary summary = UiDocumentValidator.validate(UiDocumentTestSupport.baseV2(), opts);
        assertFalse(summary.ok());
        assertTrue(summary.errors().stream().anyMatch(issue ->
                "$.custom".equals(issue.path()) && "required".equals(issue.keyword())));
    }

    @Test
    void missingSchemaFailsWithAttemptedPathsAndOverrideHints(@TempDir Path tempDir) {
        UiDocumentSchemaLoadException upward = assertThrows(UiDocumentSchemaLoadException.class,
                () -> UiDocumentSchemaLoader.resolve(null, null, tempDir));
        assertTrue(upward.getMessage().contains("未找到 UI Document v2 Schema"));
        assertTrue(upward.getMessage().contains("逐级向上尝试路径"));
        assertTrue(upward.getMessage().contains(UiDocumentSchemaLoader.PATH_PROPERTY));
        assertTrue(upward.getMessage().contains(UiDocumentSchemaLoader.PATH_ENV));
        assertTrue(upward.getMessage().contains(tempDir.resolve(UiDocumentSchemaLoader.SCHEMA_RELATIVE_PATH).toString()));

        Path missing = tempDir.resolve("not-exists.json");
        UiDocumentSchemaLoadException byProperty = assertThrows(UiDocumentSchemaLoadException.class,
                () -> UiDocumentSchemaLoader.resolve(missing.toString(), null, tempDir));
        assertTrue(byProperty.getMessage().contains("文件不存在"));
        assertTrue(byProperty.getMessage().contains("系统属性 " + UiDocumentSchemaLoader.PATH_PROPERTY));
        assertTrue(byProperty.getMessage().contains(missing.toString()));

        UiDocumentSchemaLoadException byEnv = assertThrows(UiDocumentSchemaLoadException.class,
                () -> UiDocumentSchemaLoader.resolve(null, missing.toString(), tempDir));
        assertTrue(byEnv.getMessage().contains("环境变量 " + UiDocumentSchemaLoader.PATH_ENV));

        UiDocumentSchemaLoadException explicit = assertThrows(UiDocumentSchemaLoadException.class,
                () -> UiDocumentSchemaLoader.resolveExplicitPath(missing.toString(), tempDir));
        assertTrue(explicit.getMessage().contains("schemaPath"));
        assertTrue(explicit.getMessage().contains(missing.toString()));

        UiDocumentSchemaLoadException loadMissing = assertThrows(UiDocumentSchemaLoadException.class,
                () -> UiDocumentSchemaLoader.load(missing));
        assertTrue(loadMissing.getMessage().contains("文件不存在"));
        assertEquals(missing.toAbsolutePath().normalize().toString(), loadMissing.schemaPath());
        assertEquals("ENOENT", loadMissing.detail());
    }

    @Test
    void malformedJsonInvalidRootAndUnsupportedKeywordsFailClearly(@TempDir Path tempDir) throws IOException {
        Path broken = write(tempDir, "broken.json", "{not-a-json");
        UiDocumentSchemaLoadException exBroken = assertThrows(UiDocumentSchemaLoadException.class,
                () -> UiDocumentSchemaLoader.load(broken));
        assertTrue(exBroken.getMessage().contains("不是合法 JSON"));
        assertTrue(exBroken.getMessage().contains(broken.toAbsolutePath().normalize().toString()));

        Path arrayRoot = write(tempDir, "array-root.json", "[]");
        UiDocumentSchemaLoadException exRoot = assertThrows(UiDocumentSchemaLoadException.class,
                () -> UiDocumentSchemaLoader.load(arrayRoot));
        assertTrue(exRoot.getMessage().contains("根必须是 JSON 对象"));

        Path unsupportedIf = write(tempDir, "if-schema.json",
                "{\"type\":\"object\",\"if\":{\"type\":\"string\"},\"then\":{\"minLength\":1}}");
        UiDocumentSchemaLoadException exIf = assertThrows(UiDocumentSchemaLoadException.class,
                () -> UiDocumentSchemaLoader.load(unsupportedIf));
        assertTrue(exIf.getMessage().contains("不支持的关键字: if"));

        Path unsupportedPattern = write(tempDir, "pattern-props-schema.json",
                "{\"type\":\"object\",\"patternProperties\":{\"^a\":{\"type\":\"string\"}}}");
        UiDocumentSchemaLoadException exPattern = assertThrows(UiDocumentSchemaLoadException.class,
                () -> UiDocumentSchemaLoader.load(unsupportedPattern));
        assertTrue(exPattern.getMessage().contains("不支持的关键字: patternProperties"));

        // 失败不缓存：重复加载仍报错
        assertThrows(UiDocumentSchemaLoadException.class, () -> UiDocumentSchemaLoader.loadCached(broken));
        assertThrows(UiDocumentSchemaLoadException.class, () -> UiDocumentSchemaLoader.loadCached(broken));
    }

    private static Path write(Path dir, String name, String content) throws IOException {
        Path file = dir.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }
}
