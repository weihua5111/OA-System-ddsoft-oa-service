package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerJointOpportunityCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerJointOpportunity;
import org.flowengine.partner.domain.query.FePartnerJointOpportunityQuery;

import java.util.List;

/**
 * 联合商机快照应用服务（契约 05 卷 §5.1 桥接 jointOpp / 附录 A.48，owner 档）。
 * 20261116-chenweihua：owner 为业务负责人文本（与归属 ownerId 并存）；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerJointOpportunityService {

    PageResult<FePartnerJointOpportunity> page(int pageNum, int pageSize, FePartnerJointOpportunityQuery query);

    FePartnerJointOpportunity detail(Long id);

    Long create(PartnerJointOpportunityCmd cmd);

    void update(PartnerJointOpportunityCmd cmd);

    void remove(List<Long> ids);
}