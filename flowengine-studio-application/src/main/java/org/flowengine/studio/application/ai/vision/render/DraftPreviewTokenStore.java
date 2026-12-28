package org.flowengine.studio.application.ai.vision.render;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP3：草稿预览一次性 token 存储（内存、短 TTL、取用即焚）。
 * <p>
 * 渲染器通过 {@code GET /studio/ai/vision/preview/{token}} 读取未落库 UI Document 的只读 HTML，
 * 每次渲染签发新 token，消费一次立即失效；过期会话在签发/消费时惰性清理。
 */
@Component
public class DraftPreviewTokenStore {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_SESSIONS = 512;

    public record Session(String token, String tenantId, String html, int width, int height,
                          long issuedAt, long expiresAt) {
        public boolean expired(long now) {
            return now >= expiresAt;
        }
    }

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    /** 20261228-chenweihua STUDIO-AI-21 OI-1：页面/应用并排预览用可重复读取 token（过期前可多次访问）。 */
    private final Map<String, Session> reusableSessions = new ConcurrentHashMap<>();

    /** 签发一次性预览 token；ttlMs ≤ 0 时按 60s 兜底。 */
    public Session issue(String tenantId, String html, int width, int height, long ttlMs) {
        long now = System.currentTimeMillis();
        cleanup(now);
        evictIfNeeded(sessions);
        long ttl = ttlMs > 0 ? ttlMs : 60_000L;
        Session session = new Session(newToken(), tenantId, html, width, height, now, now + ttl);
        sessions.put(session.token(), session);
        return session;
    }

    /**
     * 20261228-chenweihua STUDIO-AI-21 OI-1：签发可重复读取的 UI 预览 token（过期前每次 GET 都返回同一 HTML）。
     * 用于人工审阅「生成页 vs 参考图」并排对比：iframe 刷新/切换视口可重复读取；
     * 一次性渲染 token 仍走 {@link #issue} + {@link #consume}，语义不变。ttlMs ≤ 0 时按 10min 兜底。
     */
    public Session issueReusable(String tenantId, String html, int width, int height, long ttlMs) {
        long now = System.currentTimeMillis();
        cleanup(now);
        evictIfNeeded(reusableSessions);
        long ttl = ttlMs > 0 ? ttlMs : 600_000L;
        Session session = new Session(newToken(), tenantId, html, width, height, now, now + ttl);
        reusableSessions.put(session.token(), session);
        return session;
    }

    /** 读取可重复预览 token（不消费；不存在或已过期返回 null）。 */
    public Session peekReusable(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        Session session = reusableSessions.get(token.trim());
        if (session == null) {
            return null;
        }
        if (session.expired(System.currentTimeMillis())) {
            reusableSessions.remove(session.token(), session);
            return null;
        }
        return session;
    }

    private String newToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private void evictIfNeeded(Map<String, Session> target) {
        if (target.size() < MAX_SESSIONS) {
            return;
        }
        // 淘汰最早过期的会话，避免内存无限增长
        target.entrySet().stream()
                .min((a, b) -> Long.compare(a.getValue().expiresAt(), b.getValue().expiresAt()))
                .ifPresent(entry -> target.remove(entry.getKey(), entry.getValue()));
    }

    /** 取用并作废 token；不存在或已过期返回 null。 */
    public Session consume(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        Session session = sessions.remove(token.trim());
        if (session == null) {
            return null;
        }
        if (session.expired(System.currentTimeMillis())) {
            return null;
        }
        return session;
    }

    /** 主动作废（如渲染失败后回收）；同时清理可重复预览 token。 */
    public boolean revoke(String token) {
        if (token == null) {
            return false;
        }
        boolean removedOneTime = sessions.remove(token) != null;
        boolean removedReusable = reusableSessions.remove(token) != null;
        return removedOneTime || removedReusable;
    }

    public int activeCount() {
        cleanup(System.currentTimeMillis());
        return sessions.size() + reusableSessions.size();
    }

    public void clear() {
        sessions.clear();
        reusableSessions.clear();
    }

    private void cleanup(long now) {
        sessions.entrySet().removeIf(entry -> entry.getValue().expired(now));
        reusableSessions.entrySet().removeIf(entry -> entry.getValue().expired(now));
    }
}
