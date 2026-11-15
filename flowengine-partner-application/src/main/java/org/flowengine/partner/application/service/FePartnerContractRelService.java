package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerContractRelCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerContractRel;
import org.flowengine.partner.domain.query.FePartnerContractRelQuery;

import java.util.List;

/**
 * 伙伴合同/客户关联应用服务接口（契约 00 卷命名）。
 * 20261115-chenweihua：owner 档子资源，归属借父伙伴推导；合同/客户关联共用一资源。
 */
public interface FePartnerContractRelService {

    /** 分页列表（按父伙伴归属收敛，pageSize 上限 500） */
    PageResult<FePartnerContractRel> page(int pageNum, int pageSize, FePartnerContractRelQuery query);

    /** 详情，不存在抛「合同关联不存在或已删除」，父伙伴越权抛 403 */
    FePartnerContractRel detail(Long id);

    /** 新增，返回主键；父伙伴须存在且有权操作 */
    Long create(PartnerContractRelCmd cmd);

    /** 修改（乐观锁：version 必带；partnerId 不可变更） */
    void update(PartnerContractRelCmd cmd);

    /** 批量逻辑删除（逐条校验父伙伴范围） */
    void remove(List<Long> ids);
}
