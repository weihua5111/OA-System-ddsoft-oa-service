package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderRegistrationApplyCmd;
import org.flowengine.partner.procurement.application.cmd.TenderRegistrationQualifyCmd;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.query.FeTenderRegistrationQuery;

/**
 * 投标报名应用服务（契约 06 卷 §6.5.1 读 + §6.5.2 报名/资格审查）。
 * 20261117-chenweihua：报名生成保证金待缴记录；资格通过补建投标草稿（version 0）。
 */
public interface FeTenderRegistrationService {

    PageResult<FeTenderRegistration> pageRegistration(int pageNum, int pageSize, FeTenderRegistrationQuery query);

    FeTenderRegistration apply(TenderRegistrationApplyCmd cmd);

    FeTenderRegistration qualify(TenderRegistrationQualifyCmd cmd);
}