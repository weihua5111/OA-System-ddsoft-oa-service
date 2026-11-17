package org.flowengine.hr.application.attendance.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 考勤月报列表查询条件（只读，对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：month 非保留字保留原名（varchar(7) 'yyyy-MM'）；锁定字段只读（写经 T5 聚合/锁定服务）。
 */
@Data
@Accessors(chain = true)
public class HrAttendanceMonthlyQuery {

    /** 员工 id（精确） */
    private Long userId;

    /** 月份 yyyy-MM（精确） */
    private String month;

    /** 是否锁定（精确） */
    private Boolean locked;
}
