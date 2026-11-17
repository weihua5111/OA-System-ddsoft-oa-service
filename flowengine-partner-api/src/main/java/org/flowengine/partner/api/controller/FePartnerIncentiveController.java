package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.partner.application.cmd.PartnerAccrualSimulateCmd;
import org.flowengine.partner.application.dto.PartnerAccrualPreviewVO;
import org.flowengine.partner.application.dto.PartnerIncentiveCostVO;
import org.flowengine.partner.application.service.FePartnerIncentiveService;
import org.flowengine.partner.domain.common.PartnerIds;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 统一激励专项动作接口（契约 04 卷 §4.2，路径前缀 /partner/incentive）。
 *
 * <p>20261116-chenweihua：试算绝不落库（前端先看结果再决定是否执行）；
 * 成本为单一口径（计提 + 价格保护），partnerId 可空 = 全伙伴聚合。金额单位万元。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerIncentiveController")
@RequestMapping("/partner/incentive")
@RequiredArgsConstructor
public class FePartnerIncentiveController {

    private final FePartnerIncentiveService incentiveService;

    /** 契约 §4.2：计提试算（不落库）{ policyId, partnerIds? } → { lines, total } */
    @SaCheckPermission("partner:incentive:list")
    @PostMapping("/simulate")
    public R<PartnerAccrualPreviewVO> simulate(@RequestBody PartnerAccrualSimulateCmd cmd) {
        return R.ok(incentiveService.simulate(cmd));
    }

    /** 契约 §4.2：伙伴激励总成本（单一口径）{ total, byType } */
    @SaCheckPermission("partner:incentive:list")
    @GetMapping("/cost")
    public R<PartnerIncentiveCostVO> cost(@RequestParam(required = false) String partnerId) {
        Long pid = (partnerId == null || partnerId.isBlank()) ? null : PartnerIds.parse(partnerId);
        return R.ok(incentiveService.cost(pid));
    }
}