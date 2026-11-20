package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.indicator.application.service.IndicatorProService;
import org.flowengine.indicator.domain.model.IndLineageGraph;
import org.flowengine.indicator.domain.model.IndLineageImpact;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 20261115-chenweihua
 * 血缘读接口（B2，契约 indicatorLineage/lineageImpact）。
 * 独立 /api/lineage 前缀：契约把血缘挂在指标之外的资源路径下，不与 /api/indicators 混用。
 * Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §5.1）。
 */
@Slf4j
@RestController("indicatorLineageController")
@RequestMapping("/api/lineage")
@RequiredArgsConstructor
@Tag(name = "指标监测-血缘", description = "指标血缘查询：血缘图与变更影响面分析")
public class LineageController {

    private final IndicatorProService indicatorProService;

    /** 血缘图（契约 indicatorLineage）。未知指标返回空图，与演示层优雅降级一致 */
    @SaCheckPermission("indicator:lineage:query")
    @GetMapping("/{id}")
    @Operation(summary = "指标血缘图（未知指标返回空图）")
    public R<IndLineageGraph> lineage(@PathVariable String id) {
        return R.ok(indicatorProService.lineage(id));
    }

    /** 变更影响面（契约 lineageImpact）：构成型下游指标 + 固定消费端目录 */
    @SaCheckPermission("indicator:lineage:query")
    @GetMapping("/{id}/impact")
    @Operation(summary = "变更影响面（下游指标＋固定消费端目录）")
    public R<IndLineageImpact> impact(@PathVariable String id) {
        return R.ok(indicatorProService.lineageImpact(id));
    }
}
