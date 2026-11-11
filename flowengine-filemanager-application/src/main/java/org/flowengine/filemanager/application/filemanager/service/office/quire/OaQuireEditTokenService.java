package org.flowengine.filemanager.application.filemanager.service.office.quire;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 20261111-chenweihua：编辑密码与解锁令牌（B 线 T0-13，契约 §4.4.6 / §5.8 / §5.9）。
 *
 * <p>密码只存 PBKDF2 哈希（绝不写进 docx、不落明文）；解锁成功签发短时 HMAC 令牌，
 * 令牌里只有 fileId/userId/过期时间，不带任何权限信息 —— 权限仍以文件授权为准。</p>
 *
 * <p>令牌格式：{@code Base64Url(fileId:userId:expireEpochSecond) + "." + Base64Url(HMAC-SHA256)}。
 * 签名密钥取 {@code flowengine.office.quire.edit-token-secret}；未配置时用进程内随机密钥兜底，
 * 单实例可用，多实例会互不认可，启动日志会 WARN 提示（部署文档要求显式配置同一值）。</p>
 */
@Slf4j
@Service
public class OaQuireEditTokenService {

    /** PBKDF2 参数固定并落库（pwd_iter），以后升级参数可按行平滑迁移 */
    private static final String PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 120000;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int SALT_BYTES = 16;

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    /** 契约 §5.9：解锁令牌有效期固定 1800 秒 */
    public static final int TOKEN_TTL_SECONDS = 1800;
    /** 同一用户 + 文档解锁失败上限；超过后窗口期内直接拒绝，防在线暴力猜密码 */
    private static final int MAX_UNLOCK_FAILURES = 5;
    /** 失败计数窗口：10 分钟。固定窗口实现简单，最坏情况下攻击者每 10 分钟可试 5 次 */
    private static final long UNLOCK_WINDOW_MS = 10 * 60 * 1000L;
    /** 计数表上限：超过直接清空，防止被大量 fileId 撑爆堆内存 */
    private static final int MAX_TRACKED_UNLOCKS = 10_000;

    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();
    private static final Base64.Encoder ENCODER = Base64.getEncoder();
    private static final Base64.Decoder DECODER = Base64.getDecoder();
    private static final SecureRandom RANDOM = new SecureRandom();

    private final byte[] secret;

    /** 解锁失败计数：key = fileId:userId。单实例内存口径，多实例部署时每个实例各计各的 */
    private final Map<String, FailureWindow> unlockFailures = new ConcurrentHashMap<>();

    public OaQuireEditTokenService(@Value("${flowengine.office.quire.edit-token-secret:}") String configuredSecret) {
        if (configuredSecret == null || configuredSecret.isBlank()) {
            byte[] random = new byte[32];
            RANDOM.nextBytes(random);
            this.secret = random;
            log.warn("[OaQuireToken] 未配置 flowengine.office.quire.edit-token-secret，"
                    + "已使用进程内随机密钥；多实例部署时各实例签发的令牌互不认可");
        } else {
            this.secret = configuredSecret.getBytes(StandardCharsets.UTF_8);
        }
    }

    // ==================== 解锁限流 ====================

    /**
     * 解锁前置检查：窗口期内失败次数达到上限直接拒绝（429）。
     *
     * <p>放在校验密码之前，避免攻击者用「正确密码被拒」之外的方式继续消耗 PBKDF2
     * （120000 轮一次约几十毫秒，不限流时单机可被跑满 CPU）。</p>
     */
    public void assertUnlockAllowed(Long fileId, String userId) {
        FailureWindow window = unlockFailures.get(unlockKey(fileId, userId));
        if (window != null && System.currentTimeMillis() - window.windowStart < UNLOCK_WINDOW_MS
                && window.failures >= MAX_UNLOCK_FAILURES) {
            throw new ServiceException("密码错误次数过多，请稍后再试", 429);
        }
    }

    /** 记录一次密码错误；窗口从第一次失败开始计时，到期自动重新计数 */
    public void recordUnlockFailure(Long fileId, String userId) {
        if (unlockFailures.size() >= MAX_TRACKED_UNLOCKS) {
            // 无法精确 LRU 且条目本身没有价值，整表清空即可（最坏结果是个别用户重新获得 5 次尝试机会）
            unlockFailures.clear();
        }
        long now = System.currentTimeMillis();
        unlockFailures.compute(unlockKey(fileId, userId), (key, old) -> {
            if (old == null || now - old.windowStart >= UNLOCK_WINDOW_MS) {
                return new FailureWindow(now);
            }
            old.failures++;
            return old;
        });
    }

