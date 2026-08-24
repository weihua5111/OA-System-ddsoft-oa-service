package org.flowengine.infrastructure.im.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class ImIdempotentService {
    private final Set<String> processedKeys = ConcurrentHashMap.newKeySet();

    public boolean tryAcquire(String key, long expireSeconds) {
        boolean added = processedKeys.add(key);
        log.info("[Idempotent] tryAcquire key={} added={}", key, added);
        return added;
    }

    public void release(String key) {
        processedKeys.remove(key);
    }

    public boolean isProcessed(String key) {
        return processedKeys.contains(key);
    }

    public String generateKey(String userId, String sessionId, String msgId, String deviceId) {
        return String.format("idempotent:%s:%s:%s:%s", userId, sessionId, msgId, deviceId);
    }
}
