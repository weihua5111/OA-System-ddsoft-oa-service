package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.procurement.application.view.DealerWorkspaceView;
import org.flowengine.partner.procurement.application.view.PartnerWorkspaceView;

/**
 * 渠道商/生态伙伴工作台只读服务（契约 06 卷 §6.6，token 身份 = dealer/partner）。
 * 20261117-chenweihua：按 partnerId 聚合伙伴域既有数据投影（摘要 + 入口），明细跳转伙伴域既有页面，
 * 不重做明细接口；用既有伙伴端口内存聚合，不改伙伴端口。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
public interface TenderPortalWorkspaceService {

    DealerWorkspaceView dealerWorkspace(Long partnerId);

    PartnerWorkspaceView partnerWorkspace(Long partnerId);
}