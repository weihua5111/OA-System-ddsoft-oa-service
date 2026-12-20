package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_stock_in")
public class AssetStockInPO extends AssetBasePO {

    private String stockInNo;
    private Long supplierId;
    private String supplierName;
    private String purchaseOrderNo;
    private String warehouse;
    private String location;
    private Integer totalQty;
    private BigDecimal totalAmount;
    private String status = "DRAFT";
    private LocalDateTime postTime;
    private Long operatorId;
    private String operatorName;
    private String remark;
}
