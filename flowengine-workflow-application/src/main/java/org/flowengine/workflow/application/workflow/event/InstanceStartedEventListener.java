package org.flowengine.workflow.application.workflow.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.EventCcApplicationService;
import org.flowengine.workflow.application.workflow.service.NotificationApplicationService;
import org.flowengine.workflow.application.workflow.service.SubmitPostProcessService;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Set;

/**
 * 流程实例启动成功事件监听器。
 *
 * <p>20260724-新增：三层防御 L3 副作用层 —— 在主事务 commit 之后异步执行通知 / 抄送 / WebSocket 推送。
 *
 * <p>注解组合：
 * <ul>
 *   <li>{@link TransactionalEventListener}（{@code AFTER_COMMIT}）：
 *       仅在发布事件的事务<strong>成功 commit 之后</strong>才触发；事务回滚则不触发。
 *       避免"主事务回滚但通知已发出"的脏数据。</li>
 *   <li>{@link Transactional}（{@code REQUIRES_NEW}）：监听器自己用独立事务，
 *       通知 / 抄送 / 推送的写入互不干扰；监听器事务回滚不影响主流程。</li>
 *   <li>{@link Async}：在线程池异步执行，不阻塞主流程响应。</li>
 *   <li>{@code fallbackExecution = true}：如果事件是从非事务上下文发布的也能触发（兼容测试场景）。</li>
 * </ul>
 *
 * <p>失败处理：所有副作用都加了 try/catch，单条失败不影响其他副作用。
 * 监听器自身抛异常会被 Spring 异步框架吃掉 → 业务主表不受影响。
 * 如需重试可加 {@code @Retryable}（Spring Retry）；本次先不引入，保持依赖最小化。
 *
 * @author 陈伟华
 * @since 2026-07-24
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InstanceStartedEventListener {

    private final NotificationApplicationService notificationApplicationService;
    private final EventCcApplicationService eventCcApplicationService;
    private final InstInfoRepository instInfoRepository;
    // 20261111-chenweihua：复用提交后处理的抄送逻辑，触发"第一个用户任务"自己的抄送配置
    private final SubmitPostProcessService submitPostProcessService;

    /**
     * 处理 L3 副作用：通知 / 抄送。
     * 因为 publishEvent 时虽然主事务已 commit，但本方法内还有数据库写入（如果有），
     * 所以用独立的 REQUIRES_NEW 事务包裹，每条副作用单独 try/catch。
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void onInstanceStarted(InstanceStartedEvent event) {
        if (event == null || event.getInstId() == null) {
            log.warn("[L3] 收到空的 InstanceStartedEvent，跳过");
            return;
        }
        String instId = event.getInstId();
        log.info("[L3] 处理启动副作用: instId={}, procKey={}, firstStepName={}, assignees={}",
                instId, event.getProcKey(), event.getFirstStepName(),
                event.getAssigneeUsers() == null ? 0 : event.getAssigneeUsers().size());

        // 1. 待办通知（站内消息 + WebSocket 实时推送）
        sendTodoNotifications(event);

        // 2. 开始事件抄送
        triggerStartEventCc(event);

        // 3. 第一个用户任务的步骤抄送
        triggerFirstStepCc(event);
    }

    /**
     * 给所有待办人发"待办通知"。
     * 三渠道统一一条 fe_wf_subscribe_notify 记录：站内消息 + 消息中心 + WebSocket 实时弹窗。
     */
    private void sendTodoNotifications(InstanceStartedEvent event) {
        Set<String> assignees = event.getAssigneeUsers();
        if (assignees == null || assignees.isEmpty()) {
            log.info("[L3] 跳过待办通知：assignees 为空: instId={}", event.getInstId());
            return;
        }

        // 查询实例拿到 process_name 作为通知标题
        InstInfo instInfo = null;
        try {
            instInfo = instInfoRepository.findByInstId(event.getInstId()).orElse(null);
        } catch (Exception e) {
            log.warn("[L3] 查 instInfo 失败: instId={}, err={}", event.getInstId(), e.getMessage());
        }
        String processName = (instInfo != null && instInfo.getName() != null && !instInfo.getName().isBlank())
                ? instInfo.getName()
                : event.getFirstStepName();
        // 20261121-chenweihua：事件未携带首步骤名（firstStepName 为 null）时兜底用实例当前步骤名，
        // 避免新建流程的待办通知文案出现"当前节点:null"。
        String stepName = (event.getFirstStepName() != null && !event.getFirstStepName().isBlank())
                ? event.getFirstStepName()
                : (instInfo != null ? instInfo.getCurrentStepName() : null);
        String title = "您有一条【" + processName + "】业务需要办理";
        String content = "当前节点:" + stepName + ",请尽快处理";

        for (String userId : assignees) {
            if (userId == null || userId.isBlank()) {
                continue;
            }
            // 20261121-chenweihua：新建人若本身就是首步骤主办/经办，不给自己发待办通知（需求明确排除发起人）
            if (userId.equals(event.getStarterId())) {
                continue;
            }
            try {
                // sendTodoNotification 内部已自带"写 fe_wf_subscribe_notify + WebSocket 推送"
                notificationApplicationService.sendTodoNotification(
                        userId, event.getInstId(), processName, stepName, title, content);
            } catch (Exception ex) {
                // 单条失败不影响其他用户；记 warn，由监控告警补发
                log.error("[L3] 发待办通知失败: instId={}, userId={}, err={}",
                        event.getInstId(), userId, ex.getMessage(), ex);
            }
        }
    }

    /**
     * 触发开始事件抄送。
     */
    private void triggerStartEventCc(InstanceStartedEvent event) {
        if (event.getProcId() == null || event.getProcId().isBlank()) {
            log.info("[L3] 跳过开始事件抄送：procId 为空: instId={}", event.getInstId());
            return;
        }
        try {
            int n = eventCcApplicationService.triggerStartEventCc(
                    event.getInstId(), event.getProcId(), event.getStarterId());
            log.info("[L3] 开始事件抄送完成: instId={}, procId={}, count={}",
                    event.getInstId(), event.getProcId(), n);
        } catch (Exception e) {
            log.warn("[L3] 开始事件抄送失败: instId={}, procId={}, err={}",
                    event.getInstId(), event.getProcId(), e.getMessage());
        }
    }

    /**
     * 触发"第一个用户任务步骤"自己的抄送配置。
     *
     * <p>20261111-chenweihua-新增：原先只有"提交某个步骤、进入下一步"时才会调用
     * {@code SubmitPostProcessService#triggerStepCc}，引擎启动后实例停在第一个 UserTask 时
     * 没有任何代码去读该步骤的 user_config.copyList，导致：
     * "第一个步骤配了抄送人，但被抄送人的【抄送我的】里永远没有这条流程"。
     *
     * <p>为什么放在 AFTER_COMMIT 的异步监听器里而不是启动主事务里：
     * 抄送是 L3 副作用（可从配置重放），失败不能影响流程启动；且此时
     * fe_wf_inst_info.current_step_id 已由主事务提交，能准确拿到首步骤信息。
     *
     * <p>去重：{@code InstCcApplicationService.addCc} 内部按 (instId, ccToUserId) 去重，
     * 即使事件重放或该用户在前面步骤已被抄送过，也不会产生重复记录。
     */
    private void triggerFirstStepCc(InstanceStartedEvent event) {
        try {
            InstInfo instInfo = instInfoRepository.findByInstId(event.getInstId()).orElse(null);
            if (instInfo == null) {
                log.warn("[L3] 跳过首步骤抄送：实例不存在: instId={}", event.getInstId());
                return;
            }
            // 优先用主事务回填的当前步骤；兜底用事件里携带的首步骤
            String stepId = (instInfo.getCurrentStepId() != null && !instInfo.getCurrentStepId().isBlank())
                    ? instInfo.getCurrentStepId() : event.getFirstStepId();
            if (stepId == null || stepId.isBlank()) {
                log.info("[L3] 跳过首步骤抄送：无当前步骤: instId={}", event.getInstId());
                return;
            }
            String stepName = (instInfo.getCurrentStepName() != null && !instInfo.getCurrentStepName().isBlank())
                    ? instInfo.getCurrentStepName() : event.getFirstStepName();
            // 20261121-chenweihua：新建首步骤无提交弹框选择，variables 传 null → 沿用步骤预设 copyList
            int count = submitPostProcessService.triggerStepCc(
                    event.getInstId(), stepId, stepName, instInfo.getTaskid(), event.getStarterId(), null, null);
            log.info("[L3] 首步骤抄送完成: instId={}, stepId={}, count={}",
                    event.getInstId(), stepId, count);
        } catch (Exception e) {
            log.warn("[L3] 首步骤抄送失败: instId={}, err={}", event.getInstId(), e.getMessage());
        }
    }
}
