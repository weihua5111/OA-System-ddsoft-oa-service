package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageAckDTO;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.service.ImMessageDeliveryService;
import org.flowengine.application.im.service.ImMessageDispatchService;
import org.flowengine.application.im.service.ImMessageStateService;
import org.springframework.stereotype.Service;

/**
 * IM消息投递服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImMessageDeliveryServiceImpl implements ImMessageDeliveryService {

    private final ImMessageDispatchService dispatchService;
    private final ImMessageStateService stateService;

    @Override
    public void deliver(MessageDTO message) {
        if (message == null || message.getMsgId() == null) return;
        if (stateService.isProcessed(message.getMsgId())) {
            log.debug("[IM-Delivery] 消息已处理，忽略重复投递: msgId={}", message.getMsgId());
            return;
        }
        stateService.markProcessed(message.getMsgId());
        dispatchService.dispatch(message);
    }

    @Override
    public void ack(String msgId, String userId, String status) {
        if (msgId == null || msgId.isBlank()) return;
        stateService.ack(new MessageAckDTO(msgId, userId, status, System.currentTimeMillis(), null));
        dispatchService.ack(msgId, userId, status);
    }
}
