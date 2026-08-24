package org.flowengine.admin.application.market.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 产品详情VO
 *
 * @author ChenWeihua
 */
@Data
public class ProductDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String productCode;

    private String productName;

    private Long categoryId;

    private String categoryName;

    private String subtitle;

    private String description;

    private String coverImage;

    private List<String> imageList;

    private String unit;

    private BigDecimal originalPrice;

    private BigDecimal price;

    private BigDecimal costPrice;

    private Integer stock;

    private Integer sales;

    private String status;

    private LocalDateTime onlineTime;

    private LocalDateTime offlineTime;

    private Integer sort;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}