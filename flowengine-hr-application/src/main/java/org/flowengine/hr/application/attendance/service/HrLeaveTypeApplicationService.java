package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.application.attendance.cmd.HrLeaveTypeCmd;
import org.flowengine.hr.application.attendance.query.HrLeaveTypeQuery;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 假期类型应用服务接口（资源 leaveType）。
 * 20261117-chenweihua：minUnit 白名单 halfDay/hour；payRatio 0~1 范围校验。
 */
public interface HrLeaveTypeApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrLeaveType> page(int pageNum, int pageSize, HrLeaveTypeQuery query);

    /** 详情，不存在抛「假期类型不存在或已删除」 */
    HrLeaveType detail(Long id);

    /** 新增，返回主键 */
    Long create(HrLeaveTypeCmd cmd);

    /** 修改（乐观锁：revision 必带） */
    void update(HrLeaveTypeCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
