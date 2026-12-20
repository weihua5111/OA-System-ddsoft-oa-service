package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 盘点子任务；一计划拆多任务，独立负责人与范围；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetInventoryTask extends AssetBaseEntity {

    private String taskNo;
    private String planNo;
    private String planName;
    private Long ownerId;
    private String ownerName;
    private String scopeText;
    private String assetIds;
    private String method;
    private String status;
    private LocalDate dueDate;
    private Integer checkCount;
    private Integer diffCount;
    private Integer locationAbnormalCount;
    private String remark;
    private String diffDetail;
}