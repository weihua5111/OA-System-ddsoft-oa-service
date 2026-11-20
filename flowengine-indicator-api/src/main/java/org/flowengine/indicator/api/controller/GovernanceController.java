package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.indicator.application.service.GovernanceQueryService;
import org.flowengine.indicator.domain.model.IndAlertInhibition;
import org.flowengine.indicator.domain.model.IndAlertResult;
import org.flowengine.indicator.domain.model.IndAlertRoute;
import org.flowengine.indicator.domain.model.IndAlertRule;
import org.flowengine.indicator.domain.model.IndAlertSilence;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQualityIssue;
import org.flowengine.indicator.domain.model.IndQualityRule;
import org.flowengine.indicator.domain.model.IndQualitySummary;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.model.IndRuleTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 20261115-chenweihua
 * 告警治理与数据质量读接口（B3）。
 * Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §5.1）。
 */
@Slf4j
@RestController("indicatorGovernanceController")
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "指标监测-治理读", description = "告警治理与数据质量只读查询：预警规则、告警结果、静默/抑制/路由配置、质量汇总与问题清单")
public class GovernanceController {

    private final GovernanceQueryService governanceQueryService;

    /** 预警规则（分页，不传 page/pageSize 返回全量） */
    @SaCheckPermission("indicator:alert:rule:list")
    @GetMapping("/alert/rules")
    @Operation(summary = "预警规则列表（分页，缺省返回全量）")
    public R<IndPage<IndAlertRule>> alertRules(IndQuery query) {
        return R.ok(governanceQueryService.alertRules(query));
    }

    /** 规则模板 */
    @SaCheckPermission("indicator:alert:rule:list")
    @GetMapping("/alert/rule-templates")
    @Operation(summary = "规则模板")
    public R<List<IndRuleTemplate>> ruleTemplates() {
        return R.ok(governanceQueryService.ruleTemplates());
    }

    /** 告警结果（按灯色从差到好排序后分页） */
    @SaCheckPermission("indicator:alert:result:list")
    @GetMapping("/alert/results")
    @Operation(summary = "告警结果（按灯色从差到好排序分页）")
    public R<IndPage<IndAlertResult>> alertResults(IndQuery query) {
        return R.ok(governanceQueryService.alertResults(query));
    }

    /** 静默配置 */
    @SaCheckPermission("indicator:alert:rule:list")
    @GetMapping("/alert/silences")
    @Operation(summary = "静默配置")
    public R<List<IndAlertSilence>> alertSilences() {
        return R.ok(governanceQueryService.alertSilences());
    }

    /** 抑制配置 */
    @SaCheckPermission("indicator:alert:rule:list")
    @GetMapping("/alert/inhibitions")
    @Operation(summary = "抑制配置")
    public R<List<IndAlertInhibition>> alertInhibitions() {
        return R.ok(governanceQueryService.alertInhibitions());
    }

    /** 通知路由 */
    @SaCheckPermission("indicator:alert:rule:list")
    @GetMapping("/alert/routes")
    @Operation(summary = "通知路由")
    public R<List<IndAlertRoute>> alertRoutes() {
        return R.ok(governanceQueryService.alertRoutes());
    }

    /** 质量汇总（counts/matrix/totalIssues/closed/closeRate/newToday） */
    @SaCheckPermission("indicator:quality:query")
    @GetMapping("/quality/summary")
    @Operation(summary = "数据质量汇总（计数/矩阵/闭环率等）")
    public R<IndQualitySummary> qualitySummary() {
        return R.ok(governanceQueryService.qualitySummary());
    }

    /** 质量问题清单 */
    @SaCheckPermission("indicator:quality:query")
    @GetMapping("/quality/issues")
    @Operation(summary = "质量问题清单")
    public R<IndPage<IndQualityIssue>> qualityIssues(IndQuery query) {
        return R.ok(governanceQueryService.qualityIssues(query));
    }

    /** 质量规则配置 */
    @SaCheckPermission("indicator:quality:query")
    @GetMapping("/quality/rules")
    @Operation(summary = "质量规则配置")
    public R<List<IndQualityRule>> qualityRules() {
        return R.ok(governanceQueryService.qualityRules());
    }
}
