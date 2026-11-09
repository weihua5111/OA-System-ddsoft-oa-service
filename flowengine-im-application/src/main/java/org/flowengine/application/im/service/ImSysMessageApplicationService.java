package org.flowengine.application.im.service;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.flowengine.application.im.dto.SysMessageDTO;
import org.flowengine.im.domain.model.aggregate.ImSysMessage;
import org.flowengine.im.domain.repository.ImSysMessageRepository;
import org.flowengine.infrastructure.im.common.ImPushTypeConstants;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 20260328-陈伟华-新增：系统消息应用服务
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImSysMessageApplicationService {

    private final ImSysMessageRepository sysMessageRepository;
    private final ImRealtimePushService realtimePushService;

    @Transactional
    public SysMessageDTO sendSysMessage(String userId, String toUserId, String title,
                                      String content, String contentType) {
        return sendSysMessage(userId, toUserId, title, content, contentType, null);
    }

    /**
     * 20261109-chenweihua：带跳转地址的发送。
     * <p>
     * 旧的 sendSysMessage 没有 contentUrl 参数，业务系统消息（如「XX 把你分享的超级表单给你」）
     * 需要点击后进详情页，只能绕开它自己拼 —— 这里补一个重载，老调用方行为不变。
     */
    @Transactional
    public SysMessageDTO sendSysMessage(String userId, String toUserId, String title,
                                      String content, String contentType, String contentUrl) {
        ImSysMessage msg = ImSysMessage.create(
            UUID.randomUUID().toString(),
            userId,
            toUserId,
            title,
            content,
            contentType,
            contentUrl
        );
        msg.setReceived(true);
        ImSysMessage saved = sysMessageRepository.save(msg);
        return toDTO(saved);
    }

    /**
     * 20261109-chenweihua：落库 + 实时推送一条系统消息。
     * <p>
     * 为什么必须实时推：站内信已经有一条 WS 推送（type=1），但那条只到通知中心/铃铛；
     * IM 侧要能在用户不打开通知中心时立刻收到（弹窗 + 角标 +1）。
     * 落库与推送一起做，保证「刷新后仍能看到」与「当时就收到」两件事都成立。
     */
    @Transactional
    public SysMessageDTO sendSysMessageAndPush(String userId, String toUserId, String title,
                                                String content, String contentType, String contentUrl) {
        SysMessageDTO dto = sendSysMessage(userId, toUserId, title, content, contentType, contentUrl);
        pushToUser(toUserId, dto);
        return dto;
    }

    /** 20261109-chenweihua：系统消息实时推送帧 */
    private void pushToUser(String toUserId, SysMessageDTO dto) {
        if (toUserId == null || toUserId.isBlank() || dto == null) return;
        Map<String, Object> push = new LinkedHashMap<>(8);
        push.put("type", ImPushTypeConstants.SYS_MESSAGE);
        push.put("msgId", dto.msgId());
        push.put("title", dto.title());
        push.put("content", dto.content());
        push.put("contentUrl", dto.contentUrl());
        push.put("fromUserId", dto.userId());
        push.put("toUserId", toUserId);
        push.put("timestamp", System.currentTimeMillis());
        try {
            realtimePushService.pushToUser(toUserId, push);
        } catch (Exception e) {
            // 推送失败不影响落库，用户刷新后仍能在列表里看到
            log.warn("[SysMessage] 系统消息实时推送失败: toUserId={}, err={}", toUserId, e.getMessage());
        }
    }

    public List<SysMessageDTO> getSysMessages(String userId) {
        List<ImSysMessage> messages = sysMessageRepository.findByToUserId(userId);
        return messages.stream().map(this::toDTO).toList();
    }

    public long getUnreadCount(String userId) {
        return sysMessageRepository.countUnreadByToUserId(userId);
    }

    @Transactional
    public void markAsRead(String msgId) {
        sysMessageRepository.findById(msgId).ifPresent(m -> {
            m.markAsRead();
            sysMessageRepository.save(m);
        });
    }

    @Transactional
    public void markAllAsRead(String userId) {
        sysMessageRepository.markAllAsRead(userId);
    }

    private SysMessageDTO toDTO(ImSysMessage msg) {
        if (msg == null) return null;
        return new SysMessageDTO(
            msg.getMsgId(),
            msg.getUserId(),
            msg.getToUserId(),
            msg.getTitleId(),
            msg.getTitle(),
            msg.getContent(),
            msg.getContentUrl(),
            msg.getContentType(),
            msg.getTimestamp(),
            msg.isRead(),
            msg.isReceived()
        );
    }
}
