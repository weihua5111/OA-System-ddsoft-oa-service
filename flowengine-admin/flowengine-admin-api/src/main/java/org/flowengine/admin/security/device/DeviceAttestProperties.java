package org.flowengine.admin.security.device;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 官方客户端准入（challenge-response 验签）配置。
 *
 * 20261121-chenweihua：配置键统一为 {@code flowengine.auth.device-attest.*}，
 * 早期《设备指纹方案》里的 {@code flowengine.device-gate.*} 只作历史设计，不再使用。
 *
 * <p>默认值全部为「不拦截」：必须先显式把 enabled 与 enforce 置 true 才会拒绝请求，
 * 避免升级后一次性打断存量调用方（历史教训：enforce-clientid 曾因异常边界写错从未生效）。
 */
@Component
@ConfigurationProperties(prefix = "flowengine.auth.device-attest")
public class DeviceAttestProperties {

    /** 总开关：false 时challenge/enroll 仍可用，但业务请求不验签 */
    private boolean enabled = false;

    /** false=只记录告警不拒绝；true=验签失败返回 403 */
    private boolean enforce = false;

    /** challenge 防重放标记的存活时间（秒） */
    private int nonceTtlSeconds = 120;

    /** challenge 本身的存活时间（秒），必须 >= 客户端取到后发起请求的时间 */
    private int challengeTtlSeconds = 60;

    /** 客户端时间戳与服务端时钟允许的最大偏差（秒） */
    private int timestampSkewSeconds = 300;

    /** 免验签的 clientId（appfa 尚未迁移到独立 clientId 前的临时豁免） */
    private List<String> exemptClientIds = new ArrayList<>(List.of("appfa"));

    /** 需要验签的路径（Ant 风格）；默认覆盖全部业务接口 */
    private List<String> protectedPathPatterns = new ArrayList<>(List.of("/fe/**"));

    /** 永不验签的路径：challenge/enroll 必须在这里，否则注入器取挑战值时形成死锁 */
    private List<String> excludedPathPatterns = new ArrayList<>(List.of(
        "/fe/business/device-attest/challenge",
        "/fe/business/device-attest/enroll",
        "/fe/business/device-attest/enroll/**",
        "/fe/business/device-attest/admin/**"
    ));

    /**
     * 允许 enroll 的代码签名者指纹（SHA256 大写十六进制，可带 "SHA256:" 前缀）。
     * 为空表示不校验签名者，仅用于灰度/开发环境；生产必须配置，否则任何人都能注册公钥。
     */
    private List<String> requiredSignerFingerprints = new ArrayList<>();

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public boolean isEnforce() { return enforce; }
    public void setEnforce(boolean enforce) { this.enforce = enforce; }

    public int getNonceTtlSeconds() { return nonceTtlSeconds; }
    public void setNonceTtlSeconds(int nonceTtlSeconds) { this.nonceTtlSeconds = nonceTtlSeconds; }

    public int getChallengeTtlSeconds() { return challengeTtlSeconds; }
    public void setChallengeTtlSeconds(int challengeTtlSeconds) { this.challengeTtlSeconds = challengeTtlSeconds; }

    public int getTimestampSkewSeconds() { return timestampSkewSeconds; }
    public void setTimestampSkewSeconds(int timestampSkewSeconds) { this.timestampSkewSeconds = timestampSkewSeconds; }

    public List<String> getExemptClientIds() { return exemptClientIds; }
    public void setExemptClientIds(List<String> exemptClientIds) { this.exemptClientIds = exemptClientIds; }

    public List<String> getProtectedPathPatterns() { return protectedPathPatterns; }
    public void setProtectedPathPatterns(List<String> protectedPathPatterns) { this.protectedPathPatterns = protectedPathPatterns; }

    public List<String> getExcludedPathPatterns() { return excludedPathPatterns; }
    public void setExcludedPathPatterns(List<String> excludedPathPatterns) { this.excludedPathPatterns = excludedPathPatterns; }

    public List<String> getRequiredSignerFingerprints() { return requiredSignerFingerprints; }
    public void setRequiredSignerFingerprints(List<String> requiredSignerFingerprints) {
        this.requiredSignerFingerprints = requiredSignerFingerprints;
    }
}
