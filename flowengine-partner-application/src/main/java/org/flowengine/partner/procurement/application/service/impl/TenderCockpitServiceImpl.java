package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerIdentityRegisterRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.procurement.application.service.TenderCockpitService;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.application.support.ProcurementTodoSupport;
import org.flowengine.partner.procurement.application.view.CategoryMetric;
import org.flowengine.partner.procurement.application.view.CockpitSnapshot;
import org.flowengine.partner.procurement.application.view.EfficiencyMetrics;
import org.flowengine.partner.procurement.application.view.IdentityMetric;
import org.flowengine.partner.procurement.application.view.LabelValue;
import org.flowengine.partner.procurement.application.view.MetricDef;
import org.flowengine.partner.procurement.application.view.OverviewMetrics;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.flowengine.partner.procurement.application.view.ProcessMetrics;
import org.flowengine.partner.procurement.application.view.RiskMetric;
import org.flowengine.partner.procurement.application.view.SupplierMetric;
import org.flowengine.partner.procurement.application.view.TrendPoint;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.enums.TenderCategoryEnum;
import org.flowengine.partner.procurement.domain.enums.TenderProjectStatusEnum;
import org.flowengine.partner.procurement.domain.model.TenderCommitteeMember;
import org.flowengine.partner.procurement.domain.model.TenderDisqualified;
import org.flowengine.partner.procurement.domain.model.TenderObjection;
import org.flowengine.partner.procurement.domain.model.TenderScoreDeviation;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderDepositRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderExpertRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderOpeningRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 采购驾驶舱与指标服务实现（契约 06 卷 §6.7）。20261117-chenweihua：只注入 Repository 端口 + 待办支撑；
 * 快照一次算全 8 组（比率 0–1 保留 4 位、金额万元 2 位）；节约率用限价 lot.cap；avgEvalDays 用真实报告出具时间
 * （evaluation.updateTime）− 投标截止；avgPublicityDays 无数据回退 3；quoteDispersion 只统计 ≥2 家投标标段；
 * top5 name 返回供应商名称；identityMetrics 注册六项来自 identity 族、待办来自派生支撑。
 */
@Slf4j
@Service("tenderCockpitService")
@RequiredArgsConstructor
public class TenderCockpitServiceImpl implements TenderCockpitService {

    private static final String[] CATEGORY_KEYS = {
            "goods_operating", "service_operating", "goods_engineering", "service_engineering", "construction_engineering"
    };

    private final FeTenderProjectRepository projectRepository;
    private final FeTenderLotRepository lotRepository;
    private final FeTenderAwardRepository awardRepository;
    private final FeTenderRegistrationRepository registrationRepository;
    private final FeTenderBidRepository bidRepository;
    private final FeTenderOpeningRepository openingRepository;
    private final FeTenderEvaluationRepository evaluationRepository;
    private final FeTenderSupplierRepository supplierRepository;
    private final FeTenderExpertRepository expertRepository;
    private final FeTenderAuditRepository auditRepository;
    private final FePartnerIdentityRegisterRepository identityRegisterRepository;
    private final FePartnerRepository partnerRepository;
    private final ProcurementTodoSupport todoSupport;

