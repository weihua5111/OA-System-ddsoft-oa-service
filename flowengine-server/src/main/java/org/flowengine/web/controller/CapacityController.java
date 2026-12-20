package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.capacity.CapacityOverviewService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 容量治理后台接口。
 *
 * 依赖：CapacityOverviewService（只读组装）。
 * 被依赖：后台「容量预警」页。
 * 约束：只转发，不含业务规则；接口只读内存快照，不在请求链路访问 Redis。
 *       用 @SaCheckLogin 而非超管专属权限——容量预警是运维日常要看的，普通登录账号也要能看。
 */
@Tag(description = "CapacityController", name = "容量治理与预警")
@RestController
@RequestMapping("/admin/capacity")
@RequiredArgsConstructor
public class CapacityController {

    private final CapacityOverviewService overviewService;

    @Operation(summary = "容量总览与预警", description = "容量档、运行时指标、连接数、当前阶梯与预警列表")
    @GetMapping("/overview")
    @SaCheckLogin
    public R<Map<String, Object>> overview() {
        return R.ok(overviewService.overview());
    }

    @Operation(summary = "在线人数阶梯表", description = "各档在线人数对应的单用户配额")
    @GetMapping("/tiers")
    @SaCheckLogin
    public R<List<Map<String, Object>>> tiers() {
        return R.ok(overviewService.tiers());
    }
}