    /** 解锁成功后清空该用户在该文档上的失败计数 */
    public void clearUnlockFailures(Long fileId, String userId) {
        unlockFailures.remove(unlockKey(fileId, userId));
    }

    private static String unlockKey(Long fileId, String userId) {
        return fileId + ":" + userId;
    }

    /** 失败窗口（只在 ConcurrentHashMap.compute 的桶锁内修改）；volatile 保证跨线程读得到最新次数 */
    private static final class FailureWindow {
        private final long windowStart;
        private volatile int failures;

        private FailureWindow(long windowStart) {
            this.windowStart = windowStart;
            this.failures = 1;
        }
    }

    // ==================== 密码 ====================

    /**
     * 生成密码哈希（每次随机盐）。
     *
     * @param password 6~64 位明文，调用方已校验长度
     */
    public PasswordHash hashPassword(String password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = pbkdf2(password, salt, ITERATIONS);
        return new PasswordHash(ENCODER.encodeToString(hash), ENCODER.encodeToString(salt), ITERATIONS);
    }

    /**
     * 校验密码：算法、盐、迭代次数全部取库里的值，常数时间比较，避免时序侧信道。
     *
     * @return 哈希缺失/格式错误/密码不符统一返回 false
     */
    public boolean verifyPassword(String password, String hashBase64, String saltBase64, Integer iterations) {
        if (password == null || hashBase64 == null || saltBase64 == null) {
            return false;
        }
        try {
            byte[] expected = DECODER.decode(hashBase64);
            byte[] salt = DECODER.decode(saltBase64);
            byte[] actual = pbkdf2(password, salt, iterations == null || iterations <= 0 ? ITERATIONS : iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            log.warn("[OaQuireToken] 密码哈希格式非法: {}", e.getMessage());
            return false;
        }
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS);
        try {
            return SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).getEncoded();
        } catch (Exception e) {
            // 算法不可用属于部署环境故障，不能静默降级成「密码永远错误」或「永远正确」
            throw new IllegalStateException("密码哈希失败: " + e.getMessage(), e);
        } finally {
            // 及时清掉规范里的密码副本
            spec.clearPassword();
        }
    }

    // ==================== 令牌 ====================

    /** 签发解锁令牌（有效期固定 1800 秒） */
    public Token issue(Long fileId, String userId) {
        long expireAt = System.currentTimeMillis() / 1000 + TOKEN_TTL_SECONDS;
        String payload = fileId + ":" + userId + ":" + expireAt;
        String token = URL_ENCODER.encodeToString(payload.getBytes(StandardCharsets.UTF_8))
                + "." + URL_ENCODER.encodeToString(sign(payload));
        return new Token(token, TOKEN_TTL_SECONDS);
    }

    /**
     * 校验令牌：签名、归属、有效期三者必须同时成立。
     *
     * @return true 有效；任何异常一律 false（meta 只需要一个「是否已解锁」的布尔）
     */
    public boolean verify(String token, Long fileId, String userId) {
        if (token == null || token.isBlank()) {
            return false;
        }
        int dot = token.indexOf('.');
        if (dot <= 0 || dot == token.length() - 1) {
            return false;
        }
        String payload;
        byte[] signature;
        try {
            payload = new String(URL_DECODER.decode(token.substring(0, dot)), StandardCharsets.UTF_8);
            signature = URL_DECODER.decode(token.substring(dot + 1));
        } catch (Exception e) {
            return false;
        }
        // 先验签再解析内容：未通过签名的内容一律不可信
        if (!MessageDigest.isEqual(sign(payload), signature)) {
            return false;
        }
        String[] parts = payload.split(":");
        if (parts.length != 3) {
            return false;
        }
        if (!String.valueOf(fileId).equals(parts[0]) || !String.valueOf(userId).equals(parts[1])) {
            return false;
        }
        try {
            return System.currentTimeMillis() / 1000 <= Long.parseLong(parts[2]);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            // 算法/密钥不可用属于部署环境故障，不能静默降级成「谁都能解锁」
            throw new IllegalStateException("编辑令牌签名失败: " + e.getMessage(), e);
        }
    }

    /** 密码哈希三元组（落库：pwd_hash / pwd_salt / pwd_iter） */
    public record PasswordHash(String hash, String salt, int iterations) {
    }

    /** 签发结果（契约 §5.9：editToken + expiresIn） */
    public record Token(String editToken, int expiresIn) {
    }
}
