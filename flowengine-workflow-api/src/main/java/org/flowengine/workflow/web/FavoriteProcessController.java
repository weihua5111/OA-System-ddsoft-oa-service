package org.flowengine.workflow.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.FavoriteProcessApplicationService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 收藏流程控制器
 * API前缀: /workflow/favorite
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/favorite", "/workflow/workflow/favorite"})
@Tag(name = "收藏流程管理", description = "流程收藏相关接口")
public class FavoriteProcessController {

    private final FavoriteProcessApplicationService favoriteProcessApplicationService;

    /**
     * 收藏流程
     */
    @PostMapping({"/", "/add"})
    @Operation(summary = "收藏流程", description = "收藏指定的流程定义")
    @SaCheckPermission("workflow:favorite:add")
    @Validated
    public R<Void> favorite(
            @Parameter(description = "流程定义Key") @RequestParam String procKey) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("收藏流程: procKey={}, userId={}", procKey, userId);
        favoriteProcessApplicationService.favorite(userId, procKey);
        return R.ok();
    }

    /**
     * 取消收藏
     */
    @DeleteMapping({"/{procKey}", "/remove/{procKey}"})
    @Operation(summary = "取消收藏", description = "取消收藏指定的流程定义")
    @SaCheckPermission("workflow:favorite:remove")
    public R<Void> cancelFavorite(
            @Parameter(description = "流程定义Key") @PathVariable String procKey) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("取消收藏: procKey={}, userId={}", procKey, userId);
        favoriteProcessApplicationService.cancelFavorite(userId, procKey);
        return R.ok();
    }

    /**
     * 获取收藏列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取收藏列表", description = "获取当前用户的收藏流程列表")
    public R<Map<String, Object>> getFavoriteList(
            @Parameter(description = "关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(required = false, defaultValue = "20") Integer size) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("获取收藏列表: userId={}, keyword={}", userId, keyword);
        return R.ok(favoriteProcessApplicationService.getFavoriteList(userId, keyword, page, size));
    }

    /**
     * 检验是否已收藏
     */
    @GetMapping("/check/{procKey}")
    @Operation(summary = "检验是否已收藏", description = "检验当前用户是否已收藏指定流程")
    public R<Map<String, Object>> isFavorite(
            @Parameter(description = "流程定义Key") @PathVariable String procKey) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("检验是否已收藏: procKey={}, userId={}", procKey, userId);
        return R.ok(Map.of(
                "isFavorite", favoriteProcessApplicationService.isFavorite(userId, procKey)
        ));
    }

    /**
     * 获取收藏数量
     */
    @GetMapping("/count")
    @Operation(summary = "获取收藏数量", description = "获取当前用户的收藏流程数量")
    public R<Map<String, Object>> getFavoriteCount() {
        String userId = StpUtil.getLoginIdAsString();
        log.info("获取收藏数量: userId={}", userId);
        return R.ok(Map.of(
                "count", favoriteProcessApplicationService.getFavoriteCount(userId)
        ));
    }

    @PostMapping("/top")
    @Operation(summary = "收藏置顶(兼容)")
    public R<Void> top(@RequestParam String procKey) {
        String userId = StpUtil.getLoginIdAsString();
        favoriteProcessApplicationService.topFavorite(userId, procKey);
        return R.ok();
    }

    @PostMapping("/sort")
    @Operation(summary = "收藏排序(兼容)")
    public R<Map<String, Object>> sort(@RequestBody Map<String, Object> request) {
        String userId = StpUtil.getLoginIdAsString();
        @SuppressWarnings("unchecked")
        List<String> procKeys = (List<String>) request.get("procKeys");
        return R.ok(favoriteProcessApplicationService.sortFavorite(userId, procKeys));
    }

    /**
     * 批量收藏
     */
    @PostMapping("/batch")
    @Operation(summary = "批量收藏", description = "批量收藏多个流程")
    @SaCheckPermission("workflow:favorite:add")
    @Validated
    public R<Map<String, Object>> batchFavorite(@RequestBody Map<String, Object> request) {
        String userId = StpUtil.getLoginIdAsString();
        @SuppressWarnings("unchecked")
        List<String> procKeys = (List<String>) request.get("procKeys");
        log.info("批量收藏: procKeys={}, userId={}", procKeys, userId);
        return R.ok(favoriteProcessApplicationService.batchFavorite(userId, procKeys));
    }

    /**
     * 批量取消收藏
     */
    @DeleteMapping("/batch")
    @Operation(summary = "批量取消收藏", description = "批量取消收藏多个流程")
    @SaCheckPermission("workflow:favorite:remove")
    @Validated
    public R<Map<String, Object>> batchCancelFavorite(@RequestBody Map<String, Object> request) {
        String userId = StpUtil.getLoginIdAsString();
        @SuppressWarnings("unchecked")
        List<String> procKeys = (List<String>) request.get("procKeys");
        log.info("批量取消收藏: procKeys={}, userId={}", procKeys, userId);
        return R.ok(favoriteProcessApplicationService.batchCancelFavorite(userId, procKeys));
    }
}
