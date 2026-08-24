package org.flowengine.application.im.service;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.flowengine.application.im.dto.SysMessageDTO;
import org.flowengine.im.domain.model.aggregate.ImSysMessage;
import org.flowengine.im.domain.repository.ImSysMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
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

    @Transactional
    public SysMessageDTO sendSysMessage(String userId, String toUserId, String title,
                                      String content, String contentType) {
        ImSysMessage msg = ImSysMessage.create(
            UUID.randomUUID().toString(),
            userId,
            toUserId,
            title,
            content,
            contentType
        );
        msg.setReceived(true);
        ImSysMessage saved = sysMessageRepository.save(msg);
        return toDTO(saved);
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
