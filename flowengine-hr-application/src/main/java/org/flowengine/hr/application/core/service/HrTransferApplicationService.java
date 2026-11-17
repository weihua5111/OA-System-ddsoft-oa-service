package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrTransferCmd;
import org.flowengine.hr.application.core.query.HrTransferQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTransfer;

import java.util.List;

/**
 * 异动单应用服务接口（资源 transfer）。
 * 20261117-chenweihua：types/before/after JSON 整块透传；生效联动（改部门/岗位/职级/薪资）属 T6。
 */
public interface HrTransferApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrTransfer> page(int pageNum, int pageSize, HrTransferQuery query);

    /** 详情，不存在抛「异动单不存在或已删除」 */
    HrTransfer detail(Long id);

    /** 新增（单据状态置 draft），返回主键 */
    Long create(HrTransferCmd cmd);

    /** 修改（不碰 userId/审批字段；乐观锁：revision 必带） */
    void update(HrTransferCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}