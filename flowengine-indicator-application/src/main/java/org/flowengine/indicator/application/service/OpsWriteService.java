package org.flowengine.indicator.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.indicator.application.support.IndAuditWriter;
import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.model.IndAssessRow;
import org.flowengine.indicator.domain.model.IndSubscription;
import org.flowengine.indicator.domain.model.IndSupervision;
import org.flowengine.indicator.domain.model.IndTicket;
import org.flowengine.indicator.domain.model.IndTicketDraft;
import org.flowengine.indicator.domain.model.IndTicketFlow;
import org.flowengine.indicator.domain.repository.IndOpsRepository;
import org.flowengine.indicator.domain.repository.IndTicketRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 运营域写应用服务（B4：工单新建/流转、督办操作、考核评分、场景关注、收藏、订阅保存/启停，8 端点）。
 * 只注入 Repository 端口；校验手写 if＋ServiceException；事务内审计＋写后缓存失效。
 *
 * <p>工单状态机（任务书 §4.2-10 要求 409，演示层无守卫，此处按任务书收紧）：
 * approve/reject 需「待处理」；feedback 需「处理中」且审批步已完成；confirm/return 需 awaitConfirm。
 * 动作集合以 TS 契约为准：approve/reject/feedback/confirm/return（任务书写的 delay 不作数）。
 * 订阅归属当前登录用户：启停按 id＋userId 查，跨用户一律 404。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OpsWriteService {

    private final IndTicketRepository ticketRepository;
    private final IndOpsRepository opsRepository;
    private final IndCacheSupport cacheSupport;
    private final IndAuditWriter auditWriter;

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 9. 新建工单（契约 ticketCreate → {id}）：工单号后端发号 WO2026{1000+序号} */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createTicket(IndTicketDraft draft) {
        if (draft == null) {
            throw new ServiceException("工单内容不能为空", 400);
        }
        if (StringUtils.isBlank(draft.getType())) {
            throw new ServiceException("工单类型不能为空", 400);
        }
        if (StringUtils.isBlank(draft.getIndicatorId())) {
            throw new ServiceException("工单必须关联指标", 400);
        }
        if (StringUtils.isBlank(draft.getTitle())) {
            throw new ServiceException("工单标题不能为空", 400);
        }
        String at = LocalDateTime.now().format(TIME_FORMAT);
        IndTicket ticket = new IndTicket();
        ticket.setId("WO2026" + (1000 + ticketRepository.countTickets() + 1));
        ticket.setType(draft.getType());
        ticket.setIndicatorId(draft.getIndicatorId());
        ticket.setIndicatorName(draft.getIndicatorName());
        ticket.setUnitId(draft.getUnitId());
        ticket.setUnitName(draft.getUnitName());
        ticket.setTitle(draft.getTitle());
        ticket.setInitiator(draft.getInitiator());
        ticket.setLevel(draft.getLevel());
        ticket.setCreatedAt(at);
        ticket.setStatus("待处理");
        ticket.setFeedback("");
        ticket.setAwaitConfirm(false);
        ticket.setFlow(buildInitFlow(at));
        try {
            ticketRepository.insertTicket(ticket);
        } catch (DuplicateKeyException e) {
            // 并发发号撞车时 DB 主键兜底，提示重试而不是落重复单
            throw new ServiceException("工单号冲突，请重试", 409);
        }
        auditWriter.write("新建工单", "ticket", ticket.getId(), null, ticket);
        cacheSupport.evictHomeCache();
        return Map.of("id", ticket.getId());
    }

    /** 10. 工单流转（契约 ticketAction → {id,status}）：非法流转 409 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> ticketAction(String id, String action, String remark) {
        IndTicket ticket = ticketRepository.findTicketById(id);
        if (ticket == null) {
            throw new ServiceException("工单不存在", 404);
        }
        if (!"approve".equals(action) && !"reject".equals(action) && !"feedback".equals(action)
            && !"confirm".equals(action) && !"return".equals(action)) {
            throw new ServiceException("未知工单操作：" + (action != null ? action : ""), 400);
        }
        checkTicketState(ticket, action);
        List<IndTicketFlow> flow = ticket.getFlow();
        if (flow == null || flow.size() < 4) {
            throw new ServiceException("工单流转数据不完整", 500);
        }
        String before = auditWriter.snapshot(ticket);
        String at = LocalDateTime.now().format(TIME_FORMAT);
        switch (action) {
            case "approve" -> {
                flow.get(1).setDone(true);
                flow.get(1).setTime(at);
                ticket.setStatus("处理中");
            }
            case "reject" -> {
                flow.get(0).setDone(true);
                flow.get(1).setDone(false);
                ticket.setStatus("待处理");
            }
            case "feedback" -> {
                flow.get(2).setDone(true);
                flow.get(2).setTime(at);
                ticket.setFeedback(remark != null && !remark.isBlank() ? remark : "已处理。");
                ticket.setStatus("处理中");
                ticket.setAwaitConfirm(true);
            }
            case "confirm" -> {
                flow.get(3).setDone(true);
                flow.get(3).setTime(at);
                ticket.setStatus("处理完成");
                ticket.setAwaitConfirm(false);
            }
            default -> {
                // return：退回责任人重新处理
                flow.get(2).setDone(false);
                ticket.setAwaitConfirm(false);
                ticket.setStatus("处理中");
            }
        }
        ticketRepository.updateTicket(ticket);
        auditWriter.write("工单流转", "ticket", id, before, auditWriter.snapshot(ticket));
        cacheSupport.evictHomeCache();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("status", ticket.getStatus());
        return result;
    }

    /** 11. 督办操作（契约 supervisionAction → {id}）：urge/complete/delay */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> supervisionAction(String id, String action) {
        IndSupervision task = ticketRepository.findSupervisionById(id);
        if (task == null) {
            throw new ServiceException("督办任务不存在", 404);
        }
        if (!"urge".equals(action) && !"complete".equals(action) && !"delay".equals(action)) {
            throw new ServiceException("未知督办操作：" + (action != null ? action : ""), 400);
        }
        String before = auditWriter.snapshot(task);
        switch (action) {
            case "urge" -> task.setUrged((task.getUrged() != null ? task.getUrged() : 0) + 1);
            case "complete" -> {
                task.setStatus("已办结");
                task.setProgress(100);
            }
            default -> task.setStatus("申请延期");
        }
        ticketRepository.updateSupervision(task);
        auditWriter.write("督办操作", "supervision", id, before, auditWriter.snapshot(task));
        cacheSupport.evictHomeCache();
        return Map.of("id", id);
    }

    /** 12. 保存考核评分（契约 assessScoreSave → {unitId}）：0~100，单位不存在 404 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveAssessScore(String unitId, Double score, String remark) {
        if (StringUtils.isBlank(unitId)) {
            throw new ServiceException("考核单位不能为空", 400);
        }
        if (score == null || score < 0 || score > 100) {
            throw new ServiceException("考核评分须在 0~100 之间", 400);
        }
        IndAssessRow existing = opsRepository.findAssessScores().stream()
            .filter(r -> unitId.equals(r.getUnitId())).findFirst().orElse(null);
        String before = auditWriter.snapshot(existing);
        boolean updated = opsRepository.updateAssessScore(unitId, score, remark != null ? remark : "");
        if (!updated) {
            throw new ServiceException("考核单位不存在：" + unitId, 404);
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("unitId", unitId);
        after.put("leaderScore", score);
        after.put("leaderRemark", remark != null ? remark : "");
        auditWriter.write("保存考核评分", "assessScore", unitId, before, auditWriter.snapshot(after));
        cacheSupport.evictHomeCache();
        return Map.of("unitId", unitId);
    }

    /** 13. 关注/取消关注场景（契约 sceneFollow → {id}）：显式 followed，非取反 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> sceneFollow(String id, Boolean followed) {
        if (StringUtils.isBlank(id)) {
            throw new ServiceException("场景 id 不能为空", 400);
        }
        if (followed == null) {
            throw new ServiceException("关注状态不能为空", 400);
        }
        if (!opsRepository.sceneExists(id)) {
            throw new ServiceException("监测场景不存在：" + id, 404);
        }
        Long userId = LoginHelper.getUserId();
        boolean was = opsRepository.findFollowedSceneIds(userId).contains(id);
        opsRepository.setSceneFollow(id, userId, followed);
        auditWriter.write("关注场景", "scene", id, Map.of("followed", was), Map.of("followed", followed));
        return Map.of("id", id);
    }

    /** 14. 收藏/取消收藏（契约 favoriteToggle → {favorites}）：返回收藏后的完整列表 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> favoriteToggle(String id) {
        if (StringUtils.isBlank(id)) {
            throw new ServiceException("指标 id 不能为空", 400);
        }
        Long userId = LoginHelper.getUserId();
        List<String> current = opsRepository.findFavoriteIds(userId);
        boolean favorite = !current.contains(id);
        opsRepository.setFavorite(id, userId, favorite);
        List<String> favorites = opsRepository.findFavoriteIds(userId);
        auditWriter.write("收藏指标", "favorite", id,
            Map.of("favorites", current), Map.of("favorites", favorites));
        return Map.of("favorites", favorites);
    }

    /**
     * 15. 保存订阅（契约 subscriptionSave → {id}）：id 后端生成；
     * 同一用户＋目标重复订阅覆盖更新（保留原 id），不报错（任务书 §4.2-20）。
     * 前端携带的 id 一律不信任：只认按归属查到的既有 id，防止越权改他人订阅。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveSubscription(IndSubscription subscription) {
        if (subscription == null) {
            throw new ServiceException("订阅内容不能为空", 400);
        }
        if (StringUtils.isBlank(subscription.getTargetType()) || StringUtils.isBlank(subscription.getTargetId())) {
            throw new ServiceException("订阅目标不能为空", 400);
        }
        // 白名单与 TS 契约 targetType: '指标'|'场景'|'分类' 一致；越界值提前 400，不落 DB 触发列长异常
        String targetType = subscription.getTargetType();
        if (!"指标".equals(targetType) && !"场景".equals(targetType) && !"分类".equals(targetType)) {
            throw new ServiceException("订阅目标类型须为 指标/场景/分类", 400);
        }
        Long userId = LoginHelper.getUserId();
        IndSubscription existing = opsRepository.findSubscriptionByTarget(
            userId, subscription.getTargetType(), subscription.getTargetId());
        String before = auditWriter.snapshot(existing);
        subscription.setId(existing != null ? existing.getId() : IdWorker.getIdStr());
        if (subscription.getEnabled() == null) {
            subscription.setEnabled(true);
        }
        opsRepository.saveSubscription(subscription, userId);
        auditWriter.write("保存订阅", "subscription", subscription.getId(), before, auditWriter.snapshot(subscription));
        return Map.of("id", subscription.getId());
    }

    /** 16. 订阅启停（契约 subscriptionToggle → {id}）：取反；非本人订阅 404 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleSubscription(String id) {
        Long userId = LoginHelper.getUserId();
        IndSubscription subscription = opsRepository.findSubscriptionById(id, userId);
        if (subscription == null) {
            throw new ServiceException("订阅不存在：" + (id != null ? id : ""), 404);
        }
        String before = auditWriter.snapshot(subscription);
        boolean enabled = !Boolean.TRUE.equals(subscription.getEnabled());
        opsRepository.updateSubscriptionEnabled(id, enabled);
        subscription.setEnabled(enabled);
        auditWriter.write("启停订阅", "subscription", id, before, auditWriter.snapshot(subscription));
        return Map.of("id", id);
    }

    /* ==================== 内部装配 ==================== */

    /** 状态机守卫：非法流转 409（任务书 §4.2-10） */
    private void checkTicketState(IndTicket ticket, String action) {
        String status = ticket.getStatus();
        boolean allowed = switch (action) {
            case "approve", "reject" -> "待处理".equals(status);
            case "feedback" -> "处理中".equals(status)
                && ticket.getFlow() != null && ticket.getFlow().size() >= 2
                && Boolean.TRUE.equals(ticket.getFlow().get(1).getDone());
            case "confirm", "return" -> Boolean.TRUE.equals(ticket.getAwaitConfirm());
            default -> false;
        };
        if (!allowed) {
            throw new ServiceException("工单当前状态「" + status + "」不允许执行「" + action + "」操作", 409);
        }
    }

    /** 新建工单四步流转（actor 与演示层一致：运监发起/审批/反馈/确认） */
    private List<IndTicketFlow> buildInitFlow(String at) {
        List<IndTicketFlow> flow = new ArrayList<>(4);
        flow.add(flowStep("运监发起", "张明", at, true));
        flow.add(flowStep("运监主管审批", "王强", "", false));
        flow.add(flowStep("责任人处理反馈", "陈莉", "", false));
        flow.add(flowStep("运监确认", "张明", "", false));
        return flow;
    }

    private IndTicketFlow flowStep(String step, String actor, String time, boolean done) {
        IndTicketFlow f = new IndTicketFlow();
        f.setStep(step);
        f.setActor(actor);
        f.setTime(time);
        f.setDone(done);
        return f;
    }
}