package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 业务专题创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务专题创建DTO")
public class BusinessSpecialCreateDTO {

    @Schema(description = "专题编码")
    @NotBlank(message = "专题编码不能为空")
    private String specialCode;

    @Schema(description = "专题名称")
    @NotBlank(message = "专题名称不能为空")
    private String specialName;

    @Schema(description = "专题图标")
    private String icon;

    @Schema(description = "专题描述")
    private String description;

    @Schema(description = "排序")
    private Integer sort = 0;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status = 1;

    @Schema(description = "是否需要登录")
    private Integer requireLogin = 1;

    @Schema(description = "备注")
    private String remark;
}
