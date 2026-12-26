package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.indicator.api.dto.AnomalyDetectRequest;
import org.flowengine.indicator.application.service.IndAnomalyService;
import org.flowengine.indicator.domain.model.IndAnomalyDetectResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 指标智能分析读接口（契约 PATHS.anomalyDetect：POST /api/analysis/anomaly）。
 * Controller 只做参数接收 → 转发 → 统一返回体 R.ok，业务判定在 domain.calc.IndAnomalyDetector。
 * 权限码与 D5 契约 d50402.indicator.anomaly 保持一致。
 */
@Slf4j
@RestController("indicatorAnalysisController")
@RequestMapping("/api/analysis")
@RequiredArgsConstructor
@Tag(name = "指标监测-智能分析", description = "指标异常检测与归因（确定性计算，返回来源行与告警旁证）")
public class AnalysisController {

    private final IndAnomalyService indAnomalyService;

    /** 指标异常检测与归因（请求体可空，空值时按默认口径返回真实计算结果） */
    @SaCheckPermission("indicator:indicator:query")
    @PostMapping("/anomaly")
    @Operation(summary = "指标异常检测与归因")
    public R<IndAnomalyDetectResult> anomaly(@RequestBody(required = false) AnomalyDetectRequest request) {
        AnomalyDetectRequest req = request != null ? request : new AnomalyDetectRequest(null, null, null, null);
        return R.ok(indAnomalyService.detect(req.indicatorId(), req.statYear(), req.monthNo(), req.threshold()));
    }
}
