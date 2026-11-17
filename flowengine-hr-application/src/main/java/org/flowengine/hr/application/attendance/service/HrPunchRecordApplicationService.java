package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.application.attendance.cmd.HrPunchRecordCmd;
import org.flowengine.hr.application.attendance.query.HrPunchRecordQuery;
import org.flowengine.hr.domain.attendance.entity.HrPunchRecord;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 打卡记录应用服务接口（资源 punchRecord）。
 * 20261117-chenweihua：契约 time 映射 punchTime 列；时刻经 normalizeDatetime 归一（秒补 :00）；
 * source 白名单 manual/import/device；userId 归属不可迁移。
 */
public interface HrPunchRecordApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrPunchRecord> page(int pageNum, int pageSize, HrPunchRecordQuery query);

    /** 详情，不存在抛「打卡记录不存在或已删除」 */
    HrPunchRecord detail(Long id);

    /** 新增，返回主键 */
    Long create(HrPunchRecordCmd cmd);

    /** 修改（乐观锁：revision 必带） */
    void update(HrPunchRecordCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
