package org.flowengine.hr.application.payroll.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 个税专项附加扣除列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua。
 */
@Data
@Accessors(chain = true)
public class HrTaxDeductionQuery {

    /** 员工 id（精确） */
    private Long userId;

    /** 扣除类别（7 类中文枚举，精确） */
    private String kind;

    /** 扣除年度（精确） */
    private Integer year;

    /** HR 审核标记（精确） */
    private Boolean reviewed;
}