    @Override
    public CockpitSnapshot snapshot() {
        List<FeTenderProject> projects = projectRepository.selectAll();
        List<FeTenderLot> lots = lotRepository.selectAll();
        List<FeTenderAward> awards = awardRepository.selectAll();
        List<FeTenderRegistration> registrations = registrationRepository.selectAll();
        List<FeTenderBid> bids = bidRepository.selectAll();
        List<FeTenderOpening> openings = openingRepository.selectAll();
        List<FeTenderEvaluation> evaluations = evaluationRepository.selectAll();
        List<FeTenderSupplier> suppliers = supplierRepository.selectAll();
        List<FeTenderExpert> experts = expertRepository.selectAll();
        List<FeTenderAudit> audits = auditRepository.selectAll();
        Map<Long, FeTenderLot> lotMap = new HashMap<>();
        for (FeTenderLot l : lots) {
            lotMap.put(l.getId(), l);
        }
        Map<Long, FeTenderProject> projectMap = new HashMap<>();
        for (FeTenderProject p : projects) {
            projectMap.put(p.getId(), p);
        }
        Map<Long, String> supplierNames = new HashMap<>();
        for (FeTenderSupplier s : suppliers) {
            supplierNames.put(s.getId(), s.getName());
        }
        return new CockpitSnapshot()
                .setOverview(overview(projects, awards, registrations, experts))
                .setCategories(categories(projects, awards, projectMap))
                .setTrend(trend(awards))
                .setEfficiency(efficiency(projects, awards, lotMap))
                .setProcess(process(registrations, bids, openings, projects, evaluations, lotMap, awards))
                .setSupplier(supplier(suppliers, awards, supplierNames))
                .setRisk(risk(evaluations, bids, lots, audits, awards))
                .setIdentity(identity());
    }

    @Override
    public List<MetricDef> dictionary() {
        return DICTIONARY;
    }

    @Override
    public List<LabelValue> stageFunnel() {
        List<FeTenderProject> projects = projectRepository.selectAll();
        String[][] stages = {
                {"planning", "立项"}, {"published", "公告"}, {"registering", "报名"}, {"bidding", "投标"},
                {"opening", "开标"}, {"evaluating", "评标"}, {"publicity", "公示"}, {"awarded", "定标"}
        };
        List<LabelValue> list = new ArrayList<>();
        for (String[] stage : stages) {
            int threshold = TenderProjectStatusEnum.stageIndexOf(stage[0]);
            int value = (int) projects.stream()
                    .filter(p -> TenderProjectStatusEnum.stageIndexOf(p.getStatus()) >= threshold).count();
            list.add(new LabelValue().setLabel(stage[1]).setValue(value));
        }
        return list;
    }

    @Override
    public List<LabelValue> categoryDistribution() {
        List<FeTenderProject> projects = projectRepository.selectAll();
        List<LabelValue> list = new ArrayList<>();
        for (String key : CATEGORY_KEYS) {
            int value = (int) projects.stream().filter(p -> key.equals(p.getCategory())).count();
            list.add(new LabelValue().setLabel(TenderCategoryEnum.labelOf(key)).setValue(value));
        }
        return list;
    }

    private OverviewMetrics overview(List<FeTenderProject> projects, List<FeTenderAward> awards,
                                     List<FeTenderRegistration> registrations, List<FeTenderExpert> experts) {
        List<FeTenderProject> online = projects.stream()
                .filter(p -> TenderProjectStatusEnum.isOnline(p.getStatus())).toList();
        List<FeTenderProject> deal = projects.stream()
                .filter(p -> TenderProjectStatusEnum.isDeal(p.getStatus())).toList();
        List<FeTenderProject> report = projects.stream()
                .filter(p -> "draft".equals(p.getStatus()) || "planning".equals(p.getStatus())).toList();
        Set<String> orgIds = new HashSet<>();
        for (FeTenderProject p : projects) {
            if (p.getOrgId() != null) {
                orgIds.add(p.getOrgId());
            }
        }
        Set<Long> supplierIds = new HashSet<>();
        for (FeTenderRegistration r : registrations) {
            if (r.getSupplierId() != null) {
                supplierIds.add(r.getSupplierId());
            }
        }
        int inProgress = (int) projects.stream().filter(p -> {
            int idx = TenderProjectStatusEnum.stageIndexOf(p.getStatus());
            return idx >= 0 && idx <= 7;
        }).count();
        return new OverviewMetrics()
                .setOnlineCount(online.size())
                .setOnlineAmount(ProcurementCalc.round2(sumBudget(online)))
                .setDealCount(deal.size())
                .setDealAmount(ProcurementCalc.round2(sumAward(awards)))
                .setReportCount(report.size())
                .setReportAmount(ProcurementCalc.round2(sumBudget(report)))
                .setBuyerCount(orgIds.size())
                .setSupplierCount(supplierIds.size())
                .setExpertCount((int) experts.stream().filter(e -> !"disabled".equals(e.getStatus())).count())
                .setInProgressCount(inProgress);
    }

