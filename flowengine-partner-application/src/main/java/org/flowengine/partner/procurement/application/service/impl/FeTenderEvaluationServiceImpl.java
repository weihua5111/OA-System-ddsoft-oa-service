package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderEvaluationReportCmd;
import org.flowengine.partner.procurement.application.cmd.TenderEvaluationScoreCmd;
import org.flowengine.partner.procurement.application.service.FeTenderEvaluationService;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.model.TenderCommitteeMember;
import org.flowengine.partner.procurement.domain.model.TenderEvalScore;
import org.flowengine.partner.procurement.domain.model.TenderScoreDeviation;
import org.flowengine.partner.procurement.domain.query.FeTenderEvaluationQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * 评标应用服务实现（契约 06 卷 §6.5.1/§6.5.2）。20261117-chenweihua：只注入 Repository 端口 + 审计支撑。
 * 打分：委员会成员校验 → 加权总分（2 位）→ 按 expertId+bidId upsert → 偏离度（>0.08 notice/>0.15 warn，3 位）按 expertId upsert。
 * 报告：每评委×每投标都打分才允许；推荐最高总分候选人；评标/标段/项目转 reported/awarding。
 */
@Slf4j
@Service("tenderEvaluationService")
@RequiredArgsConstructor
public class FeTenderEvaluationServiceImpl implements FeTenderEvaluationService {

