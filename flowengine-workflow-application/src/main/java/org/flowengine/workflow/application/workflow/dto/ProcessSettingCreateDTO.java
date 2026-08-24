package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程设置创建DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程设置创建参数")
public class ProcessSettingCreateDTO {
    @Schema(description = "流程定义Key")
    @NotBlank(message = "流程定义Key不能为空")
    private String procDefKey;

    @Schema(description = "设置类型: timeout-超时设置, reminder-催办设置, copy-抄送设置, sign-签收设置")
    @NotBlank(message = "设置类型不能为空")
    private String settingType;

    @Schema(description = "设置Key")
    @NotBlank(message = "设置Key不能为空")
    private String settingKey;

    @Schema(description = "设置值")
    private String settingValue;

    @Schema(description = "设置JSON")
    private String settingJson;

    @Schema(description = "状态: 0-禁用, 1-启用")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}