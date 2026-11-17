package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.application.attendance.cmd.HrAttendanceGroupCmd;
import org.flowengine.hr.application.attendance.query.HrAttendanceGroupQuery;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceGroup;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 考勤组应用服务接口（资源 attendanceGroup）。
 * 20261117-chenweihua：kind 白名单 fixed/scheduled/free；memberIds/deptIds JSON 整块透传。
 */
public interface HrAttendanceGroupApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrAttendanceGroup> page(int pageNum, int pageSize, HrAttendanceGroupQuery query);

    /** 详情，不存在抛「考勤组不存在或已删除」 */
    HrAttendanceGroup detail(Long id);

    /** 新增，返回主键 */
    Long create(HrAttendanceGroupCmd cmd);

    /** 修改（乐观锁：revision 必带） */
    void update(HrAttendanceGroupCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
