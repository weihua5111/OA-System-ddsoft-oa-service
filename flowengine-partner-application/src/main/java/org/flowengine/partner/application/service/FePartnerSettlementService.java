package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerDeductionCmd;
import org.flowengine.partner.application.cmd.PartnerInvoiceCmd;
import org.flowengine.partner.application.cmd.PartnerInvoiceDiffCmd;
import org.flowengine.partner.application.cmd.PartnerInvoiceMatchCmd;
import org.flowengine.partner.application.cmd.PartnerPaymentCmd;
import org.flowengine.partner.application.cmd.PartnerPaymentPayCmd;
import org.flowengine.partner.application.cmd.PartnerPaymentReviewCmd;
import org.flowengine.partner.application.cmd.PartnerSettlementPoCmd;
import org.flowengine.partner.application.cmd.PartnerSettlementReceiptCmd;
import org.flowengine.partner.application.dto.PartnerInvoiceBriefDTO;
import org.flowengine.partner.application.dto.PartnerMatchResultDTO;
import org.flowengine.partner.application.dto.PartnerPaymentBriefDTO;
import org.flowengine.partner.application.dto.PartnerPaymentPlanViewDTO;
import org.flowengine.partner.application.dto.PartnerSettlementMetricsDTO;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;
import org.flowengine.partner.domain.entity.FePartnerSettlementPo;
import org.flowengine.partner.domain.entity.FePartnerSettlementReceipt;
import org.flowengine.partner.domain.query.FePartnerInvoiceQuery;
import org.flowengine.partner.domain.query.FePartnerPaymentPlanQuery;
import org.flowengine.partner.domain.query.FePartnerSettlementPoQuery;
import org.flowengine.partner.domain.query.FePartnerSettlementReceiptQuery;

import java.util.List;

/**
 * 伙伴结算应用服务（契约 02 卷 §2.4 + §2.1 桥接 + 附录 A.100.2 / A.25 / A.26）。
 *
 * <p>三单匹配参考档（Po/Receipt）CRUD、发票登记/匹配/差异处理/抵扣维护、
 * 付款申请/复核/确认，以及付款计划视图、对账指标与通用桥接投影。
 * 业务规则逐条复刻 demo/settlement.ts，派生口径集中在 SettlementCalc。</p>
 *
 * @author flowengine
 */
public interface FePartnerSettlementService {

    // ==================== 三单匹配参考 PO ====================

    PageResult<FePartnerSettlementPo> pagePo(int pageNum, int pageSize, FePartnerSettlementPoQuery query);

    FePartnerSettlementPo detailPo(Long id);

    Long createPo(PartnerSettlementPoCmd cmd);

    void updatePo(PartnerSettlementPoCmd cmd);

    void removePo(List<Long> ids);

    // ==================== 三单匹配参考收货单 ====================

    PageResult<FePartnerSettlementReceipt> pageReceipt(int pageNum, int pageSize, FePartnerSettlementReceiptQuery query);

    FePartnerSettlementReceipt detailReceipt(Long id);

    Long createReceipt(PartnerSettlementReceiptCmd cmd);

    void updateReceipt(PartnerSettlementReceiptCmd cmd);

    void removeReceipt(List<Long> ids);

    // ==================== 发票 ====================

    PageResult<FePartnerInvoice> pageInvoice(int pageNum, int pageSize, FePartnerInvoiceQuery query);

    FePartnerInvoice detailInvoice(Long id);

    /** 开票登记：重复号/三单归属/税率档位等校验全过后置 pending */
    Long createInvoice(PartnerInvoiceCmd cmd);

    /** 修改基础信息：仅「待匹配」发票可改（后端守卫，demo 无编辑动作） */
    void updateInvoice(PartnerInvoiceCmd cmd);

    /** 删除发票：已付款或已有付款申请的不可删 */
    void removeInvoice(List<Long> ids);

    /** 三单匹配：返回比对结论，同时按有无差异置 matched/diff（demo matchInvoice） */
    PartnerMatchResultDTO matchInvoice(PartnerInvoiceMatchCmd cmd);

    /** 差异处理：补票/退票/差异挂账，返回提示文案（demo resolveInvoiceDiff） */
    String resolveInvoiceDiff(PartnerInvoiceDiffCmd cmd);

    /** 抵扣项整组覆盖更新，返回净额提示文案（demo updateDeductions） */
    String updateDeductions(PartnerDeductionCmd cmd);

    // ==================== 付款申请 ====================

    PageResult<FePartnerPaymentPlan> pagePayment(int pageNum, int pageSize, FePartnerPaymentPlanQuery query);

    FePartnerPaymentPlan detailPayment(Long id);

    List<FePartnerPaymentPlan> paymentsByInvoice(Long invoiceId);

    /** 提交付款申请：金额按净额计算，置 approving 并留申请轨迹（demo applyPayment） */
    Long applyPayment(PartnerPaymentCmd cmd);

    /** 财务复核：approving→approved，返回提示文案（demo approvePayment） */
    String reviewPayment(PartnerPaymentReviewCmd cmd);

    /** 付款确认：approved→paid 并回写发票 paid，返回提示文案（demo confirmPayment） */
    String confirmPayment(PartnerPaymentPayCmd cmd);

    // ==================== 派生视图 ====================

    /** 付款计划清单：只含已挂账/已付款发票（demo paymentPlans） */
    PageResult<PartnerPaymentPlanViewDTO> pagePaymentPlan(int pageNum, int pageSize, FePartnerInvoiceQuery query);

    /** 对账指标卡（demo settlementMetrics），scope=mine/dept/all */
    PartnerSettlementMetricsDTO metrics(String scope);

    // ==================== 通用桥接投影 ====================

    /** /partner/invoice 列表简化形（附录 A.25） */
    PageResult<PartnerInvoiceBriefDTO> pageInvoiceBrief(int pageNum, int pageSize, FePartnerInvoiceQuery query);

    /** /partner/payment 列表简化形（附录 A.26，含无申请的 planned 行） */
    PageResult<PartnerPaymentBriefDTO> pagePaymentBrief(int pageNum, int pageSize, FePartnerPaymentPlanQuery query);

    /** /partner/payment 详情简化形：id 可为付款申请 id 或 planned 行的发票 id */
    PartnerPaymentBriefDTO detailPaymentBrief(Long id);
}