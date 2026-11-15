package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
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
import org.flowengine.partner.application.service.FePartnerSettlementService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.application.support.SettlementCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;
import org.flowengine.partner.domain.entity.FePartnerSettlementPo;
import org.flowengine.partner.domain.entity.FePartnerSettlementReceipt;
import org.flowengine.partner.domain.enums.PartnerDiffActionEnum;
import org.flowengine.partner.domain.enums.PartnerHandleActionEnum;
import org.flowengine.partner.domain.enums.PartnerInvoiceStatusEnum;
import org.flowengine.partner.domain.enums.PartnerPaymentMethodEnum;
import org.flowengine.partner.domain.enums.PartnerPaymentStatusEnum;
import org.flowengine.partner.domain.query.FePartnerInvoiceQuery;
import org.flowengine.partner.domain.query.FePartnerPaymentPlanQuery;
import org.flowengine.partner.domain.query.FePartnerSettlementPoQuery;
import org.flowengine.partner.domain.query.FePartnerSettlementReceiptQuery;
import org.flowengine.partner.domain.repository.FePartnerInvoiceRepository;
import org.flowengine.partner.domain.repository.FePartnerPaymentPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerSettlementPoRepository;
import org.flowengine.partner.domain.repository.FePartnerSettlementReceiptRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 伙伴结算应用服务实现（契约 02 卷 §2.4 + §2.1 桥接 + 附录 A.100.2 / A.25 / A.26）。
 *
 * <p>只注入 Repository 端口（00 卷分层铁律）；业务规则逐条复刻前端 demo/settlement.ts，
 * 派生口径集中在 {@link SettlementCalc}。专项端点返回完整实体，通用桥接返回简化投影，共用同一套表。
 * 抵扣项/审批轨迹以 text JSON 列存储，形状遵循附录 A.100.2 Deduction（type/amount/note）
 * 与 ApprovalStep（stage/operator/at/opinion），统一用 Jackson 树模型读写。</p>
 *
 * <p>与 demo 的两处后端守卫差异（均为财务安全收敛，已记录契约回填）：
 * ① 发票基础信息修改仅限「待匹配」状态；② 已付款或已有付款申请的发票不可删除。</p>
 *
 * @author flowengine
 */
@Slf4j
@Service("partnerSettlementService")
@RequiredArgsConstructor
public class FePartnerSettlementServiceImpl implements FePartnerSettlementService {

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String EMPTY_ARRAY = "[]";

    private final FePartnerSettlementPoRepository poRepository;
    private final FePartnerSettlementReceiptRepository receiptRepository;
    private final FePartnerInvoiceRepository invoiceRepository;
    private final FePartnerPaymentPlanRepository paymentRepository;
    private final FePartnerRepository partnerRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ==================== 三单匹配参考 PO ====================

    @Override
    public PageResult<FePartnerSettlementPo> pagePo(int pageNum, int pageSize, FePartnerSettlementPoQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        return poRepository.page(pn, ps, query.getOwnerId(), query.getDeptId(),
                query.getPoNo(), query.getPartnerId(), query.getSort(), query.getOrderDirection());
    }

