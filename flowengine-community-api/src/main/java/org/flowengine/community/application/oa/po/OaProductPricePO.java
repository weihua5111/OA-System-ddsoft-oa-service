package org.flowengine.community.application.oa.po;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA产品价格 PO
 *
 */
@Data
public class OaProductPricePO {

    private Long id;
    private Long productId;
    private String specification;
    private BigDecimal price;
    private Integer stock;
    private LocalDateTime updateTime;
}
