package org.flowengine.application.im.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.port.ImAppfaPushPort;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.model.row.ImMessageOutboxEvent;
import org.flowengine.im.domain.repository.ImMessageOutboxPort;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * 20261227-chenweihua：IM 消息事务 Outbox 派发器。
 *
 * <p>消息与 outbox 事件同事务落库后，由 afterCommit 触发本派发器批量领取；
 * 审计写入、三通道推送、群成员未读落库全部在事务提交后执行，回滚不产生幽灵审计。
 * 失败按指数退避重试，超过上限转 DEAD_LETTER 并打 ERROR 告警，不使用会丢任务的线程池。</p>
 */
@Slf4j
@Service
public class ImMessageOutboxDispatcher {

    public static final String EVENT_SEND_PUSH = "SEND_PUSH";
    public static final String EVENT_AUDIT_SEND = "AUDIT_SEND";
    public static final String EVENT_GROUP_UNREAD = "GROUP_UNREAD";

    private static final int BATCH_SIZE = 200;
    private final String workerId = UUID.randomUUID().toString().replace("-", "");

    private final ImMessageOutboxPort outboxPort;
    private final ImMessageRepository messageRepository;
    private final ImMessageAuditLogService auditLogService;
    private final ImChatSessionWriter chatSessionWriter;
    private final ImPushService pushService;
    private final org.flowengine.im.domain.repository.ImMessageMonitorPort monitorPort;
    private final ObjectProvider<ImAppfaPushPort> appfaPushPortProvider;

    public ImMessageOutboxDispatcher(ImMessageOutboxPort outboxPort,
                                     ImMessageRepository messageRepository,
                                     ImMessageAuditLogService auditLogService,
                                     ImChatSessionWriter chatSessionWriter,
                                     ImPushService pushService,
                                     org.flowengine.im.domain.repository.ImMessageMonitorPort monitorPort,
                                     ObjectProvider<ImAppfaPushPort> appfaPushPortProvider) {
        this.outboxPort = outboxPort;
        this.messageRepository = messageRepository;
        this.auditLogService = auditLogService;
        this.chatSessionWriter = chatSessionWriter;
        this.pushService = pushService;
        this.monitorPort = monitorPort;
        this.appfaPushPortProvider = appfaPushPortProvider;
    }

    /** 事务提交后异步触发；投递失败由调用方回退为同步派发，不依赖可丢弃的任务队列。 */
    @Async("imOutboxExecutor")
    public void dispatchAsync() {
        dispatchDue();
    }

    /** 周期性扫描因失败进入退避重试的事件，保证进程重启后仍可恢复。 */
    @Scheduled(fixedDelay = 2000)
    public void dispatchScheduled() {
        dispatchDue();
    }

    public void dispatchDue() {
        List<ImMessageOutboxEvent> events = outboxPort.claimDue(BATCH_SIZE, workerId);
        for (ImMessageOutboxEvent event : events) {
            try {
                // 派发线程（@Async/@Scheduled）无登录态：按事件落库时的租户恢复上下文，
                // 否则租户拦截器会把审计/群未读/推送查询打到默认租户。
                TenantHelper.dynamic(event.getTenantId(), () -> {
                    switch (event.getEventType()) {
                        case EVENT_AUDIT_SEND -> handleAudit(event);
                        case EVENT_GROUP_UNREAD -> handleGroupUnread(event);
                        case EVENT_SEND_PUSH -> handleSendPush(event);
                        default -> throw new IllegalArgumentException("未知的 Outbox 事件类型: " + event.getEventType());
                    }
                });
                outboxPort.ack(event.getId(), workerId);
            } catch (Exception e) {
                outboxPort.recordFailure(event.getId(), e.getMessage());
                log.error("[IM-OUTBOX] 事件派发失败: eventId={}, type={}, attempt={}, err={}",
                        event.getId(), event.getEventType(), event.getAttemptCount(), e.getMessage(), e);
            }
        }
    }

    private void handleAudit(ImMessageOutboxEvent event) {
        JSONObject payload = JSON.parseObject(event.getPayloadJson());
        auditLogService.logMessageSend(
                payload.getString("msgId"),
                payload.getString("clientMsgId"),
                payload.getString("sessionId"),
                payload.getString("fromUserId"),
                payload.getString("fromUsername"),
                payload.getString("toUserId"),
                null,
                payload.getString("content"),
                payload.getString("contentType"),
                payload.getString("chatType"));
    }

    private void handleGroupUnread(ImMessageOutboxEvent event) {
        JSONObject payload = JSON.parseObject(event.getPayloadJson());
        String msgId = payload.getString("msgId");
        ImMessage message = messageRepository.findById(msgId)
                .orElseThrow(() -> new IllegalStateException("群未读事件对应的消息不存在: " + msgId));
        chatSessionWriter.touchGroupMemberSessions(payload.getString("groupId"),
                payload.getString("fromUserId"), message);
    }

    private void handleSendPush(ImMessageOutboxEvent event) {
        JSONObject payload = JSON.parseObject(event.getPayloadJson());
        MessageDTO dto = payload.getObject("messageDTO", MessageDTO.class);
        String toUserId = payload.getString("toUserId");
        String fromUserId = payload.getString("fromUserId");
        long startTime = payload.getLongValue("startTime");
        String chatType = payload.getString("chatType");

        try {
            pushService.pushWithFallbackAsync(dto, toUserId);
            long cost = System.currentTimeMillis() - startTime;
            monitorPort.recordSendPerformance(dto.getMsgId(), fromUserId, toUserId, cost, true);
        } catch (Exception e) {
            monitorPort.recordOfflineFallback(dto.getMsgId(), toUserId);
            throw e;
        }

        ImAppfaPushPort appfaPushPort = appfaPushPortProvider.getIfAvailable();
        if (appfaPushPort != null) {
            appfaPushPort.push(dto, chatType);
        }
    }
}
