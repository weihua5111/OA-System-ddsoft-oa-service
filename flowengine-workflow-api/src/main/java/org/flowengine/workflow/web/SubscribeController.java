package org.flowengine.workflow.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.FlowSubscribeDTO;
import org.flowengine.workflow.application.workflow.dto.SubscribeResultVO;
import org.flowengine.workflow.application.workflow.service.WorkflowSubscriptionApplicationService;
import org.flowengine.workflow.domain.model.subscription.InstSubscribe;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstSubscribeMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeNotifyMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstSubscribePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribeNotifyPO;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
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

    private final WorkflowSubscriptionApplicationService workflowSubscriptionApplicationService;
    private final InstSubscribeMapper instSubscribeMapper;
    private final WfSubscribeNotifyMapper wfSubscribeNotifyMapper;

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
        if (id != null) {
            InstSubscribePO po = instSubscribeMapper.selectById(id);
            if (po != null && userId.equals(po.getUserId()) && po.getDelFlag() != null && po.getDelFlag() == 0) {
                workflowSubscriptionApplicationService.unsubscribe(po.getInstId(), userId);
            }
        }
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
        if (id == null) {
            return R.ok();
        }

        InstSubscribePO po = instSubscribeMapper.selectById(id);
        if (po == null || !userId.equals(po.getUserId()) || po.getDelFlag() == null || po.getDelFlag() != 0) {
            return R.ok();
        }

        Object enabled = updateData.get("enabled");
        if (enabled instanceof Boolean && !((Boolean) enabled)) {
            workflowSubscriptionApplicationService.unsubscribe(po.getInstId(), userId);
            return R.ok();
        }

        Object type = updateData.get("type");
        if (type == null) {
            type = updateData.get("subscribeType");
        }
        if (type != null) {
            po.setSubscribeType(String.valueOf(type));
        }
        po.setUpdateTime(LocalDateTime.now());
        instSubscribeMapper.updateById(po);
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

        List<WfSubscribeNotifyPO> all = wfSubscribeNotifyMapper.selectBySubscribeId(subscriptionId);
        List<WfSubscribeNotifyPO> filtered = all == null ? List.of() : all.stream()
                .filter(it -> userId.equals(it.getUserId()))
                .toList();

        int total = filtered.size();
        int from = Math.min((pageNo - 1) * pageSize, total);
        int to = Math.min(from + pageSize, total);
        List<WfSubscribeNotifyPO> paged = filtered.subList(from, to);

        Map<String, Object> data = new HashMap<>();
        data.put("list", paged);
        data.put("total", total);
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

        WfSubscribeNotifyPO po = wfSubscribeNotifyMapper.selectOne(
                new LambdaQueryWrapper<WfSubscribeNotifyPO>()
                        .eq(WfSubscribeNotifyPO::getNotifyId, messageId)
                        .eq(WfSubscribeNotifyPO::getUserId, userId)
                        .eq(WfSubscribeNotifyPO::getDelFlag, 0)
                        .last("LIMIT 1")
        );
        if (po != null) {
            wfSubscribeNotifyMapper.markAsRead(messageId);
        }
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
