package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.partner.procurement.application.service.TenderCockpitService;
import org.flowengine.partner.procurement.application.service.TenderTodoService;
import org.flowengine.partner.procurement.application.view.CockpitSnapshot;
import org.flowengine.partner.procurement.application.view.LabelValue;
import org.flowengine.partner.procurement.application.view.MetricDef;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 采购驾驶舱与指标（契约 06 卷 §6.7 / §6.9，内部看板，需登录）。
 * 20261117-chenweihua：快照一次算全 8 组 28 指标；字典/漏斗/待办计数辅助读。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Slf4j
@SaCheckLogin
@RestController("tenderCockpitController")
@RequestMapping("/partner/procurement")
@RequiredArgsConstructor
public class TenderCockpitController {

    private final TenderCockpitService cockpitService;
    private final TenderTodoService todoService;

    @GetMapping("/cockpit/snapshot")
    public R<CockpitSnapshot> snapshot() {
        return R.ok(cockpitService.snapshot());
    }

    @GetMapping("/metric/dictionary")
    public R<List<MetricDef>> dictionary() {
        return R.ok(cockpitService.dictionary());
    }

    @GetMapping("/stage-funnel")
    public R<List<LabelValue>> stageFunnel() {
        return R.ok(cockpitService.stageFunnel());
    }

    @GetMapping("/todo/count")
    public R<Integer> todoCount(@RequestParam String role) {
        return R.ok(todoService.count(role));
    }
}
