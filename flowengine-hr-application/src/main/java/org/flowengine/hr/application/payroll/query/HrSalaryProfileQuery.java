package org.flowengine.hr.application.payroll.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 定薪档案列表查询条件（对齐仓储 selectPage 过滤能力，均精确匹配）。
 * 20261117-chenweihua。
 */
@Data
@Accessors(chain = true)
public class HrSalaryProfileQuery {

    /** 员工 id（精确） */
    private Long userId;

    /** 薪资结构 id（精确） */
    private Long structureId;

    /** 当前生效版本 id（精确） */
    private Long currentVersionId;
}
