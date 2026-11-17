package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 绩效方案列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：scopeDeptIds/items/gradeRatios JSON 整块列不作过滤。
 */
@Data
@Accessors(chain = true)
public class HrPerfPlanQuery {

    /** 方案名称（精确） */
    private String name;

    /** 考核周期：month / quarter / halfYear / year（精确） */
    private String cycle;

    /** 状态：draft / active / closed（精确） */
    private String status;
}
