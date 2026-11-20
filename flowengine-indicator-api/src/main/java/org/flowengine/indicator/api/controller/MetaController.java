package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.indicator.application.service.MetaQueryService;
import org.flowengine.indicator.domain.model.IndHealth;
import org.flowengine.indicator.domain.model.IndOrg;
import org.flowengine.indicator.domain.model.IndUnitConversion;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 20261115-chenweihua
 * 元数据接口（B1：组织树 / 健康检查；B2：单位换算表）。
 * health 用 @SaIgnore：前端 DS.testConnection 在登录前也要能探测接口态是否可连。
 * 20261115-chenweihua 探活数据库/缓存/实时通道三依赖（任务书 §7.5），任一不可达返回 503；
 * 健康时返回 ok/service/time 并附 db/cache/realtimeConnections（纯增量，前端只读 ok/service/time）。
 */
@Slf4j
@RestController("indicatorMetaController")
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "指标监测-元数据", description = "元数据查询：组织树、单位换算表与健康检查")
public class MetaController {

    private final MetaQueryService metaQueryService;

    /** 组织树（集团→省→供电局） */
    @SaCheckPermission("indicator:indicator:list")
    @GetMapping("/meta/orgs")
    @Operation(summary = "组织树（集团→省→供电局）")
    public R<List<IndOrg>> orgs() {
        return R.ok(metaQueryService.orgs());
    }

    /** 单位换算表（契约 unitConversions） */
    @SaCheckPermission("indicator:indicator:list")
    @GetMapping("/meta/unit-conversions")
    @Operation(summary = "单位换算表")
    public R<List<IndUnitConversion>> unitConversions() {
        return R.ok(metaQueryService.unitConversions());
    }

    /** 健康检查（契约 health：{ok, service, time}；20261115-chenweihua 追加 db/cache/realtimeConnections） */
    @SaIgnore
    @GetMapping("/health")
    @Operation(summary = "健康检查（无需登录；探活数据库/缓存/实时通道，任一不可达返回 503）")
    public R<IndHealth> health() {
        return R.ok(metaQueryService.health());
    }
}