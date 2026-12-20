package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

/** OEE 记录；四项效率值由引擎计算落库，保留 4 位；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetMfgOeeRecord extends AssetBaseEntity {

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
