package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 订单查询 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "订单查询条件")
@Data
public class OrderQueryDTO {

    @Schema(description = "页码")
    @Min(value = 1, message = "页码最小为1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    @Min(value = 1, message = "每页数量最小为1")
    @Max(value = 100, message = "每页数量最大为100")
    private Integer pageSize = 10;

    @Schema(description = "订单号")
    private String orderNo;

    @Schema(description = "产品ID")
    private String productId;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "买家ID")
    private String buyerId;

    @Schema(description = "买家名称")
    private String buyerName;

    @Schema(description = "买家手机")
    private String buyerPhone;

    @Schema(description = "订单状态: 0-待支付, 1-已支付, 2-已完成, 3-已取消, 4-已退款")
    private Integer orderStatus;

    @Schema(description = "支付状态: 0-未支付, 1-已支付, 2-已退款, 3-部分退款")
    private Integer payStatus;

    @Schema(description = "支付方式: 1-微信, 2-支付宝, 3-银行卡, 4-余额, 5-线下转账")
    private Integer payMethod;

    @Schema(description = "开始日期")
    private String startDate;

    @Schema(description = "结束日期")
    private String endDate;
}