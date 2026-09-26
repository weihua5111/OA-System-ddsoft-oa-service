package org.flowengine.studio.domain.ai;

import java.util.Map;
import java.util.Objects;

/**
 * 经统一协议描述的可插入 Studio 节点。
 *
 * 节点使用扁平 parentId 表达层级，便于应用层一次性校验环引用、数量和几何范围。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record AiGeneratedNode(
        String id,
        AiNodeType type,
        String parentId,
        String name,
        double left,
        double top,
        double width,
        double height,
        double rotate,
        Map<String, Object> style,
        Map<String, Object> props
) {
    public AiGeneratedNode {
        if (isBlank(id) || type == null || isBlank(name)) {
            throw new IllegalArgumentException("AI 节点缺少必填字段");
        }
        if (!Double.isFinite(left) || !Double.isFinite(top) || !Double.isFinite(width)
                || !Double.isFinite(height) || !Double.isFinite(rotate)) {
            throw new IllegalArgumentException("AI 节点几何值无效");
        }
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("AI 节点尺寸必须大于 0");
        }
        style = style == null ? Map.of() : Map.copyOf(style);
        props = props == null ? Map.of() : Map.copyOf(props);
    }

    private static boolean isBlank(String value) {
        return Objects.isNull(value) || value.isBlank();
    }
}
