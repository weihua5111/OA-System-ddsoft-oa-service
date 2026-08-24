package org.flowengine.community.application.knowledge.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 知识栏目保存请求
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "知识栏目保存请求")
public class KnowledgeColumnSaveRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "栏目ID（修改时传入）")
    private Long id;

    @NotBlank(message = "栏目名称不能为空")
    @Size(max = 50, message = "栏目名称长度不能超过50")
    @Schema(description = "栏目名称")
    private String name;

    @Size(max = 200, message = "栏目描述长度不能超过200")
    @Schema(description = "栏目描述")
    private String description;

    @Schema(description = "父栏目ID")
    private Long parentId;

    @Schema(description = "排序号")
    private Integer sort;

    @Schema(description = "栏目图标")
    private String icon;

    @Schema(description = "封面图")
    private String coverUrl;

    @Schema(description = "是否启用")
    private Integer isEnabled = 1;

    @Schema(description = "访问权限配置")
    private List<String> permissionRoles;
}
