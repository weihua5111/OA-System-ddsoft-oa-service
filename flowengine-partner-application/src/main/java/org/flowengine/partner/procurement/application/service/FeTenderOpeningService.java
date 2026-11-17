package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.query.FeTenderOpeningQuery;

/**
 * 开标记录应用服务（契约 06 卷 §6.5.1 只读；开标动作在标段服务）。20261117-chenweihua。
 */
public interface FeTenderOpeningService {

    PageResult<FeTenderOpening> pageOpening(int pageNum, int pageSize, FeTenderOpeningQuery query);
}