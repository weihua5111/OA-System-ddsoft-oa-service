package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** 出参；ID 与数值口径统一转字符串/原值，避免精度丢失。 */
@Data
public class MfgBudgetItemVO {

    private String budgetId;
    private String bizType;
    private String bizId;
    private String bizName;
    private BigDecimal amount;
    private String remark;
    private String id;
    private String delFlag;
    private Integer revision;
}
