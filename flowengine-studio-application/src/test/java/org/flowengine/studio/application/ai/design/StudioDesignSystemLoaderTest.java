package org.flowengine.studio.application.ai.design;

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

/** Studio Design System 加载器单测：唯一真源路径解析、只读视图、覆盖优先级与 fail-fast。 */
@Tag("local")
class StudioDesignSystemLoaderTest {

    private static final String MINI_TOKEN = "{\"id\":\"tok_mini\",\"name\":\"color/mini\",\"type\":\"color\","
            + "\"collectionId\":\"col_mini\",\"modes\":[\"light\",\"dark\"],"
            + "\"values\":{\"light\":{\"kind\":\"literal\",\"value\":\"#111111\"},"
            + "\"dark\":{\"kind\":\"literal\",\"value\":\"#eeeeee\"}},"
            + "\"resolved\":{\"light\":\"#111111\",\"dark\":\"#eeeeee\"}}";

    private static final String MINI_COUNTS = "{\"tokenCollections\":1,\"tokens\":1,\"textStyles\":0,"
            + "\"themes\":2,\"uiPresetGroups\":1,\"uiPresets\":1,\"tokensByType\":{\"color\":1}}";

    private static final String MINI_COLLECTIONS = "[{\"id\":\"col_mini\",\"name\":\"迷你\",\"readonly\":true,"
            + "\"modes\":[{\"id\":\"light\",\"name\":\"浅色\"},{\"id\":\"dark\",\"name\":\"深色\"}],\"tokens\":[]}]";

    private static final String MINI_THEME_LIGHT = "{\"mode\":\"light\",\"colorScheme\":\"light\","
            + "\"tokenCollectionIds\":[\"col_mini\"],\"textStyleIds\":[],"
            + "\"aliases\":{\"mini\":\"color/mini\"},\"tokens\":{\"color/mini\":\"#111111\"}}";
    private static final String MINI_THEME_DARK = "{\"mode\":\"dark\",\"colorScheme\":\"dark\","
            + "\"tokenCollectionIds\":[\"col_mini\"],\"textStyleIds\":[],"
            + "\"aliases\":{\"mini\":\"color/mini\"},\"tokens\":{\"color/mini\":\"#eeeeee\"}}";
    private static final String MINI_THEMES = "{\"light\":" + MINI_THEME_LIGHT + ",\"dark\":" + MINI_THEME_DARK + "}";

    private static final String MINI_TYPOGRAPHY = "{\"defaultFontFamily\":\"system-ui\","
            + "\"defaultFontSize\":14,\"defaultFontWeight\":400}";
    private static final String MINI_GROUPS = "[{\"group\":\"button\",\"label\":\"按钮\",\"presetIds\":[\"p-mini\"]}]";
    private static final String MINI_PRESETS = "[{\"id\":\"p-mini\",\"group\":\"button\",\"groupLabel\":\"按钮\","
            + "\"label\":\"迷你按钮\",\"desc\":\"测试\"}]";

    private static Path moduleDir() {
        return Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
    }

