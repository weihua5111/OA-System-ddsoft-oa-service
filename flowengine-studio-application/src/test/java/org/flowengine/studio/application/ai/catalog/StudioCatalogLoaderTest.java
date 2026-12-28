package org.flowengine.studio.application.ai.catalog;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Studio Catalog 加载器单测：唯一真源路径解析、只读视图、覆盖优先级与 fail-fast。 */
@Tag("local")
class StudioCatalogLoaderTest {

    private static final String MINI_COMPONENT = """
            {"type":"mini-card","displayName":"迷你卡片","category":"basic","group":"demo","description":"测试组件",\
            "grade":"GENERATABLE","generatable":true,"tier":1,"complexity":1,\
            "propsSchema":[{"name":"text","type":"string","required":false,"default":"hi","options":null,"description":null}],\
            "acceptsChildren":false,"childRules":{"allowedTypes":[],"maxChildren":null},\
            "sizeMode":{"default":"fixed","supported":["fixed","hug","fill"]},\
            "ai":{"promptHint":"type=mini-card；props text","whenToUse":"测试","examples":[]}}""";

    private static final String MINI_COUNTS = """
            {"total":1,"generatable":1,"nonGeneratable":0,"byGrade":{"GENERATABLE":1},"byGroup":{"demo":1}}""";

    private static Path moduleDir() {
        return Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
    }

