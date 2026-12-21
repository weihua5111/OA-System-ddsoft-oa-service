package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** DCIM 值班排班；班次与备份人独立成表，供日历视图与告警派单引用；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimDutyRoster extends AssetBaseEntity {
    private LocalDate dutyDate;
    private String shift;
    private String operator;
    private String backupOperator;
}
