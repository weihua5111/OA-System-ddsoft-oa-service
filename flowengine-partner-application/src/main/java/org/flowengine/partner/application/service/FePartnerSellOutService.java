package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerSellOutSummaryCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSellOut;
import org.flowengine.partner.domain.query.FePartnerSellOutQuery;

import java.util.List;

/**
 * 动销汇总应用服务（契约 03 卷通用资源 sellOut / 附录 A.46，owner 档）。
 * 20261116-chenweihua：桥接简化形状，通用 CRUD；与专项终端动销订单（channel/sellout）是两个资源。
 * 入参为 PartnerSellOutSummaryCmd（避免与终端报单 PartnerSelloutCmd 在大小写不敏感文件系统同名冲突）。
 */
public interface FePartnerSellOutService {

    PageResult<FePartnerSellOut> page(int pageNum, int pageSize, FePartnerSellOutQuery query);

    FePartnerSellOut detail(Long id);

    Long create(PartnerSellOutSummaryCmd cmd);

    void update(PartnerSellOutSummaryCmd cmd);

    void remove(List<Long> ids);
}
