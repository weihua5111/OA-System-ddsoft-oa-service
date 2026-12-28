package org.flowengine.studio.application.ai.catalog;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Studio Catalog 单条组件条目（只读，字段直接来自共享快照，后端不另存目录）。
 * 开发日期：2026-12-27
 */
public final class CatalogComponent {

    private final String type;
    private final String displayName;
    private final String category;
    private final String group;
    private final String description;
    private final String grade;
    private final boolean generatable;
    private final Integer tier;
    private final int complexity;
    private final List<CatalogPropSchema> propsSchema;
    private final Map<String, CatalogPropSchema> propsByName;
    private final boolean acceptsChildren;
    private final List<String> childAllowedTypes;
    private final Integer childMaxChildren;
    private final String sizeModeDefault;
    private final List<String> sizeModeSupported;
    private final String promptHint;
    private final String whenToUse;

    public CatalogComponent(String type,
                            String displayName,
                            String category,
                            String group,
                            String description,
                            String grade,
                            boolean generatable,
                            Integer tier,
                            int complexity,
                            List<CatalogPropSchema> propsSchema,
                            boolean acceptsChildren,
                            List<String> childAllowedTypes,
                            Integer childMaxChildren,
                            String sizeModeDefault,
                            List<String> sizeModeSupported,
                            String promptHint,
                            String whenToUse) {
        this.type = type;
        this.displayName = displayName;
        this.category = category;
        this.group = group;
        this.description = description;
        this.grade = grade;
        this.generatable = generatable;
        this.tier = tier;
        this.complexity = complexity;
        this.propsSchema = propsSchema == null ? List.of() : List.copyOf(propsSchema);
        Map<String, CatalogPropSchema> byName = new LinkedHashMap<>();
        for (CatalogPropSchema prop : this.propsSchema) {
            byName.put(prop.name(), prop);
        }
        this.propsByName = Collections.unmodifiableMap(byName);
        this.acceptsChildren = acceptsChildren;
        this.childAllowedTypes = childAllowedTypes == null ? List.of() : List.copyOf(childAllowedTypes);
        this.childMaxChildren = childMaxChildren;
        this.sizeModeDefault = sizeModeDefault;
        this.sizeModeSupported = sizeModeSupported == null ? List.of() : List.copyOf(sizeModeSupported);
        this.promptHint = promptHint;
        this.whenToUse = whenToUse;
    }

    public String type() {
        return type;
    }

    public String displayName() {
        return displayName;
    }

    public String category() {
        return category;
    }

    public String group() {
        return group;
    }

    public String description() {
        return description;
    }

    public String grade() {
        return grade;
    }

    public boolean generatable() {
        return generatable;
    }

    public Integer tier() {
        return tier;
    }

    public int complexity() {
        return complexity;
    }

    public List<CatalogPropSchema> propsSchema() {
        return propsSchema;
    }

    public Map<String, CatalogPropSchema> propsByName() {
        return propsByName;
    }

    public CatalogPropSchema propSchema(String name) {
        return name == null ? null : propsByName.get(name);
    }

    public boolean acceptsChildren() {
        return acceptsChildren;
    }

    public List<String> childAllowedTypes() {
        return childAllowedTypes;
    }

    public Integer childMaxChildren() {
        return childMaxChildren;
    }

    public String sizeModeDefault() {
        return sizeModeDefault;
    }

    public List<String> sizeModeSupported() {
        return sizeModeSupported;
    }

    public String promptHint() {
        return promptHint;
    }

    public String whenToUse() {
        return whenToUse;
    }
}
