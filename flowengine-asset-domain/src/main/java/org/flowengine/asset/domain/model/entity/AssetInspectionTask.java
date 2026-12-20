package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 点检任务；由计划生成，异常状态驱动转工单；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetInspectionTask extends AssetBaseEntity {

    private String taskNo;
    private Long planId;
    private String planName;
    private Long assetId;
    private String assetNo;
    private String assetName;
    private Long assigneeId;
    private String assigneeName;
    private LocalDate dueDate;
    private String status;
    private String location;
    private String workOrderNo;
    private String remark;
}