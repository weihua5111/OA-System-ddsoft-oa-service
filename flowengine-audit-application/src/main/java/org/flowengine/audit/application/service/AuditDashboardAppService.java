package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.DashboardOverview;
import org.flowengine.audit.application.dto.NameValue;
import org.flowengine.audit.domain.model.entity.AuditOperationLog;
import org.flowengine.audit.domain.model.entity.Rcm;
import org.flowengine.audit.domain.model.enums.Effectiveness;
import org.flowengine.audit.domain.model.enums.RcmStatus;
import org.flowengine.audit.domain.model.enums.RiskDimension;
import org.flowengine.audit.domain.model.enums.RiskLevel;
import org.flowengine.audit.domain.model.enums.RiskStatus;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.RcmQuery;
import org.flowengine.audit.domain.model.stat.CountGroup;
import org.flowengine.audit.domain.model.stat.RcmCoverage;
import org.flowengine.audit.domain.repository.ControlRepository;
import org.flowengine.audit.domain.repository.OperationLogRepository;
import org.flowengine.audit.domain.repository.RcmRepository;
import org.flowengine.audit.domain.repository.RiskRepository;
import org.flowengine.audit.domain.rule.RcmRule;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 内控驾驶舱聚合服务：风险/控制/RCM 三大块 KPI 与分布一次组装返回。
 * 统计全部走数据库聚合（GROUP BY / COUNT），不在应用层拉全量明细。
 */
@Service
@RequiredArgsConstructor
public class AuditDashboardAppService {

    private static final List<String> CONTROL_MODE_KEYS = List.of("MANUAL", "AUTO", "HYBRID");

    private static final Map<String, String> CONTROL_MODE_LABELS = Map.of("MANUAL", "人工控制", "AUTO", "自动控制", "HYBRID", "混合控制");

    private static final Map<String, String> EFFECTIVENESS_LABELS = Map.of(
            "EFFECTIVE", "有效", "PARTIAL", "部分有效", "INEFFECTIVE", "无效", "NONE", "未测试");

    private static final Map<String, String> RCM_STATUS_LABELS = Map.of(
            "DRAFT", "编制中", "REVIEWING", "评审中", "APPROVED", "已批准", "PUBLISHED", "已发布", "ARCHIVED", "已归档");

    private final RiskRepository riskRepository;

    private final ControlRepository controlRepository;

    private final RcmRepository rcmRepository;

    private final OperationLogRepository operationLogRepository;

