package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.filemanager.config.FileManagerRedisConfig;
import org.flowengine.filemanager.domain.model.filemanager.value.ScanUploadSession;
import org.flowengine.filemanager.domain.model.filemanager.value.ScanUploadedFile;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 20261215-chenweihua：扫码上传会话的 Redis 存取。
 *
 * <p>依赖：{@code fileManagerRedisTemplate}（键 string、值 JSON）。
 * 被依赖：{@code FeScanUploadService}。
 * 约束：令牌与会话只存 Redis、不落库；所有键都带 TTL，会话过期后自然消失。
 * 文件数上限用独立的原子计数器承担，避免「读会话 → 改会话 → 写会话」在并发上传时互相覆盖。</p>
 */
@Service
public class FeScanUploadSessionStore {

    private static final String KEY_PREFIX = FileManagerRedisConfig.CACHE_PREFIX + "scan:";

    private final RedisTemplate<String, Object> redisTemplate;

    public FeScanUploadSessionStore(@Qualifier("fileManagerRedisTemplate") RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void save(ScanUploadSession session, Duration ttl) {
        redisTemplate.opsForValue().set(sessionKey(session.getSessionId()), session, ttl);
        redisTemplate.opsForValue().set(tokenKey(session.getToken()), session.getSessionId(), ttl);
    }

    public ScanUploadSession findById(String sessionId) {
        Object value = redisTemplate.opsForValue().get(sessionKey(sessionId));
        return value instanceof ScanUploadSession session ? session : null;
    }

    public ScanUploadSession findByToken(String token) {
        Object sessionId = redisTemplate.opsForValue().get(tokenKey(token));
        return sessionId instanceof String id ? findById(id) : null;
    }

    /** 关闭会话：元数据留到 TTL 结束（桌面端轮询要能读到 CLOSED），令牌索引立刻删掉，手机端再传即被拒。 */
    public void close(ScanUploadSession session, Duration ttl) {
        session.close();
        redisTemplate.opsForValue().set(sessionKey(session.getSessionId()), session, ttl);
        redisTemplate.delete(tokenKey(session.getToken()));
    }

    /** 原子占位：返回 false 表示已达上限（并发上传也只会放行 maxFiles 个）。 */
    public boolean tryReserveSlot(String sessionId, int maxFiles, Duration ttl) {
        String key = countKey(sessionId);
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redisTemplate.expire(key, ttl);
        }
        if (count != null && count > maxFiles) {
            redisTemplate.opsForValue().increment(key, -1);
            return false;
        }
        return count != null;
    }

    public void releaseSlot(String sessionId) {
        redisTemplate.opsForValue().increment(countKey(sessionId), -1);
    }

    public void appendFile(String sessionId, ScanUploadedFile file, Duration ttl) {
        String key = filesKey(sessionId);
        redisTemplate.opsForList().rightPush(key, file);
        // 列表在首次写入时才创建，TTL 必须补上，否则文件列表会比会话活得更久
        Long expire = redisTemplate.getExpire(key);
        if (expire == null || expire < 0) {
            redisTemplate.expire(key, ttl);
        }
    }

    public List<ScanUploadedFile> listFiles(String sessionId) {
        List<Object> raw = redisTemplate.opsForList().range(filesKey(sessionId), 0, -1);
        List<ScanUploadedFile> files = new ArrayList<>();
        if (raw == null) {
            return files;
        }
        for (Object item : raw) {
            if (item instanceof ScanUploadedFile file) {
                files.add(file);
            }
        }
        return files;
    }

    /** 按令牌限流：窗口内超过上限返回 false。窗口与上限由调用方给，存储侧只负责原子计数。 */
    public boolean tryAcquireRate(String token, int limitPerWindow, Duration window) {
        String key = rateKey(token);
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redisTemplate.expire(key, window.toSeconds(), TimeUnit.SECONDS);
        }
        return count != null && count <= limitPerWindow;
    }

    private String sessionKey(String sessionId) {
        return KEY_PREFIX + "session:" + sessionId;
    }

    private String tokenKey(String token) {
        return KEY_PREFIX + "token:" + token;
    }

    private String filesKey(String sessionId) {
        return KEY_PREFIX + "files:" + sessionId;
    }

    private String countKey(String sessionId) {
        return KEY_PREFIX + "count:" + sessionId;
    }

    private String rateKey(String token) {
        return KEY_PREFIX + "rate:" + token;
    }
}
