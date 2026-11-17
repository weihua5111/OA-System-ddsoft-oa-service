package org.flowengine.hr.application.attendance.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 假期类型列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua。
 */
@Data
@Accessors(chain = true)
public class HrLeaveTypeQuery {

    /** 假期名称（模糊） */
    private String name;

    /** 是否带薪（精确） */
    private Boolean paid;

    /** 最小请假单位：halfDay / hour（精确） */
    private String minUnit;

    /** 是否需证明材料（精确） */
    private Boolean needAttachment;

    /** 是否走年度额度账本（精确） */
    private Boolean annualQuota;
}
