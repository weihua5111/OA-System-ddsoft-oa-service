package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

/** DCIM 维保合同；维保合同复用供应商信息，设备清单以 JSON 存 ID 集合，删除设备不级联；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimMaintContract extends AssetBaseEntity {
    private String contractNo;
    private String supplier;
    private LocalDate startDate;
    private LocalDate endDate;
    private String deviceIds;
    private BigDecimal amount;
    private Integer reminderDays;
    private String status;
}
