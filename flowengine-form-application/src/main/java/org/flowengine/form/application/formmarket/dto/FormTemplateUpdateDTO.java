package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 表单模板更新DTO
 */
@Data
@Schema(description = "表单模板更新DTO")
public class FormTemplateUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "模板ID不能为空")
    @Schema(description = "模板ID")
    private String id;

    @Schema(description = "模板名称")
    private String name;

    @Schema(description = "模板描述")
    private String description;

    @Schema(description = "封面图")
    private String coverImage;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "标签(逗号分隔)")
    private String tags;

    @Schema(description = "价格")
    private BigDecimal price;

    @Schema(description = "是否免费")
    private Boolean isFree;

    @Schema(description = "发布状态")
    private String publishStatus;
}
