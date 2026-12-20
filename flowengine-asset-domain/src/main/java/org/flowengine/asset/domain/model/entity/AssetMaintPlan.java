package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 维保计划；触发类型与基准依据分开存，避免把法规塞进数字字段；显式字段便于领域策略直接校验，不依赖持久化框架。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetMaintPlan extends AssetBaseEntity {

    private String planNo;
    private String name;
    private String triggerType;
    private Integer intervalValue;
    private String intervalUnit;
    private String basis;
    private String scopeText;
    private String assetIds;
    private Integer leadDays = 0;
    private Long assigneeId;
    private String assigneeName;
    private String sopCode;
    private String sopVersion;
    private LocalDate nextDue;
    private LocalDate lastDone;
    private String status = "ACTIVE";
    private String remark;
}
