package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 点检定修计划；关联 F0-4 点检项 ID 集合，执行生成定修工单；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetMfgPmPlan extends AssetBaseEntity {

    private String planNo;
    private Long assetId;
    private String planName;
    private Integer cycleDays;
    private LocalDate nextDueDate;
    private String inspectItemIds;
    private String status;
}
