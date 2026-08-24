package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 业务配置创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务配置创建DTO")
public class BusinessConfigCreateDTO {

    @Schema(description = "配置编码")
    @NotBlank(message = "配置编码不能为空")
    private String configCode;

    @Schema(description = "配置名称")
    @NotBlank(message = "配置名称不能为空")
    private String configName;

    @Schema(description = "配置分类ID")
    private Long categoryId;

    @Schema(description = "业务组合ID")
    private Long portfolioId;

    @Schema(description = "配置类型(JSON/KEY-VALUE/XML)")
    private String configType = "KEY-VALUE";

    @Schema(description = "配置值/配置内容")
    private String configValue;

    @Schema(description = "配置描述")
    private String description;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status = 1;

    @Schema(description = "排序")
    private Integer sort = 0;

    @Schema(description = "是否可导出")
    private Integer exportable = 1;

    @Schema(description = "备注")
    private String remark;
}
