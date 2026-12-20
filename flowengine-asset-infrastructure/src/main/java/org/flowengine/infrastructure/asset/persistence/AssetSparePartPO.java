package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_spare_part")
public class AssetSparePartPO extends AssetBasePO {

    private String partCode;
    private String partName;
    private String spec;
    private String unit;
    private String category;
    private String abc;
    private String isCritical = "0";
    private BigDecimal price;
    private Integer leadTimeDays;
    private Integer onHand = 0;
    private Integer reserved = 0;
    private Integer safetyStock;
    private Integer reorderPoint;
    private String location;
    private LocalDate lastTxnDate;
}
