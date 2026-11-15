package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerDeductionCmd;
import org.flowengine.partner.application.cmd.PartnerInvoiceCmd;
import org.flowengine.partner.application.cmd.PartnerInvoiceDiffCmd;
import org.flowengine.partner.application.cmd.PartnerInvoiceMatchCmd;
import org.flowengine.partner.application.cmd.PartnerPaymentCmd;
import org.flowengine.partner.application.cmd.PartnerPaymentPayCmd;
import org.flowengine.partner.application.cmd.PartnerPaymentReviewCmd;
import org.flowengine.partner.application.cmd.PartnerSettlementPoCmd;
import org.flowengine.partner.application.cmd.PartnerSettlementReceiptCmd;
import org.flowengine.partner.application.dto.PartnerMatchResultDTO;
import org.flowengine.partner.application.dto.PartnerPaymentPlanViewDTO;
import org.flowengine.partner.application.dto.PartnerSettlementMetricsDTO;
import org.flowengine.partner.application.service.FePartnerSettlementService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;
import org.flowengine.partner.domain.entity.FePartnerSettlementPo;
import org.flowengine.partner.domain.entity.FePartnerSettlementReceipt;
import org.flowengine.partner.domain.query.FePartnerInvoiceQuery;
import org.flowengine.partner.domain.query.FePartnerPaymentPlanQuery;
import org.flowengine.partner.domain.query.FePartnerSettlementPoQuery;
import org.flowengine.partner.domain.query.FePartnerSettlementReceiptQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 结算域专项接口（契约 02 卷 §2.4：/partner/settlement）。
 *
 * <p>Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 三单匹配参考档（po/receipt）CRUD，发票登记/修改/删除/三单匹配/差异处理/抵扣维护，
 * 付款申请/复核/确认，付款计划视图与对账指标。
 * 三单匹配返回 R&lt;MatchResult&gt;（前端只展示结论不自己算）；
 * 差异处理/复核/付款确认/抵扣的成功文案由服务给出，用 R.okMsg 原样回前端。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerSettlementController")
@RequestMapping("/partner/settlement")
@RequiredArgsConstructor
public class FePartnerSettlementController {

    private final FePartnerSettlementService settlementService;

    // ==================== 三单匹配参考 PO ====================

