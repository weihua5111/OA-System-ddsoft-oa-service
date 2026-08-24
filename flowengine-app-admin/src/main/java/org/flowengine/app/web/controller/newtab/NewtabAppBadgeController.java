package org.flowengine.app.web.controller.newtab;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.service.INewtabAppBadgeService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 应用角标Controller
 * 20260515-陈伟华-应用角标管理接口
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Slf4j
@Tag(name = "应用角标管理", description = "应用角标：批量查询、单个查询")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/newtab/app-badge")
public class NewtabAppBadgeController {

    private final INewtabAppBadgeService appBadgeService;

    /**
     * 批量获取应用角标
     * 20260515-陈伟华-前端异步调用，不阻塞应用列表加载
     */
    @SaCheckLogin
    @GetMapping("/batch")
    @Operation(summary = "批量获取应用角标", description = "使用虚拟线程并行查询")
    public R<Map<Long, Integer>> getBatchBadge(
            @Parameter(description = "应用ID列表，逗号分隔") @RequestParam String appIds) {
        if (StrUtil.isBlank(appIds)) {
            return R.fail("应用ID列表不能为空");
        }

        // 20260515-陈伟华-解析应用ID列表
        List<Long> idList = Arrays.stream(appIds.split(","))
                .map(String::trim)
                .filter(StrUtil::isNotBlank)
                .map(Long::parseLong)
                .collect(Collectors.toList());

        if (idList.isEmpty()) {
            return R.fail("应用ID列表不能为空");
        }

        // 20260515-陈伟华-批量查询角标
        Map<Long, Integer> badgeMap = appBadgeService.getBatchBadge(idList);
        return R.ok(badgeMap);
    }

    /**
     * 获取单个应用角标
     * 20260515-陈伟华-实时查询单个应用的角标数量
     */
    @SaCheckLogin
    @GetMapping("/single")
    @Operation(summary = "获取单个应用角标", description = "实时查询单个应用的角标数量")
    public R<Integer> getSingleBadge(
            @Parameter(description = "应用ID") @RequestParam Long appId) {
        Integer count = appBadgeService.getSingleBadge(appId);
        return R.ok(count);
    }
}
