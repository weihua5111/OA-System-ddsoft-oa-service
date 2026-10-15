package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.SendMsgApplicationService.MsgContent;
import org.flowengine.workflow.application.workflow.service.SendMsgApplicationService.MsgSender;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 流程消息异步发送服务
 *
 * <p>这 4 个方法原先挂在 {@link SendMsgApplicationService} 上并在同类中以 {@code this.xxxAsync()} 调用。
 * {@code @Async} 依赖 AOP 代理，同类内部调用不经过代理，注解完全失效：抄送 50 人就是主线程串行
 * 发送 50 次，接口耗时随收件人数量线性增长。抽成独立 Bean 后调用方拿到的是代理对象，异步真正生效。
 *
 * <p>此处不吞 {@code SendMsgApplicationService} 的入参校验——调用方已完成校验与本表落库（催办日志、
 * 抄送记录），本类只负责把已确定的消息投递出去，发送异常不回抛，避免污染审批主流程事务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowMsgAsyncService {

    private final MsgSender msgSender;

    // ==================== 催办消息 ====================

    /**
     * 异步发送催办消息
     *
     * @param instId   流程实例ID
     * @param stepId   步骤ID
     * @param userIds  催办的用户ID列表
     * @param message  催办消息内容
     * @param instInfo 流程实例信息
     */
    @Async("workflowAsyncExecutor")
    public void sendUrgeMsgAsync(String instId, String stepId, List<String> userIds,
                                 String message, InstInfo instInfo) {
        try {
            for (String userId : userIds) {
                msgSender.send(buildUrgeMsgContent(instInfo, stepId, userId, message));
            }
            log.info("催办消息发送完成: instId={}, count={}", instId, userIds.size());
        } catch (Exception e) {
            log.error("催办消息发送失败: instId={}", instId, e);
        }
    }

    // ==================== 抄送消息 ====================

    /**
     * 异步发送抄送消息
     *
     * @param instId    流程实例ID
     * @param stepId    步骤ID
     * @param ccUserIds 抄送用户ID列表（已去重）
     * @param opinion   抄送意见
     * @param instInfo  流程实例信息
     */
    @Async("workflowAsyncExecutor")
    public void sendCCMsgAsync(String instId, String stepId, List<String> ccUserIds,
                               String opinion, InstInfo instInfo) {
        try {
            for (String userId : ccUserIds) {
                msgSender.send(buildCCMsgContent(instInfo, stepId, userId, opinion));
            }
            log.info("抄送消息发送完成: instId={}, count={}", instId, ccUserIds.size());
        } catch (Exception e) {
            log.error("抄送消息发送失败: instId={}", instId, e);
        }
    }

    // ==================== 退回消息 ====================

    /**
     * 异步发送退回消息
     *
     * @param instId        流程实例ID
     * @param fromUserId    退回操作人ID
     * @param targetUserId  接收人ID（流程发起人）
     * @param opinion       退回意见
     * @param instInfo      流程实例信息
     */
    @Async("workflowAsyncExecutor")
    public void sendBackMsgAsync(String instId, String fromUserId, String targetUserId,
                                 String opinion, InstInfo instInfo) {
        try {
            MsgContent msg = MsgContent.builder()
                    .toUserId(targetUserId)
                    .title("流程退回提醒")
                    .content(opinion != null ? opinion : "您的流程已被退回")
                    .bizId(instInfo.getInstId())
                    .bizType("workflow_back")
                    .extra(Map.of(
                            "fromUserId", fromUserId != null ? fromUserId : "",
                            "procName", instInfo.getName() != null ? instInfo.getName() : ""
                    ))
                    .build();
            msgSender.send(msg);
            log.info("退回消息发送完成: instId={}, targetUserId={}", instId, targetUserId);
        } catch (Exception e) {
            log.error("退回消息发送失败: instId={}", instId, e);
        }
    }

    // ==================== 待办消息 ====================

    /**
     * 异步发送待办消息
     *
     * @param instId   流程实例ID
     * @param stepId   步骤ID
     * @param userIds  待办用户ID列表
     * @param title    消息标题
     * @param instInfo 流程实例信息
     */
    @Async("workflowAsyncExecutor")
    public void sendTodoMsgAsync(String instId, String stepId, List<String> userIds,
                                 String title, InstInfo instInfo) {
        try {
            for (String userId : userIds) {
                MsgContent msg = MsgContent.builder()
                        .toUserId(userId)
                        .title(title != null ? title : "新的流程待办")
                        .content("您有一个新的流程待处理: " + (instInfo.getName() != null ? instInfo.getName() : ""))
                        .bizId(instInfo.getInstId())
                        .bizType("workflow_todo")
                        .stepId(stepId)
                        .extra(Map.of(
                                "instName", instInfo.getName() != null ? instInfo.getName() : "",
                                "urgency", instInfo.getUrgency() != null ? instInfo.getUrgency() : "普通"
                        ))
                        .build();
                msgSender.send(msg);
            }
            log.info("待办消息发送完成: instId={}, count={}", instId, userIds.size());
        } catch (Exception e) {
            log.error("待办消息发送失败: instId={}", instId, e);
        }
    }

    // ==================== 消息构造 ====================

    /**
     * 构建催办消息内容
     */
    private MsgContent buildUrgeMsgContent(InstInfo instInfo, String stepId,
                                           String userId, String message) {
        return MsgContent.builder()
                .toUserId(userId)
                .title("流程催办提醒")
                .content(message != null ? message : "您有一个待处理的流程需要尽快处理")
                .bizId(instInfo.getInstId())
                .bizType("workflow_urge")
                .stepId(stepId)
                .build();
    }

    /**
     * 构建抄送消息内容
     */
    private MsgContent buildCCMsgContent(InstInfo instInfo, String stepId,
                                         String userId, String opinion) {
        return MsgContent.builder()
                .toUserId(userId)
                .title("流程抄送提醒")
                .content(opinion != null ? opinion : "您收到一条流程抄送")
                .bizId(instInfo.getInstId())
                .bizType("workflow_cc")
                .stepId(stepId)
                .extra(Map.of(
                        "procName", instInfo.getName() != null ? instInfo.getName() : "",
                        "startTime", instInfo.getStartime() != null ? instInfo.getStartime().toString() : ""
                ))
                .build();
    }
}