    @Test
    void resolvesRepositorySnapshotByWalkingUpFromModuleDir() {
        Path resolved = StudioDesignSystemLoader.resolve(null, null, moduleDir());
        assertTrue(resolved.endsWith(Paths.get("spec", "studio", "design-system", "v1", "design-system.json")),
                "应从模块目录向上解析到仓库快照: " + resolved);
        StudioDesignSystem system = StudioDesignSystemLoader.load(resolved);
        assertEquals("studio.design-system/v1", system.schemaVersion());
        int totalTokens = system.counts().tokens();
        assertTrue(totalTokens > 0, "快照必须至少包含一个 token");
        assertEquals(totalTokens, system.tokens().size());
        assertEquals(system.counts().textStyles(), system.textStyles().size());
        assertEquals(system.counts().themes(), system.themes().size());
        assertEquals(system.counts().uiPresets(), system.uiPresets().size());
        assertEquals(system.counts().tokenCollections(), 1);
        assertTrue(system.themes().containsKey("light"));
        assertTrue(system.themes().containsKey("dark"));

        // 核心内置 token 恒定存在（供设计系统 prompt 注入与校验使用）
        for (String core : new String[]{"tok_bg_default", "tok_bg_surface", "tok_text_primary", "tok_text_secondary",
                "tok_accent", "tok_danger", "tok_radius_sm", "tok_radius_md", "tok_spacing_base"}) {
            assertTrue(system.findToken(core).isPresent(), "核心 token 缺失: " + core);
        }
        StudioDesignToken accent = system.findToken("tok_accent").orElseThrow();
        assertEquals("color/accent", accent.name());
        assertEquals("color", accent.type());
        assertEquals("#0d99ff", accent.value("light"));
        StudioDesignToken byName = system.findToken("color/bg/default").orElseThrow();
        assertEquals("tok_bg_default", byName.id());
        assertEquals("#ffffff", byName.value("light"));
        assertEquals("#1e1e1e", byName.value("dark"));
        StudioDesignToken byAlias = system.findToken("background").orElseThrow();
        assertEquals("color/bg/default", byAlias.name());
        assertTrue(system.findToken("not-exists").isEmpty());
        assertTrue(system.findToken(null).isEmpty());
        assertTrue(system.findToken("  ").isEmpty());

        assertEquals("#ffffff", system.theme("light").tokens().get("color/bg/default"));
        assertEquals("#1e1e1e", system.theme("dark").tokens().get("color/bg/default"));
        assertEquals("color/accent", system.theme("light").aliases().get("accent"));
        assertNotNull(system.typography());
        assertEquals("system-ui", system.typography().defaultFontFamily());
        assertEquals(14, system.typography().defaultFontSize());
        assertEquals(400, system.typography().defaultFontWeight());
        assertTrue(system.uiPresets().size() > 0);
        assertTrue(system.uiPresets().stream().anyMatch(preset -> "btn-primary".equals(preset.id())));
        assertFalse(system.tokens().isEmpty());
    }

    @Test
    void sharedDesignSystemIsCachedWithinProcess() {
        StudioDesignSystem first = StudioDesignSystemLoader.shared();
        StudioDesignSystem second = StudioDesignSystemLoader.shared();
        assertSame(first, second);
        assertTrue(first.tokens().size() > 0);
    }

    @Test
    void propertyAndEnvOverridesTakePrecedence(@TempDir Path tempDir) throws IOException {
        Path mini = write(tempDir, "mini-design-system.json", miniSnapshot(MINI_COUNTS, MINI_TOKEN));
        Path other = write(tempDir, "other-design-system.json", miniSnapshot(MINI_COUNTS, MINI_TOKEN));

        // 1) 显式配置属性优先级最高（同时给出时压过 env 与向上查找）
        assertEquals(mini, StudioDesignSystemLoader.resolve(mini.toString(), other.toString(), moduleDir()));
        // 2) 环境变量次之
        assertEquals(mini, StudioDesignSystemLoader.resolve(null, mini.toString(), moduleDir()));
        assertEquals(mini, StudioDesignSystemLoader.resolve("  ", mini.toString(), moduleDir()));

        StudioDesignSystem fromMini = StudioDesignSystemLoader.load(
                StudioDesignSystemLoader.resolve(null, mini.toString(), moduleDir()));
        assertEquals(1, fromMini.counts().tokens());
        assertEquals(0, fromMini.counts().textStyles());
        assertEquals(2, fromMini.counts().themes());
        assertEquals(1, fromMini.counts().uiPresets());
        assertEquals(1, fromMini.counts().uiPresetGroups());
        assertEquals(1, fromMini.counts().tokensByType().get("color"));
        StudioDesignToken miniToken = fromMini.findToken("mini").orElseThrow();
        assertEquals("tok_mini", miniToken.id());
        assertEquals("#111111", miniToken.value("light"));
        assertEquals("#eeeeee", miniToken.value("dark"));
        assertEquals("#eeeeee", fromMini.theme("dark").tokens().get("color/mini"));

        // 3) 真实 JVM 系统属性覆盖默认向上查找
        String previous = System.getProperty(StudioDesignSystemLoader.PATH_PROPERTY);
        try {
            System.setProperty(StudioDesignSystemLoader.PATH_PROPERTY, mini.toString());
            StudioDesignSystem shared = StudioDesignSystemLoader.shared();
            assertEquals(1, shared.counts().tokens());
            assertTrue(shared.findToken("tok_mini").isPresent());
            assertEquals(mini, StudioDesignSystemLoader.resolveDefaultPath());
        } finally {
            if (previous == null) {
                System.clearProperty(StudioDesignSystemLoader.PATH_PROPERTY);
            } else {
                System.setProperty(StudioDesignSystemLoader.PATH_PROPERTY, previous);
            }
        }
        // 属性清除后回到仓库真实快照（按路径缓存，互不污染）
        assertTrue(StudioDesignSystemLoader.shared().tokens().size() > 1);
        assertTrue(StudioDesignSystemLoader.resolve(null, null, moduleDir())
                .endsWith(Paths.get("spec", "studio", "design-system", "v1", "design-system.json")));
    }

