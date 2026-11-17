package org.flowengine.hr.application.payroll.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 薪酬核算明细列表查询条件（对齐仓储 selectPage 过滤能力，均精确匹配）。
 * 20261117-chenweihua：只读资源（写经 T5 核算服务）；taxProcess/items JSON 整块列不作分页过滤；
 * 工资条本人查询经服务 listByUserMonth（selectByUserMonth 仓储两步查询承接）。
 */
@Data
@Accessors(chain = true)
public class HrPayrollDetailQuery {

    /** 所属核算单 id（精确） */
    private Long runId;

    /** 员工 id（精确） */
    private Long userId;

    /** 工资条是否签收（精确） */
    private Boolean receipt;
}
