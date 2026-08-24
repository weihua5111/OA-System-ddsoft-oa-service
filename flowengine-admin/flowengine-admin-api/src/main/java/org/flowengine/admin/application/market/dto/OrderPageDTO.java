package org.flowengine.admin.application.market.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 订单分页查询DTO
 *
 * @author ChenWeihua
 */
@Data
public class OrderPageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String orderNo;

    private Long userId;

    private String status;

    private String payMethod;

    private String startDate;

    private String endDate;

    private Integer pageNum = 1;

    private Integer pageSize = 10;
}