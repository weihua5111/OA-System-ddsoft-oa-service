package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 员工自助盘点任务分发；一人一任务，确认后回写任务状态；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetSelfServiceTask extends AssetBaseEntity {

    private String taskNo;
    private String taskType;
    private String title;
    private String assetIds;
    private Long assigneeId;
    private String assigneeName;
    private String status;
    private LocalDate dueDate;
    private LocalDateTime confirmTime;
    private String sourceBillNo;
    private String remark;
}