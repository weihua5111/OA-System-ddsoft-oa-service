package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 价格查询 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "价格查询条件")
@Data
public class PriceQueryDTO {

    @Schema(description = "页码")
    @Min(value = 1, message = "页码最小为1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    @Min(value = 1, message = "每页数量最小为1")
    @Max(value = 100, message = "每页数量最大为100")
    private Integer pageSize = 10;

    @Schema(description = "产品ID")
    private String productId;

    @Schema(description = "规格名称")
    private String priceName;

    @Schema(description = "状态: 0-禁用, 1-启用")
    private Integer status;
}