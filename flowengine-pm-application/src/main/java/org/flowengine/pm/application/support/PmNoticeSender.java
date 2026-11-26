package org.flowengine.pm.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.notice.utils.FlowEngineNoticeUtils;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.flowengine.pm.domain.repository.PmNotificationRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;

/**
 * PM 通知发送器（20261127-chenweihua，照 answer NoticeSender 范例）
 * <p>
 * 自有通知中心落库 + 通用站内推送；事务提交后才推送，失败只记日志不回滚业务。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PmNoticeSender {

    private final PmNotificationRepository notificationRepository;

    public void send(Long toUserId, Long projectId, String eventType, String title, String content,
                     String targetType, Long targetId) {
        if (toUserId == null) {
            return;
        }
        PmNotification n = new PmNotification();
        n.setUserId(toUserId);
        n.setProjectId(projectId);
        n.setEventType(eventType);
        n.setTitle(title);
        n.setContent(content);
        n.setTargetType(targetType);
        n.setTargetId(targetId);
        n.setIsRead("0");
        n.setTenantId(LoginHelper.getTenantId());
        n.setCreateTime(LocalDateTime.now());
        notificationRepository.insert(n);

        String url = targetType == null ? "/pm/index" : "/pm/projects/detail/" + projectId;
        Runnable push = () -> {
            try {
                FlowEngineNoticeUtils.sendMsg(content, url, null, String.valueOf(toUserId),
                        LoginHelper.getUserIdStr(), "pm");
            } catch (Exception e) {
                log.error("[PmNotice] 站内推送失败 toUserId={} event={}", toUserId, eventType, e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    push.run();
                }
            });
        } else {
            push.run();
        }
    }
}