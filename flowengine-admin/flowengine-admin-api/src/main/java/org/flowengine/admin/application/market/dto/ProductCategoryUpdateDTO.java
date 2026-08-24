package org.flowengine.admin.application.market.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 商品分类更新DTO
 *
 * @author ChenWeihua
 */
@Data
public class ProductCategoryUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long parentId;

    @Size(max = 50, message = "分类编码长度不能超过50")
    private String categoryCode;

    @Size(max = 100, message = "分类名称长度不能超过100")
    private String categoryName;

    private String icon;

    private String description;

    private Integer sort;

    private String remark;
}
