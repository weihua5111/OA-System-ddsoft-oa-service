package org.flowengine.admin.application.business.service;

import jakarta.servlet.http.HttpServletRequest;
import org.flowengine.admin.domain.model.business.entity.DeviceCredential;

import java.util.List;

/**
 * 官方客户端准入服务（20261121-chenweihua）。
 */
public interface DeviceAttestService {

    String HEADER_DEVICE_ID = "X-Device-Id";
    String HEADER_KEY_ID = "X-Device-KeyId";
    String HEADER_TS = "X-Device-Ts";
    String HEADER_CHALLENGE = "X-Device-Challenge";
    String HEADER_SIG = "X-Device-Sig";
    String HEADER_BODY_HASH = "X-Device-Body-Hash";

    /** challenge 与签发时刻；ts 为 Unix 秒，与客户端保持同一口径 */
    record Challenge(String challenge, long ts) {}

    /** 客户端注册请求；publicKey 必须是 PEM 编码的 RSA 公钥 */
    record EnrollRequest(String keyId, String publicKey, String signerFp, String deviceFp, String clientId) {}

    record EnrollResult(String keyId, String keyFp, String status) {}

    /** ok=false 时 reason 为稳定机器码，供日志与前端提示使用 */
    record VerifyResult(boolean ok, String reason) {}

    /** 签发一次性 challenge 并写入 Redis（TTL=challengeTtlSeconds） */
    Challenge issueChallenge();

    /** 注册公钥：状态 PENDING，需管理员审批后才生效 */
    EnrollResult enroll(EnrollRequest request, Long userId, String tenantId);

    /** 校验业务请求上的 X-Device-* 签名头 */
    VerifyResult verify(HttpServletRequest request);

    /** 管理员审批：PENDING → ACTIVE */
    boolean approve(String keyId);

    /** 管理员吊销：任意状态 → REVOKED */
    boolean revoke(String keyId);

    List<DeviceCredential> listCredentials();
}
