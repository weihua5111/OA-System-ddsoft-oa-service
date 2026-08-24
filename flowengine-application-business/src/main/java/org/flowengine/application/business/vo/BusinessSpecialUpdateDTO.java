package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 业务专题更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务专题更新DTO")
public class BusinessSpecialUpdateDTO {

    @Schema(description = "专题ID")
    @NotNull(message = "专题ID不能为空")
    private Long id;

    @Schema(description = "专题编码")
    private String specialCode;

    @Schema(description = "专题名称")
    private String specialName;

    @Schema(description = "专题图标")
    private String icon;

    @Schema(description = "专题描述")
    private String description;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status;

    @Schema(description = "是否需要登录")
    private Integer requireLogin;

    @Schema(description = "备注")
    private String remark;
}
