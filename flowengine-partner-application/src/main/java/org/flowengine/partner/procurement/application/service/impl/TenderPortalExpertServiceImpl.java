package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.TenderPortalExpertService;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.support.ProcurementPageSupport;
import org.flowengine.partner.procurement.application.support.ProcurementTodoSupport;
import org.flowengine.partner.procurement.application.view.BidOption;
import org.flowengine.partner.procurement.application.view.EvalOverview;
import org.flowengine.partner.procurement.application.view.ExpertAssignment;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.enums.TenderEvalMethodEnum;
import org.flowengine.partner.procurement.domain.model.TenderCommitteeMember;
import org.flowengine.partner.procurement.domain.model.TenderEvalScore;
import org.flowengine.partner.procurement.domain.model.TenderScoreDeviation;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 专家/评委工作台只读服务实现（契约 06 卷 §6.6）。20261117-chenweihua：只注入 Repository 端口 + 待办支撑；
 * 按委员会成员身份服务端过滤；overview/bid-options 非本人委员会 → 空（不泄露他人评审）；
 * 打分匿名编号「投标人 {bidId尾3位}」；权重文案 = 价格/技术/商务/交期 百分比。
 */
@Slf4j
@Service("tenderPortalExpertService")
@RequiredArgsConstructor
public class TenderPortalExpertServiceImpl implements TenderPortalExpertService {

    private final FeTenderEvaluationRepository evaluationRepository;
    private final FeTenderLotRepository lotRepository;
    private final FeTenderProjectRepository projectRepository;
    private final FeTenderBidRepository bidRepository;
    private final ProcurementTodoSupport todoSupport;

    @Override
    public PageResult<ExpertAssignment> assignments(int pageNum, int pageSize, Long expertId) {
        List<ExpertAssignment> list = new ArrayList<>();
        if (expertId != null) {
            String expertIdStr = String.valueOf(expertId);
            Map<Long, FeTenderProject> projects = projectMap();
            Map<Long, FeTenderLot> lots = lotMap();
            for (FeTenderEvaluation e : evaluationRepository.selectAll()) {
                List<TenderCommitteeMember> committee =
                        ProcurementJsonText.readList(e.getCommittee(), TenderCommitteeMember[].class);
                TenderCommitteeMember member = committee.stream()
                        .filter(c -> expertIdStr.equals(c.getExpertId())).findFirst().orElse(null);
                if (member == null) {
                    continue;
                }
                FeTenderProject project = projects.get(e.getProjectId());
                FeTenderLot lot = lots.get(e.getLotId());
                int scored = (int) ProcurementJsonText.readList(e.getScores(), TenderEvalScore[].class).stream()
                        .filter(s -> expertIdStr.equals(s.getExpertId())).count();
                int deviations = (int) ProcurementJsonText.readList(e.getDeviations(), TenderScoreDeviation[].class).stream()
                        .filter(d -> expertIdStr.equals(d.getExpertId())).count();
                int totalBids = bidRepository.selectByLotId(e.getLotId()).size();
                list.add(new ExpertAssignment()
                        .setEvaluationId(String.valueOf(e.getId()))
                        .setProjectName(project == null ? "" : nz(project.getName()))
                        .setLotTitle(lot == null ? "" : nz(lot.getTitle()))
                        .setMethod(TenderEvalMethodEnum.labelOf(e.getMethod()))
                        .setRole("chair".equals(member.getRole()) ? "主任委员" : "评委")
                        .setStatus(e.getStatus())
                        .setScored(scored)
                        .setTotalBids(totalBids)
                        .setReport(nz(e.getReport()))
                        .setDeviations(deviations)
                        .setAvoidHint(Boolean.TRUE.equals(member.getAvoided()) ? "该标段存在与投标人关联，需回避" : ""));
            }
        }
        return ProcurementPageSupport.paginate(list, pageNum, pageSize);
    }