    @Test
    void resolvesRepositorySnapshotByWalkingUpFromModuleDir() {
        Path resolved = StudioCatalogLoader.resolve(null, null, moduleDir());
        assertTrue(resolved.endsWith(Paths.get("spec", "studio", "catalog", "v1", "catalog.json")),
                "应从模块目录向上解析到仓库快照: " + resolved);
        StudioCatalog catalog = StudioCatalogLoader.load(resolved);
        assertEquals("studio.catalog/v1", catalog.schemaVersion());
        // 20261227-chenweihua：快照随组件补齐（AI-02 B1/B2）增长，改为结构性动态断言，不再冻结具体数量
        int total = catalog.counts().total();
        assertTrue(total > 0, "快照必须至少包含一个组件");
        assertEquals(total, catalog.components().size());
        assertEquals(total, catalog.types().size());
        assertEquals(total, catalog.counts().generatable() + catalog.counts().nonGeneratable());
        assertEquals(total, catalog.counts().byGrade().values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(total, catalog.counts().byGroup().values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(catalog.counts().generatable(), catalog.generatableTypes().size());
        assertTrue(catalog.counts().byGrade().getOrDefault("GENERATABLE", 0) > 0);
        assertTrue(catalog.counts().byGrade().getOrDefault("BUSINESS", 0) > 0);
        assertTrue(catalog.counts().byGrade().getOrDefault("DESIGN_ONLY", 0) > 0);
        assertTrue(catalog.counts().byGrade().getOrDefault("WHITEBOARD_ONLY", 0) > 0);
        int byTierTotal = catalog.byTier().values().stream().mapToInt(List::size).sum();
        assertTrue(byTierTotal > 0 && byTierTotal <= total, "byTier 分组总数应在 1..total 之间");
        for (int tier = 1; tier <= 4; tier++) {
            assertTrue(catalog.byTier().get(tier) != null, "tier " + tier + " 应存在分组");
        }
        // 核心可生成类型恒定存在（供 AI 提示词与校验使用）
        for (String core : List.of("text", "button", "chart", "alert")) {
            assertTrue(catalog.find(core).isPresent(), "核心组件类型缺失: " + core);
            assertTrue(catalog.generatableTypes().contains(core), "核心组件类型必须可生成: " + core);
        }
    }

    @Test
    void queriesByTypeCaseInsensitivelyAndExposesReadOnlyViews() {
        StudioCatalog catalog = StudioCatalogLoader.load(StudioCatalogLoader.resolve(null, null, moduleDir()));
        CatalogComponent text = catalog.find("text").orElseThrow();
        assertEquals("text", text.type());
        assertTrue(text.generatable());
        assertEquals(Integer.valueOf(1), text.tier());
        assertEquals(1, text.propsSchema().size());
        assertEquals("text", text.propsSchema().get(0).name());
        assertEquals("string", text.propsSchema().get(0).type());
        assertEquals("text", text.propSchema("text").name());

        assertEquals("rect", catalog.find("RECT").orElseThrow().type());
        assertEquals("biz-addressBook", catalog.find("biz-addressbook").orElseThrow().type());
        assertTrue(catalog.find("not-exists").isEmpty());
        assertTrue(catalog.find(null).isEmpty());

        assertTrue(catalog.generatableTypes().contains("text"));
        assertTrue(catalog.generatableTypes().contains("biz-addressBook"));
        for (String nonGeneratable : List.of("group", "vector", "sticky", "pen", "connector", "frameBoard", "shapeRect")) {
            assertFalse(catalog.generatableTypes().contains(nonGeneratable), nonGeneratable + " 不应在可生成列表");
        }
        for (CatalogComponent component : catalog.byGrade().get("DESIGN_ONLY")) {
            assertFalse(component.generatable());
        }
        for (CatalogComponent component : catalog.byGrade().get("WHITEBOARD_ONLY")) {
            assertFalse(component.generatable());
        }
        for (CatalogComponent component : catalog.generatableComponents()) {
            assertTrue(component.generatable());
            assertTrue(component.tier() != null && component.tier() >= 1 && component.tier() <= 4);
        }
    }

    @Test
    void sharedCatalogIsCachedWithinProcess() {
        StudioCatalog first = StudioCatalogLoader.shared();
        StudioCatalog second = StudioCatalogLoader.shared();
        assertSame(first, second);
        assertTrue(first.counts().total() > 0);
    }

    @Test
    void propertyAndEnvOverridesTakePrecedence(@TempDir Path tempDir) throws IOException {
        Path mini = write(tempDir, "mini-catalog.json", miniSnapshot(MINI_COUNTS, MINI_COMPONENT));
        Path other = write(tempDir, "other-catalog.json", miniSnapshot(MINI_COUNTS, MINI_COMPONENT));

        // 1) 显式配置属性优先级最高（同时给出时压过 env 与向上查找）
        assertEquals(mini, StudioCatalogLoader.resolve(mini.toString(), other.toString(), moduleDir()));
        // 2) 环境变量次之
        assertEquals(mini, StudioCatalogLoader.resolve(null, mini.toString(), moduleDir()));
        assertEquals(mini, StudioCatalogLoader.resolve("  ", mini.toString(), moduleDir()));

        StudioCatalog fromMini = StudioCatalogLoader.load(StudioCatalogLoader.resolve(null, mini.toString(), moduleDir()));
        assertEquals(1, fromMini.counts().total());
        assertNotNull(fromMini.find("mini-card").orElse(null));
        assertEquals("hi", fromMini.find("mini-card").orElseThrow().propsByName().get("text").defaultValue().asText());

        // 3) 真实 JVM 系统属性覆盖默认向上查找
        String previous = System.getProperty(StudioCatalogLoader.PATH_PROPERTY);
        try {
            System.setProperty(StudioCatalogLoader.PATH_PROPERTY, mini.toString());
            StudioCatalog shared = StudioCatalogLoader.shared();
            assertEquals(1, shared.counts().total());
            assertTrue(shared.find("mini-card").isPresent());
            assertEquals(mini, StudioCatalogLoader.resolveDefaultPath());
        } finally {
            if (previous == null) {
                System.clearProperty(StudioCatalogLoader.PATH_PROPERTY);
            } else {
                System.setProperty(StudioCatalogLoader.PATH_PROPERTY, previous);
            }
        }
        // 属性清除后回到仓库真实快照（按路径缓存，互不污染）
        assertTrue(StudioCatalogLoader.shared().counts().total() > 0);
        assertTrue(StudioCatalogLoader.resolve(null, null, moduleDir())
                .endsWith(Paths.get("spec", "studio", "catalog", "v1", "catalog.json")));
    }

    @Test
    void missingSnapshotFailsWithAttemptedPathsAndOverrideHint(@TempDir Path tempDir) {
        IllegalStateException upward = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.resolve(null, null, tempDir));
        assertTrue(upward.getMessage().contains("未找到 Studio Catalog 快照"));
        assertTrue(upward.getMessage().contains("逐级向上尝试路径"));
        assertTrue(upward.getMessage().contains(StudioCatalogLoader.PATH_PROPERTY));
        assertTrue(upward.getMessage().contains(StudioCatalogLoader.PATH_ENV));
        assertTrue(upward.getMessage().contains(tempDir.resolve(StudioCatalogLoader.CATALOG_RELATIVE_PATH).toString()));

        Path missing = tempDir.resolve("not-exists.json");
        IllegalStateException byProperty = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.resolve(missing.toString(), null, tempDir));
        assertTrue(byProperty.getMessage().contains("快照不存在"));
        assertTrue(byProperty.getMessage().contains("系统属性 " + StudioCatalogLoader.PATH_PROPERTY));
        assertTrue(byProperty.getMessage().contains(missing.toString()));

        IllegalStateException byEnv = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.resolve(null, missing.toString(), tempDir));
        assertTrue(byEnv.getMessage().contains("环境变量 " + StudioCatalogLoader.PATH_ENV));

