package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 采购订单；验收状态独立，重复验收在应用层拒绝；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetPurchaseOrder extends AssetBaseEntity {

    private String orderNo;
    private Long supplierId;
    private String supplierName;
    private String contractNo;
    private BigDecimal totalAmount;
    private LocalDate orderDate;
    private LocalDate expectedDate;
    private String status;
    private String remark;
}