package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerDealRegistrationCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerDealRegistration;
import org.flowengine.partner.domain.query.FePartnerDealRegistrationQuery;

import java.util.List;

/**
 * 商机报备快照应用服务（契约 05 卷 §5.1 桥接 dealReg / 附录 A.44，owner 档）。
 * 20261116-chenweihua：partner/customer/project 为名称文本；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerDealRegistrationService {

    PageResult<FePartnerDealRegistration> page(int pageNum, int pageSize, FePartnerDealRegistrationQuery query);

    FePartnerDealRegistration detail(Long id);

    Long create(PartnerDealRegistrationCmd cmd);

    void update(PartnerDealRegistrationCmd cmd);

    void remove(List<Long> ids);
}