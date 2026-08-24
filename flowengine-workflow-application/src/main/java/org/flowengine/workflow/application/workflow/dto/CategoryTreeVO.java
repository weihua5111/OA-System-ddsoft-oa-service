package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 分类树VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "CategoryTreeVO", description = "分类树")
public class CategoryTreeVO {
    @Schema(description = "树类型")
    private String type;

    @Schema(description = "类型描述")
    private String description;

    @Schema(description = "树节点列表")
    private List<CategoryTreeNodeVO> roots;
}
