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
 * PM 通知发送器（，照 answer NoticeSender 范例）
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
        send(toUserId, projectId, eventType, title, content, targetType, targetId, LoginHelper.getTenantId());
    }

    /**
     * 20261215：显式传租户的重载。
     * 为什么：定时任务等无登录态线程里 LoginHelper.getTenantId() 返回 null，租户列只能靠
     * PlusTenantLineHandler 回落默认租户，多租户下会把 A 租户项目的通知写成默认租户的数据。
     * 调用方手里本来就有项目行，直接把项目租户传进来才是对的。
     */
    public void send(Long toUserId, Long projectId, String eventType, String title, String content,
                     String targetType, Long targetId, String tenantId) {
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
        n.setTenantId(tenantId);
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