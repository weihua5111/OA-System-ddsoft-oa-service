package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.indicator.application.service.IndicatorProService;
import org.flowengine.indicator.application.service.IndicatorQueryService;
import org.flowengine.indicator.domain.model.IndCaliber;
import org.flowengine.indicator.domain.model.IndCaliberVersion;
import org.flowengine.indicator.domain.model.IndCompose;
import org.flowengine.indicator.domain.model.IndContribution;
import org.flowengine.indicator.domain.model.IndFactor;
import org.flowengine.indicator.domain.model.IndGrainResult;
import org.flowengine.indicator.domain.model.IndIndicatorRow;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.model.IndRelation;
import org.flowengine.indicator.domain.model.IndSemantic;
import org.flowengine.indicator.domain.model.IndTrendSeries;
import org.flowengine.indicator.domain.model.IndUnitValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 20261115-chenweihua
 * 指标基础读接口（B1，契约 PATHS.indicators/indicatorDetail/indicatorSeries/indicatorUnits/indicatorCompose）
 * ＋专业能力读（B2，契约 indicatorGrain/indicatorSemantics/caliberList/caliberVersions/indicatorRelations/
 * indicatorFactors/rootCause）。
 * Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §5.1）。
 * 路径字面 /api/*：与前端 contract.ts 一一对应，前端 DS 切接口态零改动。
 */
@Slf4j
@RestController("indicatorController")
@RequestMapping("/api/indicators")
@RequiredArgsConstructor
public class IndicatorController {

    private final IndicatorQueryService indicatorQueryService;
    private final IndicatorProService indicatorProService;

    /** 指标分页列表（不传 page/pageSize 返回全量，与演示层一致） */
    @SaCheckPermission("indicator:indicator:list")
    @GetMapping
    public R<IndPage<IndIndicatorRow>> list(IndQuery query) {
        return R.ok(indicatorQueryService.pageIndicators(query));
    }

    /** 指标详情（含派生值与月度序列） */
    @SaCheckPermission("indicator:indicator:query")
    @GetMapping("/{id}")
    public R<IndIndicatorRow> detail(@PathVariable String id) {
        return R.ok(indicatorQueryService.detail(id));
    }

    /** 趋势序列（12 槽，未出数月份 null） */
    @SaCheckPermission("indicator:indicator:query")
    @GetMapping("/{id}/series")
    public R<IndTrendSeries> series(@PathVariable String id) {
        return R.ok(indicatorQueryService.series(id));
    }

    /** 单位口径（unitId 缺省取二级单位，否则下钻） */
    @SaCheckPermission("indicator:indicator:query")
    @GetMapping("/{id}/units")
    public R<List<IndUnitValue>> units(@PathVariable String id,
                                       @RequestParam(required = false) String unitId) {
        return R.ok(indicatorQueryService.units(id, unitId));
    }

    /** 构成拆解（单元>维度>因子） */
    @SaCheckPermission("indicator:indicator:query")
    @GetMapping("/{id}/compose")
    public R<IndCompose> compose(@PathVariable String id) {
        return R.ok(indicatorQueryService.compose(id));
    }

    /** 多粒度折叠（契约 indicatorGrain）。grain ∈ 月/季/年，缺省「月」 */
    @SaCheckPermission("indicator:indicator:query")
    @GetMapping("/{id}/grain")
    public R<IndGrainResult> grain(@PathVariable String id,
                                   @RequestParam(required = false) String grain) {
        return R.ok(indicatorProService.grain(id, grain));
    }

    /** 语义层定义（契约 indicatorSemantics） */
    @SaCheckPermission("indicator:indicator:query")
    @GetMapping("/{id}/semantics")
    public R<IndSemantic> semantics(@PathVariable String id) {
        return R.ok(indicatorProService.semantics(id));
    }

    /** 口径列表（契约 caliberList） */
    @SaCheckPermission("indicator:caliber:list")
    @GetMapping("/{id}/calibers")
    public R<List<IndCaliber>> calibers(@PathVariable String id) {
        return R.ok(indicatorProService.calibers(id));
    }

    /** 口径版本历史（契约 caliberVersions）。cid 为口径名称 */
    @SaCheckPermission("indicator:caliber:list")
    @GetMapping("/{id}/calibers/{cid}/versions")
    public R<List<IndCaliberVersion>> caliberVersions(@PathVariable String id,
                                                      @PathVariable String cid) {
        return R.ok(indicatorProService.caliberVersions(id, cid));
    }

    /** 指标关系（契约 indicatorRelations） */
    @SaCheckPermission("indicator:relation:list")
    @GetMapping("/{id}/relations")
    public R<List<IndRelation>> relations(@PathVariable String id) {
        return R.ok(indicatorProService.relations(id));
    }

    /** 因子拆解（契约 indicatorFactors） */
    @SaCheckPermission("indicator:indicator:query")
    @GetMapping("/{id}/factors")
    public R<List<IndFactor>> factors(@PathVariable String id) {
        return R.ok(indicatorProService.factors(id));
    }

    /** 根因贡献度（契约 rootCause） */
    @SaCheckPermission("indicator:indicator:query")
    @GetMapping("/{id}/root-cause")
    public R<List<IndContribution>> rootCause(@PathVariable String id) {
        return R.ok(indicatorProService.rootCause(id));
    }
}