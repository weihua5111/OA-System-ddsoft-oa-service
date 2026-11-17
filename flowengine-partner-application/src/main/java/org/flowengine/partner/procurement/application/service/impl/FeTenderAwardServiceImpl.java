package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderAwardArchiveCmd;
import org.flowengine.partner.procurement.application.cmd.TenderAwardHandoverCmd;
import org.flowengine.partner.procurement.application.cmd.TenderAwardObjectCmd;
import org.flowengine.partner.procurement.application.service.FeTenderAwardService;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.model.TenderAwardHandover;
import org.flowengine.partner.procurement.domain.model.TenderObjection;
import org.flowengine.partner.procurement.domain.query.FeTenderAwardQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定标与公示应用服务实现（契约 06 卷 §6.5.1/§6.5.2）。20261117-chenweihua：只注入 Repository 端口 + 审计支撑。
 * 异议受理（supervisor）：理由必填 → objections 追加 → objected；公示归档（buyer）：有异议禁归档 → 标段/项目 awarded。
 * 移交合同/订单只回传草稿 id（HT-/PO-{lotId}-01），不写合同/订单既有模块；合同移交同时归档，订单移交不改状态。
 */
@Slf4j
@Service("tenderAwardService")
@RequiredArgsConstructor
public class FeTenderAwardServiceImpl implements FeTenderAwardService {

    private final FeTenderAwardRepository awardRepository;
    private final FeTenderLotRepository lotRepository;
    private final FeTenderProjectRepository projectRepository;
    private final ProcurementAuditSupport auditSupport;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderAward> pageAward(int pageNum, int pageSize, FeTenderAwardQuery query) {
        return awardRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderAwardQuery() : query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderAward object(TenderAwardObjectCmd cmd) {
        Long awardId = cmd == null ? null : cmd.getAwardId();
        FeTenderAward award = awardId == null ? null : awardRepository.selectById(awardId);
        if (award == null) {
            throw auditSupport.blocked("supervisor", "异议受理", awardId, "定标记录不存在");
        }
        String reason = cmd.getReason();
        if (StringUtils.isBlank(reason)) {
            throw auditSupport.blocked("supervisor", "异议受理", awardId, "异议必须写明理由");
        }
        List<TenderObjection> objections = ProcurementJsonText.readList(award.getObjections(), TenderObjection[].class);
        objections.add(new TenderObjection().setAt(ProcurementTime.nowTs()).setReason(reason));
        award.setObjections(ProcurementJsonText.writeList(objections));
        award.setStatus("objected");
        award.setUpdateBy(PartnerAudit.username());
        award.setUpdateTime(LocalDateTime.now());
        awardRepository.update(award);
        auditSupport.record("supervisor", "异议受理", String.valueOf(awardId), "success");
        return award;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderAward archive(TenderAwardArchiveCmd cmd) {
        Long awardId = cmd == null ? null : cmd.getAwardId();
        FeTenderAward award = awardId == null ? null : awardRepository.selectById(awardId);
        if (award == null) {
            throw auditSupport.blocked("buyer", "公示归档", awardId, "定标记录不存在");
        }
        if ("objected".equals(award.getStatus())) {
            throw auditSupport.blocked("buyer", "公示归档", awardId, "存在未处理的异议，不能归档");
        }
        award.setStatus("archived");
        award.setUpdateBy(PartnerAudit.username());
        award.setUpdateTime(LocalDateTime.now());
        awardRepository.update(award);
        advanceLot(award.getLotId(), "awarded");
        advanceProject(award.getProjectId(), "awarded");
        auditSupport.record("buyer", "公示归档", String.valueOf(awardId), "success");
        return award;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderAward handoverContract(TenderAwardHandoverCmd cmd) {
        Long lotId = cmd == null ? null : cmd.getLotId();
        FeTenderAward award = lotId == null ? null : awardRepository.selectByLotId(lotId);
        if (award == null) {
            throw auditSupport.blocked("buyer", "移交合同", lotId, "定标记录不存在");
        }
        TenderAwardHandover handover = ensureHandover(award);
        handover.setContractId("HT-" + lotId + "-01");
        award.setStatus("archived");
        award.setUpdateBy(PartnerAudit.username());
        award.setUpdateTime(LocalDateTime.now());
        awardRepository.update(award);
        auditSupport.record("buyer", "移交合同", String.valueOf(lotId), "success");
        return award;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderAward handoverOrder(TenderAwardHandoverCmd cmd) {
        Long lotId = cmd == null ? null : cmd.getLotId();
        FeTenderAward award = lotId == null ? null : awardRepository.selectByLotId(lotId);
        if (award == null) {
            throw auditSupport.blocked("buyer", "移交订单", lotId, "定标记录不存在");
        }
        TenderAwardHandover handover = ensureHandover(award);
        handover.setOrderId("PO-" + lotId + "-01");
        award.setUpdateBy(PartnerAudit.username());
        award.setUpdateTime(LocalDateTime.now());
        awardRepository.update(award);
        auditSupport.record("buyer", "移交订单", String.valueOf(lotId), "success");
        return award;
    }

    // ==================== 内部工具 ====================

    private static TenderAwardHandover ensureHandover(FeTenderAward award) {
        TenderAwardHandover handover = award.getHandover();
        if (handover == null) {
            handover = new TenderAwardHandover().setAt(ProcurementTime.nowTs());
            award.setHandover(handover);
        }
        return handover;
    }

    private void advanceLot(Long lotId, String status) {
        if (lotId == null) {
            return;
        }
        FeTenderLot lot = lotRepository.selectById(lotId);
        if (lot != null) {
            lot.setStatus(status);
            lot.setUpdateBy(PartnerAudit.username());
            lot.setUpdateTime(LocalDateTime.now());
            lotRepository.update(lot);
        }
    }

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

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}