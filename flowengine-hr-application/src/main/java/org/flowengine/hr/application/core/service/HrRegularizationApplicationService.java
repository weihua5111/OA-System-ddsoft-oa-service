package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrRegularizationCmd;
import org.flowengine.hr.application.core.query.HrRegularizationQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRegularization;

import java.util.List;

/**
 * 转正单应用服务接口（资源 regularization）。
 * 20261117-chenweihua：单据审批字段服务端维护；生效联动（改职级/薪资）属 T6，不在本服务。
 */
public interface HrRegularizationApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrRegularization> page(int pageNum, int pageSize, HrRegularizationQuery query);

    /** 详情，不存在抛「转正单不存在或已删除」 */
    HrRegularization detail(Long id);

    /** 新增（单据状态置 draft），返回主键 */
    Long create(HrRegularizationCmd cmd);

    /** 修改（不碰 userId/审批字段；乐观锁：revision 必带） */
    void update(HrRegularizationCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}