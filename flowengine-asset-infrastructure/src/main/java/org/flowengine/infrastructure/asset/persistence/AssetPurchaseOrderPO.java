package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_purchase_order")
public class AssetPurchaseOrderPO extends AssetBasePO {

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