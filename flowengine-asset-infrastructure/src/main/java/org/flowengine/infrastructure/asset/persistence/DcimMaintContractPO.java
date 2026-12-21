package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_maint_contract")
public class DcimMaintContractPO extends AssetBasePO {
    private String contractNo;
    private String supplier;
    private LocalDate startDate;
    private LocalDate endDate;
    private String deviceIds;
    private BigDecimal amount;
    private Integer reminderDays;
    private String status;
}
