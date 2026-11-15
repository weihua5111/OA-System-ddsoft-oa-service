package org.flowengine.indicator.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.indicator.domain.calc.IndAnalytics;
import org.flowengine.indicator.domain.calc.IndCalculator;
import org.flowengine.indicator.domain.calc.IndGrain;
import org.flowengine.indicator.domain.model.IndCaliber;
import org.flowengine.indicator.domain.model.IndCaliberVersion;
import org.flowengine.indicator.domain.model.IndCompose;
import org.flowengine.indicator.domain.model.IndComposeItem;
import org.flowengine.indicator.domain.model.IndContribution;
import org.flowengine.indicator.domain.model.IndFactor;
import org.flowengine.indicator.domain.model.IndGrainResult;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.model.IndLineageGraph;
import org.flowengine.indicator.domain.model.IndLineageImpact;
import org.flowengine.indicator.domain.model.IndRelation;
import org.flowengine.indicator.domain.model.IndSemantic;
import org.flowengine.indicator.domain.model.IndTrendSeries;
import org.flowengine.indicator.domain.model.IndUnitValue;
import org.flowengine.indicator.domain.repository.IndCaliberRepository;
import org.flowengine.indicator.domain.repository.IndIndicatorRepository;
import org.flowengine.indicator.domain.repository.IndLineageRepository;
import org.flowengine.indicator.domain.repository.IndRelationRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/**
 * 20261115-chenweihua
 * 专业能力读应用服务（B2：粒度/语义/口径/关系/血缘/因子/根因）。
 * 只注入 Repository 端口；序列/单位/构成复用 B1 的 IndicatorQueryService，
 * 保证同一份数据只有一条装配路径（避免两处口径漂移）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IndicatorProService {

    private final IndIndicatorRepository indicatorRepository;
    private final IndCaliberRepository caliberRepository;
    private final IndRelationRepository relationRepository;
    private final IndLineageRepository lineageRepository;
    private final IndicatorQueryService indicatorQueryService;

    /**
     * 消费端固定目录（移植 governance.ts CONSUMER_KINDS）。
     * 消费端是平台级固定资产，不随指标变化，故不落库。
     */
    private static final String[][] CONSUMER_KINDS = {
        {"看板", "监测首页 · 关键指标区", "运监中心"},
        {"看板", "经营业绩考核看板", "计划经营部"},
        {"订阅", "每日 08:00 指标日报", "张明"},
        {"报告", "月度经营分析报告", "李伟"},
        {"API", "指标服务开放接口", "数据中心"}
    };

    /** 多粒度折叠（契约 indicatorGrain）。grain 缺省「月」；季/年不预测（空带） */
    public IndGrainResult grain(String id, String grain) {
        IndTrendSeries s = indicatorQueryService.series(id);
        IndGrain.GrainInput input = new IndGrain.GrainInput();
        input.cum = s.getCum();
        input.plan = s.getPlan();
        input.lastYear = s.getLastYear();
        input.lastCum = s.getLastCum();
        input.labels = s.getLabels();
        input.kind = s.getKind();
        input.grain = grain != null && !grain.isEmpty() ? grain : "月";
        return IndGrain.grainSeries(input);
    }

    /** 语义层定义（契约 indicatorSemantics）。一指标一份，存主表 semantics_json */
    public IndSemantic semantics(String id) {
        IndIndicator ind = mustIndicator(id);
        if (ind.getSemantics() == null) {
            throw new ServiceException("指标缺少语义层定义：" + id, 404);
        }
        return ind.getSemantics();
    }

    /** 口径列表（契约 caliberList）。缺省合并已在种子落库，写入口径时同样补齐（B4） */
    public List<IndCaliber> calibers(String id) {
        mustIndicator(id);
        return caliberRepository.findByIndicatorId(id);
    }

    /**
     * 口径版本历史（契约 caliberVersions）。cid 是口径名称（契约口径），
     * 匹配不到取第一组兜底，与演示层 list.find(x => x.name === cid) ?? list[0] 一致。
     */
    public List<IndCaliberVersion> caliberVersions(String id, String cid) {
        mustIndicator(id);
        LinkedHashMap<String, List<IndCaliberVersion>> groups = caliberRepository.findVersionGroups(id);
        if (groups.isEmpty()) {
            return List.of();
        }
        List<IndCaliberVersion> hit = cid != null ? groups.get(cid) : null;
        return hit != null ? hit : groups.values().iterator().next();
    }

    /** 指标关系（契约 indicatorRelations） */
    public List<IndRelation> relations(String id) {
        mustIndicator(id);
        return relationRepository.findByIndicatorId(id);
    }

    /** 血缘图（契约 indicatorLineage）。未知指标返回空图，与演示层优雅降级一致 */
    public IndLineageGraph lineage(String id) {
        return lineageRepository.findGraph(id);
    }

    /** 变更影响面（契约 lineageImpact）：构成型关系的下游指标 + 固定消费端目录 */
    public IndLineageImpact lineageImpact(String id) {
        IndIndicator ind = indicatorRepository.findById(id);
        String indName = ind != null ? ind.getName() : id;
        List<IndRelation> rels = relationRepository.findByIndicatorId(id);
        List<IndLineageImpact.Ref> downstream = new ArrayList<>();
        for (IndRelation rel : rels) {
            if (!"构成".equals(rel.getType())) {
                continue;
            }
            IndIndicator target = indicatorRepository.findById(rel.getTargetId());
            if (target == null) {
                continue;
            }
            IndLineageImpact.Ref ref = new IndLineageImpact.Ref();
            ref.setId(target.getId());
            ref.setName(target.getName());
            downstream.add(ref);
        }
        List<IndLineageImpact.Consumer> consumers = new ArrayList<>(CONSUMER_KINDS.length);
        for (int i = 0; i < CONSUMER_KINDS.length; i += 1) {
            IndLineageImpact.Consumer c = new IndLineageImpact.Consumer();
            c.setId("CON-" + id + "-" + i);
            c.setKind(CONSUMER_KINDS[i][0]);
            c.setName(CONSUMER_KINDS[i][1]);
            c.setOwner(CONSUMER_KINDS[i][2]);
            consumers.add(c);
        }
        IndLineageImpact impact = new IndLineageImpact();
        impact.setConsumers(consumers);
        impact.setIndicators(downstream);
        impact.setRisk(downstream.size() >= 2 ? "高" : downstream.size() == 1 ? "中" : "低");
        impact.setNote("口径或状态变更将影响 " + downstream.size() + " 个衍生指标、"
            + consumers.size() + " 个消费端（" + indName + "）");
        return impact;
    }

    /** 因子拆解（契约 indicatorFactors）：率指标拆分子/分母，量指标按构成项 */
    public List<IndFactor> factors(String id) {
        IndIndicator ind = mustIndicator(id);
        IndCompose compose = indicatorQueryService.compose(id);
        List<IndFactor> factors = new ArrayList<>(compose.getItems().size());
        for (IndComposeItem item : compose.getItems()) {
            IndFactor f = new IndFactor();
            f.setName(item.getName());
            f.setRole(factorRole(ind.getKind(), item.getName()));
            f.setValue(item.getValue());
            f.setUnit(ind.getUnit());
            f.setNote(String.format(Locale.ROOT, "%.1f%% 占比", item.getRatio()));
            factors.add(f);
        }
        return factors;
    }

    /**
     * 根因贡献度（契约 rootCause）：按二级单位拆「实际 vs 计划」偏离。
     * 计划值由同比反推：plan = cum / (1 + yoy/100)，同比 -100% 时分母为 0 兜底 cum。
     */
    public List<IndContribution> rootCause(String id) {
        List<IndUnitValue> rows = indicatorQueryService.units(id, null);
        List<IndAnalytics.ContributionPart> parts = new ArrayList<>(rows.size());
        for (IndUnitValue row : rows) {
            double plan = IndCalculator.safeDiv(row.getCum(), 1 + row.getYoy() / 100, row.getCum());
            parts.add(new IndAnalytics.ContributionPart(row.getUnitName(), row.getCum(), plan));
        }
        return IndAnalytics.contributions(parts);
    }

    /* ==================== 内部 ==================== */

    private IndIndicator mustIndicator(String id) {
        IndIndicator ind = indicatorRepository.findById(id);
        if (ind == null) {
            throw new ServiceException("指标不存在：" + (id != null ? id : ""), 404);
        }
        return ind;
    }

    /** 因子角色（移植 demoReaders.factorRole） */
    private static String factorRole(String kind, String name) {
        if (!"rate".equals(kind)) {
            return "构成项";
        }
        return name != null && name.contains("分子") ? "分子" : "分母";
    }
}