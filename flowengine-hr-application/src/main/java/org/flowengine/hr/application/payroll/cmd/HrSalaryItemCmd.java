package org.flowengine.hr.application.payroll.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 薪资项新增/修改入参（前端 HrSalaryItem，types/api/hr/payroll.ts L6-15）。
 * 20261117-chenweihua：amount 为结构行项目默认金额（元），实际金额以定薪版本 items 为准；
 * kind 白名单 earning/deduction；公式点号变量白名单门照 structure/formula.ts（TC-PAY-01）；
 * structureId 归属创建后不可迁移（照 B0 防护）。revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrSalaryItemCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 所属薪资结构 hr_salary_structure.id（创建必填，不可修改） */
    private Long structureId;

    /** 薪资项名称（创建必填；同结构内不重名） */
    private String name;

    /** 增减项：earning 增项 / deduction 扣项（白名单） */
    private String kind;

    /** 是否计税（缺省 true，DB DEFAULT true） */
    private Boolean taxable;

    /** 是否计入参保基数（缺省 false，DB DEFAULT false） */
    private Boolean socialBase;

    /** 计算公式（空串=固定金额项；点号变量须在白名单） */
    private String formula;

    /** 结构行项目默认金额（元；非负，round2 到分） */
    private BigDecimal amount;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
