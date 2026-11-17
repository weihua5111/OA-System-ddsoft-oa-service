package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderExpertDrawCmd;
import org.flowengine.partner.procurement.application.service.FeTenderExpertService;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.view.DrawResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.model.TenderAvoidRecord;
import org.flowengine.partner.procurement.domain.model.TenderCommitteeMember;
import org.flowengine.partner.procurement.domain.query.FeTenderExpertQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderExpertRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 评标专家应用服务实现（契约 06 卷 §6.5.1/§6.5.2/§6.5.3）。20261117-chenweihua：只注入 Repository 端口 + 审计支撑。
 * 抽取判定序：标段存在 → 单数 → ≥5 → 评标预建 → 不重复组建 → 库容 → 种子洗牌 + 回避剔除 → 凑满 count。
 * 先校验委员会人数再给被抽专家 drawCount+1（避免校验失败时浪费更新）；洗牌 Collections.shuffle(seed) 可复现。
 */
@Slf4j
@Service("tenderExpertService")
@RequiredArgsConstructor
public class FeTenderExpertServiceImpl implements FeTenderExpertService {

    private final FeTenderExpertRepository expertRepository;
    private final FeTenderEvaluationRepository evaluationRepository;
    private final FeTenderLotRepository lotRepository;
    private final FeTenderProjectRepository projectRepository;
    private final FeTenderBidRepository bidRepository;
    private final ProcurementAuditSupport auditSupport;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderExpert> pageExpert(int pageNum, int pageSize, FeTenderExpertQuery query) {
        return expertRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderExpertQuery() : query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createExpert(FeTenderExpert entity) {
        if (entity == null) {
            throw new ServiceException("专家数据不能为空");
        }
        entity.setCreateBy(PartnerAudit.username());
        entity.setCreateTime(LocalDateTime.now());
        expertRepository.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateExpert(FeTenderExpert entity) {
        if (entity == null || entity.getId() == null) {
            throw new ServiceException("专家数据不能为空");
        }
        entity.setUpdateBy(PartnerAudit.username());
        entity.setUpdateTime(LocalDateTime.now());
        expertRepository.update(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteExpert(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        expertRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DrawResult draw(TenderExpertDrawCmd cmd) {
        Long lotId = cmd == null ? null : cmd.getLotId();
        FeTenderLot lot = lotId == null ? null : lotRepository.selectById(lotId);
        if (lot == null) {
            throw auditSupport.blocked("buyer", "抽取专家", lotId, "标段不存在");
        }
        Integer count = cmd.getCount();
        if (count == null || count % 2 == 0) {
            throw auditSupport.blocked("buyer", "抽取专家", lotId, "评标委员会人数必须为单数");
        }
        if (count < ProcurementCalc.COMMITTEE_MIN_SIZE) {
            throw auditSupport.blocked("buyer", "抽取专家", lotId,
                    "评标委员会人数不得少于 " + ProcurementCalc.COMMITTEE_MIN_SIZE + " 人");
        }
        FeTenderEvaluation evaluation = evaluationRepository.selectByLotId(lotId);
        if (evaluation == null) {
            throw auditSupport.blocked("buyer", "抽取专家", lotId, "该标段尚未创建评标记录");
        }
        List<TenderCommitteeMember> existing = ProcurementJsonText.readList(evaluation.getCommittee(), TenderCommitteeMember[].class);
        if (!existing.isEmpty()) {
            throw auditSupport.blocked("buyer", "抽取专家", lotId, "该标段已组建评标委员会");
        }
        List<FeTenderExpert> pool = new ArrayList<>();
        for (FeTenderExpert expert : expertRepository.selectAll()) {
            if (!"disabled".equals(expert.getStatus())) {
                pool.add(expert);
            }
        }
        if (pool.size() < count) {
            throw auditSupport.blocked("buyer", "抽取专家", lotId, "专家库人数不足，无法抽取");
        }

        int seed = cmd.getSeed() == null ? ProcurementCalc.DEFAULT_DRAW_SEED : cmd.getSeed();
        Collections.shuffle(pool, new Random(seed));
        List<String> supplierIds = new ArrayList<>();
        for (FeTenderBid bid : bidRepository.selectByLotId(lotId)) {
            if (bid.getSupplierId() != null) {
                supplierIds.add(String.valueOf(bid.getSupplierId()));
            }
        }
        List<FeTenderExpert> candidates = new ArrayList<>();
        for (FeTenderExpert expert : pool) {
            if (!hitsAvoid(expert, supplierIds)) {
                candidates.add(expert);
            }
        }
        int avoidedCount = pool.size() - candidates.size();
        List<TenderCommitteeMember> committee = new ArrayList<>();
        List<FeTenderExpert> drawn = new ArrayList<>();
        int limit = Math.min(count, candidates.size());
        for (int i = 0; i < limit; i++) {
            FeTenderExpert expert = candidates.get(i);
            committee.add(new TenderCommitteeMember()
                    .setExpertId(String.valueOf(expert.getId()))
                    .setName(expert.getName())
                    .setOrg(expert.getOrg())
                    .setMajor(expert.getMajor())
                    .setRole(committee.isEmpty() ? "chair" : "member")
                    .setAvoided(false));
            drawn.add(expert);
        }
        if (committee.size() != count) {
            throw auditSupport.blocked("buyer", "抽取专家", lotId,
                    "按专业与回避规则仅能抽到 " + committee.size() + " 人，无法组成 " + count + " 人委员会");
        }

        // 校验通过后才累加抽取次数（避免失败路径浪费更新）
        for (FeTenderExpert expert : drawn) {
            expert.setDrawCount((expert.getDrawCount() == null ? 0 : expert.getDrawCount()) + 1);
            expert.setUpdateBy(PartnerAudit.username());
            expert.setUpdateTime(LocalDateTime.now());
            expertRepository.update(expert);
        }
        evaluation.setCommittee(ProcurementJsonText.writeList(committee));
        evaluation.setDrawSeed(seed);
        evaluation.setDrawBatch("DR-" + lotId + "-" + seed);
        evaluation.setStatus("committee_formed");
        evaluation.setUpdateBy(PartnerAudit.username());
        evaluation.setUpdateTime(LocalDateTime.now());
        evaluationRepository.update(evaluation);

        lot.setStatus("evaluating");
        lot.setUpdateBy(PartnerAudit.username());
        lot.setUpdateTime(LocalDateTime.now());
        lotRepository.update(lot);
        advanceProject(lot.getProjectId(), "evaluating");
        auditSupport.record("buyer", "抽取专家", String.valueOf(lotId), "success");

        String message = "已抽取 " + count + " 名专家" + (avoidedCount > 0 ? "，回避 " + avoidedCount + " 人" : "");
        return new DrawResult().setEvaluation(evaluation).setMessage(message);
    }

    // ==================== 内部工具 ====================

    private static boolean hitsAvoid(FeTenderExpert expert, List<String> supplierIds) {
        if (supplierIds.isEmpty()) {
            return false;
        }
        List<TenderAvoidRecord> history = ProcurementJsonText.readList(expert.getAvoidHistory(), TenderAvoidRecord[].class);
        for (TenderAvoidRecord record : history) {
            if (record.getSupplierId() != null && supplierIds.contains(record.getSupplierId())) {
                return true;
            }
        }
        return false;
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