package org.flowengine.hr.application.payroll.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 薪资项列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua。
 */
@Data
@Accessors(chain = true)
public class HrSalaryItemQuery {

    /** 所属薪资结构 id（精确） */
    private Long structureId;

    /** 薪资项名称（模糊） */
    private String name;

    /** 增减项 earning/deduction（精确） */
    private String kind;

    /** 是否计税（精确） */
    private Boolean taxable;

    /** 是否计入参保基数（精确） */
    private Boolean socialBase;
}