    private List<CategoryMetric> categories(List<FeTenderProject> projects, List<FeTenderAward> awards,
                                            Map<Long, FeTenderProject> projectMap) {
        List<CategoryMetric> list = new ArrayList<>();
        for (String key : CATEGORY_KEYS) {
            Set<Long> projectIds = new HashSet<>();
            int count = 0;
            for (FeTenderProject p : projects) {
                if (key.equals(p.getCategory())) {
                    projectIds.add(p.getId());
                    count++;
                }
            }
            BigDecimal amount = BigDecimal.ZERO;
            for (FeTenderAward a : awards) {
                if (projectIds.contains(a.getProjectId())) {
                    amount = amount.add(nz(a.getAwardAmount()));
                }
            }
            list.add(new CategoryMetric().setKey(key).setName(TenderCategoryEnum.labelOf(key))
                    .setCount(count).setAmount(ProcurementCalc.round2(amount)));
        }
        return list;
    }

    private List<TrendPoint> trend(List<FeTenderAward> awards) {
        Map<String, Integer> counts = new TreeMap<>();
        Map<String, BigDecimal> amounts = new TreeMap<>();
        for (FeTenderAward a : awards) {
            String approvedAt = a.getApprovedAt();
            if (approvedAt == null || approvedAt.length() < 7) {
                continue;
            }
            String month = approvedAt.substring(0, 7);
            counts.merge(month, 1, Integer::sum);
            amounts.merge(month, nz(a.getAwardAmount()), BigDecimal::add);
        }
        List<TrendPoint> list = new ArrayList<>();
        for (String month : counts.keySet()) {
            list.add(new TrendPoint().setMonth(month).setCount(counts.get(month))
                    .setAmount(ProcurementCalc.round2(amounts.get(month))));
        }
        return list;
    }

    private EfficiencyMetrics efficiency(List<FeTenderProject> projects, List<FeTenderAward> awards,
                                         Map<Long, FeTenderLot> lotMap) {
        BigDecimal totalBudget = sumBudget(projects);
        BigDecimal tenderBudget = BigDecimal.ZERO;
        BigDecimal singleBudget = BigDecimal.ZERO;
        for (FeTenderProject p : projects) {
            if ("public_tender".equals(p.getMethod()) || "invited_tender".equals(p.getMethod())) {
                tenderBudget = tenderBudget.add(nz(p.getBudget()));
            }
            if ("single_source".equals(p.getMethod())) {
                singleBudget = singleBudget.add(nz(p.getBudget()));
            }
        }
        BigDecimal capSum = BigDecimal.ZERO;
        for (FeTenderAward a : awards) {
            FeTenderLot lot = lotMap.get(a.getLotId());
            if (lot != null) {
                capSum = capSum.add(nz(lot.getCap()));
            }
        }
        BigDecimal awardAmount = sumAward(awards);
        BigDecimal savingAmount = capSum.subtract(awardAmount).max(BigDecimal.ZERO);
        return new EfficiencyMetrics()
                .setTenderCoverage(ratio(tenderBudget, totalBudget))
                .setSavingRate(ratio(savingAmount, capSum))
                .setSavingAmount(ProcurementCalc.round2(savingAmount))
                .setTotalBudget(ProcurementCalc.round2(totalBudget))
                .setAwardAmount(ProcurementCalc.round2(awardAmount))
                .setSingleSourceRate(ratio(singleBudget, totalBudget));
    }

