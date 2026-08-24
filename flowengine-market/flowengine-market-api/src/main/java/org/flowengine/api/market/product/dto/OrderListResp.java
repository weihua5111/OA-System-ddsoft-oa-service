package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 订单列表响应 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "订单列表响应")
@Data
public class OrderListResp {

    @Schema(description = "当前页码")
    private Integer pageNum;

    @Schema(description = "每页数量")
    private Integer pageSize;

    @Schema(description = "总记录数")
    private Long total;

    @Schema(description = "订单列表")
    private List<OrderDTO> list;
}