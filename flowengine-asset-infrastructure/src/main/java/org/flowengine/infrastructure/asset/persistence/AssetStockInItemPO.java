package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_stock_in_item")
public class AssetStockInItemPO extends AssetBasePO {

    private Long stockInId;
    private String stockInNo;
    private String partCode;
    private String partName;
    private String spec;
    private String unit;
    private Integer quantity = 1;
    private BigDecimal unitPrice;
    private BigDecimal amount;
    private String batchNo;
    private String location;
}
