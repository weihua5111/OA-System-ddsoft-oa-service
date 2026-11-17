package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.application.attendance.query.HrAttendanceMonthlyQuery;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.common.PageResult;

/**
 * 考勤月报应用服务接口（资源 attendanceMonthly，只读 page/detail）。
 * 20261117-chenweihua：月报是派生投影（P2 薪酬输入），写经 T5 聚合服务；锁定/解锁字段只读
 * （locked/lockedBy/lockedTime 由 T5 锁定服务维护，TC-ATT-09/10），本服务不提供写路径。
 */
public interface HrAttendanceMonthlyApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrAttendanceMonthly> page(int pageNum, int pageSize, HrAttendanceMonthlyQuery query);

    /** 详情，不存在抛「考勤月报不存在或已删除」 */
    HrAttendanceMonthly detail(Long id);
}
