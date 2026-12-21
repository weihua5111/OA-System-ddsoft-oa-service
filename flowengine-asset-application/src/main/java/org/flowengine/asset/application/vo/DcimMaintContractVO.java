package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** DCIM 维保合同 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimMaintContractVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String contractNo;
    private String supplier;
    private String startDate;
    private String endDate;
    private String deviceIds;
    private BigDecimal amount;
    private Integer reminderDays;
    private String status;
}
