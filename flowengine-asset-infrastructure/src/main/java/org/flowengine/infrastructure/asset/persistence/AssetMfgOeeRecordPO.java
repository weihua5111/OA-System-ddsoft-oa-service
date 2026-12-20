package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_oee_record")
public class AssetMfgOeeRecordPO extends AssetBasePO {

    private Long assetId;
    private LocalDate statDate;
    private Integer planMinutes;
    private Integer runMinutes;
    private BigDecimal idealCycleSec;
    private Integer outputQty;
    private Integer defectQty;
    private BigDecimal availability;
    private BigDecimal performance;
    private BigDecimal quality;
    private BigDecimal oee;
}