    @Test
    void missingSnapshotFailsWithAttemptedPathsAndOverrideHint(@TempDir Path tempDir) {
        IllegalStateException upward = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.resolve(null, null, tempDir));
        assertTrue(upward.getMessage().contains("未找到 Studio Design System 快照"));
        assertTrue(upward.getMessage().contains("逐级向上尝试路径"));
        assertTrue(upward.getMessage().contains(StudioDesignSystemLoader.PATH_PROPERTY));
        assertTrue(upward.getMessage().contains(StudioDesignSystemLoader.PATH_ENV));
        assertTrue(upward.getMessage().contains(tempDir.resolve(StudioDesignSystemLoader.SNAPSHOT_RELATIVE_PATH).toString()));

        Path missing = tempDir.resolve("not-exists.json");
        IllegalStateException byProperty = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.resolve(missing.toString(), null, tempDir));
        assertTrue(byProperty.getMessage().contains("快照不存在"));
        assertTrue(byProperty.getMessage().contains("系统属性 " + StudioDesignSystemLoader.PATH_PROPERTY));
        assertTrue(byProperty.getMessage().contains(missing.toString()));

        IllegalStateException byEnv = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.resolve(null, missing.toString(), tempDir));
        assertTrue(byEnv.getMessage().contains("环境变量 " + StudioDesignSystemLoader.PATH_ENV));

        IllegalStateException loadMissing = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.load(missing));
        assertTrue(loadMissing.getMessage().contains("快照不存在"));
        assertTrue(loadMissing.getMessage().contains(missing.toAbsolutePath().normalize().toString()));
    }

    @Test
    void malformedJsonFailsClearly(@TempDir Path tempDir) throws IOException {
        Path broken = write(tempDir, "broken.json", "{not-a-json");
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> StudioDesignSystemLoader.load(broken));
        assertTrue(ex.getMessage().contains("JSON 解析失败"));
        assertTrue(ex.getMessage().contains(broken.toAbsolutePath().normalize().toString()));
    }

    @Test
    void missingOrInvalidFieldsFailFast(@TempDir Path tempDir) throws IOException {
        Path ok = write(tempDir, "ok.json", miniSnapshot(MINI_COUNTS, MINI_TOKEN));
        assertEquals(1, StudioDesignSystemLoader.load(ok).counts().tokens());

        Path unsupported = write(tempDir, "bad-version.json",
                miniSnapshot(MINI_COUNTS, MINI_TOKEN).replace("studio.design-system/v1", "studio.design-system/v9"));
        IllegalStateException exVersion = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.load(unsupported));
        assertTrue(exVersion.getMessage().contains("内容无效"));
        assertTrue(exVersion.getMessage().contains("不支持的 schemaVersion"));

        Path missingTokens = write(tempDir, "missing-tokens.json",
                miniSnapshot(MINI_COUNTS, MINI_TOKEN)
                        .replace("\"tokens\":[" + MINI_TOKEN + "]", "\"tokens\":\"oops\""));
        IllegalStateException exTokens = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.load(missingTokens));
        assertTrue(exTokens.getMessage().contains("缺字段 tokens"));

        Path badType = write(tempDir, "bad-type.json",
                miniSnapshot(MINI_COUNTS, MINI_TOKEN.replace("\"type\":\"color\"", "\"type\":\"bogus\"")));
        IllegalStateException exType = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.load(badType));
        assertTrue(exType.getMessage().contains("type 非法"));

        Path duplicate = write(tempDir, "duplicate-token.json",
                miniSnapshot(MINI_COUNTS, MINI_TOKEN + "," + MINI_TOKEN));
        IllegalStateException exDuplicate = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.load(duplicate));
        assertTrue(exDuplicate.getMessage().contains("存在重复 token id"));

        Path missingResolved = write(tempDir, "missing-resolved.json",
                miniSnapshot(MINI_COUNTS, MINI_TOKEN.replace(
                        "\"resolved\":{\"light\":\"#111111\",\"dark\":\"#eeeeee\"}", "\"resolved\":{}")));
        IllegalStateException exResolved = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.load(missingResolved));
        assertTrue(exResolved.getMessage().contains("resolved.light 缺失"));

        Path missingDark = write(tempDir, "missing-dark.json",
                miniSnapshot(MINI_COUNTS, MINI_TOKEN)
                        .replace(MINI_THEMES, "{\"light\":" + MINI_THEME_LIGHT + "}"));
        IllegalStateException exDark = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.load(missingDark));
        assertTrue(exDark.getMessage().contains("缺字段 themes.dark"));

        Path badCounts = write(tempDir, "counts-mismatch.json",
                miniSnapshot(MINI_COUNTS.replace("\"tokens\":1", "\"tokens\":2"), MINI_TOKEN));
        IllegalStateException exCounts = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.load(badCounts));
        assertTrue(exCounts.getMessage().contains("counts 与快照内容统计不一致"));

        Path badByType = write(tempDir, "by-type-mismatch.json",
                miniSnapshot(MINI_COUNTS.replace("\"color\":1", "\"radius\":1"), MINI_TOKEN));
        IllegalStateException exByType = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.load(badByType));
        assertTrue(exByType.getMessage().contains("counts.tokensByType 与 tokens 统计不一致"));

        Path missingTypography = write(tempDir, "missing-typography.json",
                miniSnapshot(MINI_COUNTS, MINI_TOKEN)
                        .replace(",\"typography\":" + MINI_TYPOGRAPHY, ""));
        IllegalStateException exTypography = assertThrows(IllegalStateException.class,
                () -> StudioDesignSystemLoader.load(missingTypography));
        assertTrue(exTypography.getMessage().contains("缺字段 typography"));
    }

    private static String miniSnapshot(String countsJson, String tokensJson) {
        return "{\"schemaVersion\":\"studio.design-system/v1\""
                + ",\"counts\":" + countsJson
                + ",\"tokenCollections\":" + MINI_COLLECTIONS
                + ",\"tokens\":[" + tokensJson + "]"
                + ",\"textStyles\":[]"
                + ",\"themes\":" + MINI_THEMES
                + ",\"typography\":" + MINI_TYPOGRAPHY
                + ",\"uiPresetGroups\":" + MINI_GROUPS
                + ",\"uiPresets\":" + MINI_PRESETS + "}";
    }

    private static Path write(Path dir, String name, String content) throws IOException {
        Path file = dir.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }
}