    private ProcessMetrics process(List<FeTenderRegistration> registrations, List<FeTenderBid> bids,
                                   List<FeTenderOpening> openings, List<FeTenderProject> projects,
                                   List<FeTenderEvaluation> evaluations, Map<Long, FeTenderLot> lotMap,
                                   List<FeTenderAward> awards) {
        int registrationCount = registrations.size();
        int bidCount = bids.size();
        int openedCount = openings.size();
        int disqualifiedCount = 0;
        for (FeTenderOpening o : openings) {
            disqualifiedCount += ProcurementJsonText.readList(o.getDisqualified(), TenderDisqualified[].class).size();
        }
        int failedCount = (int) projects.stream().filter(p -> "failed".equals(p.getStatus())).count();
        List<Long> evalDays = new ArrayList<>();
        for (FeTenderEvaluation e : evaluations) {
            if (!"reported".equals(e.getStatus())) {
                continue;
            }
            FeTenderLot lot = lotMap.get(e.getLotId());
            long days = lot == null ? 0L
                    : Math.max(0L, ProcurementTime.daysBetween(lot.getBidDeadline(),
                    ProcurementTime.formatDateTime(e.getUpdateTime())));
            evalDays.add(days);
        }
        List<Long> publicityDays = new ArrayList<>();
        for (FeTenderAward a : awards) {
            if (a.getPublicityStart() != null && !a.getPublicityStart().isBlank()
                    && a.getPublicityEnd() != null && !a.getPublicityEnd().isBlank()) {
                publicityDays.add(Math.max(0L, ProcurementTime.daysBetween(a.getPublicityStart(), a.getPublicityEnd())));
            }
        }
        return new ProcessMetrics()
                .setRegistrationCount(registrationCount)
                .setBidCount(bidCount)
                .setBidParticipation(ratio(BigDecimal.valueOf(bidCount), BigDecimal.valueOf(registrationCount)))
                .setOpenedCount(openedCount)
                .setDisqualifiedCount(disqualifiedCount)
                .setDiscardRate(ratio(BigDecimal.valueOf(disqualifiedCount), BigDecimal.valueOf(openedCount)))
                .setFailedCount(failedCount)
                .setFailedRate(ratio(BigDecimal.valueOf(failedCount), BigDecimal.valueOf(projects.size())))
                .setAvgEvalDays(avgRound(evalDays))
                .setAvgPublicityDays(publicityDays.isEmpty() ? ProcurementCalc.PUBLICITY_MIN_DAYS : avgRound(publicityDays));
    }

