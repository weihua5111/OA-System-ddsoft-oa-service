package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_energy_metric")
public class DcimEnergyMetricPO extends AssetBasePO {
    private LocalDate statDate;
    private Long rackId;
    private BigDecimal loadRate;
    private BigDecimal pue;
    private BigDecimal carbon;
}
