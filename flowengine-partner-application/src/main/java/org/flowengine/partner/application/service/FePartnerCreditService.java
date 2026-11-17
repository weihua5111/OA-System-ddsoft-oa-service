package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerCreditCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCredit;
import org.flowengine.partner.domain.query.FePartnerCreditQuery;

import java.math.BigDecimal;
import java.util.List;

/**
 * 授信台账应用服务（契约 03 卷通用资源 credit / 附录 A.35 + §3.5 occupied，owner 档）。
 * 20261116-chenweihua：occupied 03 卷口径＝该伙伴未结清渠道订单合计；
 * 04 卷配额落地后补「配额已占用」部分（契约 §3.5 合计口径）。
 */
public interface FePartnerCreditService {

    PageResult<FePartnerCredit> page(int pageNum, int pageSize, FePartnerCreditQuery query);

    FePartnerCredit detail(Long id);

    Long create(PartnerCreditCmd cmd);

    void update(PartnerCreditCmd cmd);

    void remove(List<Long> ids);

    /** 已占用额度（万元）：该伙伴 open 渠道订单合计（04 卷补配额占用） */
    BigDecimal occupied(Long partnerId);
}
