package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.indicator.api.dto.IdRequest;
import org.flowengine.indicator.api.dto.InhibitionSaveRequest;
import org.flowengine.indicator.api.dto.RouteSaveRequest;
import org.flowengine.indicator.api.dto.RuleSaveRequest;
import org.flowengine.indicator.api.dto.SilenceSaveRequest;
import org.flowengine.indicator.application.service.GovernanceWriteService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 20261115-chenweihua
 * 治理域写接口（B4，契约 alertRuleSave/alertRuleToggle/silenceSave/inhibitionSave/routeSave，5 端点）。
 * Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §5.1）。
 */
@Slf4j
@RestController("indicatorGovernanceWriteController")
@RequestMapping("/api")
@RequiredArgsConstructor
public class GovernanceWriteController {

    private final GovernanceWriteService governanceWriteService;

    /** 保存预警规则（六元组唯一 409；等级数 2~4） */
    @SaCheckPermission("indicator:alert:rule:save")
    @PostMapping("/alert/rules")
    public R<Map<String, Object>> saveRule(@RequestBody RuleSaveRequest body) {
        return R.ok(governanceWriteService.saveRule(body != null ? body.rule() : null));
    }

    /** 规则启停（取反） */
    @SaCheckPermission("indicator:alert:rule:save")
    @PutMapping("/alert/rules/{id}/status")
    public R<Map<String, Object>> toggleRule(@PathVariable String id,
                                             @RequestBody(required = false) IdRequest body) {
        return R.ok(governanceWriteService.toggleRule(id));
    }

    /** 保存静默窗口（不得与既有启用中的静默重叠） */
    @SaCheckPermission("indicator:alert:rule:save")
    @PostMapping("/alert/silences")
    public R<Map<String, Object>> saveSilence(@RequestBody SilenceSaveRequest body) {
        return R.ok(governanceWriteService.saveSilence(body != null ? body.silence() : null));
    }

    /** 保存抑制配置（范围不得为空） */
    @SaCheckPermission("indicator:alert:rule:save")
    @PostMapping("/alert/inhibitions")
    public R<Map<String, Object>> saveInhibition(@RequestBody InhibitionSaveRequest body) {
        return R.ok(governanceWriteService.saveInhibition(body != null ? body.inhibition() : null));
    }

    /** 保存通知路由（渠道必须 available=true） */
    @SaCheckPermission("indicator:alert:rule:save")
    @PostMapping("/alert/routes")
    public R<Map<String, Object>> saveRoute(@RequestBody RouteSaveRequest body) {
        return R.ok(governanceWriteService.saveRoute(body != null ? body.route() : null));
    }
}