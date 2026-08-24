package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 产品列表响应 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "产品列表响应")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductListResp {

    @Schema(description = "当前页码")
    private Integer pageNum;

    @Schema(description = "每页数量")
    private Integer pageSize;

    @Schema(description = "总记录数")
    private Long total;

    @Schema(description = "产品列表")
    private List<ProductDTO> list;
}