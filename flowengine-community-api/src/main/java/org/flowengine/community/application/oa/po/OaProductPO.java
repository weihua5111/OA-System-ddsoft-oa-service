package org.flowengine.community.application.oa.po;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA产品 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductPO {

    private Long id;
    private String name;
    private String description;
    private Long categoryId;
    private BigDecimal price;
    private String coverUrl;
    private String images;
    private String status;
    private LocalDateTime createTime;
}
