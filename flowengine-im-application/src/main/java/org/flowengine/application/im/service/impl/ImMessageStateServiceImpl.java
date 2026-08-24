package org.flowengine.application.im.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageAckDTO;
import org.flowengine.application.im.service.ImMessageStateService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IM消息状态服务实现
 */
@Slf4j
@Service
public class ImMessageStateServiceImpl implements ImMessageStateService {

    private final Set<String> processedMsgIds = ConcurrentHashMap.newKeySet();
    private final Set<String> ackedMsgIds = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<String, List<String>> offlineMessageIndex = new ConcurrentHashMap<>();

    @Override
    public void ack(MessageAckDTO ack) {
        if (ack == null || ack.msgId() == null || ack.msgId().isBlank()) return;
        ackedMsgIds.add(ack.msgId());
        log.info("[IM-State] ACK: msgId={}, userId={}, status={}", ack.msgId(), ack.userId(), ack.status());
    }

    @Override
    public boolean isProcessed(String msgId) {
        return msgId != null && processedMsgIds.contains(msgId);
    }

    @Override
    public void markProcessed(String msgId) {
        if (msgId == null || msgId.isBlank()) return;
        processedMsgIds.add(msgId);
    }

    @Override
    public List<String> listPendingOfflineMessages(String userId) {
        if (userId == null || userId.isBlank()) return Collections.emptyList();
        return new ArrayList<>(offlineMessageIndex.getOrDefault(userId, Collections.emptyList()));
    }
}