    @Override
    public PageResult<PendingTodo> todos(int pageNum, int pageSize, Long expertId) {
        return ProcurementPageSupport.paginate(todoSupport.expertTodos(expertId), pageNum, pageSize);
    }

    @Override
    public EvalOverview overview(Long evaluationId, Long expertId) {
        FeTenderEvaluation e = evaluationId == null ? null : evaluationRepository.selectById(evaluationId);
        if (e == null || !isMember(e, expertId)) {
            return null;
        }
        String expertIdStr = String.valueOf(expertId);
        List<FeTenderBid> lotBids = bidRepository.selectByLotId(e.getLotId());
        List<TenderEvalScore> scores = ProcurementJsonText.readList(e.getScores(), TenderEvalScore[].class);
        Map<String, BigDecimal> weights = e.getWeights() == null
                ? ProcurementCalc.weightsOf(e.getMethod()) : e.getWeights();
        List<EvalOverview.MyScore> myScores = new ArrayList<>();
        for (TenderEvalScore s : scores) {
            if (!expertIdStr.equals(s.getExpertId())) {
                continue;
            }
            FeTenderBid bid = lotBids.stream()
                    .filter(b -> String.valueOf(b.getId()).equals(s.getBidId())).findFirst().orElse(null);
            String bidLabel = bid == null ? s.getBidId() : "投标人 " + tail3(String.valueOf(bid.getId()));
            myScores.add(new EvalOverview.MyScore().setBidLabel(bidLabel)
                    .setTotal(s.getTotal() == null ? BigDecimal.ZERO : s.getTotal()));
        }
        return new EvalOverview()
                .setEvaluationId(String.valueOf(e.getId()))
                .setBidCount(lotBids.size())
                .setMethod(TenderEvalMethodEnum.labelOf(e.getMethod()))
                .setWeightsLabel(weightsLabel(weights))
                .setScoredCount(scores.size())
                .setMyScores(myScores)
                .setReport(nz(e.getReport()));
    }

    @Override
    public List<BidOption> bidOptions(Long evaluationId, Long expertId) {
        FeTenderEvaluation e = evaluationId == null ? null : evaluationRepository.selectById(evaluationId);
        List<BidOption> options = new ArrayList<>();
        if (e == null || !isMember(e, expertId)) {
            return options;
        }
        for (FeTenderBid b : bidRepository.selectByLotId(e.getLotId())) {
            String bidId = String.valueOf(b.getId());
            options.add(new BidOption().setLabel("投标人 " + tail3(bidId)).setValue(bidId));
        }
        return options;
    }

    private boolean isMember(FeTenderEvaluation e, Long expertId) {
        if (expertId == null) {
            return false;
        }
        String expertIdStr = String.valueOf(expertId);
        return ProcurementJsonText.readList(e.getCommittee(), TenderCommitteeMember[].class).stream()
                .anyMatch(c -> expertIdStr.equals(c.getExpertId()));
    }

    private static String weightsLabel(Map<String, BigDecimal> weights) {
        return "价格 " + percent(ProcurementCalc.weightOf(weights, "price"))
                + "% / 技术 " + percent(ProcurementCalc.weightOf(weights, "tech"))
                + "% / 商务 " + percent(ProcurementCalc.weightOf(weights, "commercial"))
                + "% / 交期 " + percent(ProcurementCalc.weightOf(weights, "delivery")) + "%";
    }

    private static String percent(BigDecimal weight) {
        return weight.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    private static String tail3(String id) {
        return id.length() <= 3 ? id : id.substring(id.length() - 3);
    }

    private Map<Long, FeTenderProject> projectMap() {
        Map<Long, FeTenderProject> map = new HashMap<>();
        for (FeTenderProject p : projectRepository.selectAll()) {
            map.put(p.getId(), p);
        }
        return map;
    }

    private Map<Long, FeTenderLot> lotMap() {
        Map<Long, FeTenderLot> map = new HashMap<>();
        for (FeTenderLot l : lotRepository.selectAll()) {
            map.put(l.getId(), l);
        }
        return map;
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }
}