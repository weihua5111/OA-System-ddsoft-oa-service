package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerSellOrderCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSellOrder;
import org.flowengine.partner.domain.query.FePartnerSellOrderQuery;

import java.util.List;

/**
 * 销售订单应用服务（契约 03 卷通用资源 sellOrder / 附录 A.39，owner 档）。
 * 20261116-chenweihua：桥接简化形状，通用 CRUD；与专项渠道订单（authorization/order）是两个资源。
 */
public interface FePartnerSellOrderService {

    PageResult<FePartnerSellOrder> page(int pageNum, int pageSize, FePartnerSellOrderQuery query);

    FePartnerSellOrder detail(Long id);

    Long create(PartnerSellOrderCmd cmd);

    void update(PartnerSellOrderCmd cmd);

    void remove(List<Long> ids);
}
