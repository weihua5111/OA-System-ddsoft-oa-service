package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_maint_plan")
public class AssetMaintPlanPO extends AssetBasePO {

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
