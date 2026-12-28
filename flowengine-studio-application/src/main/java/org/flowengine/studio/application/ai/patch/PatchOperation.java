package org.flowengine.studio.application.ai.patch;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 单条元素级补丁操作（由 {@link StudioPatchParser} 解析、{@link StudioPatchEngine} 应用）。
 * <p>
 * op 白名单：add / update / remove / move / props / style / layout（按元素 id 定位，绝不整页重写）。
 * 字段按 op 类型可空；{@code hasParent}/{@code hasProps}/{@code hasStyle} 区分“未提供”与“显式 null/空对象”
 * （显式 null parentId 表示挂到根级；空 props/style 对象在解析期拒绝）。
 * 20261227-chenweihua STUDIO-AI-10
 */
public record PatchOperation(
        String op,
        String id,
        String type,
        String parentId,
        boolean hasParent,
        String name,
        Double left,
        Double top,
        Double width,
        Double height,
        Double rotate,
        Map<String, Object> props,
        Map<String, Object> style,
        boolean hasProps,
        boolean hasStyle
) {

    public PatchOperation {
        props = props == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(props));
        style = style == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(style));
    }

    public boolean hasGeometryField() {
        return left != null || top != null || width != null || height != null || rotate != null;
    }
}
