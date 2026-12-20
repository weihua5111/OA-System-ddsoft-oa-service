package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 点检计划；版本化 SOP 编码与周期分离，周期值配单位解释；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetInspectionPlan extends AssetBaseEntity {

    private String planNo;
    private String name;
    private String assetIds;
    private Integer cycleValue;
    private String cycleUnit;
    private Long assigneeId;
    private String assigneeName;
    private String sopCode;
    private String sopVersion;
    private LocalDate nextDue;
    private LocalDate lastDone;
    private String status;
    private String remark;
}