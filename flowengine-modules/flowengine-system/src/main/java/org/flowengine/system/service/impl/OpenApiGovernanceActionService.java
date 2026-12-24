package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysOpenApiKey;
import org.flowengine.system.domain.SysWebhookDeadLetter;
import org.flowengine.system.mapper.SysOpenApiKeyMapper;
import org.flowengine.system.mapper.SysWebhookDeadLetterMapper;
import org.flowengine.system.service.OpenApiGovernanceActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/** 开放接口治理：密钥仅落哈希、轮换/撤销、Webhook HMAC 与防重放、死信落库。 */
@Service
@RequiredArgsConstructor
public class OpenApiGovernanceActionService implements OpenApiGovernanceActionPort {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long MAX_SKEW_SECONDS = 300L;

    private final SysOpenApiKeyMapper keyMapper;
    private final SysWebhookDeadLetterMapper deadLetterMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> issue(String name, Integer expireDays) {
        String tenantId = requireWrite();
        return doIssue(tenantId, name, expireDays, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rotate(Long keyId) {
        String tenantId = requireWrite();
        SysOpenApiKey old = requireKey(keyId, tenantId);
        old.setStatus("REVOKED");
        old.setRevokedAt(LocalDateTime.now());
        keyMapper.updateById(old);
        return doIssue(tenantId, old.getName(), 365, old.getKeyId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> revoke(Long keyId) {
        String tenantId = requireWrite();
        SysOpenApiKey key = requireKey(keyId, tenantId);
        key.setStatus("REVOKED");
        key.setRevokedAt(LocalDateTime.now());
        keyMapper.updateById(key);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("keyId", keyId);
        out.put("status", "REVOKED");
        return out;
    }

    @Override
    public Map<String, Object> authenticate(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new ServiceException("[OPEN_API_KEY_INVALID]");
        }
        String hash = sha256(rawKey);
        SysOpenApiKey key = keyMapper.selectOne(new LambdaQueryWrapper<SysOpenApiKey>()
            .eq(SysOpenApiKey::getKeyHash, hash));
        if (key == null || !"ACTIVE".equals(key.getStatus())) {
            throw new ServiceException("[OPEN_API_KEY_INVALID]");
        }
        if (key.getExpiresAt() != null && key.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ServiceException("[OPEN_API_KEY_EXPIRED]");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("keyId", key.getKeyId());
        out.put("tenantId", key.getTenantId());
        out.put("prefix", key.getKeyPrefix());
        out.put("name", key.getName());
        out.put("scope", "open-api");
        return out;
    }

    @Override
    public Map<String, Object> webhookSign(String webhookId, String payload, String secret, long timestamp) {
        String signature = hmac(secret, timestamp + "." + payload);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("webhookId", webhookId);
        out.put("timestamp", timestamp);
        out.put("signature", "v1=" + signature);
        out.put("algorithm", "HmacSHA256");
        out.put("replayWindowSeconds", MAX_SKEW_SECONDS);
        return out;
    }

    @Override
    public boolean webhookVerify(String payload, String secret, long timestamp, String signature) {
        if (payload == null || secret == null || signature == null) {
            return false;
        }
        long now = System.currentTimeMillis() / 1000;
        if (Math.abs(now - timestamp) > MAX_SKEW_SECONDS) {
            return false;
        }
        String expected = "v1=" + hmac(secret, timestamp + "." + payload);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
            signature.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void recordDeadLetter(String webhookId, String eventType, String payload, String signature, String error) {
        SysWebhookDeadLetter d = new SysWebhookDeadLetter();
        d.setTenantId(TenantIsolationGuard.requireTenantId());
        d.setWebhookId(webhookId);
        d.setEventType(eventType);
        d.setPayload(payload);
        d.setSignature(signature);
        d.setRetryCount(0);
        d.setLastError(error == null ? null : error.substring(0, Math.min(error.length(), 500)));
        d.setCreatedAt(LocalDateTime.now());
        deadLetterMapper.insert(d);
    }

    private Map<String, Object> doIssue(String tenantId, String name, Integer expireDays, Long rotatedFrom) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = "oa_" + HexFormat.of().formatHex(bytes);
        SysOpenApiKey key = new SysOpenApiKey();
        key.setTenantId(tenantId);
        key.setKeyPrefix(raw.substring(0, 11));
        key.setKeyHash(sha256(raw));
        key.setName(name);
        key.setStatus("ACTIVE");
        key.setRotatedFrom(rotatedFrom);
        key.setCreatedBy(safeUserId());
        key.setCreatedAt(LocalDateTime.now());
        key.setExpiresAt(LocalDateTime.now().plusDays(expireDays == null || expireDays <= 0 ? 365 : Math.min(expireDays, 3650)));
        keyMapper.insert(key);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("keyId", key.getKeyId());
        out.put("prefix", key.getKeyPrefix());
        out.put("apiKey", raw);
        out.put("name", key.getName());
        out.put("expiresAt", key.getExpiresAt());
        out.put("rotatedFrom", rotatedFrom);
        out.put("warning", "明文密钥仅本次返回，请立即保存");
        return out;
    }

    private String requireWrite() {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[OPEN_API_FORBIDDEN] 未登录");
        }
        if (!LoginHelper.isSuperAdmin(user.getUserId())
                && (user.getMenuPermission() == null || !user.getMenuPermission().contains("system:client:edit"))) {
            throw new ServiceException("[OPEN_API_FORBIDDEN] 缺少权限: system:client:edit");
        }
        return TenantIsolationGuard.requireTenantId();
    }

    private SysOpenApiKey requireKey(Long keyId, String tenantId) {
        SysOpenApiKey key = keyMapper.selectById(keyId);
        if (key == null || !tenantId.equals(key.getTenantId())) {
            throw new ServiceException("[OPEN_API_KEY_NOT_FOUND]");
        }
        return key;
    }

    private Long safeUserId() {
        try { return LoginHelper.getUserId(); } catch (Exception e) { return null; }
    }

    private String sha256(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String hmac(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}