package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 业务配置更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务配置更新DTO")
public class BusinessConfigUpdateDTO {

    @Schema(description = "配置ID")
    @NotNull(message = "配置ID不能为空")
    private Long id;

    @Schema(description = "配置编码")
    private String configCode;

    @Schema(description = "配置名称")
    private String configName;

    @Schema(description = "配置分类ID")
    private Long categoryId;

    @Schema(description = "业务组合ID")
    private Long portfolioId;

    @Schema(description = "配置类型(JSON/KEY-VALUE/XML)")
    private String configType;

    @Schema(description = "配置值/配置内容")
    private String configValue;

    @Schema(description = "配置描述")
    private String description;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "是否可导出")
    private Integer exportable;

    @Schema(description = "备注")
    private String remark;
}
