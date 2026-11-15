package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPaymentCmd;
import org.flowengine.partner.application.cmd.PartnerPaymentReviewCmd;
import org.flowengine.partner.application.dto.PartnerPaymentBriefDTO;
import org.flowengine.partner.application.service.FePartnerSettlementService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.query.FePartnerPaymentPlanQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 付款通用桥接接口（契约 02 卷 §2.1 + 附录 A.26：/partner/payment 简化形）。
 *
 * <p>由付款计划视图投影（已挂账/已付款发票）：有付款申请取申请（applied/approved/paid），
 * 无申请为 planned 行（id 取发票 id）。payNo="PAY"+id、terms="月结"+账期天数。
 * POST 映射付款申请、PUT 映射财务复核；付款确认/退票等动作走专项 /partner/settlement/payment/*。
 * 付款记录承载财务审批轨迹，不提供 DELETE（删除语义在 demo 与契约中均不存在）。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerPaymentController")
@RequestMapping("/partner/payment")
@RequiredArgsConstructor
public class FePartnerPaymentController {

    private final FePartnerSettlementService settlementService;

    @SaCheckPermission("partner:payment:list")
    @GetMapping("/list")
    public TableDataInfo<PartnerPaymentBriefDTO> list(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      FePartnerPaymentPlanQuery query) {
        PageResult<PartnerPaymentBriefDTO> result = settlementService.pagePaymentBrief(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:payment:query")
    @GetMapping("/{id}")
    public R<PartnerPaymentBriefDTO> detail(@PathVariable String id) {
        return R.ok(settlementService.detailPaymentBrief(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:payment:add")
    @PostMapping
    public R<String> apply(@RequestBody PartnerPaymentCmd cmd) {
        return R.ok("操作成功", String.valueOf(settlementService.applyPayment(cmd)));
    }

    @SaCheckPermission("partner:payment:edit")
    @PutMapping
    public R<Void> review(@RequestBody PartnerPaymentReviewCmd cmd) {
        return R.okMsg(settlementService.reviewPayment(cmd));
    }
}