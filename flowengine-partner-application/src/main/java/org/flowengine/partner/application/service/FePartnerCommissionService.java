package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerCommissionCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCommission;
import org.flowengine.partner.domain.query.FePartnerCommissionQuery;

import java.util.List;

/**
 * 佣金快照应用服务（契约 05 卷 §5.1 桥接 commission / 附录 A.45，owner 档）。
 * 20261116-chenweihua：deal 为关联商机名称文本；rate 存 0–1；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerCommissionService {

    PageResult<FePartnerCommission> page(int pageNum, int pageSize, FePartnerCommissionQuery query);

    FePartnerCommission detail(Long id);

    Long create(PartnerCommissionCmd cmd);

    void update(PartnerCommissionCmd cmd);

    void remove(List<Long> ids);
}