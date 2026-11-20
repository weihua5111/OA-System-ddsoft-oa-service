package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "指标监测-治理写", description = "治理写操作：预警规则保存与启停、静默窗口、抑制配置、通知路由维护")
public class GovernanceWriteController {

    private final GovernanceWriteService governanceWriteService;

    /** 保存预警规则（六元组唯一 409；等级数 2~4） */
    @SaCheckPermission("indicator:alert:rule:save")
    @PostMapping("/alert/rules")
    @Operation(summary = "保存预警规则（六元组唯一 409；等级数 2~4）")
    public R<Map<String, Object>> saveRule(@RequestBody RuleSaveRequest body) {
        return R.ok(governanceWriteService.saveRule(body != null ? body.rule() : null));
    }

    /** 规则启停（取反） */
    @SaCheckPermission("indicator:alert:rule:save")
    @PutMapping("/alert/rules/{id}/status")
    @Operation(summary = "预警规则启停（取反）")
    public R<Map<String, Object>> toggleRule(@PathVariable String id,
                                             @RequestBody(required = false) IdRequest body) {
        return R.ok(governanceWriteService.toggleRule(id));
    }

    /** 保存静默窗口（不得与既有启用中的静默重叠） */
    @SaCheckPermission("indicator:alert:rule:save")
    @PostMapping("/alert/silences")
    @Operation(summary = "保存静默窗口（不得与启用中的静默重叠）")
    public R<Map<String, Object>> saveSilence(@RequestBody SilenceSaveRequest body) {
        return R.ok(governanceWriteService.saveSilence(body != null ? body.silence() : null));
    }

    /** 保存抑制配置（范围不得为空） */
    @SaCheckPermission("indicator:alert:rule:save")
    @PostMapping("/alert/inhibitions")
    @Operation(summary = "保存抑制配置（范围不得为空）")
    public R<Map<String, Object>> saveInhibition(@RequestBody InhibitionSaveRequest body) {
        return R.ok(governanceWriteService.saveInhibition(body != null ? body.inhibition() : null));
    }

    /** 保存通知路由（渠道必须 available=true） */
    @SaCheckPermission("indicator:alert:rule:save")
    @PostMapping("/alert/routes")
    @Operation(summary = "保存通知路由（渠道必须 available=true）")
    public R<Map<String, Object>> saveRoute(@RequestBody RouteSaveRequest body) {
        return R.ok(governanceWriteService.saveRoute(body != null ? body.route() : null));
    }
}