package org.flowengine.application.im.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImGroupNotificationService {

    private final ImGroupMemberRepository memberRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final Map<String, WebSocketSession> userSessions = new ConcurrentHashMap<>();

    public void notifyGroupUpdate(String groupId, String type, Map<String, Object> data) {
        List<String> memberIds = memberRepository.findMemberIdsByGroupId(groupId);
        Map<String, Object> notification = new HashMap<>();
        notification.put("type", "groupUpdate");
        notification.put("subType", type);
        notification.put("groupId", groupId);
        notification.put("data", data);
        notification.put("timestamp", System.currentTimeMillis());

        for (String memberId : memberIds) {
            sendToUser(memberId, notification);
        }
        log.info("[GroupNotify] 群通知已发送: groupId={}, type={}, members={}", groupId, type, memberIds.size());
    }

    private void sendToUser(String userId, Map<String, Object> message) {
        WebSocketSession session = userSessions.get(userId);
        if (session != null && session.isOpen()) {
            try {
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
            } catch (Exception e) {
                log.warn("[GroupNotify] 发送失败: userId={}", userId, e);
            }
        }
    }

    public static void registerSession(String userId, WebSocketSession session) {
        userSessions.put(userId, session);
    }

    public static void removeSession(String userId) {
        userSessions.remove(userId);
    }
}
