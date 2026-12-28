package org.flowengine.studio.application.ai.design;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 确定性设计系统 prompt 裁剪器：
 * 把 token 集合摘要（颜色/圆角/间距/字体/文本样式）、light/dark 主题约束、生成规则与
 * UI Preset 可选项按固定顺序拼接并裁剪到字符预算（默认 {@link #DEFAULT_BUDGET_CHARS}）。
 * <ul>
 *   <li>固定基座（始终优先保留）：表头、生成规则、双主题约束、字体/文本样式摘要、语义别名；</li>
 *   <li>token 列表按 type 优先级（color→radius→spacing→number→string→boolean）→ name → id 排序；</li>
 *   <li>UI Preset 按快照顺序列出（来自前端 UI_PRESET_GROUP_ORDER → 组内声明顺序）；</li>
 *   <li>超出预算时按稳定前缀截断并注明「已裁剪：仅列出 k/total …」，同一输入两次输出逐字符一致。</li>
 * </ul>
 * 开发日期：2026-12-27
 */
public final class StudioDesignSystemPromptBuilder {

    /** 注入 UI_GENERATION system prompt 的默认字符预算（含表头、规则与裁剪说明）。 */
    public static final int DEFAULT_BUDGET_CHARS = 2400;

    private static final List<String> TYPE_ORDER = List.of("color", "radius", "spacing", "number", "string", "boolean");

    private static final Comparator<StudioDesignToken> TOKEN_ORDER = Comparator
            .comparingInt((StudioDesignToken token) -> typeRank(token.type()))
            .thenComparing(StudioDesignToken::name)
            .thenComparing(StudioDesignToken::id);

    private static final String TOKEN_TITLE = "设计 token（type | id | 名称 | light | dark；tokenBindings 引用下列 token id）：";
    private static final String PRESET_TITLE = "UI Preset 可选项（用户需求匹配时在 plan 中选用，非必选）：";

    public String trim(StudioDesignSystem system, int budgetChars) {
        Objects.requireNonNull(system, "system");
        if (budgetChars <= 0) {
            throw new IllegalArgumentException("Design System prompt 预算必须大于 0: " + budgetChars);
        }
        List<StudioDesignToken> tokens = new ArrayList<>(system.tokens());
        tokens.sort(TOKEN_ORDER);
        List<StudioDesignTextStyle> textStyles = new ArrayList<>(system.textStyles());
        List<StudioDesignUiPreset> presets = new ArrayList<>(system.uiPresets());

        List<String> baseLines = baseLines(system, textStyles);
        String base = String.join("\n", baseLines);
        if (base.length() > budgetChars) {
            return base.substring(0, budgetChars);
        }
        List<String> tokenLines = new ArrayList<>(tokens.size());
        for (StudioDesignToken token : tokens) {
            tokenLines.add(tokenLine(token));
        }
        List<String> presetLines = new ArrayList<>(presets.size());
        for (StudioDesignUiPreset preset : presets) {
            presetLines.add(presetLine(preset));
        }

        String full = fullPrompt(base, tokenLines, presetLines);
        if (full.length() <= budgetChars) {
            return full;
        }

        StringBuilder out = new StringBuilder(base);
        int remaining = budgetChars - base.length();
        if (!tokenLines.isEmpty()) {
            String block = fitBlock(TOKEN_TITLE, tokenLines, remaining, true);
            if (block != null) {
                out.append('\n').append(block);
                remaining -= 1 + block.length();
            } else {
                String note = fitNote(truncationNote("token", 0, tokenLines.size()), remaining);
                if (note != null) {
                    out.append('\n').append(note);
                    remaining -= 1 + note.length();
                }
            }
        }
        if (!presetLines.isEmpty()) {
            String block = fitBlock(PRESET_TITLE, presetLines, remaining, false);
            if (block != null) {
                out.append('\n').append(block);
                remaining -= 1 + block.length();
            } else {
                String note = fitNote(truncationNote("UI Preset", 0, presetLines.size()), remaining);
                if (note != null) {
                    out.append('\n').append(note);
                    remaining -= 1 + note.length();
                }
            }
        }
        return out.toString();
    }

    public String promptSummary(StudioDesignSystem system) {
        return trim(system, DEFAULT_BUDGET_CHARS);
    }

    private static List<String> baseLines(StudioDesignSystem system, List<StudioDesignTextStyle> textStyles) {
        String header = "设计系统（Design System " + system.schemaVersion() + "；token=" + system.tokens().size()
                + "，文本样式=" + textStyles.size() + "，主题=" + String.join("/", system.themes().keySet())
                + "，UI Preset=" + system.uiPresets().size() + "）：";
        String rule1 = "生成规则：优先使用设计系统 token 引用/绑定——节点 tokenBindings.fillTokenId/strokeTokenId/"
                + "textTokenId/radiusTokenId/spacingTokenId 必须取自下列 token id，颜色/圆角/间距优先用 token 表达，"
                + "禁止随意写死颜色/数值。";
        String rule2 = "禁止与例外：不得绕过 token 硬编码颜色；仅当用户明确要求写死颜色时可使用字面颜色，且必须在对应节点"
                + " props.tokenException=true 并写 props.tokenExceptionReason 说明例外原因。";
        String rule3 = "双主题约束：同一页面必须同时适配 light/dark（每个 token 含两种模式取值，禁止只适配单一模式）；"
                + "文字与背景保持 WCAG AA 对比度（正文≥4.5:1，大号/图标≥3:1）。";
        String typographyLine = typographyLine(system, textStyles);
        String aliasesLine = aliasesLine(system);
        List<String> lines = new ArrayList<>(6);
        lines.add(header);
        lines.add(rule1);
        lines.add(rule2);
        lines.add(rule3);
        lines.add(typographyLine);
        if (aliasesLine != null) {
            lines.add(aliasesLine);
        }
        return lines;
    }

    private static String typographyLine(StudioDesignSystem system, List<StudioDesignTextStyle> textStyles) {
        StudioDesignTypography typography = system.typography();
        String base = "字体与文本样式：默认字体=" + (typography == null ? "-" : typography.defaultFontFamily())
                + "，默认字号=" + (typography == null ? "-" : typography.defaultFontSize())
                + "，默认字重=" + (typography == null ? "-" : typography.defaultFontWeight())
                + "；项目文本样式=" + textStyles.size() + " 个";
        if (textStyles.isEmpty()) {
            return base + "（为空时用节点 style 字段 + props.textStyleId 引用）。";
        }
        StringBuilder list = new StringBuilder("（可用：");
        for (int i = 0; i < textStyles.size(); i++) {
            if (i > 0) {
                list.append("；");
            }
            StudioDesignTextStyle style = textStyles.get(i);
            list.append(compact(style.name())).append('(').append(style.id()).append(')');
        }
        list.append("）");
        return base + list;
    }

    private static String aliasesLine(StudioDesignSystem system) {
        Map<String, String> aliases = new TreeMap<>();
        for (StudioDesignTheme theme : system.themes().values()) {
            theme.aliases().forEach(aliases::putIfAbsent);
        }
        if (aliases.isEmpty()) {
            return null;
        }
        StringBuilder line = new StringBuilder("语义别名：");
        boolean first = true;
        for (Map.Entry<String, String> entry : aliases.entrySet()) {
            if (!first) {
                line.append("；");
            }
            first = false;
            line.append(entry.getKey()).append("→").append(entry.getValue());
        }
        return line.toString();
    }

    private static String tokenLine(StudioDesignToken token) {
        StringBuilder line = new StringBuilder();
        line.append("- ").append(compact(token.type()))
                .append(" | ").append(token.id())
                .append(" | ").append(compact(token.name()))
                .append(" | light=").append(formatValue(token.resolved().get("light")))
                .append(" | dark=").append(formatValue(token.resolved().get("dark")));
        if (token.description() != null && !token.description().isBlank()) {
            line.append(" | ").append(compact(token.description()));
        }
        return line.toString();
    }

    private static String presetLine(StudioDesignUiPreset preset) {
        return "- [" + compact(preset.group()) + "] " + preset.id() + " " + compact(preset.label())
                + "：" + compact(preset.desc());
    }

    private static String fullPrompt(String base, List<String> tokenLines, List<String> presetLines) {
        StringBuilder out = new StringBuilder(base);
        if (!tokenLines.isEmpty()) {
            out.append('\n').append(TOKEN_TITLE);
            for (String line : tokenLines) {
                out.append('\n').append(line);
            }
        }
        if (!presetLines.isEmpty()) {
            out.append('\n').append(PRESET_TITLE);
            for (String line : presetLines) {
                out.append('\n').append(line);
            }
        }
        return out.toString();
    }

    /**
     * 在 remaining 预算内尽量容纳标题 + 前 k 条列表项；k &lt; total 时追加裁剪注记。
     * 无法容纳标题 + 至少 1 条时返回 null（调用方按需写裁剪注记）。
     */
    private static String fitBlock(String title, List<String> lines, int remaining, boolean tokenBlock) {
        int total = lines.size();
        if (total == 0 || remaining <= 0) {
            return null;
        }
        int best = 0;
        int running = title.length();
        for (int k = 1; k <= total; k++) {
            running += 1 + lines.get(k - 1).length();
            int cost = running + (k < total ? 1 + truncationNote(tokenBlock ? "token" : "UI Preset", k, total).length() : 0);
            if (cost <= remaining) {
                best = k;
            }
        }
        if (best == 0) {
            return null;
        }
        StringBuilder out = new StringBuilder(title);
        for (int i = 0; i < best; i++) {
            out.append('\n').append(lines.get(i));
        }
        if (best < total) {
            out.append('\n').append(truncationNote(tokenBlock ? "token" : "UI Preset", best, total));
        }
        return out.toString();
    }

    private static String truncationNote(String kind, int listed, int total) {
        return "（已裁剪：仅列出 " + listed + "/" + total + " 个 " + kind + "，其余 " + (total - listed)
                + " 个未列出；完整列表见 design-system 快照）";
    }

    private static String fitNote(String note, int remaining) {
        if (remaining >= note.length()) {
            return note;
        }
        return null;
    }

    private static int typeRank(String type) {
        int index = TYPE_ORDER.indexOf(type);
        return index < 0 ? TYPE_ORDER.size() : index;
    }

    private static String formatValue(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Number number) {
            double d = number.doubleValue();
            if (Double.isFinite(d) && d == Math.rint(d) && Math.abs(d) < 1e15) {
                return String.valueOf((long) d);
            }
            return String.valueOf(d);
        }
        if (value instanceof Boolean bool) {
            return bool.toString();
        }
        return compact(String.valueOf(value));
    }

    private static String compact(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }
}
