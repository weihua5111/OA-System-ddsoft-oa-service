package org.flowengine.hr.application.attendance.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 考勤组列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua。
 */
@Data
@Accessors(chain = true)
public class HrAttendanceGroupQuery {

    /** 考勤组名称（模糊） */
    private String name;

    /** 考勤制度：fixed / scheduled / free（精确） */
    private String kind;

    /** 默认班次 id（精确） */
    private Long shiftId;

    /** 是否允许加班（精确） */
    private Boolean overtimeEnabled;
}
