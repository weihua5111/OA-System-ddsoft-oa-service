package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.FavoriteRequest;
import org.flowengine.workflow.application.workflow.dto.FavoriteResult;
import org.flowengine.workflow.application.workflow.dto.SubscribeRequest;
import org.flowengine.workflow.application.workflow.dto.SubscribeResult;
import org.flowengine.workflow.application.workflow.service.SubscriptionApplicationService;
import org.flowengine.workflow.application.workflow.vo.FavoriteVO;
import org.flowengine.workflow.application.workflow.vo.SubscribeVO;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 订阅与收藏控制器 - 提供订阅和收藏相关接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/subscription")
@Tag(name = "订阅与收藏管理", description = "订阅和收藏相关接口")
public class SubscriptionController {

    private final SubscriptionApplicationService subscriptionApplicationService;

    // ==================== 订阅相关 ====================

    /**
     * 订阅流程- 兼容旧接口/process/flowSubscribe
     */
    @PostMapping("/subscribe")
    @Operation(summary = "订阅流程", description = "用户订阅流程实例的进展通知")
    public R<SubscribeResult> subscribe(
            @Validated @RequestBody SubscribeRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Name", required = false) String userName) {

        String subscribeUserId = getCurrentUserId(userId);
        String subscribeUserName = getCurrentUserName(userName);

        log.info("订阅流程请求: type={}, procKey={}, instId={}, userId={}",
                request.getSubscribeType(), request.getProcKey(), request.getInstId(), subscribeUserId);

        SubscribeResult result = subscriptionApplicationService.subscribe(request, subscribeUserId, subscribeUserName);
        return R.ok(result);
    }