    private final FeTenderEvaluationRepository evaluationRepository;
    private final FeTenderLotRepository lotRepository;
    private final FeTenderProjectRepository projectRepository;
    private final FeTenderBidRepository bidRepository;
    private final FeTenderSupplierRepository supplierRepository;
    private final ProcurementAuditSupport auditSupport;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderEvaluation> pageEvaluation(int pageNum, int pageSize, FeTenderEvaluationQuery query) {
        return evaluationRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderEvaluationQuery() : query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TenderEvalScore score(TenderEvaluationScoreCmd cmd) {
        Long evaluationId = cmd == null ? null : cmd.getEvaluationId();
        FeTenderEvaluation evaluation = evaluationId == null ? null : evaluationRepository.selectById(evaluationId);
        if (evaluation == null) {
            throw auditSupport.blocked("expert", "评审打分", evaluationId, "评标记录不存在");
        }
        String expertId = cmd.getExpertId() == null ? null : String.valueOf(cmd.getExpertId());
        List<TenderCommitteeMember> committee = ProcurementJsonText.readList(evaluation.getCommittee(), TenderCommitteeMember[].class);
        boolean inCommittee = expertId != null && committee.stream().anyMatch(m -> expertId.equals(m.getExpertId()));
        if (!inCommittee) {
            throw auditSupport.blocked("expert", "评审打分", evaluationId, "您不在本标段的评标委员会中");
        }
        if ("reported".equals(evaluation.getStatus())) {
            throw auditSupport.blocked("expert", "评审打分", evaluationId, "评标报告已出具，不能再打分");
        }
        String bidId = cmd.getBidId() == null ? null : String.valueOf(cmd.getBidId());
        BigDecimal total = ProcurementCalc.scoreTotal(cmd.getPrice(), cmd.getTech(), cmd.getCommercial(),
                cmd.getDelivery(), evaluation.getWeights());
        TenderEvalScore score = new TenderEvalScore()
                .setExpertId(expertId)
                .setBidId(bidId)
                .setPrice(cmd.getPrice())
                .setTech(cmd.getTech())
                .setCommercial(cmd.getCommercial())
                .setDelivery(cmd.getDelivery())
                .setTotal(total);
        List<TenderEvalScore> scores = ProcurementJsonText.readList(evaluation.getScores(), TenderEvalScore[].class);
        upsertScore(scores, score);
        evaluation.setStatus("scored");

        BigDecimal avg = averageTotal(scores);
        BigDecimal rawDeviation = ProcurementCalc.deviationRaw(total, avg);
        String level = ProcurementCalc.deviationLevel(rawDeviation);
        List<TenderScoreDeviation> deviations = ProcurementJsonText.readList(evaluation.getDeviations(), TenderScoreDeviation[].class);
        if (level != null) {
            TenderScoreDeviation deviation = new TenderScoreDeviation()
                    .setExpertId(expertId)
                    .setField("total")
                    .setDeviation(ProcurementCalc.round3(rawDeviation))
                    .setLevel(level);
            upsertDeviation(deviations, deviation);
        }
        evaluation.setScores(ProcurementJsonText.writeList(scores));
        evaluation.setDeviations(ProcurementJsonText.writeList(deviations));
        evaluation.setUpdateBy(PartnerAudit.username());
        evaluation.setUpdateTime(LocalDateTime.now());
        evaluationRepository.update(evaluation);
        auditSupport.record("expert", "评审打分", String.valueOf(evaluationId), "success");
        return score;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderEvaluation report(TenderEvaluationReportCmd cmd) {
        Long evaluationId = cmd == null ? null : cmd.getEvaluationId();
        FeTenderEvaluation evaluation = evaluationId == null ? null : evaluationRepository.selectById(evaluationId);
        if (evaluation == null) {
            throw auditSupport.blocked("buyer", "出具报告", evaluationId, "评标记录不存在");
        }
        FeTenderLot lot = lotRepository.selectById(evaluation.getLotId());
        if (lot == null) {
            throw auditSupport.blocked("buyer", "出具报告", evaluationId, "标段数据不完整");
        }
        List<FeTenderBid> lotBids = bidRepository.selectByLotId(evaluation.getLotId());
        List<TenderCommitteeMember> committee = ProcurementJsonText.readList(evaluation.getCommittee(), TenderCommitteeMember[].class);
        List<TenderEvalScore> scores = ProcurementJsonText.readList(evaluation.getScores(), TenderEvalScore[].class);
        boolean unfinished = committee.stream().anyMatch(member -> lotBids.stream().anyMatch(bid ->
                scores.stream().noneMatch(s -> member.getExpertId() != null && member.getExpertId().equals(s.getExpertId())
                        && String.valueOf(bid.getId()).equals(s.getBidId()))));
        if (unfinished) {
            throw auditSupport.blocked("buyer", "出具报告", evaluationId, "仍有评委未完成打分，不能出具报告");
        }
        TenderEvalScore best = scores.stream().max(Comparator.comparing(TenderEvalScore::getTotal,
                Comparator.nullsFirst(Comparator.naturalOrder()))).orElse(null);
        FeTenderBid bestBid = null;
        if (best != null) {
            for (FeTenderBid bid : lotBids) {
                if (String.valueOf(bid.getId()).equals(best.getBidId())) {
                    bestBid = bid;
                    break;
                }
            }
        }
        String candidate = bestBid != null ? "：" + supplierName(bestBid.getSupplierId()) : "";
        String bestTotal = best != null && best.getTotal() != null ? best.getTotal().toPlainString() : "0";
        evaluation.setReport("本标段共 " + lotBids.size() + " 份有效投标文件，评标委员会 " + committee.size()
                + " 人，推荐第 1 候选人" + candidate + "，得分 " + bestTotal + "。");
        evaluation.setStatus("reported");
        evaluation.setUpdateBy(PartnerAudit.username());
        evaluation.setUpdateTime(LocalDateTime.now());
        evaluationRepository.update(evaluation);

        lot.setStatus("awarding");
        lot.setUpdateBy(PartnerAudit.username());
        lot.setUpdateTime(LocalDateTime.now());
        lotRepository.update(lot);
        advanceProject(evaluation.getProjectId(), "awarding");
        auditSupport.record("buyer", "出具报告", String.valueOf(evaluationId), "success");
        return evaluation;
    }

    // ==================== 内部工具 ====================

    private static void upsertScore(List<TenderEvalScore> scores, TenderEvalScore score) {
        for (int i = 0; i < scores.size(); i++) {
            TenderEvalScore existing = scores.get(i);
            if (score.getExpertId() != null && score.getExpertId().equals(existing.getExpertId())
                    && score.getBidId() != null && score.getBidId().equals(existing.getBidId())) {
                scores.set(i, score);
                return;
            }
        }
        scores.add(score);
    }

    private static void upsertDeviation(List<TenderScoreDeviation> deviations, TenderScoreDeviation deviation) {
        for (int i = 0; i < deviations.size(); i++) {
            if (deviation.getExpertId() != null && deviation.getExpertId().equals(deviations.get(i).getExpertId())) {
                deviations.set(i, deviation);
                return;
            }
        }
        deviations.add(deviation);
    }

    private static BigDecimal averageTotal(List<TenderEvalScore> scores) {
        if (scores.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (TenderEvalScore score : scores) {
            sum = sum.add(score.getTotal() == null ? BigDecimal.ZERO : score.getTotal());
        }
        return sum.divide(BigDecimal.valueOf(scores.size()), 6, RoundingMode.HALF_UP);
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