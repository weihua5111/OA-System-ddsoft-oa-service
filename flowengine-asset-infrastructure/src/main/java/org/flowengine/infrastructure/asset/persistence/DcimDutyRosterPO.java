package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_duty_roster")
public class DcimDutyRosterPO extends AssetBasePO {
    private LocalDate dutyDate;
    private String shift;
    private String operator;
    private String backupOperator;
}