    /**
     * 取消订阅
     */
    @DeleteMapping("/subscribe")
    @Operation(summary = "取消订阅", description = "取消已订阅的流程通知")
    public R<Void> unsubscribe(
            @Parameter(description = "订阅类型") @RequestParam(defaultValue = "PROCESS_INST") String subscribeType,
            @Parameter(description = "流程定义Key") @RequestParam(required = false) String procKey,
            @Parameter(description = "流程实例ID") @RequestParam(required = false) String instId,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {

        String cancelUserId = getCurrentUserId(userId);

        log.info("取消订阅请求: type={}, procKey={}, instId={}, userId={}",
                subscribeType, procKey, instId, cancelUserId);

        boolean success = subscriptionApplicationService.unsubscribe(subscribeType, procKey, instId, cancelUserId);
        return success ? R.ok() : R.fail("订阅不存在");
    }

    /**
     * 获取用户的订阅列表
     */
    @GetMapping("/subscribes")
    @Operation(summary = "获取订阅列表", description = "获取当前用户的订阅列表")
    public R<List<SubscribeVO>> getUserSubscribes(
            @Parameter(description = "订阅状态") @RequestParam(required = false) String status,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {

        String queryUserId = getCurrentUserId(userId);
        log.info("获取订阅列表: userId={}, status={}", queryUserId, status);

        List<SubscribeVO> subscribes = subscriptionApplicationService.getUserSubscriptions(queryUserId, status);
        return R.ok(subscribes);
    }

    /**
     * 校验是否已订阅
     */
    @GetMapping("/subscribes/check")
    @Operation(summary = "校验订阅状态", description = "校验用户是否已订阅指定流程")
    public R<Boolean> isSubscribed(
            @Parameter(description = "订阅类型") @RequestParam(defaultValue = "PROCESS_INST") String subscribeType,
            @Parameter(description = "流程定义Key") @RequestParam(required = false) String procKey,
            @Parameter(description = "流程实例ID") @RequestParam(required = false) String instId,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {

        String queryUserId = getCurrentUserId(userId);
        log.info("校验订阅状态: type={}, procKey={}, instId={}, userId={}",
                subscribeType, procKey, instId, queryUserId);

        boolean subscribed = subscriptionApplicationService.isSubscribed(queryUserId, subscribeType, procKey, instId);
        return R.ok(subscribed);
    }

    // ==================== 收藏相关 ====================

    /**
     * 收藏流程实例- 兼容旧接口/process/favoriteProcess
     */
    @PostMapping("/favorite")
    @Operation(summary = "收藏流程实例", description = "用户收藏常用流程实例")
    public R<FavoriteResult> favoriteProcess(
            @Validated @RequestBody FavoriteRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Name", required = false) String userName) {

        String favoriteUserId = getCurrentUserId(userId);
        String favoriteUserName = getCurrentUserName(userName);

        log.info("收藏流程请求: type={}, procKey={}, instId={}, userId={}",
                request.getFavoriteType(), request.getProcKey(), request.getInstId(), favoriteUserId);

        FavoriteResult result = subscriptionApplicationService.favoriteProcess(request, favoriteUserId, favoriteUserName);
        return R.ok(result);
    }

    /**
     * 取消收藏- 兼容旧接口/process/cancelFavoriteProcess
     */
    @DeleteMapping("/favorite")
    @Operation(summary = "取消收藏", description = "取消已收藏的流程实例")
    public R<Void> cancelFavorite(
            @Parameter(description = "收藏类型") @RequestParam(defaultValue = "PROCESS_INST") String favoriteType,
            @Parameter(description = "流程定义Key") @RequestParam(required = false) String procKey,
            @Parameter(description = "流程实例ID") @RequestParam(required = false) String instId,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {

        String cancelUserId = getCurrentUserId(userId);

        log.info("取消收藏请求: type={}, procKey={}, instId={}, userId={}",
                favoriteType, procKey, instId, cancelUserId);

        boolean success = subscriptionApplicationService.cancelFavoriteProcess(favoriteType, procKey, instId, cancelUserId);
        return success ? R.ok() : R.fail("收藏不存在");
    }

    /**
     * 获取用户的收藏列表
     */
    @GetMapping("/favorites")
    @Operation(summary = "获取收藏列表", description = "获取当前用户的收藏列表")
    public R<List<FavoriteVO>> getUserFavorites(
            @Parameter(description = "收藏状态") @RequestParam(required = false) String status,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {

        String queryUserId = getCurrentUserId(userId);
        log.info("获取收藏列表: userId={}, status={}", queryUserId, status);

        List<FavoriteVO> favorites = subscriptionApplicationService.getUserFavorites(queryUserId, status);
        return R.ok(favorites);
    }

    /**
     * 获取用户收藏夹列表
     */
    @GetMapping("/favorites/folders")
    @Operation(summary = "获取收藏夹列表", description = "获取当前用户的收藏夹列表")
    public R<List<String>> getFavoriteFolders(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {

        String queryUserId = getCurrentUserId(userId);
        log.info("获取收藏夹列表: userId={}", queryUserId);

        List<String> folders = subscriptionApplicationService.getUserFavoriteFolders(queryUserId);
        return R.ok(folders);
    }

    /**
     * 校验是否已收藏
     */
    @GetMapping("/favorites/check")
    @Operation(summary = "校验收藏状态", description = "校验用户是否已收藏指定流程")
    public R<Boolean> isFavorited(
            @Parameter(description = "收藏类型") @RequestParam(defaultValue = "PROCESS_INST") String favoriteType,
            @Parameter(description = "流程定义Key") @RequestParam(required = false) String procKey,
            @Parameter(description = "流程实例ID") @RequestParam(required = false) String instId,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {

        String queryUserId = getCurrentUserId(userId);
        log.info("校验收藏状态: type={}, procKey={}, instId={}, userId={}",
                favoriteType, procKey, instId, queryUserId);

        boolean favorited = subscriptionApplicationService.isFavorited(queryUserId, favoriteType, procKey, instId);
        return R.ok(favorited);
    }

    // ==================== 辅助方法 ====================

    /**
     * 获取当前用户ID
     */
    private String getCurrentUserId(String userId) {
        if (userId != null && !userId.isBlank()) {
            return userId;
        }
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            // 对齐要求：禁止匿名默认 admin 回退，避免未登录场景伪成功写入业务数据。
            throw new IllegalStateException("未登录或会话已失效");
        }
    }

    /**
     * 获取当前用户昵称
     */
    private String getCurrentUserName(String userName) {
        if (userName != null && !userName.isBlank()) {
            return userName;
        }
        // 兼容策略：当请求头未传用户名时，至少回退到当前登录ID；若未登录则由 getCurrentUserId 抛错终止请求。
        return getCurrentUserId(null);
    }
}
