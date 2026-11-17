package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.partner.procurement.application.service.TenderPortalWorkspaceService;
import org.flowengine.partner.procurement.application.view.DealerWorkspaceView;
import org.flowengine.partner.procurement.application.view.PartnerWorkspaceView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 渠道商/生态伙伴工作台接口（契约 06 卷 §6.6，token 身份 = dealer/partner）。
 * 20261117-chenweihua：partnerId 由认证门户会话传入，按 partnerId 聚合伙伴域投影（摘要 + 入口）；
 * 明细跳转伙伴域既有页面（/partner/partner-portal），不重做明细接口。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Slf4j
@RestController("tenderPortalWorkspaceController")
@RequestMapping("/partner/procurement")
@RequiredArgsConstructor
@SaCheckLogin
public class TenderPortalWorkspaceController {

    private final TenderPortalWorkspaceService portalWorkspaceService;

    @GetMapping("/dealer/workspace")
    public R<DealerWorkspaceView> dealerWorkspace(@RequestParam Long partnerId) {
        return R.ok(portalWorkspaceService.dealerWorkspace(partnerId));
    }

    @GetMapping("/partner/workspace")
    public R<PartnerWorkspaceView> partnerWorkspace(@RequestParam Long partnerId) {
        return R.ok(portalWorkspaceService.partnerWorkspace(partnerId));
    }
}