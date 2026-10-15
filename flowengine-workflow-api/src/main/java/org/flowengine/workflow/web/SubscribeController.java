package org.flowengine.workflow.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.FlowSubscribeDTO;
import org.flowengine.workflow.application.workflow.dto.SubscribeResultVO;
import org.flowengine.workflow.application.workflow.service.WorkflowSubscriptionApplicationService;
import org.flowengine.workflow.domain.model.subscription.InstSubscribe;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 订阅控制器
 * API前缀: /workflow/subscribe
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/subscribe")
@Tag(name = "订阅管理", description = "流程状态订阅相关接口")
public class SubscribeController {

    // 20261015-P1-7a：原先此处还注入了 InstSubscribeMapper / WfSubscribeNotifyMapper，
    // 由本类自行做归属校验、定向更新与内存分页。这些数据访问与业务判断已整体下沉到
    // WorkflowSubscriptionApplicationService，本层只负责参数解析与响应拼装。
    private final WorkflowSubscriptionApplicationService workflowSubscriptionApplicationService;

    /**
     * 订阅流程状态
     */
    @PostMapping("/process")
    @Operation(summary = "订阅流程状态", description = "订阅指定流程的状态变更通知")
    @SaCheckPermission("workflow:subscribe:execute")
    @Validated
    public R<Map<String, Object>> subscribe(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "订阅类型") @RequestParam(required = false, defaultValue = "all") String type) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("订阅流程状态: instId={}, userId={}, type={}", instId, userId, type);

        FlowSubscribeDTO dto = new FlowSubscribeDTO();
        dto.setInstId(instId);
        dto.setSubscribeType(type);
        SubscribeResultVO result = workflowSubscriptionApplicationService.subscribe(dto, userId);

        Map<String, Object> data = new HashMap<>();
        data.put("success", result.isSuccess());
        data.put("message", result.getMessage());
        data.put("type", result.getSubscribeType());
        data.put("expireTime", result.getExpireTime());
        return R.ok(data);
    }

    /**
     * 取消订阅
     */
    @PostMapping("/cancel")
    @Operation(summary = "取消订阅", description = "取消流程状态的订阅")
    @SaCheckPermission("workflow:subscribe:execute")
    public R<Void> unsubscribe(
            @Parameter(description = "订阅ID") @RequestParam String subscriptionId) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("取消订阅: subscriptionId={}, userId={}", subscriptionId, userId);

        Long id = parseLong(subscriptionId);
        // 20261015-P1-7a：归属校验（存在 + 属于当前用户 + 未软删除）已下沉到应用服务，
        // 校验不通过时同样静默返回成功，保持原有对外行为不变。
        workflowSubscriptionApplicationService.cancelBySubscriptionId(id, userId);
        return R.ok();
    }

    /**
     * 获取订阅列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取订阅列表", description = "获取当前用户的订阅列表")
    public R<Map<String, Object>> getSubscribeList(
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(required = false, defaultValue = "10") Integer size) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("获取订阅列表: userId={}", userId);

        int pageNo = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? 10 : size;
        int offset = (pageNo - 1) * pageSize;

        List<InstSubscribe> list = workflowSubscriptionApplicationService.getUserSubscriptions(userId, offset, pageSize);
        int total = workflowSubscriptionApplicationService.countUserSubscriptions(userId);

        Map<String, Object> data = new HashMap<>();
        data.put("list", list);
        data.put("total", total);
        data.put("page", pageNo);
        data.put("size", pageSize);
        return R.ok(data);
    }

    /**
     * 获取订阅状态
     */
    @GetMapping("/status")
    @Operation(summary = "获取订阅状态", description = "获取用户对指定流程的订阅状态")
    public R<Map<String, Object>> getSubscribeStatus(
            @Parameter(description = "流程实例ID") @RequestParam String instId) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("获取订阅状态: instId={}, userId={}", instId, userId);

        Map<String, Object> data = new HashMap<>();
        data.put("instId", instId);
        data.put("userId", userId);
        data.put("subscribed", workflowSubscriptionApplicationService.isSubscribed(instId, userId));
        return R.ok(data);
    }

    /**
     * 更新订阅
     */
    @PutMapping("/update")
    @Operation(summary = "更新订阅", description = "更新订阅的推送方式或状态")
    @SaCheckPermission("workflow:subscribe:execute")
    @Validated
    public R<Void> updateSubscribe(
            @Parameter(description = "订阅ID") @RequestParam String subscriptionId,
            @RequestBody Map<String, Object> updateData) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("更新订阅: subscriptionId={}, userId={}", subscriptionId, userId);

        Long id = parseLong(subscriptionId);
        // 20261015-P1-7a：归属校验与「enabled=false 即取消订阅 / type 变更」的判断
        // 全部下沉到应用服务，本层只管解析入参与返回。
        workflowSubscriptionApplicationService.updateSubscriptionById(id, userId, updateData);
        return R.ok();
    }

    /**
     * 获取订阅消息列表
     */
    @GetMapping("/messages")
    @Operation(summary = "获取订阅消息列表", description = "获取订阅的流程状态变更消息")
    public R<Map<String, Object>> getSubscribeMessages(
            @Parameter(description = "订阅ID") @RequestParam String subscriptionId,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(required = false, defaultValue = "10") Integer size) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("获取订阅消息列表: subscriptionId={}, userId={}", subscriptionId, userId);

        int pageNo = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? 10 : size;

        // 20261015-P1-7a：userId 归属过滤 + 内存分页原先写在本方法里，
        // 已下沉到应用服务（数据源也从 Mapper 换成 domain 端口）。
        WorkflowSubscriptionApplicationService.SubscribeMessagePage pageResult =
                workflowSubscriptionApplicationService.getUserNotifyMessages(subscriptionId, userId, pageNo, pageSize);

        Map<String, Object> data = new HashMap<>();
        data.put("list", pageResult.list());
        data.put("total", pageResult.total());
        data.put("page", pageNo);
        data.put("size", pageSize);
        return R.ok(data);
    }

    /**
     * 标记消息已读
     */
    @PostMapping("/read")
    @Operation(summary = "标记消息已读", description = "标记订阅消息为已读状态")
    @SaCheckPermission("workflow:subscribe:execute")
    public R<Void> markAsRead(
            @Parameter(description = "消息ID") @RequestParam String messageId) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("标记消息已读: messageId={}, userId={}", messageId, userId);

        // 20261015-P1-7a：原先在此用 LambdaQueryWrapper 直查通知表做归属校验、
        // 再调 Mapper.markAsRead。两步均已下沉到应用服务。
        workflowSubscriptionApplicationService.markNotifyAsRead(messageId, userId);
        return R.ok();
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (Exception ignored) {
            return null;
        }
    }
}
