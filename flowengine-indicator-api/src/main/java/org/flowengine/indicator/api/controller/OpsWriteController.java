package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.indicator.api.dto.AssessScoreRequest;
import org.flowengine.indicator.api.dto.IdRequest;
import org.flowengine.indicator.api.dto.SceneFollowRequest;
import org.flowengine.indicator.api.dto.SubscriptionSaveRequest;
import org.flowengine.indicator.api.dto.SupervisionActionRequest;
import org.flowengine.indicator.api.dto.TicketActionRequest;
import org.flowengine.indicator.api.dto.TicketCreateRequest;
import org.flowengine.indicator.application.service.OpsWriteService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 20261115-chenweihua
 * 运营域写接口（B4，契约 ticketCreate/ticketAction/supervisionAction/assessScoreSave/
 * sceneFollow/favoriteToggle/subscriptionSave/subscriptionToggle，8 端点）。
 * Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §5.1）。
 * 收藏/关注/订阅归属一律取认证上下文（LoginHelper），不读前端自证头。
 */
@Slf4j
@RestController("indicatorOpsWriteController")
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "指标监测-运营台账写", description = "运营台账写操作：工单创建与流转、督办操作、考核评分、场景关注、收藏与订阅管理")
public class OpsWriteController {

    private final OpsWriteService opsWriteService;

    /** 新建工单（工单号后端发号） */
    @SaCheckPermission("indicator:ticket:create")
    @PostMapping("/tickets")
    @Operation(summary = "新建工单（工单号后端发号）")
    public R<Map<String, Object>> createTicket(@RequestBody TicketCreateRequest body) {
        return R.ok(opsWriteService.createTicket(body != null ? body.data() : null));
    }

    /** 工单流转（approve/reject/feedback/confirm/return；非法流转 409） */
    @SaCheckPermission("indicator:ticket:action")
    @PostMapping("/tickets/{id}/action")
    @Operation(summary = "工单流转（审批/驳回/反馈/确认/退回；非法流转 409）")
    public R<Map<String, Object>> ticketAction(@PathVariable String id, @RequestBody TicketActionRequest body) {
        return R.ok(opsWriteService.ticketAction(id,
            body != null ? body.action() : null, body != null ? body.remark() : null));
    }

    /** 督办操作（urge/complete/delay） */
    @SaCheckPermission("indicator:supervision:action")
    @PostMapping("/supervision/tasks/{id}/action")
    @Operation(summary = "督办操作（urge/complete/delay）")
    public R<Map<String, Object>> supervisionAction(@PathVariable String id,
                                                    @RequestBody SupervisionActionRequest body) {
        return R.ok(opsWriteService.supervisionAction(id, body != null ? body.action() : null));
    }

    /** 保存考核评分（0~100） */
    @SaCheckPermission("indicator:assess:save")
    @PostMapping("/assess/scores")
    @Operation(summary = "保存考核评分（0~100）")
    public R<Map<String, Object>> saveAssessScore(@RequestBody AssessScoreRequest body) {
        return R.ok(opsWriteService.saveAssessScore(
            body != null ? body.unitId() : null,
            body != null ? body.score() : null,
            body != null ? body.remark() : null));
    }

    /** 关注/取消关注场景（显式 followed） */
    @SaCheckPermission("indicator:scene:follow")
    @PostMapping("/scenes/{id}/follow")
    @Operation(summary = "关注/取消关注场景（显式 followed）")
    public R<Map<String, Object>> sceneFollow(@PathVariable String id, @RequestBody SceneFollowRequest body) {
        return R.ok(opsWriteService.sceneFollow(id, body != null ? body.followed() : null));
    }

    /** 收藏/取消收藏指标（返回收藏后的完整列表） */
    @SaCheckPermission("indicator:favorite:toggle")
    @PostMapping("/favorites")
    @Operation(summary = "收藏/取消收藏指标（返回收藏后完整列表）")
    public R<Map<String, Object>> favoriteToggle(@RequestBody IdRequest body) {
        return R.ok(opsWriteService.favoriteToggle(body != null ? body.id() : null));
    }

    /** 保存订阅（id 后端生成；同用户同目标重复订阅覆盖） */
    @SaCheckPermission("indicator:subscription:save")
    @PostMapping("/subscriptions")
    @Operation(summary = "保存订阅（id 后端生成；重复订阅覆盖）")
    public R<Map<String, Object>> saveSubscription(@RequestBody SubscriptionSaveRequest body) {
        return R.ok(opsWriteService.saveSubscription(body != null ? body.subscription() : null));
    }

    /** 订阅启停（取反；非本人订阅 404） */
    @SaCheckPermission("indicator:subscription:save")
    @PutMapping("/subscriptions/{id}/status")
    @Operation(summary = "订阅启停（取反；非本人订阅 404）")
    public R<Map<String, Object>> toggleSubscription(@PathVariable String id,
                                                     @RequestBody(required = false) IdRequest body) {
        return R.ok(opsWriteService.toggleSubscription(id));
    }
}