package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_inspection_plan")
public class AssetInspectionPlanPO extends AssetBasePO {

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