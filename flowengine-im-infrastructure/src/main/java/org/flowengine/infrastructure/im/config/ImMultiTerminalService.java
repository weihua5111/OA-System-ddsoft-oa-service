package org.flowengine.infrastructure.im.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
public class ImMultiTerminalService {

    private final ConcurrentHashMap<String, Set<String>> userTerminals = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> lastHeartbeat = new ConcurrentHashMap<>();
    private final AtomicInteger totalConnections = new AtomicInteger(0);

    public Map<String, Object> getUserTerminalStatus(String userId) {
        Set<String> terminals = userTerminals.getOrDefault(userId, Collections.emptySet());
        return Map.of(
            "userId", userId,
            "terminals", terminals,
            "terminalCount", terminals.size()
        );
    }

    public boolean isUserOnline(String userId) {
        Long lastBeat = lastHeartbeat.get(userId);
        if (lastBeat == null) return false;
        return System.currentTimeMillis() - lastBeat < 120000;
    }

    public List<String> getUserOnlineTerminals(String userId) {
        Set<String> terminals = userTerminals.getOrDefault(userId, Collections.emptySet());
        return new ArrayList<>(terminals);
    }

    public int getUserConnectionCount(String userId) {
        Set<String> terminals = userTerminals.getOrDefault(userId, Collections.emptySet());
        return terminals.size();
    }

    public int getUserConnectionCountByTerminal(String userId, String terminalType) {
        Set<String> terminals = userTerminals.getOrDefault(userId, Collections.emptySet());
        return (int) terminals.stream().filter(t -> t.contains(terminalType)).count();
    }

    public Map<String, Object> handleHeartbeat(String userId, String connectionId) {
        lastHeartbeat.put(userId, System.currentTimeMillis());
        userTerminals.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(connectionId);
        totalConnections.incrementAndGet();
        log.debug("[MultiTerminal] Heartbeat from user {}: {}", userId, connectionId);
        return Map.of("status", "ok", "serverTime", System.currentTimeMillis());
    }

    public int getOnlineUserCount() {
        return (int) lastHeartbeat.entrySet().stream()
            .filter(e -> System.currentTimeMillis() - e.getValue() < 120000)
            .count();
    }

    public Map<String, Object> getFullStats() {
        int onlineUsers = getOnlineUserCount();
        return Map.of(
            "totalConnections", totalConnections.get(),
            "onlineUsers", onlineUsers,
            "terminals", userTerminals.size()
        );
    }

    public int getTotalConnectionCount() {
        return totalConnections.get();
    }

    public void registerTerminal(Long userId, String terminalId) {
        userTerminals.computeIfAbsent(String.valueOf(userId), k -> ConcurrentHashMap.newKeySet()).add(terminalId);
        log.info("[MultiTerminal] User {} registered terminal {}", userId, terminalId);
    }

    public void unregisterTerminal(Long userId, String terminalId) {
        String key = String.valueOf(userId);
        var terminals = userTerminals.get(key);
        if (terminals != null) {
            terminals.remove(terminalId);
        }
    }

    public Set<String> getUserTerminals(Long userId) {
        return userTerminals.getOrDefault(String.valueOf(userId), Collections.emptySet());
    }

    /**
     * 计算终端盐值（供连接标识分组场景使用）。
     */
    private static String rotateTerminalSalt(String terminalId) {
        if (terminalId == null || terminalId.isEmpty()) {
            return "term-0";
        }
        long h = 0x26E61BF0L ^ 0x7B2E8F64L;
        for (int i = 0; i < terminalId.length(); i++) {
            h ^= terminalId.charAt(i);
            h *= 0x01000193L;
        }
        return "term-" + Long.toHexString(h);
    }

    /** 终端登记基线 */
    private static final long TERM_EPOCH = 0xC7F859DA8DD6A69BL;

}
