package org.flowengine.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;

/** D9 多端与集成共用的签名、防重放、幂等键与事件留痕支撑。 */
@Component
@RequiredArgsConstructor
public class D9ActionSupport {

    private final D8ActionSupport d8;

    public String requirePermission(String permission) {
        return d8.requirePermission(permission);
    }

    public String requireAnyPermission(String... permissions) {
        return d8.requireAnyPermission(permissions);
    }

    public Long actorId() {
        return d8.actorId();
    }

    public void appendEvent(String eventType, String aggregateType, String aggregateId, String tenantId, Object body) {
        d8.appendEvent(eventType, aggregateType, aggregateId, tenantId, body);
    }

    public String writeJson(Object value) {
        return d8.writeJson(value);
    }

    /** 幂等键必须显式提供且长度受控，避免无键重复写入。 */
    public String requireRequestKey(Object value) {
        String key = value == null ? null : String.valueOf(value).trim();
        if (key == null || key.isEmpty() || key.length() > 128) {
            throw new ServiceException("[D9_REQUEST_KEY_INVALID] requestKey 必须为 1~128 字符");
        }
        return key;
    }

    public String requireNonBlank(Object value, String label) {
        String text = value == null ? null : String.valueOf(value).trim();
        if (text == null || text.isEmpty()) {
            throw new ServiceException("[D9_INVALID_PARAM] " + label + " 不能为空");
        }
        return text;
    }

    /** 校验外部回调/免登签名的时间窗口，返回当前秒级时间戳。 */
    public long verifyTimestamp(Object value, long maxSkewSeconds) {
        if (value == null) {
            throw new ServiceException("[D9_SIGNATURE_INVALID] 缺少时间戳");
        }
        long ts;
        try {
            ts = Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw new ServiceException("[D9_SIGNATURE_INVALID] 时间戳格式非法");
        }
        if (Math.abs(Instant.now().getEpochSecond() - ts) > maxSkewSeconds) {
            throw new ServiceException("[D9_SIGNATURE_EXPIRED] 签名超出允许时间窗口");
        }
        return ts;
    }

    public String hmacSha256(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HmacSHA256 不可用", e);
        }
    }

    public String verifyHmac(String secret, String data, String signature) {
        if (secret == null || secret.isBlank() || signature == null || signature.isBlank()) {
            throw new ServiceException("[D9_SIGNATURE_INVALID] 缺少签名或密钥");
        }
        String expected = hmacSha256(secret, data);
        // 兼容开放平台 webhook 的 v1= 签名头格式与裸 hex 摘要
        String provided = signature.startsWith("v1=") ? signature.substring(3) : signature;
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8))) {
            throw new ServiceException("[D9_SIGNATURE_INVALID] 签名校验失败");
        }
        return expected;
    }

    public String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /** 生成规范化的签名载荷，避免字段顺序歧义。 */
    public String canonical(String... parts) {
        return String.join("|", parts);
    }

    public Map<String, Object> result(String key, Object value) {
        return Map.of(key, value);
    }
}
