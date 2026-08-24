package org.flowengine.workflow.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 表单导入请求 DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "表单导入请求")
public class FormImportRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "表单名称不能为空")
    @Size(max = 100, message = "表单名称长度不能超过100")
    @Schema(description = "表单名称")
    private String name;

    @NotBlank(message = "表单编码不能为空")
    @Size(max = 64, message = "表单编码长度不能超过64")
    @Schema(description = "表单编码")
    private String code;

    @NotBlank(message = "表单配置不能为空")
    @Schema(description = "表单JSON配置")
    private String json;

    @Size(max = 500, message = "表单描述长度不能超过500")
    @Schema(description = "表单描述")
    private String description;

    @Size(max = 500, message = "备注长度不能超过500")
    @Schema(description = "备注")
    private String remark;
}