        IllegalStateException loadMissing = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.load(missing));
        assertTrue(loadMissing.getMessage().contains("快照不存在"));
        assertTrue(loadMissing.getMessage().contains(missing.toAbsolutePath().normalize().toString()));
    }

    @Test
    void malformedJsonFailsClearly(@TempDir Path tempDir) throws IOException {
        Path broken = write(tempDir, "broken.json", "{not-a-json");
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> StudioCatalogLoader.load(broken));
        assertTrue(ex.getMessage().contains("JSON 解析失败"));
        assertTrue(ex.getMessage().contains(broken.toAbsolutePath().normalize().toString()));
    }

    @Test
    void missingOrInvalidFieldsFailFast(@TempDir Path tempDir) throws IOException {
        Path missingComponents = write(tempDir, "missing-components.json", """
                {"schemaVersion":"studio.catalog/v1","counts":{"total":0,"generatable":0,"nonGeneratable":0,\
                "byGrade":{},"byGroup":{}}}
                """);
        IllegalStateException ex1 = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.load(missingComponents));
        assertTrue(ex1.getMessage().contains("内容无效"));
        assertTrue(ex1.getMessage().contains("缺字段 components"));

        Path unsupported = write(tempDir, "bad-version.json",
                miniSnapshot(MINI_COUNTS, MINI_COMPONENT).replace("studio.catalog/v1", "studio.catalog/v9"));
        IllegalStateException ex2 = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.load(unsupported));
        assertTrue(ex2.getMessage().contains("不支持的 schemaVersion"));

        Path missingType = write(tempDir, "missing-type.json",
                miniSnapshot(MINI_COUNTS, MINI_COMPONENT.replace("\"type\":\"mini-card\",", "")));
        IllegalStateException ex3 = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.load(missingType));
        assertTrue(ex3.getMessage().contains("缺字段 type"));

        Path missingGeneratable = write(tempDir, "missing-generatable.json",
                miniSnapshot(MINI_COUNTS, MINI_COMPONENT.replace("\"generatable\":true,", "")));
        IllegalStateException ex4 = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.load(missingGeneratable));
        assertTrue(ex4.getMessage().contains("缺字段 generatable"));

        Path badPropsSchema = write(tempDir, "bad-props-schema.json",
                miniSnapshot(MINI_COUNTS, MINI_COMPONENT.replace("\"propsSchema\":[", "\"propsSchema\":\"oops\",\"x\":[")));
        IllegalStateException ex5 = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.load(badPropsSchema));
        assertTrue(ex5.getMessage().contains("缺字段 propsSchema"));

        Path gradeMismatch = write(tempDir, "grade-mismatch.json",
                miniSnapshot(MINI_COUNTS, MINI_COMPONENT.replace("\"grade\":\"GENERATABLE\"", "\"grade\":\"DESIGN_ONLY\"")));
        IllegalStateException ex6 = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.load(gradeMismatch));
        assertTrue(ex6.getMessage().contains("与 generatable=true 不一致"));

        Path badTier = write(tempDir, "bad-tier.json",
                miniSnapshot(MINI_COUNTS, MINI_COMPONENT.replace("\"tier\":1", "\"tier\":9")));
        IllegalStateException ex7 = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.load(badTier));
        assertTrue(ex7.getMessage().contains("tier 超出范围"));

        Path countsMismatch = write(tempDir, "counts-mismatch.json",
                miniSnapshot(MINI_COUNTS.replace("\"total\":1", "\"total\":2"), MINI_COMPONENT));
        IllegalStateException ex8 = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.load(countsMismatch));
        assertTrue(ex8.getMessage().contains("counts 与 components 统计不一致"));

        Path duplicateTypes = write(tempDir, "duplicate-types.json",
                miniSnapshot(MINI_COUNTS.replace("\"total\":1", "\"total\":2")
                                .replace("\"generatable\":1", "\"generatable\":2")
                                .replace("\"nonGeneratable\":0", "\"nonGeneratable\":0")
                                .replace("\"GENERATABLE\":1", "\"GENERATABLE\":2")
                                .replace("\"demo\":1", "\"demo\":2"),
                        MINI_COMPONENT + "," + MINI_COMPONENT));
        IllegalStateException ex9 = assertThrows(IllegalStateException.class,
                () -> StudioCatalogLoader.load(duplicateTypes));
        assertTrue(ex9.getMessage().contains("存在重复组件类型"));
    }

    private static String miniSnapshot(String countsJson, String componentsJson) {
        return "{\"schemaVersion\":\"studio.catalog/v1\",\"counts\":" + countsJson
                + ",\"components\":[" + componentsJson + "]}";
    }

    private static Path write(Path dir, String name, String content) throws IOException {
        Path file = dir.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }
}
