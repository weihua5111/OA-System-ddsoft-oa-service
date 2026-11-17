package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderLotAwardCmd;
import org.flowengine.partner.procurement.application.cmd.TenderLotOpenCmd;
import org.flowengine.partner.procurement.application.service.FeTenderLotService;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.application.view.LotSummary;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.enums.TenderBidStatusEnum;
import org.flowengine.partner.procurement.domain.model.TenderOpeningItem;
import org.flowengine.partner.procurement.domain.query.FeTenderLotQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderOpeningRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 标段应用服务实现（契约 06 卷 §6.5.1/§6.5.2/§6.5.3）。20261117-chenweihua：只注入 Repository 端口 + 审计支撑。
 * 开标：唱标记录（有效投标）+ 投标转 opened + 项目转 opening + 预建空评标记录；定标：须评标 reported，公示期 3 日。
 * 校验失败经 auditSupport.blocked 先落 blocked 审计再抛业务异常（HTTP 200 + code 500 + msg 原样）。
 */
@Slf4j
@Service("tenderLotService")
@RequiredArgsConstructor
public class FeTenderLotServiceImpl implements FeTenderLotService {

    private final FeTenderLotRepository lotRepository;
    private final FeTenderProjectRepository projectRepository;
    private final FeTenderRegistrationRepository registrationRepository;
    private final FeTenderBidRepository bidRepository;
    private final FeTenderOpeningRepository openingRepository;
    private final FeTenderEvaluationRepository evaluationRepository;
    private final FeTenderAwardRepository awardRepository;
    private final FeTenderSupplierRepository supplierRepository;
    private final ProcurementAuditSupport auditSupport;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderLot> pageLot(int pageNum, int pageSize, FeTenderLotQuery query) {
        return lotRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderLotQuery() : query);
    }

    @Override
    public LotSummary summary(Long lotId) {
        FeTenderLot lot = lotRepository.selectById(lotId);
        if (lot == null) {
            throw new ServiceException("标段不存在");
        }
        int registrationCount = registrationRepository.selectByLotId(lotId).size();
        int bidCount = bidRepository.selectByLotId(lotId).size();
        FeTenderEvaluation evaluation = evaluationRepository.selectByLotId(lotId);
        boolean evaluated = evaluation != null && "reported".equals(evaluation.getStatus());
        FeTenderAward award = awardRepository.selectByLotId(lotId);
        BigDecimal savingAmount = BigDecimal.ZERO;
        if (award != null && award.getAwardAmount() != null && lot.getCap() != null) {
            savingAmount = ProcurementCalc.round2(lot.getCap().subtract(award.getAwardAmount()).max(BigDecimal.ZERO));
        }
        return new LotSummary()
                .setRegistrationCount(registrationCount)
                .setBidCount(bidCount)
                .setEvaluated(evaluated)
                .setAwarded(award != null)
                .setSavingAmount(savingAmount);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createLot(FeTenderLot entity) {
        if (entity == null) {
            throw new ServiceException("标段数据不能为空");
        }
        entity.setCreateBy(PartnerAudit.username());
        entity.setCreateTime(LocalDateTime.now());
        lotRepository.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateLot(FeTenderLot entity) {
        if (entity == null || entity.getId() == null) {
            throw new ServiceException("标段数据不能为空");
        }
        entity.setUpdateBy(PartnerAudit.username());
        entity.setUpdateTime(LocalDateTime.now());
        lotRepository.update(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteLot(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        lotRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderOpening open(TenderLotOpenCmd cmd) {
        Long lotId = cmd == null ? null : cmd.getLotId();
        FeTenderLot lot = lotId == null ? null : lotRepository.selectById(lotId);
        if (lot == null) {
            throw auditSupport.blocked("buyer", "开标", lotId, "标段不存在");
        }
        if (!openingRepository.selectByLotId(lotId).isEmpty()) {
            throw auditSupport.blocked("buyer", "开标", lotId, "该标段已开标");
        }
        List<FeTenderBid> lotBids = new ArrayList<>();
        for (FeTenderBid bid : bidRepository.selectByLotId(lotId)) {
            if (TenderBidStatusEnum.isActive(bid.getStatus())) {
                lotBids.add(bid);
            }
        }
        String now = ProcurementTime.nowTs();
        List<TenderOpeningItem> records = new ArrayList<>();
        for (FeTenderBid bid : lotBids) {
            records.add(new TenderOpeningItem()
                    .setSupplierName(supplierName(bid.getSupplierId()))
                    .setQuoteAmount(bid.getQuoteAmount())
                    .setAt(now));
        }
        FeTenderOpening opening = new FeTenderOpening()
                .setProjectId(lot.getProjectId())
                .setLotId(lotId)
                .setOpenedAt(now)
                .setHost(PartnerAudit.username())
                .setRecords(ProcurementJsonText.writeList(records))
                .setDisqualified("[]");
        opening.setCreateBy(PartnerAudit.username());
        opening.setCreateTime(LocalDateTime.now());
        openingRepository.insert(opening);

        for (FeTenderBid bid : lotBids) {
            bid.setStatus("opened");
            bid.setUpdateBy(PartnerAudit.username());
            bid.setUpdateTime(LocalDateTime.now());
            bidRepository.update(bid);
        }
        lot.setStatus("opening");
        lot.setUpdateBy(PartnerAudit.username());
        lot.setUpdateTime(LocalDateTime.now());
        lotRepository.update(lot);
        advanceProject(lot.getProjectId(), "opening");

        // 开标后预建空评标记录（committee/scores/deviations 空），供后续抽取专家（契约 P6）
        if (evaluationRepository.selectByLotId(lotId) == null) {
            FeTenderEvaluation evaluation = new FeTenderEvaluation()
                    .setProjectId(lot.getProjectId())
                    .setLotId(lotId)
                    .setMethod(lot.getEvalMethod())
                    .setWeights(lot.getWeights())
                    .setCommittee("[]")
                    .setScores("[]")
                    .setDeviations("[]")
                    .setStatus("reviewing");
            evaluation.setCreateBy(PartnerAudit.username());
            evaluation.setCreateTime(LocalDateTime.now());
            evaluationRepository.insert(evaluation);
        }
        auditSupport.record("buyer", "开标", String.valueOf(lotId), "success");
        return opening;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderAward award(TenderLotAwardCmd cmd) {
        Long lotId = cmd == null ? null : cmd.getLotId();
        FeTenderLot lot = lotId == null ? null : lotRepository.selectById(lotId);
        if (lot == null) {
            throw auditSupport.blocked("buyer", "定标", lotId, "标段不存在");
        }
        FeTenderEvaluation evaluation = evaluationRepository.selectByLotId(lotId);
        if (evaluation == null || !"reported".equals(evaluation.getStatus())) {
            throw auditSupport.blocked("buyer", "定标", lotId, "评标报告未出具，不能定标");
        }
        BigDecimal amount = cmd.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw auditSupport.blocked("buyer", "定标", lotId, "中标金额必须大于 0");
        }
        Long winnerId = cmd.getWinnerId();
        BigDecimal awardAmount = ProcurementCalc.round2(amount);
        String now = ProcurementTime.nowTs();
        FeTenderAward award = awardRepository.selectByLotId(lotId);
        boolean isNew = award == null;
        if (isNew) {
            award = new FeTenderAward();
            award.setObjections("[]");
        }
        award.setProjectId(lot.getProjectId());
        award.setLotId(lotId);
        award.setWinnerId(winnerId);
        award.setSupplierName(supplierName(winnerId));
        award.setAwardAmount(awardAmount);
        award.setApprovedBy(PartnerAudit.username());
        award.setApprovedAt(now);
        award.setPublicityStart(ProcurementTime.today());
        award.setPublicityEnd(ProcurementTime.plusDays(ProcurementCalc.PUBLICITY_MIN_DAYS));
        award.setStatus("publicity");
        if (isNew) {
            award.setCreateBy(PartnerAudit.username());
            award.setCreateTime(LocalDateTime.now());
            awardRepository.insert(award);
        } else {
            award.setUpdateBy(PartnerAudit.username());
            award.setUpdateTime(LocalDateTime.now());
            awardRepository.update(award);
        }
        lot.setWinnerId(winnerId);
        lot.setAwardAmount(awardAmount);
        lot.setStatus("publicity");
        lot.setUpdateBy(PartnerAudit.username());
        lot.setUpdateTime(LocalDateTime.now());
        lotRepository.update(lot);
        advanceProject(lot.getProjectId(), "publicity");
        auditSupport.record("buyer", "定标", String.valueOf(lotId), "success");
        return award;
    }

    // ==================== 内部工具 ====================

    private void advanceProject(Long projectId, String status) {
        if (projectId == null) {
            return;
        }
        FeTenderProject project = projectRepository.selectById(projectId);
        if (project != null) {
            project.setStatus(status);
            project.setUpdateBy(PartnerAudit.username());
            project.setUpdateTime(LocalDateTime.now());
            projectRepository.update(project);
        }
    }

    private String supplierName(Long supplierId) {
        if (supplierId == null) {
            return "";
        }
        FeTenderSupplier supplier = supplierRepository.selectById(supplierId);
        return supplier != null && supplier.getName() != null ? supplier.getName() : String.valueOf(supplierId);
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}