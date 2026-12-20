package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_bill")
public class AssetBillPO extends AssetBasePO {

    private String billNo;
    private String billType;
    private String title;
    private Long applicantId;
    private String applicantName;
    private Long deptId;
    private String deptName;
    private String reason;
    private LocalDateTime applyTime;
    private LocalDate expectedDate;
    private String approveStatus = "DRAFT";
    private LocalDateTime approveTime;
    private Long approverId;
    private String effectStatus = "NONE";
    private LocalDateTime effectTime;
    private String flowInstanceId;
    private BigDecimal amount;
    private String remark;
}
