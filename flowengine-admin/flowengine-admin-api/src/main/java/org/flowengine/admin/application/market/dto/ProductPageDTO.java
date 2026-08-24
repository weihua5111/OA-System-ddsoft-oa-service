package org.flowengine.admin.application.market.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 商品分页查询DTO
 *
 * @author ChenWeihua
 */
@Data
public class ProductPageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long categoryId;

    private String status;

    private String keyword;

    private Integer pageNum = 1;

    private Integer pageSize = 10;
}