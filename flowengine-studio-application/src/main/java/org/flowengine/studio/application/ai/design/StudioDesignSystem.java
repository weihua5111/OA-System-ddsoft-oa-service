package org.flowengine.studio.application.ai.design;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Studio 设计系统进程内只读视图：token / 文本样式 / light-dark 主题 / 字体默认值 / UI Preset 可选项。
 * 数据来自唯一真源 spec/studio/design-system/v1/design-system.json（前端由既有 tokenCollections /
 * textStyles / uiPresets 导出），后端不内嵌第二份调色板或 token 体系。
 * 开发日期：2026-12-27
 */
public final class StudioDesignSystem {

    public static final String SUPPORTED_SCHEMA_VERSION = "studio.design-system/v1";
    public static final String MODE_LIGHT = "light";
    public static final String MODE_DARK = "dark";

    private final String schemaVersion;
    private final StudioDesignSystemCounts counts;
    private final List<StudioDesignToken> tokens;
    private final List<StudioDesignTextStyle> textStyles;
    private final Map<String, StudioDesignTheme> themes;
    private final StudioDesignTypography typography;
    private final List<StudioDesignUiPreset> uiPresets;
    private final Map<String, StudioDesignToken> byId;
    private final Map<String, StudioDesignToken> byName;

    public StudioDesignSystem(
            String schemaVersion,
            StudioDesignSystemCounts counts,
            List<StudioDesignToken> tokens,
            List<StudioDesignTextStyle> textStyles,
            Map<String, StudioDesignTheme> themes,
            StudioDesignTypography typography,
            List<StudioDesignUiPreset> uiPresets
    ) {
        this.schemaVersion = schemaVersion;
        this.counts = counts;
        this.tokens = tokens == null ? List.of() : List.copyOf(tokens);
        this.textStyles = textStyles == null ? List.of() : List.copyOf(textStyles);
        this.typography = typography;
        this.uiPresets = uiPresets == null ? List.of() : List.copyOf(uiPresets);

        Map<String, StudioDesignToken> idLookup = new LinkedHashMap<>();
        Map<String, StudioDesignToken> nameLookup = new LinkedHashMap<>();
        for (StudioDesignToken token : this.tokens) {
            idLookup.put(token.id(), token);
            nameLookup.put(token.name(), token);
        }
        this.byId = Collections.unmodifiableMap(idLookup);
        this.byName = Collections.unmodifiableMap(nameLookup);

        // 主题展示顺序稳定：light → dark → 其余按名称升序
        Map<String, StudioDesignTheme> ordered = new LinkedHashMap<>();
        if (themes != null) {
            if (themes.containsKey(MODE_LIGHT)) {
                ordered.put(MODE_LIGHT, themes.get(MODE_LIGHT));
            }
            if (themes.containsKey(MODE_DARK)) {
                ordered.put(MODE_DARK, themes.get(MODE_DARK));
            }
            Map<String, StudioDesignTheme> rest = new TreeMap<>();
            themes.forEach((key, value) -> {
                if (!MODE_LIGHT.equals(key) && !MODE_DARK.equals(key)) {
                    rest.put(key, value);
                }
            });
            ordered.putAll(rest);
        }
        this.themes = Collections.unmodifiableMap(ordered);
    }

    public String schemaVersion() {
        return schemaVersion;
    }

    public StudioDesignSystemCounts counts() {
        return counts;
    }

    public List<StudioDesignToken> tokens() {
        return tokens;
    }

    public List<StudioDesignTextStyle> textStyles() {
        return textStyles;
    }

    /** 主题 mode → 主题视图（通常 light / dark）。 */
    public Map<String, StudioDesignTheme> themes() {
        return themes;
    }

    public StudioDesignTheme theme(String mode) {
        return mode == null ? null : themes.get(mode);
    }

    public StudioDesignTypography typography() {
        return typography;
    }

    public List<StudioDesignUiPreset> uiPresets() {
        return uiPresets;
    }

    /**
     * 按 token id / 名称 / 语义别名（themes.aliases）查询；大小写敏感精确匹配，未找到返回 empty。
     */
    public Optional<StudioDesignToken> findToken(String ref) {
        if (ref == null || ref.isBlank()) {
            return Optional.empty();
        }
        String key = ref.trim();
        StudioDesignToken byIdHit = byId.get(key);
        if (byIdHit != null) {
            return Optional.of(byIdHit);
        }
        StudioDesignToken byNameHit = byName.get(key);
        if (byNameHit != null) {
            return Optional.of(byNameHit);
        }
        for (StudioDesignTheme theme : themes.values()) {
            String target = theme.aliases().get(key);
            if (target == null || target.isBlank()) {
                continue;
            }
            StudioDesignToken aliasByName = byName.get(target);
            if (aliasByName != null) {
                return Optional.of(aliasByName);
            }
            StudioDesignToken aliasById = byId.get(target);
            if (aliasById != null) {
                return Optional.of(aliasById);
            }
        }
        return Optional.empty();
    }

    /** 主题内全部 token 名（确定性顺序：按 token 排序列表） */
    public List<String> tokenNames() {
        List<String> names = new ArrayList<>(tokens.size());
        for (StudioDesignToken token : tokens) {
            names.add(token.name());
        }
        return names;
    }

    /** 确定性裁剪后的 prompt 摘要（默认预算见 {@link StudioDesignSystemPromptBuilder#DEFAULT_BUDGET_CHARS}）。 */
    public String promptSummary() {
        return promptSummary(StudioDesignSystemPromptBuilder.DEFAULT_BUDGET_CHARS);
    }

    public String promptSummary(int budgetChars) {
        return new StudioDesignSystemPromptBuilder().trim(this, budgetChars);
    }
}
