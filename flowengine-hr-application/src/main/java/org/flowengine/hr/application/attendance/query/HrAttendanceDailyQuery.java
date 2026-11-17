package org.flowengine.hr.application.attendance.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 考勤日汇总列表查询条件（只读，对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：契约 date 映射实体 workDate 列，服务层解析 yyyy-MM-dd；
 * status 是日状态（非单据审批态）。
 */
@Data
@Accessors(chain = true)
public class HrAttendanceDailyQuery {

    /** 员工 id（精确） */
    private Long userId;

    /** 考勤日期 yyyy-MM-dd（契约 date，精确） */
    private String date;

    /** 班次 id（精确） */
    private Long shiftId;

    /** 日状态：normal / late / early / absent / missing / leave / rest（精确） */
    private String status;
}
