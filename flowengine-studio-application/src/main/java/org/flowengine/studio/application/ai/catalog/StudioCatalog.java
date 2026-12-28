package org.flowengine.studio.application.ai.catalog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Studio Catalog 进程内只读视图：按 type 查询、全部类型、可生成列表、按 grade/tier 分组与 counts。
 * 数据来自唯一真源 spec/studio/catalog/v1/catalog.json（由 WP1 导出并维护），后端不内嵌第二份目录。
 * 开发日期：2026-12-27
 */
public final class StudioCatalog {

    public static final String GRADE_GENERATABLE = "GENERATABLE";
    public static final String GRADE_BUSINESS = "BUSINESS";
    public static final String GRADE_DESIGN_ONLY = "DESIGN_ONLY";
    public static final String GRADE_WHITEBOARD_ONLY = "WHITEBOARD_ONLY";
    public static final List<String> GRADES = List.of(
            GRADE_GENERATABLE, GRADE_BUSINESS, GRADE_DESIGN_ONLY, GRADE_WHITEBOARD_ONLY);

    private final String schemaVersion;
    private final CatalogCounts counts;
    private final List<CatalogComponent> components;
    private final List<String> types;
    private final Map<String, CatalogComponent> byTypeLower;
    private final List<CatalogComponent> generatableComponents;
    private final List<String> generatableTypes;
    private final Map<String, List<CatalogComponent>> byGrade;
    private final Map<Integer, List<CatalogComponent>> byTier;

    public StudioCatalog(String schemaVersion, CatalogCounts counts, List<CatalogComponent> components) {
        this.schemaVersion = schemaVersion;
        this.counts = counts;
        this.components = components == null ? List.of() : List.copyOf(components);

        List<String> allTypes = new ArrayList<>(this.components.size());
        Map<String, CatalogComponent> lookup = new LinkedHashMap<>();
        List<CatalogComponent> generatable = new ArrayList<>();
        List<String> generatableTypeList = new ArrayList<>();
        Map<String, List<CatalogComponent>> gradeBuckets = new LinkedHashMap<>();
        for (String grade : GRADES) {
            gradeBuckets.put(grade, new ArrayList<>());
        }
        Map<Integer, List<CatalogComponent>> tierBuckets = new TreeMap<>();
        for (CatalogComponent component : this.components) {
            allTypes.add(component.type());
            lookup.put(component.type().toLowerCase(Locale.ROOT), component);
            gradeBuckets.computeIfAbsent(component.grade(), key -> new ArrayList<>()).add(component);
            if (component.generatable()) {
                generatable.add(component);
                generatableTypeList.add(component.type());
                if (component.tier() != null) {
                    tierBuckets.computeIfAbsent(component.tier(), key -> new ArrayList<>()).add(component);
                }
            }
        }
        this.types = List.copyOf(allTypes);
        this.byTypeLower = Collections.unmodifiableMap(lookup);
        this.generatableComponents = List.copyOf(generatable);
        this.generatableTypes = List.copyOf(generatableTypeList);

        Map<String, List<CatalogComponent>> gradeView = new LinkedHashMap<>();
        gradeBuckets.forEach((grade, list) -> gradeView.put(grade, List.copyOf(list)));
        this.byGrade = Collections.unmodifiableMap(gradeView);

        Map<Integer, List<CatalogComponent>> tierView = new TreeMap<>();
        tierBuckets.forEach((tier, list) -> tierView.put(tier, List.copyOf(list)));
        this.byTier = Collections.unmodifiableMap(tierView);
    }

    public String schemaVersion() {
        return schemaVersion;
    }

    public CatalogCounts counts() {
        return counts;
    }

    public List<CatalogComponent> components() {
        return components;
    }

    public List<String> types() {
        return types;
    }

    /** 按 type 查询（大小写不敏感，返回快照中的规范 type）。 */
    public Optional<CatalogComponent> find(String type) {
        if (type == null || type.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byTypeLower.get(type.trim().toLowerCase(Locale.ROOT)));
    }

    public List<CatalogComponent> generatableComponents() {
        return generatableComponents;
    }

    public List<String> generatableTypes() {
        return generatableTypes;
    }

    /** grade → 该分级组件列表（含不可生成分级）。 */
    public Map<String, List<CatalogComponent>> byGrade() {
        return byGrade;
    }

    /** tier → 该分级可生成组件列表（仅 generatable=true 且 tier 非空）。 */
    public Map<Integer, List<CatalogComponent>> byTier() {
        return byTier;
    }

    /** 确定性裁剪后的 prompt 摘要（默认预算见 {@link StudioCatalogPromptTrimmer#DEFAULT_BUDGET_CHARS}）。 */
    public String promptSummary() {
        return promptSummary(StudioCatalogPromptTrimmer.DEFAULT_BUDGET_CHARS);
    }

    public String promptSummary(int budgetChars) {
        return new StudioCatalogPromptTrimmer().trim(this, budgetChars);
    }
}
