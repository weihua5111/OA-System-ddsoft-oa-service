package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.application.attendance.cmd.HrShiftCmd;
import org.flowengine.hr.application.attendance.query.HrShiftQuery;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 班次应用服务接口（资源 shift）。
 * 20261117-chenweihua：上下班时刻 HH:mm 格式校验；先读后改/乐观锁照 B0。
 */
public interface HrShiftApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrShift> page(int pageNum, int pageSize, HrShiftQuery query);

    /** 详情，不存在抛「班次不存在或已删除」 */
    HrShift detail(Long id);

    /** 新增，返回主键 */
    Long create(HrShiftCmd cmd);

    /** 修改（乐观锁：revision 必带） */
    void update(HrShiftCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
