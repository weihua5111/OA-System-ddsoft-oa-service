package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderRegistrationApplyCmd;
import org.flowengine.partner.procurement.application.cmd.TenderRegistrationQualifyCmd;
import org.flowengine.partner.procurement.application.service.FeTenderRegistrationService;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.query.FeTenderRegistrationQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderDepositRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * 投标报名应用服务实现（契约 06 卷 §6.5.1/§6.5.2）。20261117-chenweihua：只注入 Repository 端口 + 审计支撑。
 * 报名校验序：标段→项目→供应商→黑名单→品类准入→报名截止→重复；成功生成报名 + 保证金待缴记录。
 * 资格审查：通过 qualified + 补建投标草稿（version 0，已有不重复）；不通过 rejected + 理由（必填）。
 */
@Slf4j
@Service("tenderRegistrationService")
@RequiredArgsConstructor
public class FeTenderRegistrationServiceImpl implements FeTenderRegistrationService {

    private final FeTenderRegistrationRepository registrationRepository;
    private final FeTenderLotRepository lotRepository;
    private final FeTenderProjectRepository projectRepository;
    private final FeTenderSupplierRepository supplierRepository;
    private final FeTenderDepositRepository depositRepository;
    private final FeTenderBidRepository bidRepository;
    private final ProcurementAuditSupport auditSupport;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderRegistration> pageRegistration(int pageNum, int pageSize, FeTenderRegistrationQuery query) {
        return registrationRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderRegistrationQuery() : query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderRegistration apply(TenderRegistrationApplyCmd cmd) {
        Long lotId = cmd == null ? null : cmd.getLotId();
        Long supplierId = cmd == null ? null : cmd.getSupplierId();
        FeTenderLot lot = lotId == null ? null : lotRepository.selectById(lotId);
        if (lot == null) {
            throw auditSupport.blocked("supplier", "报名", lotId, "标段不存在");
        }
        FeTenderProject project = projectRepository.selectById(lot.getProjectId());
        if (project == null) {
            throw auditSupport.blocked("supplier", "报名", lotId, "项目数据不完整");
        }
        FeTenderSupplier supplier = supplierId == null ? null : supplierRepository.selectById(supplierId);
        if (supplier == null) {
            throw auditSupport.blocked("supplier", "报名", lotId, "供应商不存在");
        }
        if (Boolean.TRUE.equals(supplier.getBlacklisted())) {
            throw auditSupport.blocked("supplier", "报名", lotId, "该供应商在风险黑名单内，不能报名");
        }
        List<String> categories = ProcurementJsonText.readList(supplier.getCategories(), String[].class);
        if (!categories.contains(project.getCategory())) {
            throw auditSupport.blocked("supplier", "报名", lotId, "不覆盖该项目的品类准入范围");
        }
        if (ProcurementTime.isPast(lot.getRegisterDeadline())) {
            throw auditSupport.blocked("supplier", "报名", lotId, "已过报名截止时间，不能报名");
        }
        if (!registrationRepository.selectByLotIdAndSupplierId(lotId, supplierId).isEmpty()) {
            throw auditSupport.blocked("supplier", "报名", lotId, "已报名该标段，请勿重复提交");
        }
        FeTenderRegistration registration = new FeTenderRegistration()
                .setProjectId(project.getId())
                .setLotId(lotId)
                .setSupplierId(supplierId)
                .setAppliedAt(ProcurementTime.nowTs())
                .setStatus("applied")
                .setChannel("public")
                .setDocuments(ProcurementJsonText.writeList(Arrays.asList("营业执照.pdf", "资质证书.pdf")));
        registration.setCreateBy(PartnerAudit.username());
        registration.setCreateTime(LocalDateTime.now());
        registrationRepository.insert(registration);

        FeTenderDeposit deposit = new FeTenderDeposit()
                .setRegistrationId(registration.getId())
                .setMethod("transfer")
                .setAmount(BigDecimal.ZERO)
                .setCapRatio(BigDecimal.ZERO)
                .setInterest(BigDecimal.ZERO)
                .setStatus("unpaid");
        deposit.setCreateBy(PartnerAudit.username());
        deposit.setCreateTime(LocalDateTime.now());
        depositRepository.insert(deposit);

        registration.setDepositId(deposit.getId());
        registration.setUpdateBy(PartnerAudit.username());
        registration.setUpdateTime(LocalDateTime.now());
        registrationRepository.update(registration);
        auditSupport.record("supplier", "报名", String.valueOf(lotId), "success");
        return registration;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderRegistration qualify(TenderRegistrationQualifyCmd cmd) {
        Long id = cmd == null ? null : cmd.getId();
        FeTenderRegistration registration = id == null ? null : registrationRepository.selectById(id);
        if (registration == null) {
            throw auditSupport.blocked("buyer", "资格审查", id, "报名记录不存在");
        }
        boolean passed = Boolean.TRUE.equals(cmd.getPassed());
        String reason = cmd.getReason();
        if (!passed && StringUtils.isBlank(reason)) {
            throw auditSupport.blocked("buyer", "资格审查", id, "资格不通过必须写明理由");
        }
        if (passed) {
            registration.setStatus("qualified");
            registration.setQualifyResult(StringUtils.isNotBlank(reason) ? reason : "资质齐全，符合品类准入要求");
            registration.setRejectReason(null);
            ensureBidDraft(registration);
        } else {
            registration.setStatus("rejected");
            registration.setRejectReason(reason);
            registration.setQualifyResult(null);
        }
        registration.setUpdateBy(PartnerAudit.username());
        registration.setUpdateTime(LocalDateTime.now());
        registrationRepository.update(registration);
        auditSupport.record("buyer", "资格审查", String.valueOf(id), "success");
        return registration;
    }

    // ==================== 内部工具 ====================

    /** 资格通过后补建投标草稿（合格报名必有投标记录，已有不重复创建；version 0） */
    private void ensureBidDraft(FeTenderRegistration registration) {
        if (!bidRepository.selectByRegistrationId(registration.getId()).isEmpty()) {
            return;
        }
        FeTenderBid bid = new FeTenderBid()
                .setRegistrationId(registration.getId())
                .setProjectId(registration.getProjectId())
                .setLotId(registration.getLotId())
                .setSupplierId(registration.getSupplierId())
                .setTechFile("")
                .setBizFile("")
                .setVersion(0)
                .setStatus("draft")
                .setQuoteAmount(BigDecimal.ZERO)
                .setClarifications("[]");
        bid.setCreateBy(PartnerAudit.username());
        bid.setCreateTime(LocalDateTime.now());
        bidRepository.insert(bid);
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}