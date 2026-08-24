package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 分类树节点VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(name = "CategoryTreeNodeVO", description = "分类树节点")
public class CategoryTreeNodeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "分类ID")
    private Long id;

    @Schema(description = "分类名称")
    private String name;

    @Schema(description = "分类编码")
    private String code;

    @Schema(description = "父分类ID")
    private String parentId;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "颜色")
    private String color;

    @Schema(description = "状态: 0-禁用, 1-启用")
    private Integer status;

    @Schema(description = "子节点数据（流程实例数量等）")
    private List<Map<String, Object>> data = new ArrayList<>();

    @Schema(description = "子节点")
    private List<CategoryTreeNodeVO> children = new ArrayList<>();

    public CategoryTreeNodeVO() {
    }

    public CategoryTreeNodeVO(Long id, String name, String code, String parentId, Integer sort,
            String icon, String color, Integer status, List<Map<String, Object>> data,
            List<CategoryTreeNodeVO> children) {
        this.id = id;
        this.name = name;
        this.code = code;
        this.parentId = parentId;
        this.sort = sort;
        this.icon = icon;
        this.color = color;
        this.status = status;
        this.data = data;
        this.children = children;
    }
}