    private SupplierMetric supplier(List<FeTenderSupplier> suppliers, List<FeTenderAward> awards,
                                    Map<Long, String> supplierNames) {
        Map<Long, BigDecimal> amountByWinner = new HashMap<>();
        for (FeTenderAward a : awards) {
            if (a.getWinnerId() != null) {
                amountByWinner.merge(a.getWinnerId(), nz(a.getAwardAmount()), BigDecimal::add);
            }
        }
        List<Map.Entry<Long, BigDecimal>> sorted = new ArrayList<>(amountByWinner.entrySet());
        sorted.sort(Comparator.comparing((Map.Entry<Long, BigDecimal> e) -> e.getValue()).reversed());
        List<Map.Entry<Long, BigDecimal>> top5 = sorted.subList(0, Math.min(5, sorted.size()));
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal v : amountByWinner.values()) {
            total = total.add(v);
        }
        BigDecimal top5Sum = BigDecimal.ZERO;
        List<SupplierMetric.Top5> top5List = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> e : top5) {
            top5Sum = top5Sum.add(e.getValue());
            String name = supplierNames.getOrDefault(e.getKey(), String.valueOf(e.getKey()));
            top5List.add(new SupplierMetric.Top5().setName(name).setAmount(ProcurementCalc.round2(e.getValue())));
        }
        int newApproved = (int) identityRegisterRepository.selectPage(1, 1, "approved").getTotal();
        return new SupplierMetric()
                .setTotal(suppliers.size())
                .setBlacklisted((int) suppliers.stream().filter(s -> Boolean.TRUE.equals(s.getBlacklisted())).count())
                .setNewApproved(newApproved)
                .setTop5Share(ratio(top5Sum, total))
                .setTop5(top5List);
    }

    private RiskMetric risk(List<FeTenderEvaluation> evaluations, List<FeTenderBid> bids, List<FeTenderLot> lots,
                            List<FeTenderAudit> audits, List<FeTenderAward> awards) {
        int conflictHits = 0;
        int expertTotal = 0;
        int deviationCount = 0;
        int warnCount = 0;
        for (FeTenderEvaluation e : evaluations) {
            List<TenderCommitteeMember> committee =
                    ProcurementJsonText.readList(e.getCommittee(), TenderCommitteeMember[].class);
            expertTotal += committee.size();
            conflictHits += (int) committee.stream().filter(c -> Boolean.TRUE.equals(c.getAvoided())).count();
            List<TenderScoreDeviation> deviations =
                    ProcurementJsonText.readList(e.getDeviations(), TenderScoreDeviation[].class);
            deviationCount += deviations.size();
            warnCount += (int) deviations.stream().filter(d -> "warn".equals(d.getLevel())).count();
        }
        int objectionCount = 0;
        for (FeTenderAward a : awards) {
            objectionCount += ProcurementJsonText.readList(a.getObjections(), TenderObjection[].class).size();
        }
        return new RiskMetric()
                .setConflictHits(conflictHits)
                .setExpertTotal(expertTotal)
                .setConflictRate(ratio(BigDecimal.valueOf(conflictHits), BigDecimal.valueOf(expertTotal)))
                .setDeviationCount(deviationCount)
                .setWarnCount(warnCount)
                .setQuoteDispersion(quoteDispersion(lots, bids))
                .setBlockedActions((int) audits.stream().filter(a -> "blocked".equals(a.getResult())).count())
                .setObjectionCount(objectionCount);
    }

    private BigDecimal quoteDispersion(List<FeTenderLot> lots, List<FeTenderBid> bids) {
        Map<Long, List<BigDecimal>> quotesByLot = new HashMap<>();
        for (FeTenderBid b : bids) {
            quotesByLot.computeIfAbsent(b.getLotId(), k -> new ArrayList<>()).add(nz(b.getQuoteAmount()));
        }
        List<BigDecimal> values = new ArrayList<>();
        for (FeTenderLot lot : lots) {
            List<BigDecimal> quotes = quotesByLot.get(lot.getId());
            if (quotes == null || quotes.size() <= 1) {
                continue;
            }
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal q : quotes) {
                sum = sum.add(q);
            }
            BigDecimal avg = sum.divide(BigDecimal.valueOf(quotes.size()), 6, RoundingMode.HALF_UP);
            if (avg.signum() == 0) {
                values.add(BigDecimal.ZERO);
                continue;
            }
            BigDecimal variance = BigDecimal.ZERO;
            for (BigDecimal q : quotes) {
                BigDecimal diff = q.subtract(avg);
                variance = variance.add(diff.multiply(diff));
            }
            variance = variance.divide(BigDecimal.valueOf(quotes.size()), 6, RoundingMode.HALF_UP);
            double cv = Math.sqrt(variance.doubleValue()) / avg.doubleValue();
            values.add(BigDecimal.valueOf(cv));
        }
        if (values.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal v : values) {
            sum = sum.add(v);
        }
        return ProcurementCalc.round4(sum.divide(BigDecimal.valueOf(values.size()), 6, RoundingMode.HALF_UP));
    }

    private IdentityMetric identity() {
        long submitted = identityRegisterRepository.selectPage(1, 1, null).getTotal();
        long approved = identityRegisterRepository.selectPage(1, 1, "approved").getTotal();
        long rejected = identityRegisterRepository.selectPage(1, 1, "rejected").getTotal();
        long needsFix = identityRegisterRepository.selectPage(1, 1, "needs_fix").getTotal();
        long identities = partnerRepository.selectPage(1, 1, new FePartnerQuery()).getTotal();
        List<PendingTodo> todos = todoSupport.allTodos();
        int openTodos = (int) todos.stream().filter(t -> "open".equals(t.getStatus())).count();
        int overdueTodos = (int) todos.stream()
                .filter(t -> "open".equals(t.getStatus()) && ProcurementTime.isPast(t.getDueAt())).count();
        return new IdentityMetric()
                .setSubmitted((int) submitted)
                .setApproved((int) approved)
                .setRejected((int) rejected)
                .setNeedsFix((int) needsFix)
                .setConversion(ratio(BigDecimal.valueOf(approved), BigDecimal.valueOf(submitted)))
                .setRejectRate(ratio(BigDecimal.valueOf(rejected + needsFix), BigDecimal.valueOf(submitted)))
                .setAccounts((int) approved)
                .setIdentities((int) identities)
                .setOpenTodos(openTodos)
                .setOverdueTodos(overdueTodos);
    }

    private static BigDecimal sumBudget(List<FeTenderProject> projects) {
        BigDecimal sum = BigDecimal.ZERO;
        for (FeTenderProject p : projects) {
            sum = sum.add(nz(p.getBudget()));
        }
        return sum;
    }

    private static BigDecimal sumAward(List<FeTenderAward> awards) {
        BigDecimal sum = BigDecimal.ZERO;
        for (FeTenderAward a : awards) {
            sum = sum.add(nz(a.getAwardAmount()));
        }
        return sum;
    }

    private static BigDecimal ratio(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return ProcurementCalc.round4(numerator.divide(denominator, 6, RoundingMode.HALF_UP));
    }

    private static int avgRound(List<Long> days) {
        if (days.isEmpty()) {
            return 0;
        }
        long sum = 0;
        for (long d : days) {
            sum += d;
        }
        return BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(days.size()), 0, RoundingMode.HALF_UP).intValue();
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static final List<MetricDef> DICTIONARY = buildDictionary();

    private static List<MetricDef> buildDictionary() {
        List<MetricDef> list = new ArrayList<>();
        list.add(def("online_count", "上线项目数", "已发布招标公告且处于报名期内的项目数量",
                "COUNT(project where status in 报名中/投标中)", "procurement.projects", "日", "采购运营", "规模"));
        list.add(def("online_amount", "上线项目金额", "已上线项目的预算金额合计",
                "SUM(project.budget where status 已上线)", "procurement.projects", "日", "采购运营", "规模"));
        list.add(def("deal_count", "成交项目数", "已完成定标的项目数量",
                "COUNT(project where status in 公示中/已定标/已归档)", "procurement.projects", "日", "采购运营", "规模"));
        list.add(def("deal_amount", "成交项目金额", "已定标项目的中标金额合计",
                "SUM(award.awardAmount)", "procurement.awards", "日", "采购运营", "规模"));
        list.add(def("report_count", "立项报备数", "已立项但尚未发布招标公告的采购需求数量",
                "COUNT(project where status in 草稿/立项待审)", "procurement.projects", "日", "需求管理", "规模"));
        list.add(def("report_amount", "立项报备金额", "已立项未招标的预算金额合计",
                "SUM(project.budget where status in 草稿/立项待审)", "procurement.projects", "日", "需求管理", "规模"));
        list.add(def("buyer_count", "采购人/招标人", "发起过招标项目的采购单位去重数",
                "COUNT(DISTINCT project.orgId)", "procurement.projects", "日", "采购运营", "规模"));
        list.add(def("supplier_count", "供应商/投标人", "参与过报名的供应商去重数",
                "COUNT(DISTINCT registration.supplierId)", "procurement.registrations", "日", "供应商管理", "规模"));
        list.add(def("expert_count", "评标专家", "在册且可参与抽取的评标专家人数",
                "COUNT(expert where status != 'disabled')", "procurement.experts", "月", "评标管理", "规模"));
        list.add(def("type_amount", "各项目类型交易额", "按经营货物/经营服务/工程货物/工程服务/工程施工五分类统计成交金额",
                "SUM(award.amount group by project.category)", "procurement.projects + awards", "日", "采购运营", "规模"));
        list.add(def("tender_coverage", "招标覆盖率", "通过公开/邀请招标方式完成的采购额占总采购额的比例",
                "招标方式采购额 ÷ 总采购额", "procurement.projects", "月", "采购运营", "效率与竞争"));
        list.add(def("saving_rate", "节约率", "中标价相对最高限价的降幅",
                "(最高限价 − 中标价) ÷ 最高限价", "procurement.awards", "月", "成本管理", "效率与竞争"));
        list.add(def("saving_amount", "节约额", "按最高限价与中标价差额累计的采购成本节约",
                "Σ(最高限价 − 中标价)", "procurement.awards", "月", "成本管理", "效率与竞争"));
        list.add(def("bid_participation", "投标参与率", "实际递交投标文件的家数占报名家数的比例，衡量竞争充分度",
                "投标数 ÷ 报名数", "procurement.registrations + bids", "月", "采购运营", "流程"));
        list.add(def("discard_rate", "废标率", "废标标段数占已开标标段数的比例",
                "废标标段数 ÷ 开标标段数", "procurement.openings", "月", "评标管理", "流程"));
        list.add(def("failed_rate", "流标率", "流标项目数占招标项目总数的比例",
                "流标项目数 ÷ 招标项目数", "procurement.projects", "月", "采购运营", "流程"));
        list.add(def("eval_duration", "平均评标周期", "从投标截止到评标报告出具的自然日均值",
                "AVG(报告出具时间 − 投标截止时间)", "procurement.evaluations", "月", "评标管理", "流程"));
        list.add(def("publicity_days", "平均公示时长", "中标候选人公示的实际天数",
                "AVG(公示结束 − 公示开始)", "procurement.awards", "月", "监督", "流程"));
        list.add(def("supplier_concentration", "供应商集中度 CR5", "前 5 家供应商成交额占成交总额的比例，衡量单一来源依赖风险",
                "TOP5 成交额 ÷ 成交总额", "procurement.awards", "季", "供应商管理", "供应商"));
        list.add(def("single_source_rate", "单一来源采购占比", "单一来源方式采购金额占总采购额的比例",
                "单一来源金额 ÷ 总采购额", "procurement.projects", "月", "采购运营", "供应商"));
        list.add(def("blacklist_count", "黑名单在册数", "处于黑名单状态的供应商数量",
                "COUNT(supplier where blacklisted)", "procurement.suppliers", "月", "合规风控", "供应商"));
        list.add(def("register_conversion", "注册转化率", "审核通过的注册申请数占提交注册申请数的比例",
                "通过数 ÷ 提交数", "identity.requests", "月", "准入管理", "门户与身份"));
        list.add(def("register_reject_rate", "注册驳回率", "被驳回或要求补正的注册申请占比",
                "(驳回数 + 待补正数) ÷ 提交数", "identity.requests", "月", "准入管理", "门户与身份"));
        list.add(def("expert_conflict_rate", "专家冲突回避率", "因与投标人存在关联而被回避的专家占比",
                "回避命中专家数 ÷ 参与抽取专家数", "procurement.evaluations", "季", "评标管理", "风险"));
        list.add(def("score_deviation", "专家打分偏离度", "评委打分相对均值的偏离幅度，超过阈值即预警",
                "|个人得分 − 场均得分| ÷ 场均得分", "procurement.evaluations", "月", "评标管理", "风险"));
        list.add(def("quote_dispersion", "投标报价离散度", "同标段各家报价的变异系数，越低越可能存在陪标",
                "标准差 ÷ 平均值", "procurement.bids", "月", "合规风控", "风险"));
        list.add(def("deposit_overdue", "保证金逾期未退", "已超过应退时间但仍未退还的保证金笔数",
                "COUNT(deposit where refundDueAt < now and status != refunded)", "procurement.deposits", "日", "结算管理", "履约与结算"));
        list.add(def("audit_blocked", "被拦截的操作", "因前置校验未通过而被拦截的流程动作次数",
                "COUNT(audit where result = blocked)", "procurement.audits", "日", "流程审计", "风险"));
        return list;
    }

    private static MetricDef def(String key, String name, String definition, String formula,
                                 String source, String frequency, String owner, String group) {
        return new MetricDef().setKey(key).setName(name).setDefinition(definition).setFormula(formula)
                .setSource(source).setFrequency(frequency).setOwner(owner).setGroup(group);
    }
}