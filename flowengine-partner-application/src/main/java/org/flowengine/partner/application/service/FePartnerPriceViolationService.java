package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPriceViolationCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceViolation;
import org.flowengine.partner.domain.query.FePartnerPriceViolationQuery;

import java.util.List;

/**
 * 价格稽查违规应用服务（契约 03 卷通用资源 violation / 附录 A.41，owner 档）。
 * 20261116-chenweihua：桥接简化形状，通用 CRUD。
 */
public interface FePartnerPriceViolationService {

    PageResult<FePartnerPriceViolation> page(int pageNum, int pageSize, FePartnerPriceViolationQuery query);

    FePartnerPriceViolation detail(Long id);

    Long create(PartnerPriceViolationCmd cmd);

    void update(PartnerPriceViolationCmd cmd);

    void remove(List<Long> ids);
}
