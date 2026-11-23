package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.DeviceAttestService;
import org.flowengine.admin.domain.model.business.entity.DeviceCredential;
import org.flowengine.admin.infrastructure.business.mapper.DeviceCredentialMapper;
import org.flowengine.admin.security.device.DeviceAttestProperties;
import org.flowengine.admin.security.device.SignCanonicalizer;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PSSParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 官方客户端准入服务实现（20261121-chenweihua）。
 *
 * <p>challenge 在一次请求中承担两个职责：服务端质询值 + 防重放令牌。
 * 签发时写 {@code device-attest:challenge:<value>}，验签通过后用
 * {@code setObjectIfAbsent} 原子占用 {@code device-attest:used:<value>}，
 * 第二次使用同一 challenge 必然失败。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceAttestServiceImpl implements DeviceAttestService {

    private static final String CHALLENGE_KEY_PREFIX = "device-attest:challenge:";
    private static final String USED_KEY_PREFIX = "device-attest:used:";
    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_REVOKED = "REVOKED";

    private final DeviceAttestProperties properties;
    private final DeviceCredentialMapper credentialMapper;

    @Override
    public Challenge issueChallenge() {
        String challenge = SignCanonicalizer.randomChallenge();
        long ts = Instant.now().getEpochSecond();
        int ttl = Math.max(10, properties.getChallengeTtlSeconds());
        RedisUtils.setCacheObject(CHALLENGE_KEY_PREFIX + challenge, String.valueOf(ts), ttl, TimeUnit.SECONDS);
        return new Challenge(challenge, ts);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EnrollResult enroll(EnrollRequest request, Long userId, String tenantId) {
        if (request == null || !StringUtils.hasText(request.keyId()) || !StringUtils.hasText(request.publicKey())) {
            throw new IllegalArgumentException("keyId 与 publicKey 不能为空");
        }
        if (!request.keyId().matches("[A-Za-z0-9_-]{16,64}")) {
            throw new IllegalArgumentException("keyId 格式非法（只允许 16-64 位字母数字、_、-）");
        }
        try {
            KeyFactory.getInstance("RSA").generatePublic(
                new X509EncodedKeySpec(SignCanonicalizer.parsePublicKeyDer(request.publicKey())));
        } catch (Exception e) {
            throw new IllegalArgumentException("publicKey 不是合法的 RSA 公钥（需要 SubjectPublicKeyInfo PEM）", e);
        }

        List<String> allowedSigners = properties.getRequiredSignerFingerprints();
        String presentedSigner = normalizeFingerprint(request.signerFp());
        boolean signerAllowed = allowedSigners == null || allowedSigners.stream()
            .map(DeviceAttestServiceImpl::normalizeFingerprint)
            .filter(java.util.Objects::nonNull)
            .filter(s -> !s.isEmpty())
            .anyMatch(s -> s.equals(presentedSigner));
        if ((allowedSigners != null && !allowedSigners.isEmpty()) && !signerAllowed) {
            log.warn("[DeviceAttest] enroll 拒绝：签名者指纹不在白名单 signerFp={}", request.signerFp());
            throw new IllegalArgumentException("客户端签名者指纹不在白名单");
        }

        DeviceCredential existing = credentialMapper.selectByKeyId(request.keyId());
        if (existing != null) {
            if (STATUS_REVOKED.equals(existing.getStatus())) {
                throw new IllegalArgumentException("该 keyId 已吊销，请重新生成设备密钥");
            }
            return new EnrollResult(existing.getDeviceKeyId(), existing.getKeyFp(), existing.getStatus());
        }

        String keyFp = SignCanonicalizer.keyFingerprint(request.publicKey());
        DeviceCredential entity = new DeviceCredential()
            .setDeviceKeyId(request.keyId())
            .setUserId(userId)
            .setPublicKey(request.publicKey())
            .setKeyFp(keyFp)
            .setSignerFp(request.signerFp())
            .setDeviceFp(request.deviceFp())
            .setStatus(STATUS_PENDING)
            .setTenantId(tenantId)
            .setCreateTime(LocalDateTime.now())
            .setDelFlag("0");
        credentialMapper.insert(entity);
        log.info("[DeviceAttest] 新设备注册待审批 keyId={} keyFp={} signerFp={}",
            request.keyId(), keyFp, request.signerFp());
        return new EnrollResult(request.keyId(), keyFp, STATUS_PENDING);
    }

    @Override
    public VerifyResult verify(HttpServletRequest request) {
        String keyId = request.getHeader(HEADER_KEY_ID);
        String ts = request.getHeader(HEADER_TS);
        String challenge = request.getHeader(HEADER_CHALLENGE);
        String sig = request.getHeader(HEADER_SIG);
        if (!StringUtils.hasText(keyId) || !StringUtils.hasText(ts) || !StringUtils.hasText(challenge)
            || !StringUtils.hasText(sig)) {
            return fail("missing-header", keyId, request);
        }

        String issuedTs = RedisUtils.getCacheObject(CHALLENGE_KEY_PREFIX + challenge);
        if (issuedTs == null) {
            return fail("challenge-unknown-or-expired", keyId, request);
        }

        try {
            long clientTs = Long.parseLong(ts);
            long skew = Math.abs(Instant.now().getEpochSecond() - clientTs);
            if (skew > Math.max(1, properties.getTimestampSkewSeconds())) {
                return fail("timestamp-out-of-window", keyId, request);
            }
        } catch (NumberFormatException e) {
            return fail("timestamp-invalid", keyId, request);
        }

        DeviceCredential credential = credentialMapper.selectByKeyId(keyId);
        if (credential == null || !STATUS_ACTIVE.equals(credential.getStatus())) {
            return fail("credential-not-active", keyId, request);
        }
        if (credential.getExpireTime() != null && credential.getExpireTime().isBefore(LocalDateTime.now())) {
            return fail("credential-expired", keyId, request);
        }

        String bodyHash;
        try {
            String contentType = request.getContentType();
            // JSON 由 RepeatableFilter 缓存了原始字节，可独立重算 body 摘要；
            // multipart 等流式请求无法重复读，退化为使用客户端上报的摘要（签名本身仍保护该头）。
            if (StringUtils.startsWithIgnoreCase(contentType, "application/json")) {
                bodyHash = SignCanonicalizer.bodyHash(request.getInputStream().readAllBytes());
            } else {
                bodyHash = request.getHeader(HEADER_BODY_HASH);
                if (bodyHash == null) bodyHash = SignCanonicalizer.bodyHash(new byte[0]);
            }
        } catch (IOException e) {
            return fail("body-unreadable", keyId, request);
        }

        String canonical = SignCanonicalizer.build(
            request.getMethod(), request.getRequestURI(), bodyHash, ts, challenge);
        if (!verifySignature(credential.getPublicKey(), canonical, sig)) {
            return fail("signature-invalid", keyId, request);
        }

        // 验签通过后才原子消费，避免攻击者用无效签名把别人的 challenge 占掉
        int nonceTtl = Math.max(30, properties.getNonceTtlSeconds());
        boolean firstUse = RedisUtils.setObjectIfAbsent(
            USED_KEY_PREFIX + challenge, "1", Duration.ofSeconds(nonceTtl));
        if (!firstUse) {
            return fail("challenge-replayed", keyId, request);
        }
        // 已消费的 challenge 立即失效，缩短重放窗口
        RedisUtils.deleteObject(CHALLENGE_KEY_PREFIX + challenge);
        return new VerifyResult(true, "ok");
    }

    @Override
    public boolean approve(String keyId) {
        return credentialMapper.updateStatus(keyId, STATUS_ACTIVE) > 0;
    }

    @Override
    public boolean revoke(String keyId) {
        return credentialMapper.updateStatus(keyId, STATUS_REVOKED) > 0;
    }

    @Override
    public List<DeviceCredential> listCredentials() {
        return credentialMapper.selectList(null);
    }

    private boolean verifySignature(String publicKeyPem, String canonical, String signatureBase64Url) {
        try {
            PublicKey publicKey = KeyFactory.getInstance("RSA").generatePublic(
                new X509EncodedKeySpec(SignCanonicalizer.parsePublicKeyDer(publicKeyPem)));
            Signature verifier = Signature.getInstance("RSASSA-PSS");
            verifier.setParameter(new PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 32, 1));
            verifier.initVerify(publicKey);
            verifier.update(SignCanonicalizer.bytes(canonical));
            return verifier.verify(Base64.getUrlDecoder().decode(signatureBase64Url));
        } catch (Exception e) {
            log.warn("[DeviceAttest] 验签异常: {}", e.getMessage());
            return false;
        }
    }

    private VerifyResult fail(String reason, String keyId, HttpServletRequest request) {
        log.warn("[DeviceAttest] 验签失败 reason={} keyId={} method={} uri={} clientIp={}",
            reason, keyId, request.getMethod(), request.getRequestURI(), request.getRemoteAddr());
        return new VerifyResult(false, reason);
    }

    private static String normalizeFingerprint(String fp) {
        if (fp == null) return "";
        return fp.trim().toUpperCase(java.util.Locale.ROOT).replace("SHA256:", "");
    }
}
