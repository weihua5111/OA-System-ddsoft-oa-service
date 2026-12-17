package org.flowengine.filemanager.domain.model.filemanager.value;

import lombok.Getter;
import lombok.Setter;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

/**
 * 20261215-chenweihua：表单附件「扫码上传」会话。
 *
 * <p>依赖：JDK（SecureRandom / Base64）。
 * 被依赖：application 层的 {@code FeScanUploadService} 与 {@code FeScanUploadSessionStore}（Redis 存取需要无参构造与读写器）。
 * 约束：会话只存在于 Redis、不落库；令牌只能上传，读不到任何文件，因此本类不持有任何文件内容。</p>
 */
@Getter
@Setter
public class ScanUploadSession {

    public static final String STATUS_WAITING = "WAITING";
    public static final String STATUS_DONE = "DONE";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_CLOSED = "CLOSED";

    private static final SecureRandom RANDOM = new SecureRandom();

    private String sessionId;
    /** 一次性令牌：只出现在二维码链接里，只能上传 */
    private String token;
    private String ownerUserId;
    private String ownerUserName;
    private String tenantId;
    /** 与控件 accept 一致，空串表示不限制 */
    private String accept;
    private int maxFiles;
    private long createdAt;
    private long expireAt;
    private boolean closed;

    /**
     * @param ttlSeconds 令牌有效期，源自「二维码扫开后的可用时长」这一业务口径
     */
    public static ScanUploadSession create(String ownerUserId, String ownerUserName, String tenantId,
                                           String accept, int maxFiles, long nowMillis, long ttlSeconds) {
        ScanUploadSession session = new ScanUploadSession();
        session.sessionId = randomToken(16);
        session.token = randomToken(32);
        session.ownerUserId = ownerUserId;
        session.ownerUserName = ownerUserName;
        session.tenantId = tenantId;
        session.accept = accept == null ? "" : accept;
        session.maxFiles = maxFiles;
        session.createdAt = nowMillis;
        session.expireAt = nowMillis + ttlSeconds * 1000L;
        session.closed = false;
        return session;
    }

    public boolean isExpired(long nowMillis) {
        return nowMillis >= expireAt;
    }

    public boolean canUpload(long nowMillis) {
        return !closed && !isExpired(nowMillis);
    }

    public int remaining(int uploadedCount) {
        return Math.max(0, maxFiles - uploadedCount);
    }

    public String status(long nowMillis, int uploadedCount) {
        if (closed) {
            return STATUS_CLOSED;
        }
        if (isExpired(nowMillis)) {
            return STATUS_EXPIRED;
        }
        return uploadedCount >= maxFiles ? STATUS_DONE : STATUS_WAITING;
    }

    public void close() {
        this.closed = true;
    }

    /**
     * 与桌面端 beforeUpload 同一套 accept 判定：扩展名（.pdf）、MIME（application/pdf）、MIME 前缀（image/*）三种写法都认。
     */
    public boolean accepts(String fileName, String contentType) {
        if (accept == null || accept.isBlank()) {
            return true;
        }
        String extension = extensionOf(fileName);
        String mime = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        for (String raw : accept.split(",")) {
            String item = raw.trim();
            if (item.isEmpty()) {
                continue;
            }
            if (item.startsWith(".")) {
                if (extension.equals(item.substring(1).toLowerCase(Locale.ROOT))) {
                    return true;
                }
            } else if (item.endsWith("/*")) {
                if (mime.startsWith(item.substring(0, item.length() - 1).toLowerCase(Locale.ROOT))) {
                    return true;
                }
            } else if (mime.equals(item.toLowerCase(Locale.ROOT)) || extension.equals(item.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static String extensionOf(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        return dot < 0 || dot == fileName.length() - 1
                ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String randomToken(int bytes) {
        byte[] buffer = new byte[bytes];
        RANDOM.nextBytes(buffer);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
    }
}
