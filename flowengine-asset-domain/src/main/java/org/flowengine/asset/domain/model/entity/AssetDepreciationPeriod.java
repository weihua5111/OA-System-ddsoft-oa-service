package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 折旧会计期间；状态独立记录，结账后禁止再计提；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetDepreciationPeriod extends AssetBaseEntity {

    private String period;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private String status;
    private Integer assetCount;
    private BigDecimal totalAmount;
    private String voucherNo;
    private LocalDateTime closeTime;
    private String remark;
}