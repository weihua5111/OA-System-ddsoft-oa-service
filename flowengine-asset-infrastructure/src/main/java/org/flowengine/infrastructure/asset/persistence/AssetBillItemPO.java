package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_bill_item")
public class AssetBillItemPO extends AssetBasePO {

    private Long billId;
    private String billNo;
    private Long assetId;
    private String assetNo;
    private String assetName;
    private Integer quantity = 1;
    private String unit;
    private BigDecimal unitPrice;
    private String beforeValue;
    private String afterValue;
    private String itemStatus = "PENDING";
    private String failReason;
    private Integer sortOrder = 0;
}
