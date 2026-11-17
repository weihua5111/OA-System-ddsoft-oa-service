package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerTicketCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTicket;
import org.flowengine.partner.domain.query.FePartnerTicketQuery;

import java.util.List;

/**
 * 工单快照应用服务（契约 05 卷 §5.1 桥接 ticket / 附录 A.29，owner 档）。
 * 20261116-chenweihua：partner 为伙伴名称文本；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerTicketService {

    PageResult<FePartnerTicket> page(int pageNum, int pageSize, FePartnerTicketQuery query);

    FePartnerTicket detail(Long id);

    Long create(PartnerTicketCmd cmd);

    void update(PartnerTicketCmd cmd);

    void remove(List<Long> ids);
}