package org.flowengine.admin.application.market.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 产品分类树VO
 *
 * @author ChenWeihua
 */
@Data
public class ProductCategoryTreeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long parentId;

    private String categoryCode;

    private String categoryName;

    private String icon;

    private String description;

    private Integer sort;

    private String enabled;

    private List<ProductCategoryTreeVO> children;
}