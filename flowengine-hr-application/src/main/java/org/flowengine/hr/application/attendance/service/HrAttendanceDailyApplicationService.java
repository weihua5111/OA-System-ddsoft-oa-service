package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.application.attendance.query.HrAttendanceDailyQuery;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.common.PageResult;

/**
 * 考勤日汇总应用服务接口（资源 attendanceDaily，只读 page/detail）。
 * 20261117-chenweihua：日汇总是派生投影，写经 T5 聚合服务（recalcDaily 后端等价），
 * 本服务不提供 create/update/remove，杜绝与聚合双写冲突（前端 recalcDaily 后台态 no-op 同口径）。
 */
public interface HrAttendanceDailyApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrAttendanceDaily> page(int pageNum, int pageSize, HrAttendanceDailyQuery query);

    /** 详情，不存在抛「考勤日汇总不存在或已删除」 */
    HrAttendanceDaily detail(Long id);
}
