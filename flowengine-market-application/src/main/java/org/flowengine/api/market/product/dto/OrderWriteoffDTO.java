package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 订单核销 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "订单核销")
@Data
public class OrderWriteoffDTO {

    @Schema(description = "订单ID")
    @NotBlank(message = "订单ID不能为空")
    private String orderId;

    @Schema(description = "核销码")
    @NotBlank(message = "核销码不能为空")
    private String verifyCode;

    @Schema(description = "核销人")
    private String writeoffBy;

    @Schema(description = "核销备注")
    private String remark;
}