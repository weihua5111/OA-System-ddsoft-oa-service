package org.flowengine.workflow.domain.workflow.vo;

import java.util.List;

/**
 * 分类树节点VO - 用于前端树形组件
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public record CategoryTreeNodeVO(
    /** 节点ID */
    Long id,
    /** 节点名称 */
    String name,
    /** 父节点ID */
    String parentId,
    /** 排序号 */
    Integer sort,
    /** 实例数量 */
    Long instNum,
    /** 已办实例数量 */
    Long dealInstNum,
    /** 节点类型 */
    String nodeType,
    /** 图标 */
    String icon,
    /** 颜色 */
    String color,
    /** 子节点 */
    List<CategoryTreeNodeVO> children
) {
    /**
     * 创建根节点
     */
    public static CategoryTreeNodeVO root(Long id, String name) {
        return new CategoryTreeNodeVO(id, name, "0", 0, 0L, 0L, "root", null, null, List.of());
    }

    /**
     * 创建普通节点
     */
    public static CategoryTreeNodeVO of(Long id, String name, String parentId, Integer sort) {
        return new CategoryTreeNodeVO(id, name, parentId, sort, 0L, 0L, "node", null, null, List.of());
    }

    /**
     * 创建带数量的节点
     */
    public static CategoryTreeNodeVO withCount(Long id, String name, String parentId, Integer sort,
                                               Long instNum, Long dealInstNum) {
        return new CategoryTreeNodeVO(id, name, parentId, sort, instNum, dealInstNum, "node", null, null, List.of());
    }

    /**
     * 添加子节点
     */
    public CategoryTreeNodeVO addChild(CategoryTreeNodeVO child) {
        return new CategoryTreeNodeVO(
            this.id,
            this.name,
            this.parentId,
            this.sort,
            this.instNum,
            this.dealInstNum,
            this.nodeType,
            this.icon,
            this.color,
            java.util.stream.Stream.concat(
                this.children.stream(),
                java.util.stream.Stream.of(child)
            ).toList()
        );
    }

    /**
     * 设置子节点列表
     */
    public CategoryTreeNodeVO setChildren(List<CategoryTreeNodeVO> children) {
        return new CategoryTreeNodeVO(
            this.id,
            this.name,
            this.parentId,
            this.sort,
            this.instNum,
            this.dealInstNum,
            this.nodeType,
            this.icon,
            this.color,
            children
        );
    }
}
