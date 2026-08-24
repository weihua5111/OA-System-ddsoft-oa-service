package org.flowengine.community.application.knowledge.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 知识分类保存请求
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "知识分类保存请求")
public class KnowledgeClassSaveRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "分类ID（修改时传入）")
    private Long id;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "分类名称长度不能超过50")
    @Schema(description = "分类名称")
    private String name;

    @Size(max = 200, message = "分类描述长度不能超过200")
    @Schema(description = "分类描述")
    private String description;

    @Schema(description = "所属栏目ID")
    private Long columnId;

    @Schema(description = "父分类ID")
    private Long parentId;

    @Schema(description = "排序号")
    private Integer sort;

    @Schema(description = "分类图标")
    private String icon;

    @Schema(description = "是否启用")
    private Integer isEnabled = 1;
}
