package org.flowengine.community.application.oa.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "创建表单模板命令")
public class FormTemplateCreateDTO {
    @NotBlank(message = "模板名称不能为空")
    @Schema(description = "模板名称")
    private String name;
    @NotBlank(message = "模板编码不能为空")
    @Schema(description = "模板编码")
    private String code;
    @Schema(description = "分类ID")
    private String categoryId;
    @Schema(description = "模板内容（JSON）")
    private String content;
}
