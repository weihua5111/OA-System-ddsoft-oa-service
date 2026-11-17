package org.flowengine.hr.application.core.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 薪资沿革追加入参（只增不改不删，hr_salary_history，前端 HrSalaryHistory）。
 * 20261117-chenweihua：薪资敏感字段，展示侧掩码由 Controller/权限层负责（B0-T5）；
 * sourceDoc 记录来源单据（入职单/转正单/异动单 id）。
 */
@Data
public class HrSalaryHistoryCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 员工 sys_user.user_id（必填） */
    private Long userId;

    /** 生效日期 yyyy-MM-dd（必填） */
    private String effectDate;

    /** 薪资（元/月，必填，非负） */
    private BigDecimal salary;

    /** 来源单据标识（入职单/转正单/异动单 id） */
    private String sourceDoc;

    /** 备注 */
    private String remark;
}