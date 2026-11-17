package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerAccrualRunCmd;
import org.flowengine.partner.application.cmd.PartnerAccrualSettleCmd;
import org.flowengine.partner.application.cmd.PartnerAccrualSimulateCmd;
import org.flowengine.partner.application.dto.PartnerAccrualPreviewVO;
import org.flowengine.partner.application.dto.PartnerIncentiveCostVO;

/**
 * 统一激励专项动作服务（契约 04 卷 §4.2，路径前缀 /partner/incentive）。
 * 20261116-chenweihua：试算绝不落库；执行计提覆盖同政策旧记录；
 * 确认无前置守卫（demo 同源）；兑现须已确认且幂等；成本单一口径（计提 + 价格保护）。
 */
public interface FePartnerIncentiveService {

    /** 计提试算（不落库）：{ policyId, partnerIds? } → { lines, total } */
    PartnerAccrualPreviewVO simulate(PartnerAccrualSimulateCmd cmd);

    /** 执行计提（落库覆盖）：政策必须 active；返回完整成功文案（含覆盖警告子句） */
    String run(PartnerAccrualRunCmd cmd);

    /** 伙伴确认：payoutStatus → confirmed，成功文案「已确认，伙伴门户可见」 */
    void confirm(Long id);

    /** 兑现：须 confirmed；deduct → deducted / cash → paid；已兑现幂等拦截 */
    void settle(Long id, PartnerAccrualSettleCmd cmd);

    /** 伙伴激励总成本（partnerId 可空 = 全伙伴聚合）：{ total, byType } */
    PartnerIncentiveCostVO cost(Long partnerId);
}