    @Override
    public FePartnerSettlementPo detailPo(Long id) {
        return requirePo(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createPo(PartnerSettlementPoCmd cmd) {
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择供应商伙伴");
        }
        validateReferenceNumbers(cmd.getQty(), cmd.getUnitPrice(), "采购数量不能为负", "采购单价不能为负");
        BigDecimal taxRate = requireTaxRate(cmd.getTaxRate());
        String poNo = StringUtils.isBlank(cmd.getPoNo())
                ? genNo("SPO2026", poRepository.countByPoNo(null)) : cmd.getPoNo().trim();
        if (poRepository.countByPoNo(poNo) > 0) {
            throw new ServiceException("采购订单号 " + poNo + " 已存在");
        }
        FePartnerSettlementPo po = new FePartnerSettlementPo();
        po.setId(SnowflakeIdUtils.nextId());
        po.setPoNo(poNo);
        po.setPartnerId(cmd.getPartnerId());
        po.setItemName(cmd.getItemName());
        po.setQty(cmd.getQty() == null ? BigDecimal.ZERO : cmd.getQty());
        po.setUnitPrice(cmd.getUnitPrice() == null ? BigDecimal.ZERO : cmd.getUnitPrice());
        po.setTaxRate(taxRate);
        po.setPoDate(StringUtils.isBlank(cmd.getPoDate()) ? LocalDate.now().toString() : cmd.getPoDate());
        po.setRemark(cmd.getRemark());
        po.setVersion(1);
        fillOwner(po, cmd.getOwnerId(), cmd.getOwnerName(), cmd.getDeptId(), cmd.getDeptName());
        stampCreate(po);
        poRepository.insert(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePo(PartnerSettlementPoCmd cmd) {
        FePartnerSettlementPo po = requirePo(cmd.getId());
        assertVersion(po.getVersion(), cmd.getVersion());
        if (cmd.getPartnerId() != null) {
            po.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getItemName() != null) {
            po.setItemName(cmd.getItemName());
        }
        if (cmd.getQty() != null) {
            if (cmd.getQty().compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("采购数量不能为负");
            }
            po.setQty(cmd.getQty());
        }
        if (cmd.getUnitPrice() != null) {
            if (cmd.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("采购单价不能为负");
            }
            po.setUnitPrice(cmd.getUnitPrice());
        }
        if (cmd.getTaxRate() != null) {
            po.setTaxRate(requireTaxRate(cmd.getTaxRate()));
        }
        if (StringUtils.isNotBlank(cmd.getPoDate())) {
            po.setPoDate(cmd.getPoDate());
        }
        if (cmd.getRemark() != null) {
            po.setRemark(cmd.getRemark());
        }
        stampUpdate(po);
        if (poRepository.update(po) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removePo(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的结算采购订单");
        }
        for (Long id : ids) {
            FePartnerSettlementPo po = requirePo(id);
            PageResult<FePartnerSettlementReceipt> receipts = receiptRepository.page(1, 1, null, null,
                    null, po.getPoNo(), null, null, null);
            if (receipts.getTotal() > 0) {
                throw new ServiceException("采购订单 " + po.getPoNo() + " 已有收货单引用，不能删除");
            }
            PageResult<FePartnerInvoice> invoices = invoiceRepository.page(1, 1, null, null,
                    null, null, po.getPoNo(), null, null, null);
            if (invoices.getTotal() > 0) {
                throw new ServiceException("采购订单 " + po.getPoNo() + " 已有发票引用，不能删除");
            }
        }
        poRepository.deleteByIds(ids);
    }

    // ==================== 三单匹配参考收货单 ====================

    @Override
    public PageResult<FePartnerSettlementReceipt> pageReceipt(int pageNum, int pageSize, FePartnerSettlementReceiptQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        return receiptRepository.page(pn, ps, query.getOwnerId(), query.getDeptId(),
                query.getReceiptNo(), query.getPoNo(), query.getPartnerId(),
                query.getSort(), query.getOrderDirection());
    }

    @Override
    public FePartnerSettlementReceipt detailReceipt(Long id) {
        return requireReceipt(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createReceipt(PartnerSettlementReceiptCmd cmd) {
        if (StringUtils.isBlank(cmd.getPoNo())) {
            throw new ServiceException("请填写所属采购订单号");
        }
        FePartnerSettlementPo po = poRepository.selectByPoNo(cmd.getPoNo().trim());
        if (po == null) {
            throw new ServiceException("关联 PO " + cmd.getPoNo() + " 不存在");
        }
        validateReferenceNumbers(cmd.getQty(), cmd.getUnitPrice(), "实收数量不能为负", "验收单价不能为负");
        String receiptNo = StringUtils.isBlank(cmd.getReceiptNo())
                ? genNo("SGR2026", receiptRepository.countByReceiptNo(null)) : cmd.getReceiptNo().trim();
        if (receiptRepository.countByReceiptNo(receiptNo) > 0) {
            throw new ServiceException("收货单号 " + receiptNo + " 已存在");
        }
        FePartnerSettlementReceipt receipt = new FePartnerSettlementReceipt();
        receipt.setId(SnowflakeIdUtils.nextId());
        receipt.setReceiptNo(receiptNo);
        receipt.setPoNo(po.getPoNo());
        receipt.setPartnerId(cmd.getPartnerId() != null ? cmd.getPartnerId() : po.getPartnerId());
        receipt.setQty(cmd.getQty() == null ? BigDecimal.ZERO : cmd.getQty());
        receipt.setUnitPrice(cmd.getUnitPrice() == null ? BigDecimal.ZERO : cmd.getUnitPrice());
        receipt.setReceiptDate(StringUtils.isBlank(cmd.getReceiptDate()) ? LocalDate.now().toString() : cmd.getReceiptDate());
        receipt.setWarehouse(cmd.getWarehouse());
        receipt.setRemark(cmd.getRemark());
        receipt.setVersion(1);
        fillOwner(receipt, cmd.getOwnerId(), cmd.getOwnerName(), cmd.getDeptId(), cmd.getDeptName());
        stampCreate(receipt);
        receiptRepository.insert(receipt);
        return receipt.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateReceipt(PartnerSettlementReceiptCmd cmd) {
        FePartnerSettlementReceipt receipt = requireReceipt(cmd.getId());
        assertVersion(receipt.getVersion(), cmd.getVersion());
        if (cmd.getPartnerId() != null) {
            receipt.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getQty() != null) {
            if (cmd.getQty().compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("实收数量不能为负");
            }
            receipt.setQty(cmd.getQty());
        }
        if (cmd.getUnitPrice() != null) {
            if (cmd.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("验收单价不能为负");
            }
            receipt.setUnitPrice(cmd.getUnitPrice());
        }
        if (StringUtils.isNotBlank(cmd.getReceiptDate())) {
            receipt.setReceiptDate(cmd.getReceiptDate());
        }
        if (cmd.getWarehouse() != null) {
            receipt.setWarehouse(cmd.getWarehouse());
        }
        if (cmd.getRemark() != null) {
            receipt.setRemark(cmd.getRemark());
        }
        stampUpdate(receipt);
        if (receiptRepository.update(receipt) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeReceipt(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的结算收货单");
        }
        for (Long id : ids) {
            FePartnerSettlementReceipt receipt = requireReceipt(id);
            // 发票按收货单号引用：跨归属全量比对（删除完整性守卫，参考档数据量小）
            boolean referenced = invoiceRepository.selectByScope(null, null).stream()
                    .anyMatch(inv -> receipt.getReceiptNo().equals(inv.getReceiptNo()));
            if (referenced) {
                throw new ServiceException("收货单 " + receipt.getReceiptNo() + " 已有发票引用，不能删除");
            }
        }
        receiptRepository.deleteByIds(ids);
    }

    // ==================== 发票 ====================

    @Override
    public PageResult<FePartnerInvoice> pageInvoice(int pageNum, int pageSize, FePartnerInvoiceQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        return invoiceRepository.page(pn, ps, query.getOwnerId(), query.getDeptId(),
                query.getInvoiceNo(), query.getPartnerId(), query.getPoNo(), query.getStatus(),
                query.getSort(), query.getOrderDirection());
    }

    @Override
    public FePartnerInvoice detailInvoice(Long id) {
        return requireInvoice(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createInvoice(PartnerInvoiceCmd cmd) {
        String invoiceNo = cmd.getInvoiceNo() == null ? "" : cmd.getInvoiceNo().trim();
        if (invoiceNo.isEmpty()) {
            throw new ServiceException("请填写发票号");
        }
        if (invoiceRepository.countByInvoiceNo(invoiceNo) > 0) {
            throw new ServiceException("发票号 " + invoiceNo + " 已存在，重复发票号不可入账");
        }
        Long partnerId = cmd.getSupplierId() != null ? cmd.getSupplierId() : cmd.getPartnerId();
        if (partnerId == null) {
            throw new ServiceException("请选择供应商");
        }
        FePartnerSettlementPo po = requireReferencePo(cmd.getPoNo());
        FePartnerSettlementReceipt receipt = requireReferenceReceipt(cmd.getReceiptNo());
        if (!receipt.getPoNo().equals(po.getPoNo())) {
            throw new ServiceException("收货单 " + receipt.getReceiptNo() + " 不属于 PO " + po.getPoNo() + "，三单归属不一致");
        }
        BigDecimal qty = cmd.getQty() == null ? BigDecimal.ZERO : cmd.getQty();
        BigDecimal unitPrice = resolveUnitPrice(cmd.getUnitPrice(), cmd.getPrice());
        if (qty.compareTo(BigDecimal.ZERO) < 0 || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("开票数量与单价不能为负");
        }
        BigDecimal taxRate = requireTaxRate(cmd.getTaxRate());
        if (taxRate.compareTo(SettlementCalc.TAX_RATE_MIN) < 0 || taxRate.compareTo(SettlementCalc.TAX_RATE_MAX) > 0) {
            throw new ServiceException("税率须在 " + trimNum(SettlementCalc.TAX_RATE_MIN) + " ~ "
                    + trimNum(SettlementCalc.TAX_RATE_MAX) + " 之间");
        }
        if (!SettlementCalc.isTaxRateOption(taxRate)) {
            throw new ServiceException("税率不在法定税率档位内，请重新选择");
        }
        if (StringUtils.isBlank(cmd.getInvoiceDate())) {
            throw new ServiceException("请填写开票日期");
        }
        int termDays = cmd.getTermDays() == null ? 0 : cmd.getTermDays();
        if (termDays < 0) {
            throw new ServiceException("账期天数不能为负");
        }
        FePartnerInvoice invoice = new FePartnerInvoice();
        invoice.setId(SnowflakeIdUtils.nextId());
        invoice.setInvoiceNo(invoiceNo);
        invoice.setPartnerId(partnerId);
        invoice.setPoNo(po.getPoNo());
        invoice.setReceiptNo(receipt.getReceiptNo());
        invoice.setQty(qty);
        invoice.setUnitPrice(unitPrice);
        invoice.setTaxRate(taxRate);
        invoice.setInvoiceDate(cmd.getInvoiceDate());
        invoice.setTermDays(termDays);
        invoice.setStatus(PartnerInvoiceStatusEnum.PENDING.getCode());
        invoice.setDeductions(EMPTY_ARRAY);
        invoice.setPaymentSuspended(false);
        invoice.setRemark(cmd.getRemark() == null ? "" : cmd.getRemark().trim());
        invoice.setVersion(1);
        fillOwner(invoice, cmd.getOwnerId(), cmd.getOwnerName(), cmd.getDeptId(), cmd.getDeptName());
        stampCreate(invoice);
        invoiceRepository.insert(invoice);
        return invoice.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateInvoice(PartnerInvoiceCmd cmd) {
        FePartnerInvoice invoice = requireInvoice(cmd.getId());
        assertVersion(invoice.getVersion(), cmd.getVersion());
        if (!PartnerInvoiceStatusEnum.PENDING.getCode().equals(invoice.getStatus())) {
            throw new ServiceException("仅「待匹配」的发票可修改基础信息");
        }
        String invoiceNo = StringUtils.isNotBlank(cmd.getInvoiceNo()) ? cmd.getInvoiceNo().trim() : invoice.getInvoiceNo();
        if (!invoiceNo.equals(invoice.getInvoiceNo()) && invoiceRepository.countByInvoiceNo(invoiceNo) > 0) {
            throw new ServiceException("发票号 " + invoiceNo + " 已存在，重复发票号不可入账");
        }
        Long partnerId = cmd.getSupplierId() != null ? cmd.getSupplierId()
                : (cmd.getPartnerId() != null ? cmd.getPartnerId() : invoice.getPartnerId());
        if (partnerId == null) {
            throw new ServiceException("请选择供应商");
        }
        String poNo = StringUtils.isNotBlank(cmd.getPoNo()) ? cmd.getPoNo() : invoice.getPoNo();
        FePartnerSettlementPo po = requireReferencePo(poNo);
        String receiptNo = StringUtils.isNotBlank(cmd.getReceiptNo()) ? cmd.getReceiptNo() : invoice.getReceiptNo();
        FePartnerSettlementReceipt receipt = requireReferenceReceipt(receiptNo);
        if (!receipt.getPoNo().equals(po.getPoNo())) {
            throw new ServiceException("收货单 " + receipt.getReceiptNo() + " 不属于 PO " + po.getPoNo() + "，三单归属不一致");
        }
        BigDecimal qty = cmd.getQty() != null ? cmd.getQty() : invoice.getQty();
        BigDecimal unitPrice = cmd.getUnitPrice() != null || cmd.getPrice() != null
                ? resolveUnitPrice(cmd.getUnitPrice(), cmd.getPrice()) : invoice.getUnitPrice();
        if (qty.compareTo(BigDecimal.ZERO) < 0 || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("开票数量与单价不能为负");
        }
        BigDecimal taxRate = cmd.getTaxRate() != null ? cmd.getTaxRate() : invoice.getTaxRate();
        taxRate = requireTaxRate(taxRate);
        if (taxRate.compareTo(SettlementCalc.TAX_RATE_MIN) < 0 || taxRate.compareTo(SettlementCalc.TAX_RATE_MAX) > 0) {
            throw new ServiceException("税率须在 " + trimNum(SettlementCalc.TAX_RATE_MIN) + " ~ "
                    + trimNum(SettlementCalc.TAX_RATE_MAX) + " 之间");
        }
        if (!SettlementCalc.isTaxRateOption(taxRate)) {
            throw new ServiceException("税率不在法定税率档位内，请重新选择");
        }
        String invoiceDate = StringUtils.isNotBlank(cmd.getInvoiceDate()) ? cmd.getInvoiceDate() : invoice.getInvoiceDate();
        if (StringUtils.isBlank(invoiceDate)) {
            throw new ServiceException("请填写开票日期");
        }
        int termDays = cmd.getTermDays() != null ? cmd.getTermDays() : invoice.getTermDays();
        if (termDays < 0) {
            throw new ServiceException("账期天数不能为负");
        }
        invoice.setInvoiceNo(invoiceNo);
        invoice.setPartnerId(partnerId);
        invoice.setPoNo(po.getPoNo());
        invoice.setReceiptNo(receipt.getReceiptNo());
        invoice.setQty(qty);
        invoice.setUnitPrice(unitPrice);
        invoice.setTaxRate(taxRate);
        invoice.setInvoiceDate(invoiceDate);
        invoice.setTermDays(termDays);
        if (cmd.getRemark() != null) {
            invoice.setRemark(cmd.getRemark());
        }
        stampUpdate(invoice);
        if (invoiceRepository.update(invoice) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeInvoice(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的发票");
        }
        for (Long id : ids) {
            FePartnerInvoice invoice = requireInvoice(id);
            if (PartnerInvoiceStatusEnum.PAID.getCode().equals(invoice.getStatus())) {
                throw new ServiceException("已付款发票不能删除");
            }
            if (!paymentRepository.selectByInvoiceId(id).isEmpty()) {
                throw new ServiceException("发票 " + invoice.getInvoiceNo() + " 已有付款申请，不能删除");
            }
            paymentRepository.deleteByInvoiceId(id);
        }
        invoiceRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PartnerMatchResultDTO matchInvoice(PartnerInvoiceMatchCmd cmd) {
        FePartnerInvoice invoice = requireInvoice(cmd.getInvoiceId());
        FePartnerSettlementPo po = poRepository.selectByPoNo(invoice.getPoNo());
        FePartnerSettlementReceipt receipt = receiptRepository.selectByReceiptNo(invoice.getReceiptNo());
        PartnerMatchResultDTO result = SettlementCalc.match(invoice, po, receipt);
        if (Boolean.TRUE.equals(result.getHasDiff())) {
            invoice.setStatus(PartnerInvoiceStatusEnum.DIFF.getCode());
        } else {
            invoice.setStatus(PartnerInvoiceStatusEnum.MATCHED.getCode());
            invoice.setHandleAction(PartnerHandleActionEnum.MATCH.getCode());
            invoice.setHandledBy(defaultApplicant());
            invoice.setHandledAt(LocalDate.now().toString());
        }
        stampUpdate(invoice);
        if (invoiceRepository.update(invoice) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resolveInvoiceDiff(PartnerInvoiceDiffCmd cmd) {
        FePartnerInvoice invoice = requireInvoice(cmd.getInvoiceId());
        if (!PartnerInvoiceStatusEnum.DIFF.getCode().equals(invoice.getStatus())) {
            throw new ServiceException("仅「差异待处理」的发票可做差异处理");
        }
        String handler = cmd.getHandler() == null ? "" : cmd.getHandler().trim();
        if (handler.isEmpty()) {
            throw new ServiceException("请填写处理人");
        }
        String note = firstNonBlank(cmd.getNote(), cmd.getRemark());
        note = note == null ? "" : note.trim();
        if (note.isEmpty()) {
            throw new ServiceException("请填写处理说明");
        }
        String action = cmd.getAction();
        if (!PartnerDiffActionEnum.isValid(action)) {
            throw new ServiceException("请选择差异处理动作");
        }
        String today = LocalDate.now().toString();
        if (PartnerDiffActionEnum.RETURN.getCode().equals(action)) {
            invoice.setStatus(PartnerInvoiceStatusEnum.RETURNED.getCode());
            invoice.setPaymentSuspended(false);
        } else if (PartnerDiffActionEnum.SUPPLEMENT.getCode().equals(action)) {
            invoice.setStatus(PartnerInvoiceStatusEnum.POSTED.getCode());
            invoice.setPaymentSuspended(true);
        } else {
            invoice.setStatus(PartnerInvoiceStatusEnum.POSTED.getCode());
            invoice.setPaymentSuspended(false);
        }
        invoice.setHandleAction(action);
        invoice.setHandledBy(handler);
        invoice.setHandledAt(today);
        invoice.setRemark(note + "（" + handler + " " + today + "）");
        stampUpdate(invoice);
        if (invoiceRepository.update(invoice) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (PartnerDiffActionEnum.RETURN.getCode().equals(action)) {
            return "发票 " + invoice.getInvoiceNo() + " 已退回供应商并作废";
        }
        if (PartnerDiffActionEnum.SUPPLEMENT.getCode().equals(action)) {
            return "发票 " + invoice.getInvoiceNo() + " 已补票挂账，付款挂起至补票完成";
        }
        return "发票 " + invoice.getInvoiceNo() + " 差异已挂账，允许按净额付款";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updateDeductions(PartnerDeductionCmd cmd) {
        FePartnerInvoice invoice = requireInvoice(cmd.getInvoiceId());
        if (PartnerInvoiceStatusEnum.PAID.getCode().equals(invoice.getStatus())) {
            throw new ServiceException("已付款发票不能修改抵扣项");
        }
        List<PartnerDeductionCmd.Deduction> source = cmd.getDeductions() == null ? List.of() : cmd.getDeductions();
        ArrayNode array = objectMapper.createArrayNode();
        double total = 0;
        for (PartnerDeductionCmd.Deduction d : source) {
            BigDecimal amount = d.getAmount() == null ? BigDecimal.ZERO : d.getAmount();
            if (amount.compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("抵扣金额不能为负");
            }
            total += amount.doubleValue();
            ObjectNode node = objectMapper.createObjectNode();
            node.put("type", d.getType());
            node.put("amount", amount);
            node.put("note", d.getNote());
            array.add(node);
        }
        BigDecimal deductionTotal = SettlementCalc.round2(total);
        BigDecimal gross = SettlementCalc.amountWithTax(invoice);
        if (deductionTotal.compareTo(gross) > 0) {
            throw new ServiceException("抵扣合计 " + trimNum(deductionTotal) + " 万元超过含税应付 " + trimNum(gross) + " 万元");
        }
        invoice.setDeductions(array.toString());
        stampUpdate(invoice);
        if (invoiceRepository.update(invoice) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        BigDecimal net = SettlementCalc.round2(gross.doubleValue() - deductionTotal.doubleValue());
        return "抵扣项已更新，净额 " + net.setScale(2, RoundingMode.HALF_UP).toPlainString() + " 万元";
    }

    // ==================== 付款申请 ====================

    @Override
    public PageResult<FePartnerPaymentPlan> pagePayment(int pageNum, int pageSize, FePartnerPaymentPlanQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        return paymentRepository.page(pn, ps, query.getOwnerId(), query.getDeptId(),
                query.getInvoiceId(), query.getPartnerId(), query.getStatus(), query.getMethod(),
                query.getSort(), query.getOrderDirection());
    }

    @Override
    public FePartnerPaymentPlan detailPayment(Long id) {
        return requirePayment(id);
    }

    @Override
    public List<FePartnerPaymentPlan> paymentsByInvoice(Long invoiceId) {
        requireInvoice(invoiceId);
        return paymentRepository.selectByInvoiceId(invoiceId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long applyPayment(PartnerPaymentCmd cmd) {
        FePartnerInvoice invoice = requireInvoice(cmd.getInvoiceId());
        if (!PartnerInvoiceStatusEnum.POSTED.getCode().equals(invoice.getStatus())) {
            throw new ServiceException("只有已挂账的发票才能申请付款");
        }
        if (Boolean.TRUE.equals(invoice.getPaymentSuspended())) {
            throw new ServiceException("该发票因补票挂起了付款，请先完成补票再申请");
        }
        boolean inFlight = paymentRepository.selectByInvoiceId(invoice.getId()).stream()
                .anyMatch(p -> !PartnerPaymentStatusEnum.PAID.getCode().equals(p.getStatus()));
        if (inFlight) {
            throw new ServiceException("发票 " + invoice.getInvoiceNo() + " 已有在途付款申请，不能重复提交");
        }
        BigDecimal amount = SettlementCalc.netPayable(invoice);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("抵扣后净额不大于 0，无需付款");
        }
        String method = resolvePaymentMethod(cmd.getMethod(), cmd.getPlan());
        String opinion = firstNonBlank(cmd.getRemark(), cmd.getPlan());
        if (StringUtils.isBlank(opinion)) {
            opinion = partnerDisplayName(invoice.getPartnerId()) + " 发票 " + invoice.getInvoiceNo() + " 申请付款";
        }
        String today = LocalDate.now().toString();
        String applicant = defaultApplicant();
        FePartnerPaymentPlan request = new FePartnerPaymentPlan();
        request.setId(SnowflakeIdUtils.nextId());
        request.setInvoiceId(invoice.getId());
        request.setPartnerId(invoice.getPartnerId());
        request.setAmount(amount);
        request.setMethod(method);
        request.setStatus(PartnerPaymentStatusEnum.APPROVING.getCode());
        request.setAppliedBy(applicant);
        request.setAppliedAt(today);
        ArrayNode trail = objectMapper.createArrayNode();
        trail.add(approvalStep("申请", applicant, today, opinion.trim()));
        request.setTrail(trail.toString());
        request.setVersion(1);
        inheritOwner(request, invoice);
        stampCreate(request);
        paymentRepository.insert(request);
        return request.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reviewPayment(PartnerPaymentReviewCmd cmd) {
        Long requestId = cmd.getRequestId() != null ? cmd.getRequestId() : cmd.getId();
        FePartnerPaymentPlan request = requirePayment(requestId);
        if (!PartnerPaymentStatusEnum.APPROVING.getCode().equals(request.getStatus())) {
            throw new ServiceException("仅审批中的付款申请可复核");
        }
        String opinion = cmd.getOpinion() == null ? "" : cmd.getOpinion().trim();
        if (opinion.isEmpty()) {
            throw new ServiceException("请填写复核意见");
        }
        request.setStatus(PartnerPaymentStatusEnum.APPROVED.getCode());
        ArrayNode trail = readArray(request.getTrail());
        trail.add(approvalStep("财务复核", defaultApplicant(), LocalDate.now().toString(), opinion));
        request.setTrail(trail.toString());
        stampUpdate(request);
        if (paymentRepository.update(request) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "付款申请已批准，可执行付款";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String confirmPayment(PartnerPaymentPayCmd cmd) {
        Long requestId = cmd.getRequestId() != null ? cmd.getRequestId() : cmd.getId();
        FePartnerPaymentPlan request = requirePayment(requestId);
        if (!PartnerPaymentStatusEnum.APPROVED.getCode().equals(request.getStatus())) {
            throw new ServiceException("未批准的付款申请不能付款，请先完成财务复核");
        }
        String opinion = cmd.getOpinion() == null ? "" : cmd.getOpinion().trim();
        if (opinion.isEmpty()) {
            throw new ServiceException("请填写付款确认意见");
        }
        request.setStatus(PartnerPaymentStatusEnum.PAID.getCode());
        ArrayNode trail = readArray(request.getTrail());
        trail.add(approvalStep("付款确认", defaultApplicant(), LocalDate.now().toString(), opinion));
        request.setTrail(trail.toString());
        stampUpdate(request);
        if (paymentRepository.update(request) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        FePartnerInvoice invoice = invoiceRepository.selectById(request.getInvoiceId());
        if (invoice != null) {
            invoice.setStatus(PartnerInvoiceStatusEnum.PAID.getCode());
            stampUpdate(invoice);
            if (invoiceRepository.update(invoice) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
        }
        return "付款已完成，金额 " + request.getAmount().setScale(2, RoundingMode.HALF_UP).toPlainString() + " 万元";
    }

    // ==================== 派生视图 ====================

    @Override
    public PageResult<PartnerPaymentPlanViewDTO> pagePaymentPlan(int pageNum, int pageSize, FePartnerInvoiceQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        List<FePartnerInvoice> invoices = invoiceRepository.selectByScope(query.getOwnerId(), query.getDeptId());
        Map<Long, FePartnerPaymentPlan> firstByInvoice = firstRequestByInvoice(
                paymentRepository.selectByScope(query.getOwnerId(), query.getDeptId()));
        LocalDate today = LocalDate.now();
        List<PartnerPaymentPlanViewDTO> all = new ArrayList<>();
        for (FePartnerInvoice inv : invoices) {
            if (!PartnerInvoiceStatusEnum.POSTED.getCode().equals(inv.getStatus())
                    && !PartnerInvoiceStatusEnum.PAID.getCode().equals(inv.getStatus())) {
                continue;
            }
            if (query.getPartnerId() != null && !query.getPartnerId().equals(inv.getPartnerId())) {
                continue;
            }
            if (StringUtils.isNotBlank(query.getInvoiceNo())
                    && (inv.getInvoiceNo() == null || !inv.getInvoiceNo().contains(query.getInvoiceNo()))) {
                continue;
            }
            if (StringUtils.isNotBlank(query.getPoNo()) && !query.getPoNo().equals(inv.getPoNo())) {
                continue;
            }
            all.add(SettlementCalc.planOf(inv, firstByInvoice.get(inv.getId()), today));
        }
        return manualPage(all, pn, ps);
    }

    @Override
    public PartnerSettlementMetricsDTO metrics(String scope) {
        FePartnerInvoiceQuery query = new FePartnerInvoiceQuery();
        query.setScope(scope);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        List<FePartnerInvoice> invoices = invoiceRepository.selectByScope(query.getOwnerId(), query.getDeptId());
        List<FePartnerPaymentPlan> payments = paymentRepository.selectByScope(query.getOwnerId(), query.getDeptId());
        return SettlementCalc.metrics(invoices, payments, LocalDate.now());
    }

    // ==================== 通用桥接投影 ====================

    @Override
    public PageResult<PartnerInvoiceBriefDTO> pageInvoiceBrief(int pageNum, int pageSize, FePartnerInvoiceQuery query) {
        PageResult<FePartnerInvoice> page = pageInvoice(pageNum, pageSize, query);
        Map<Long, String> names = new HashMap<>();
        List<PartnerInvoiceBriefDTO> rows = new ArrayList<>();
        for (FePartnerInvoice inv : page.getRows()) {
            rows.add(toInvoiceBrief(inv, names));
        }
        return PageResult.of(rows, page.getTotal(), page.getPageNum(), page.getPageSize());
    }

    @Override
    public PageResult<PartnerPaymentBriefDTO> pagePaymentBrief(int pageNum, int pageSize, FePartnerPaymentPlanQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        List<FePartnerInvoice> invoices = invoiceRepository.selectByScope(query.getOwnerId(), query.getDeptId());
        Map<Long, FePartnerPaymentPlan> firstByInvoice = firstRequestByInvoice(
                paymentRepository.selectByScope(query.getOwnerId(), query.getDeptId()));
        LocalDate today = LocalDate.now();
        Map<Long, String> names = new HashMap<>();
        List<PartnerPaymentBriefDTO> all = new ArrayList<>();
        for (FePartnerInvoice inv : invoices) {
            if (!PartnerInvoiceStatusEnum.POSTED.getCode().equals(inv.getStatus())
                    && !PartnerInvoiceStatusEnum.PAID.getCode().equals(inv.getStatus())) {
                continue;
            }
            if (query.getInvoiceId() != null && !query.getInvoiceId().equals(inv.getId())) {
                continue;
            }
            if (query.getPartnerId() != null && !query.getPartnerId().equals(inv.getPartnerId())) {
                continue;
            }
            FePartnerPaymentPlan req = firstByInvoice.get(inv.getId());
            if (StringUtils.isNotBlank(query.getMethod())
                    && (req == null || !query.getMethod().equals(req.getMethod()))) {
                continue;
            }
            PartnerPaymentBriefDTO dto = toPaymentBrief(inv, req, today, names);
            if (StringUtils.isNotBlank(query.getStatus()) && !query.getStatus().equals(dto.getStatus())) {
                continue;
            }
            all.add(dto);
        }
        return manualPage(all, pn, ps);
    }

    @Override
    public PartnerPaymentBriefDTO detailPaymentBrief(Long id) {
        FePartnerPaymentPlan request = paymentRepository.selectById(id);
        Map<Long, String> names = new HashMap<>();
        if (request != null) {
            PartnerDocScopeGuard.assertScope(request.getId(), request.getOwnerId(), request.getDeptId(), "付款申请");
            FePartnerInvoice invoice = invoiceRepository.selectById(request.getInvoiceId());
            return toPaymentBrief(invoice, request, LocalDate.now(), names);
        }
        FePartnerInvoice invoice = invoiceRepository.selectById(id);
        if (invoice == null) {
            throw new ServiceException("付款记录不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(invoice.getId(), invoice.getOwnerId(), invoice.getDeptId(), "发票");
        if (!PartnerInvoiceStatusEnum.POSTED.getCode().equals(invoice.getStatus())
                && !PartnerInvoiceStatusEnum.PAID.getCode().equals(invoice.getStatus())) {
            throw new ServiceException("该发票尚无付款计划");
        }
        // 与列表投影同口径：有申请取最新一条（selectByInvoiceId 已按最新在前），无申请才是 planned
        List<FePartnerPaymentPlan> requests = paymentRepository.selectByInvoiceId(invoice.getId());
        FePartnerPaymentPlan latest = requests.isEmpty() ? null : requests.get(0);
        return toPaymentBrief(invoice, latest, LocalDate.now(), names);
    }

    // ==================== 私有辅助 ====================

    private FePartnerSettlementPo requirePo(Long id) {
        FePartnerSettlementPo po = poRepository.selectById(id);
        if (po == null) {
            throw new ServiceException("结算采购订单不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(po.getId(), po.getOwnerId(), po.getDeptId(), "结算采购订单");
        return po;
    }

    private FePartnerSettlementReceipt requireReceipt(Long id) {
        FePartnerSettlementReceipt receipt = receiptRepository.selectById(id);
        if (receipt == null) {
            throw new ServiceException("结算收货单不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(receipt.getId(), receipt.getOwnerId(), receipt.getDeptId(), "结算收货单");
        return receipt;
    }

    private FePartnerInvoice requireInvoice(Long id) {
        FePartnerInvoice invoice = invoiceRepository.selectById(id);
        if (invoice == null) {
            throw new ServiceException("发票不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(invoice.getId(), invoice.getOwnerId(), invoice.getDeptId(), "发票");
        return invoice;
    }

    private FePartnerPaymentPlan requirePayment(Long id) {
        FePartnerPaymentPlan request = paymentRepository.selectById(id);
        if (request == null) {
            throw new ServiceException("付款申请不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(request.getId(), request.getOwnerId(), request.getDeptId(), "付款申请");
        return request;
    }

    private FePartnerSettlementPo requireReferencePo(String poNo) {
        String trimmed = poNo == null ? "" : poNo.trim();
        FePartnerSettlementPo po = trimmed.isEmpty() ? null : poRepository.selectByPoNo(trimmed);
        if (po == null) {
            throw new ServiceException("关联 PO " + poNo + " 不存在");
        }
        return po;
    }

    private FePartnerSettlementReceipt requireReferenceReceipt(String receiptNo) {
        String trimmed = receiptNo == null ? "" : receiptNo.trim();
        FePartnerSettlementReceipt receipt = trimmed.isEmpty() ? null : receiptRepository.selectByReceiptNo(trimmed);
        if (receipt == null) {
            throw new ServiceException("收货单 " + receiptNo + " 不存在");
        }
        return receipt;
    }

    private void assertVersion(Integer current, Integer incoming) {
        if (incoming == null || !incoming.equals(current)) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private void validateReferenceNumbers(BigDecimal qty, BigDecimal unitPrice, String qtyMsg, String priceMsg) {
        if (qty != null && qty.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(qtyMsg);
        }
        if (unitPrice != null && unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(priceMsg);
        }
    }

    private BigDecimal requireTaxRate(BigDecimal taxRate) {
        if (taxRate == null) {
            throw new ServiceException("请填写税率");
        }
        return taxRate;
    }

    private BigDecimal resolveUnitPrice(BigDecimal unitPrice, BigDecimal price) {
        BigDecimal value = unitPrice != null ? unitPrice : price;
        return value == null ? BigDecimal.ZERO : value;
    }

    private String resolvePaymentMethod(String method, String plan) {
        if (StringUtils.isNotBlank(method)) {
            if (!PartnerPaymentMethodEnum.isValid(method)) {
                throw new ServiceException("付款方式不正确");
            }
            return method;
        }
        if (StringUtils.isNotBlank(plan) && PartnerPaymentMethodEnum.isValid(plan)) {
            return plan;
        }
        return PartnerPaymentMethodEnum.CASH.getCode();
    }

    private ObjectNode approvalStep(String stage, String operator, String at, String opinion) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("stage", stage);
        node.put("operator", operator);
        node.put("at", at);
        node.put("opinion", opinion);
        return node;
    }

    private ArrayNode readArray(String json) {
        if (StringUtils.isBlank(json)) {
            return objectMapper.createArrayNode();
        }
        try {
            tools.jackson.databind.JsonNode node = objectMapper.readTree(json);
            if (node != null && node.isArray()) {
                return (ArrayNode) node;
            }
        } catch (Exception e) {
            log.warn("[伙伴·结算] JSON 数组解析失败，按空数组兜底: {}", e.getMessage());
        }
        return objectMapper.createArrayNode();
    }

    private Map<Long, FePartnerPaymentPlan> firstRequestByInvoice(List<FePartnerPaymentPlan> payments) {
        Map<Long, FePartnerPaymentPlan> map = new HashMap<>();
        for (FePartnerPaymentPlan req : payments) {
            map.putIfAbsent(req.getInvoiceId(), req);
        }
        return map;
    }

    private PartnerInvoiceBriefDTO toInvoiceBrief(FePartnerInvoice inv, Map<Long, String> names) {
        FePartnerSettlementPo po = poRepository.selectByPoNo(inv.getPoNo());
        FePartnerSettlementReceipt receipt = receiptRepository.selectByReceiptNo(inv.getReceiptNo());
        PartnerMatchResultDTO match = SettlementCalc.match(inv, po, receipt);
        PartnerInvoiceBriefDTO dto = new PartnerInvoiceBriefDTO();
        dto.setId(String.valueOf(inv.getId()));
        dto.setInvNo(inv.getInvoiceNo());
        dto.setRecNo(inv.getReceiptNo());
        dto.setSupplier(resolvePartnerName(names, inv.getPartnerId()));
        dto.setAmount(SettlementCalc.amountWithTax(inv));
        dto.setTaxRate(inv.getTaxRate());
        dto.setStatus(bridgeInvoiceStatus(inv.getStatus()));
        dto.setPoOk(match.getPriceDiff().compareTo(BigDecimal.ZERO) == 0
                && match.getTaxDiff().compareTo(BigDecimal.ZERO) == 0);
        dto.setReceiptOk(match.getQtyDiff().compareTo(BigDecimal.ZERO) == 0);
        dto.setInvoiceOk(!Boolean.TRUE.equals(match.getHasDiff()));
        return dto;
    }

    private PartnerPaymentBriefDTO toPaymentBrief(FePartnerInvoice invoice, FePartnerPaymentPlan request,
                                                  LocalDate today, Map<Long, String> names) {
        PartnerPaymentBriefDTO dto = new PartnerPaymentBriefDTO();
        Long partnerId = request != null ? request.getPartnerId() : (invoice == null ? null : invoice.getPartnerId());
        dto.setSupplier(resolvePartnerName(names, partnerId));
        if (request != null) {
            dto.setId(String.valueOf(request.getId()));
            dto.setAmount(request.getAmount());
            dto.setStatus(bridgePaymentStatus(request.getStatus()));
        } else {
            dto.setId(String.valueOf(invoice.getId()));
            dto.setAmount(SettlementCalc.netPayable(invoice));
            dto.setStatus("planned");
        }
        dto.setPayNo("PAY" + dto.getId());
        if (invoice != null) {
            dto.setDueDate(SettlementCalc.dueDateOf(invoice));
            dto.setTerms("月结" + (invoice.getTermDays() == null ? 0 : invoice.getTermDays()));
        } else {
            dto.setDueDate("");
            dto.setTerms("月结0");
        }
        return dto;
    }

    private String bridgeInvoiceStatus(String status) {
        if (PartnerInvoiceStatusEnum.PENDING.getCode().equals(status)) {
            return "registered";
        }
        if (PartnerInvoiceStatusEnum.MATCHED.getCode().equals(status)
                || PartnerInvoiceStatusEnum.POSTED.getCode().equals(status)
                || PartnerInvoiceStatusEnum.PAID.getCode().equals(status)) {
            return "matched";
        }
        return "mismatched";
    }

    private String bridgePaymentStatus(String status) {
        if (PartnerPaymentStatusEnum.APPROVING.getCode().equals(status)) {
            return "applied";
        }
        if (PartnerPaymentStatusEnum.APPROVED.getCode().equals(status)) {
            return "approved";
        }
        return "paid";
    }

    private String resolvePartnerName(Map<Long, String> names, Long partnerId) {
        if (partnerId == null) {
            return "";
        }
        if (names.containsKey(partnerId)) {
            return names.get(partnerId);
        }
        FePartner partner = partnerRepository.selectById(partnerId);
        String name;
        if (partner == null) {
            name = String.valueOf(partnerId);
        } else if (StringUtils.isNotBlank(partner.getShortName())) {
            name = partner.getShortName();
        } else {
            name = partner.getName();
        }
        names.put(partnerId, name);
        return name;
    }

    /** 伙伴展示名（申请意见兜底文案用，与 demo partnerName 一致取简称） */
    private String partnerDisplayName(Long partnerId) {
        return resolvePartnerName(new HashMap<>(), partnerId);
    }

    private String defaultApplicant() {
        String nick = PartnerAudit.nickName();
        return StringUtils.isBlank(nick) ? "当前用户" : nick;
    }

    private String genNo(String prefix, int existingCount) {
        return prefix + String.format("%03d", existingCount + 1);
    }

    private String trimNum(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    private String firstNonBlank(String a, String b) {
        return StringUtils.isNotBlank(a) ? a : b;
    }

    private <T> PageResult<T> manualPage(List<T> all, int pageNum, int pageSize) {
        int total = all.size();
        int from = Math.min((pageNum - 1) * pageSize, total);
        int to = Math.min(from + pageSize, total);
        return PageResult.of(new ArrayList<>(all.subList(from, to)), total, pageNum, pageSize);
    }

    private int normalizePageNum(int pageNum) {
        return pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(int pageSize) {
        int size = pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private void fillOwner(FePartnerSettlementPo e, Long ownerId, String ownerName, Long deptId, String deptName) {
        e.setOwnerId(ownerId != null ? ownerId : PartnerAudit.userId());
        e.setDeptId(deptId != null ? deptId : PartnerAudit.deptId());
        e.setOwnerName(StringUtils.isNotBlank(ownerName) ? ownerName : PartnerAudit.nickName());
        e.setDeptName(StringUtils.isNotBlank(deptName) ? deptName : PartnerAudit.deptName());
    }

    private void fillOwner(FePartnerSettlementReceipt e, Long ownerId, String ownerName, Long deptId, String deptName) {
        e.setOwnerId(ownerId != null ? ownerId : PartnerAudit.userId());
        e.setDeptId(deptId != null ? deptId : PartnerAudit.deptId());
        e.setOwnerName(StringUtils.isNotBlank(ownerName) ? ownerName : PartnerAudit.nickName());
        e.setDeptName(StringUtils.isNotBlank(deptName) ? deptName : PartnerAudit.deptName());
    }

    private void fillOwner(FePartnerInvoice e, Long ownerId, String ownerName, Long deptId, String deptName) {
        e.setOwnerId(ownerId != null ? ownerId : PartnerAudit.userId());
        e.setDeptId(deptId != null ? deptId : PartnerAudit.deptId());
        e.setOwnerName(StringUtils.isNotBlank(ownerName) ? ownerName : PartnerAudit.nickName());
        e.setDeptName(StringUtils.isNotBlank(deptName) ? deptName : PartnerAudit.deptName());
    }

    private void inheritOwner(FePartnerPaymentPlan request, FePartnerInvoice invoice) {
        request.setOwnerId(invoice.getOwnerId());
        request.setOwnerName(invoice.getOwnerName());
        request.setDeptId(invoice.getDeptId());
        request.setDeptName(invoice.getDeptName());
    }

    private void stampCreate(FePartnerSettlementPo e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerSettlementPo e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerSettlementReceipt e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerSettlementReceipt e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerInvoice e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerInvoice e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerPaymentPlan e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPaymentPlan e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}