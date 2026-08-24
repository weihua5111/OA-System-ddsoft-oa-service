package org.flowengine.community.application.oa.po;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA产品订单 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductOrderPO {

    private Long id;
    private String orderNo;
    private Long productId;
    private String buyerId;
    private BigDecimal amount;
    private Integer quantity;
    private String status;
    private LocalDateTime createTime;
}