    @SaCheckPermission("partner:settlement:list")
    @GetMapping("/po/list")
    public TableDataInfo<FePartnerSettlementPo> poList(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       FePartnerSettlementPoQuery query) {
        PageResult<FePartnerSettlementPo> result = settlementService.pagePo(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:settlement:query")
    @GetMapping("/po/{id}")
    public R<FePartnerSettlementPo> poDetail(@PathVariable String id) {
        return R.ok(settlementService.detailPo(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:settlement:add")
    @PostMapping("/po")
    public R<String> createPo(@RequestBody PartnerSettlementPoCmd cmd) {
        return R.ok("操作成功", String.valueOf(settlementService.createPo(cmd)));
    }

    @SaCheckPermission("partner:settlement:edit")
    @PutMapping("/po")
    public R<Void> updatePo(@RequestBody PartnerSettlementPoCmd cmd) {
        settlementService.updatePo(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:settlement:remove")
    @DeleteMapping("/po/{ids}")
    public R<Void> removePo(@PathVariable String ids) {
        settlementService.removePo(PartnerIds.parseList(ids));
        return R.ok();
    }

    // ==================== 三单匹配参考收货单 ====================

    @SaCheckPermission("partner:settlement:list")
    @GetMapping("/receipt/list")
    public TableDataInfo<FePartnerSettlementReceipt> receiptList(@RequestParam(defaultValue = "1") int pageNum,
                                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                                 FePartnerSettlementReceiptQuery query) {
        PageResult<FePartnerSettlementReceipt> result = settlementService.pageReceipt(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:settlement:query")
    @GetMapping("/receipt/{id}")
    public R<FePartnerSettlementReceipt> receiptDetail(@PathVariable String id) {
        return R.ok(settlementService.detailReceipt(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:settlement:add")
    @PostMapping("/receipt")
    public R<String> createReceipt(@RequestBody PartnerSettlementReceiptCmd cmd) {
        return R.ok("操作成功", String.valueOf(settlementService.createReceipt(cmd)));
    }

    @SaCheckPermission("partner:settlement:edit")
    @PutMapping("/receipt")
    public R<Void> updateReceipt(@RequestBody PartnerSettlementReceiptCmd cmd) {
        settlementService.updateReceipt(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:settlement:remove")
    @DeleteMapping("/receipt/{ids}")
    public R<Void> removeReceipt(@PathVariable String ids) {
        settlementService.removeReceipt(PartnerIds.parseList(ids));
        return R.ok();
    }

    // ==================== 发票 ====================

    @SaCheckPermission("partner:settlement:list")
    @GetMapping("/invoice/list")
    public TableDataInfo<FePartnerInvoice> invoiceList(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       FePartnerInvoiceQuery query) {
        PageResult<FePartnerInvoice> result = settlementService.pageInvoice(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:settlement:query")
    @GetMapping("/invoice/{id}")
    public R<FePartnerInvoice> invoiceDetail(@PathVariable String id) {
        return R.ok(settlementService.detailInvoice(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:settlement:add")
    @PostMapping("/invoice")
    public R<String> createInvoice(@RequestBody PartnerInvoiceCmd cmd) {
        return R.ok("操作成功", String.valueOf(settlementService.createInvoice(cmd)));
    }

    @SaCheckPermission("partner:settlement:edit")
    @PutMapping("/invoice")
    public R<Void> updateInvoice(@RequestBody PartnerInvoiceCmd cmd) {
        settlementService.updateInvoice(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:settlement:remove")
    @DeleteMapping("/invoice/{ids}")
    public R<Void> removeInvoice(@PathVariable String ids) {
        settlementService.removeInvoice(PartnerIds.parseList(ids));
        return R.ok();
    }

    @SaCheckPermission("partner:settlement:edit")
    @PostMapping("/invoice/match")
    public R<PartnerMatchResultDTO> matchInvoice(@RequestBody PartnerInvoiceMatchCmd cmd) {
        return R.ok(settlementService.matchInvoice(cmd));
    }

    @SaCheckPermission("partner:settlement:edit")
    @PostMapping("/invoice/diff")
    public R<Void> resolveInvoiceDiff(@RequestBody PartnerInvoiceDiffCmd cmd) {
        return R.okMsg(settlementService.resolveInvoiceDiff(cmd));
    }

    @SaCheckPermission("partner:settlement:edit")
    @PostMapping("/deduction")
    public R<Void> updateDeductions(@RequestBody PartnerDeductionCmd cmd) {
        return R.okMsg(settlementService.updateDeductions(cmd));
    }

    // ==================== 付款申请 ====================

    @SaCheckPermission("partner:settlement:list")
    @GetMapping("/payment/list")
    public TableDataInfo<FePartnerPaymentPlan> paymentList(@RequestParam(defaultValue = "1") int pageNum,
                                                           @RequestParam(defaultValue = "10") int pageSize,
                                                           FePartnerPaymentPlanQuery query) {
        PageResult<FePartnerPaymentPlan> result = settlementService.pagePayment(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:settlement:query")
    @GetMapping("/payment/{id}")
    public R<FePartnerPaymentPlan> paymentDetail(@PathVariable String id) {
        return R.ok(settlementService.detailPayment(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:settlement:query")
    @GetMapping("/payment/invoice/{invoiceId}")
    public R<List<FePartnerPaymentPlan>> paymentsByInvoice(@PathVariable String invoiceId) {
        return R.ok(settlementService.paymentsByInvoice(PartnerIds.parse(invoiceId)));
    }

    @SaCheckPermission("partner:settlement:add")
    @PostMapping("/payment")
    public R<String> applyPayment(@RequestBody PartnerPaymentCmd cmd) {
        return R.ok("操作成功", String.valueOf(settlementService.applyPayment(cmd)));
    }

    @SaCheckPermission("partner:settlement:edit")
    @PostMapping("/payment/review")
    public R<Void> reviewPayment(@RequestBody PartnerPaymentReviewCmd cmd) {
        return R.okMsg(settlementService.reviewPayment(cmd));
    }

    @SaCheckPermission("partner:settlement:edit")
    @PostMapping("/payment/pay")
    public R<Void> confirmPayment(@RequestBody PartnerPaymentPayCmd cmd) {
        return R.okMsg(settlementService.confirmPayment(cmd));
    }

    // ==================== 派生视图 ====================

    @SaCheckPermission("partner:settlement:list")
    @GetMapping("/payment/plan/list")
    public TableDataInfo<PartnerPaymentPlanViewDTO> paymentPlanList(@RequestParam(defaultValue = "1") int pageNum,
                                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                                    FePartnerInvoiceQuery query) {
        PageResult<PartnerPaymentPlanViewDTO> result = settlementService.pagePaymentPlan(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:settlement:list")
    @GetMapping("/metrics")
    public R<PartnerSettlementMetricsDTO> metrics(@RequestParam(required = false) String scope) {
        return R.ok(settlementService.metrics(scope));
    }
}