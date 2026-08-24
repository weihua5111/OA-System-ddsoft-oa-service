package org.flowengine.admin.application.market.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 订单发货DTO
 *
 * @author ChenWeihua
 */
@Data
public class OrderShipDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String logisticsCompany;

    private String trackingNo;

    private String remark;
}