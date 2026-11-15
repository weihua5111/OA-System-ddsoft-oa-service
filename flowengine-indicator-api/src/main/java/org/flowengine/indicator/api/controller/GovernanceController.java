package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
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
public class GovernanceController {

    private final GovernanceQueryService governanceQueryService;

    /** 预警规则（分页，不传 page/pageSize 返回全量） */
    @SaCheckPermission("indicator:alert:rule:list")
    @GetMapping("/alert/rules")
    public R<IndPage<IndAlertRule>> alertRules(IndQuery query) {
        return R.ok(governanceQueryService.alertRules(query));
    }

    /** 规则模板 */
    @SaCheckPermission("indicator:alert:rule:list")
    @GetMapping("/alert/rule-templates")
    public R<List<IndRuleTemplate>> ruleTemplates() {
        return R.ok(governanceQueryService.ruleTemplates());
    }

    /** 告警结果（按灯色从差到好排序后分页） */
    @SaCheckPermission("indicator:alert:result:list")
    @GetMapping("/alert/results")
    public R<IndPage<IndAlertResult>> alertResults(IndQuery query) {
        return R.ok(governanceQueryService.alertResults(query));
    }

    /** 静默配置 */
    @SaCheckPermission("indicator:alert:rule:list")
    @GetMapping("/alert/silences")
    public R<List<IndAlertSilence>> alertSilences() {
        return R.ok(governanceQueryService.alertSilences());
    }

    /** 抑制配置 */
    @SaCheckPermission("indicator:alert:rule:list")
    @GetMapping("/alert/inhibitions")
    public R<List<IndAlertInhibition>> alertInhibitions() {
        return R.ok(governanceQueryService.alertInhibitions());
    }

    /** 通知路由 */
    @SaCheckPermission("indicator:alert:rule:list")
    @GetMapping("/alert/routes")
    public R<List<IndAlertRoute>> alertRoutes() {
        return R.ok(governanceQueryService.alertRoutes());
    }

    /** 质量汇总（counts/matrix/totalIssues/closed/closeRate/newToday） */
    @SaCheckPermission("indicator:quality:query")
    @GetMapping("/quality/summary")
    public R<IndQualitySummary> qualitySummary() {
        return R.ok(governanceQueryService.qualitySummary());
    }

    /** 质量问题清单 */
    @SaCheckPermission("indicator:quality:query")
    @GetMapping("/quality/issues")
    public R<IndPage<IndQualityIssue>> qualityIssues(IndQuery query) {
        return R.ok(governanceQueryService.qualityIssues(query));
    }

    /** 质量规则配置 */
    @SaCheckPermission("indicator:quality:query")
    @GetMapping("/quality/rules")
    public R<List<IndQualityRule>> qualityRules() {
        return R.ok(governanceQueryService.qualityRules());
    }
}
