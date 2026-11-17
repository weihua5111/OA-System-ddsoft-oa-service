package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.application.attendance.cmd.HrScheduleCmd;
import org.flowengine.hr.application.attendance.query.HrScheduleQuery;
import org.flowengine.hr.domain.attendance.entity.HrSchedule;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 排班应用服务接口（资源 schedule）。
 * 20261117-chenweihua：同 (userId,workDate) 唯一性服务层收敛（审查 Issue5，DB 无唯一约束）；
 * userId 归属不可迁移；契约 date 映射 workDate 列。
 */
public interface HrScheduleApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrSchedule> page(int pageNum, int pageSize, HrScheduleQuery query);

    /** 详情，不存在抛「排班不存在或已删除」 */
    HrSchedule detail(Long id);

    /** 新增（同人同日已存在则拒绝），返回主键 */
    Long create(HrScheduleCmd cmd);

    /** 修改（乐观锁：revision 必带；改期重校唯一性排除自身） */
    void update(HrScheduleCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
