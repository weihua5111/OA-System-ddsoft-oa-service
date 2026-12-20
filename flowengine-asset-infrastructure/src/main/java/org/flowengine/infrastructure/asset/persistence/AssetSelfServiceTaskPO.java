package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_self_service_task")
public class AssetSelfServiceTaskPO extends AssetBasePO {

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