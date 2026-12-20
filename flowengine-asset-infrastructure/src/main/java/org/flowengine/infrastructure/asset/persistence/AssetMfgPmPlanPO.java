package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_pm_plan")
public class AssetMfgPmPlanPO extends AssetBasePO {

    private String planNo;
    private Long assetId;
    private String planName;
    private Integer cycleDays;
    private LocalDate nextDueDate;
    private String inspectItemIds;
    private String status;
}