    public DashboardOverview overview() {
        DashboardOverview vo = new DashboardOverview();

        /* ---------- 风险 ---------- */
        long riskTotal = riskRepository.countAll();
        vo.setRiskTotal(riskTotal);
        vo.setKeyRiskTotal(riskRepository.countKey());
        Map<String, Long> levelMap = toMap(riskRepository.countByLevel());
        long critical = levelMap.getOrDefault(RiskLevel.CRITICAL.getCode(), 0L);
        long high = levelMap.getOrDefault(RiskLevel.HIGH.getCode(), 0L);
        vo.setCriticalRiskCount(critical);
        vo.setHighRiskCount(high);
        vo.setActiveRiskCount(riskRepository.countByStatus(RiskStatus.ACTIVE.getCode()));
        vo.setDraftRiskCount(riskRepository.countByStatus(RiskStatus.DRAFT.getCode()));
        vo.setAssessCount(riskRepository.countAssessments());
        List<NameValue> levelDist = new ArrayList<>();
        for (RiskLevel level : RiskLevel.values()) {
            levelDist.add(new NameValue(level.getCode(), level.getLabel(), levelMap.getOrDefault(level.getCode(), 0L)));
        }
        vo.setRiskLevelDist(levelDist);
        Map<String, Long> dimMap = toMap(riskRepository.countByDimension());
        List<NameValue> dimDist = new ArrayList<>();
        for (RiskDimension dim : RiskDimension.values()) {
            dimDist.add(new NameValue(dim.getCode(), dim.getLabel(), dimMap.getOrDefault(dim.getCode(), 0L)));
        }
        for (Map.Entry<String, Long> e : dimMap.entrySet()) {
            if (RiskDimension.fromCode(e.getKey()) == null) {
                dimDist.add(new NameValue(e.getKey(), e.getKey(), e.getValue()));
            }
        }
        vo.setDimensionDist(dimDist);
        List<NameValue> statusDist = new ArrayList<>();
        for (RiskStatus status : RiskStatus.values()) {
            long count = riskRepository.countByStatus(status.getCode());
            if (count > 0) {
                statusDist.add(new NameValue(status.getCode(), status.getLabel(), count));
            }
        }
        vo.setRiskStatusDist(statusDist);
        vo.setHeatmap(riskRepository.heatmap());
        vo.setTopRisks(riskRepository.listTop(8));

        /* ---------- 控制 ---------- */
        long controlTotal = controlRepository.countAll();
        long tested = controlRepository.countTested();
        long effective = controlRepository.countEffective();
        vo.setControlTotal(controlTotal);
        vo.setKeyControlTotal(controlRepository.countKey());
        vo.setControlTested(tested);
        vo.setControlEffective(effective);
        vo.setControlTestRate(rate(tested, controlTotal));
        vo.setControlEffectiveRate(rate(effective, tested));
        Map<String, Long> modeMap = toMap(controlRepository.countByMode());
        List<NameValue> modeDist = new ArrayList<>();
        for (String key : CONTROL_MODE_KEYS) {
            modeDist.add(new NameValue(key, CONTROL_MODE_LABELS.get(key), modeMap.getOrDefault(key, 0L)));
        }
        vo.setControlModeDist(modeDist);
        Map<String, Long> effMap = toMap(controlRepository.countByEffectiveness());
        List<NameValue> effDist = new ArrayList<>();
        for (Effectiveness eff : Effectiveness.values()) {
            effDist.add(new NameValue(eff.getCode(), EFFECTIVENESS_LABELS.get(eff.getCode()), effMap.getOrDefault(eff.getCode(), 0L)));
        }
        vo.setControlEffectivenessDist(effDist);

        /* ---------- RCM ---------- */
        long rcmTotal = 0;
        List<Long> rcmCounts = new ArrayList<>();
        List<NameValue> rcmDist = new ArrayList<>();
        for (RcmStatus st : RcmStatus.values()) {
            long count = rcmRepository.countByStatus(st.getCode());
            rcmTotal += count;
            rcmCounts.add(count);
            if (count > 0) {
                rcmDist.add(new NameValue(st.getCode(), RCM_STATUS_LABELS.getOrDefault(st.getCode(), st.getLabel()), count));
            }
        }
        vo.setRcmTotal(rcmTotal);
        vo.setRcmStatusDist(rcmDist);
        vo.setPublishedRcmCount(rcmRepository.countByStatus(RcmStatus.PUBLISHED.getCode()));

        RcmQuery latestQuery = new RcmQuery();
        latestQuery.setStatus(RcmStatus.PUBLISHED.getCode());
        latestQuery.setPageNum(1);
        latestQuery.setPageSize(1);
        PageData<Rcm> latestPage = rcmRepository.page(latestQuery);
        if (!latestPage.getRows().isEmpty()) {
            Rcm latest = latestPage.getRows().get(0);
            RcmCoverage coverage = RcmRule.coverage(latest.getId(), riskRepository.listBriefs(), rcmRepository.listItems(latest.getId()));
            vo.setLatestRcmId(latest.getId());
            vo.setLatestRcmName(latest.getName());
            vo.setLatestRcmStatus(latest.getStatus());
            vo.setLatestRcmYear(latest.getRcmYear());
            vo.setLatestRcmVersion(latest.getVersionNo());
            vo.setCoverageRate(coverage.getCoverageRate());
            vo.setKeyCoverageRate(coverage.getKeyCoverageRate());
        } else {
            vo.setCoverageRate(0.0);
            vo.setKeyCoverageRate(0.0);
        }

        /* ---------- 动态 ---------- */
        vo.setRecentLogs(operationLogRepository.listRecent(8));
        return vo;
    }

    public PageData<AuditOperationLog> operationLogs(int pageNum, int pageSize) {
        return operationLogRepository.page(pageNum, pageSize);
    }

    private static Map<String, Long> toMap(List<CountGroup> groups) {
        Map<String, Long> map = new HashMap<>();
        if (groups != null) {
            for (CountGroup group : groups) {
                map.put(group.getKeyValue(), group.count());
            }
        }
        return map;
    }

    private static double rate(long part, long total) {
        if (total <= 0) {
            return 0.0;
        }
        return Math.round(part * 1000.0 / total) / 10.0;
    }
}