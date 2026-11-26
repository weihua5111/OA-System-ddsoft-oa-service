package org.flowengine.answer.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.notice.utils.FlowEngineNoticeUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 问答通知发送器（Task 6）：FlowEngineNoticeUtils 的单一边界封装。
 * 20261126-chenweihua：事务内注册 afterCommit 回调，提交后才真正发送——
 * 回滚的事务绝不产出通知（设计书 §4.2「通知发送在事务提交后」）；无事务上下文时直发。
 * moduleCode 固定 answer，contentUrl 指向 /answer/question/detail/{id}（§4.6）。
 * 事件口径（被邀请/被回答/被采纳/被评论）由调用方服务判定，自评论不发等规则在调用侧守卫。
 */
@Slf4j
@Component
public class NoticeSender {

    private static final String MODULE_CODE = "answer";

    /**
     * 发送问题相关通知（事务提交后）。
     *
     * @param content    消息内容
     * @param toUserId   接收人用户 ID
     * @param fromUserId 触发人用户 ID（可空，空串兜底）
     * @param questionId 问题 ID，决定跳转地址
     */
    public void sendQuestionNotice(String content, Long toUserId, Long fromUserId, Long questionId) {
        if (toUserId == null || questionId == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    doSend(content, toUserId, fromUserId, questionId);
                }
            });
        } else {
            doSend(content, toUserId, fromUserId, questionId);
        }
    }

    private void doSend(String content, Long toUserId, Long fromUserId, Long questionId) {
        // 边界守卫：afterCommit 回调在事务提交后执行，此处抛异常会冒泡给业务调用方
        // （业务已提交却收到失败）。通知属旁路，失败只记日志，四个消费方统一受益。
        try {
            String url = "/answer/question/detail/" + questionId;
            FlowEngineNoticeUtils.sendMsg(content, url, url,
                    String.valueOf(toUserId), fromUserId == null ? "" : String.valueOf(fromUserId), MODULE_CODE);
        } catch (Exception e) {
            log.error("问答通知发送失败: questionId={}, toUserId={}", questionId, toUserId, e);
        }
    }
}
