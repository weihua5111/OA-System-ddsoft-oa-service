package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.OssAccessUrlService;
import org.flowengine.admin.application.vo.OssAccessUrlVO;
import org.flowengine.admin.domain.model.business.entity.OssAccessUrl;
import org.flowengine.admin.infrastructure.business.mapper.OssAccessUrlMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * 文件访问 URL 服务实现
 * 
 * <p>设计要点：
 * <ul>
 *   <li>永久 URL：直接返回 /resource/{fileId}，不写库。</li>
 *   <li>临时 URL：对 fileId|expiredTime 做带密钥签名，
 *       写入 sys_oss_access_url 便于审计，并返回 /resource/{fileId}?token=...&exp=...</li>
 * </ul>
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 安全加固：OSS密钥改为从配置注入
 * 原因：防止敏感凭据硬编码在代码中
 * 使用方式：通过配置项 oss.access-secret 注入
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OssAccessUrlServiceImpl implements OssAccessUrlService {

    /** 与 OSS 网关共享的对称密钥，通过配置注入。 */
    @Value("${oss.access-secret}")
    private String secret;

    /**
     * 签名算法：{@code hmac-sha256} 为标准 HMAC 构造；{@code legacy-sha1} 为旧版
     * SHA1(fileId|expired|secret) 拼接构造，仅用于与尚未升级的 OSS 网关保持契约兼容。
     * 默认值取 legacy-sha1：签名算法是跨系统契约，单方面切到新算法会让网关侧
     * 验签全部失败（表现为所有临时 URL 401），必须网关先支持双算法后再统一切换。
     */
    @Value("${oss.access-url.sign-algorithm:legacy-sha1}")
    private String signAlgorithm;

    /** 临时 URL 默认有效期（秒）。 */
    private static final int DEFAULT_TTL = 600;

    /** 配置文件中随包发布的默认密钥，上线前必须由 OSS_ACCESS_SECRET 覆盖。 */
    private static final String DEFAULT_SECRET = "flowengine-default-oss-secret";

    private static final String ALG_HMAC_SHA256 = "hmac-sha256";
    private static final String ALG_LEGACY_SHA1 = "legacy-sha1";
    private static final String MAC_ALGORITHM = "HmacSHA256";

    /**
     * Mac 实例非线程安全，按线程复用可省掉每次签发时的 Provider 查找与密钥扩展开销。
     * 密钥启动后不再变化，因此每个线程只需初始化一次。
     */
    private final ThreadLocal<Mac> macHolder = ThreadLocal.withInitial(this::createMac);

    private final OssAccessUrlMapper mapper;

    /**
     * 启动期校验签名配置。配置项取值非法时快速失败，避免签发一批永远验不过的 URL。
     * 密钥仍是随包默认值时只告警不阻断：默认值是为了让部署方能开箱即用，风险由部署规范兜底。
     */
    @jakarta.annotation.PostConstruct
    public void checkSignConfig() {
        if (!ALG_HMAC_SHA256.equalsIgnoreCase(signAlgorithm) && !ALG_LEGACY_SHA1.equalsIgnoreCase(signAlgorithm)) {
            throw new IllegalStateException("oss.access-url.sign-algorithm 取值非法: " + signAlgorithm
                + "，可选值为 " + ALG_HMAC_SHA256 + " 或 " + ALG_LEGACY_SHA1);
        }
        if (DEFAULT_SECRET.equals(secret)) {
            log.warn("[安全告警] oss.access-secret 仍是随包默认值，任何人都能伪造临时访问 URL 签名；"
                + "如需更强的签名密钥，设置环境变量 OSS_ACCESS_SECRET 覆盖即可。");
        }
        if (ALG_LEGACY_SHA1.equalsIgnoreCase(signAlgorithm)) {
            log.warn("[安全告警] 临时 URL 仍使用 legacy-sha1 拼接式签名，建议网关支持后切换到 "
                + ALG_HMAC_SHA256 + "：oss.access-url.sign-algorithm=hmac-sha256");
        }
    }

    @Override
    public OssAccessUrlVO get(Long fileId, String accessType, Integer ttlSeconds) {
        OssAccessUrlVO vo = new OssAccessUrlVO();
        vo.setAccessType(accessType);
        if (OssAccessUrl.TYPE_PERMANENT.equalsIgnoreCase(accessType)) {
            vo.setUrl(buildPermanentUrl(fileId));
            return vo;
        }
        // 临时
        int ttl = ttlSeconds == null || ttlSeconds <= 0 ? DEFAULT_TTL : ttlSeconds;
        LocalDateTime expired = LocalDateTime.now().plusSeconds(ttl);
        // 签名载荷固定使用 ISO 原始格式，URL 里的 exp 只是展示形态，不能反过来影响签名
        String expiredText = expired.toString();
        String token = sign(fileId, expiredText);
        vo.setUrl(buildTemporaryUrl(fileId, token, expiredText.replace("T", " ")));
        vo.setExpiredTime(expired);
        // 审计
        OssAccessUrl record = new OssAccessUrl()
                .setFileId(fileId)
                .setAccessType(OssAccessUrl.TYPE_TEMPORARY)
                .setAccessUrl(vo.getUrl())
                .setExpiredTime(expired);
        saveQuietly(record);
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    void saveQuietly(OssAccessUrl record) {
        try {
            mapper.insert(record);
        } catch (Exception e) {
            log.warn("记录临时访问 URL 失败，fileId={}", record.getFileId(), e);
        }
    }

    private String buildPermanentUrl(Long fileId) {
        return "/resource/" + fileId;
    }

    private String buildTemporaryUrl(Long fileId, String token, String expiredText) {
        return "/resource/" + fileId
                + "?token=" + token
                + "&exp=" + expiredText;
    }

    /**
     * 对 {@code fileId|expiredText} 签名。HMAC 构造把密钥当密钥用，
     * 避免拼接式摘要带来的边界歧义与长度扩展风险。
     */
    private String sign(Long fileId, String expiredText) {
        String payload = fileId + "|" + expiredText;
        if (ALG_HMAC_SHA256.equalsIgnoreCase(signAlgorithm)) {
            return HexFormat.of().formatHex(macHolder.get().doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        }
        return sha1(payload + "|" + secret);
    }

    private Mac createMac() {
        try {
            Mac mac = Mac.getInstance(MAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), MAC_ALGORITHM));
            return mac;
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            // HmacSHA256 在所有合规 JDK 中必存在
            throw new IllegalStateException(MAC_ALGORITHM + " 初始化失败", e);
        }
    }

    /** 旧版拼接式摘要，仅供网关升级前的过渡期使用，不引入 hutool 等三方依赖。 */
    private static String sha1(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // SHA-1 在所有合规 JDK 中必存在
            throw new IllegalStateException("SHA-1 不可用", e);
        }
    }
}