package org.flowengine.appfa.compat.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.port.ImAppfaPushPort;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261027-chenweihua：PC 原生 IM → appfa 移动端实时推送适配器。
 * <p>
 * 两端共用 im_message / im_session，PC 发送后无需回写任何表，
 * 这里只把同一条消息按 appfa 旧报文口径推到 FaSseHub（appfa 前端消费的那套字段）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FaAppfaPushAdapter implements ImAppfaPushPort {

    private final FaImRealtimePublisher publisher;

    @Override
    public void push(MessageDTO message, String chatType) {
        if (message == null || message.getMsgId() == null || message.getFromId() == null
            || message.getToUserId() == null) {
            return;
        }
        try {
            String type = "group".equals(chatType) ? "group" : "friend";
            // 扩展字段按 appfa 口径给出：文件信息 + 媒体 URL（appfa 消费 contenturl/fileUrl）
            Map<String, Object> extras = new LinkedHashMap<>();
            if (message.getFileName() != null && !message.getFileName().isBlank()) {
                extras.put("fileName", message.getFileName());
            }
            if (message.getFileSize() != null) {
                extras.put("fileSize", message.getFileSize());
            }
            if (message.getDuration() != null && message.getDuration() > 0) {
                extras.put("videoDuration", message.getDuration());
            }
            if (message.getFileUrl() != null && !message.getFileUrl().isBlank()) {
                extras.put("contenturl", message.getFileUrl());
            }
            publisher.publish(message.getFromId(), message.getToUserId(), type,
                message.getContent(), message.getContentType(), message.getMsgId(),
                message.getMsgId(), extras, message.getTimestamp());
        } catch (Exception e) {
            // 移动端推送失败不影响 PC 主链路（移动端轮询/长轮询兜底）
            log.warn("[FaAppfaPush] 推送失败: msgId={}, err={}", message.getMsgId(), e.getMessage());
        }
    }
}
