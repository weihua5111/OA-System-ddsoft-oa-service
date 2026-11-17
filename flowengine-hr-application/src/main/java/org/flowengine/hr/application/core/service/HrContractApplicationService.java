package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrContractCmd;
import org.flowengine.hr.application.core.query.HrContractQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrContract;

import java.util.List;

/**
 * 合同应用服务接口（资源 contract）。
 * 20261117-chenweihua：日期先后校验；单据审批字段服务端维护，通用 update 不覆盖。
 */
public interface HrContractApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrContract> page(int pageNum, int pageSize, HrContractQuery query);

    /** 详情，不存在抛「合同不存在或已删除」 */
    HrContract detail(Long id);

    /** 新增（单据状态置 draft），返回主键 */
    Long create(HrContractCmd cmd);

    /** 修改（不碰 userId/审批字段；乐观锁：revision 必带） */
    void update(HrContractCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}