package org.flowengine.hr.application.talent.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 培训计划列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：courseIds/scopeDeptIds JSON 整块列与预算列不作过滤。
 */
@Data
@Accessors(chain = true)
public class HrTrainingPlanQuery {

    /** 计划年度（精确） */
    private Integer year;

    /** 计划名称（精确） */
    private String name;

    /** 状态：draft / active / closed（精确） */
    private String status;
}
