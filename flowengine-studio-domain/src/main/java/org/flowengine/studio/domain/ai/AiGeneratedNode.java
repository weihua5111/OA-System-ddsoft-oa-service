package org.flowengine.studio.domain.ai;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 经统一协议描述的可插入 Studio 节点。
 *
 * 节点使用扁平 parentId 表达层级，便于应用层一次性校验环引用、数量和几何范围。
 * type 为 Studio Catalog 组件类型标识（如 rect/text/button/biz-xxx），由应用层按 Catalog 快照校验与归一；
 * 保留 {@link AiNodeType} 重载构造器用于既有协议调用方兼容。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public record AiGeneratedNode(
        String id,
        String type,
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
    /** 兼容旧协议枚举构造（枚举名转小写 Catalog 规范 type，由应用层再按 Catalog 校验）。 */
    public AiGeneratedNode(String id, AiNodeType type, String parentId, String name,
                           double left, double top, double width, double height, double rotate,
                           Map<String, Object> style, Map<String, Object> props) {
        this(id, type == null ? null : type.name().toLowerCase(Locale.ROOT), parentId, name,
                left, top, width, height, rotate, style, props);
    }

    public AiGeneratedNode {
        if (isBlank(id) || isBlank(type) || isBlank(name)) {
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
