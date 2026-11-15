package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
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
 * health 用 @SaIgnore：前端 DS.testConnection 在登录前也要能探测接口态是否可连，
 * 返回体只有服务名与时间，不含业务数据。
 */
@Slf4j
@RestController("indicatorMetaController")
@RequestMapping("/api")
@RequiredArgsConstructor
public class MetaController {

    private final MetaQueryService metaQueryService;

    /** 组织树（集团→省→供电局） */
    @SaCheckPermission("indicator:indicator:list")
    @GetMapping("/meta/orgs")
    public R<List<IndOrg>> orgs() {
        return R.ok(metaQueryService.orgs());
    }

    /** 单位换算表（契约 unitConversions） */
    @SaCheckPermission("indicator:indicator:list")
    @GetMapping("/meta/unit-conversions")
    public R<List<IndUnitConversion>> unitConversions() {
        return R.ok(metaQueryService.unitConversions());
    }

    /** 健康检查（契约 health：{ok, service, time}） */
    @SaIgnore
    @GetMapping("/health")
    public R<IndHealth> health() {
        return R.ok(metaQueryService.health());
    }
}