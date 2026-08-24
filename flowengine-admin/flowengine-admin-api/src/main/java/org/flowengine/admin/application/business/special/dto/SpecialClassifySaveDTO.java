package org.flowengine.admin.application.business.special.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 专题分类保存 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "专题分类保存DTO")
public class SpecialClassifySaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "分类ID（编辑时必填）")
    private String id;

    @Schema(description = "分类名称", required = true)
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "分类名称不能超过50个字符")
    private String name;

    @Schema(description = "分类编码", required = true)
    @NotBlank(message = "分类编码不能为空")
    @Size(max = 50, message = "分类编码不能超过50个字符")
    private String code;

    @Schema(description = "分类图标")
    private String icon;

    @Schema(description = "分类描述")
    @Size(max = 200, message = "描述不能超过200个字符")
    private String description;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "状态: 1-启用 0-禁用")
    private String status;

    @Schema(description = "专题类型: service-服务专题, work-办事专题, app-应用专题")
    private String specialType;
}
