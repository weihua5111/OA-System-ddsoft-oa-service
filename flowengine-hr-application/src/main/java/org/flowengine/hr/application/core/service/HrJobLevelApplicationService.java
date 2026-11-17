package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrJobLevelCmd;
import org.flowengine.hr.application.core.query.HrJobLevelQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrJobLevel;

import java.util.List;

/**
 * 职级应用服务接口（资源 jobLevel，照 partner 应用服务分层）。
 * 20261117-chenweihua：更新先读后改（仓储整行 SET），乐观锁冲突抛业务异常。
 */
public interface HrJobLevelApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrJobLevel> page(int pageNum, int pageSize, HrJobLevelQuery query);

    /** 详情，不存在抛「职级不存在或已删除」 */
    HrJobLevel detail(Long id);

    /** 新增，返回主键 */
    Long create(HrJobLevelCmd cmd);

    /** 修改（乐观锁：revision 必带） */
    void update(HrJobLevelCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}