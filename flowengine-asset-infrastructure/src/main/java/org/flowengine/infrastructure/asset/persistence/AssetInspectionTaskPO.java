package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_inspection_task")
public class AssetInspectionTaskPO extends AssetBasePO {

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