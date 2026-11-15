package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.StrUtil;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/**
 * 20261025-chenweihua：OnlyOffice 文档回源下载的签名器。
 *
 * <p><b>为什么需要它</b>：OnlyOffice Document Server 拉取文档时是<b>服务器到服务器</b>的请求，
 * 不携带浏览器登录态，Sa-Token 那一套会话鉴权对它无效。能证明「这个请求确实是我方签发」的，
 * 只有请求里带的签名。</p>
 *
 * <p><b>为什么签发与校验放在一起</b>：签发方（构建编辑器配置时拼 document.url）与
 * 校验方（接收回源请求时验签）必须用同一套算法、同一把密钥、同一份 subject 拼接规则。
 * 两处各写一份的话，改了一处忘了另一处，表现是「文档能打开但保存永远失败」——
 * 这种症状没有任何报错线索，极难排查。收敛到一个类后只有一份实现可改。</p>
 *
 * <p><b>密钥为什么复用 flowengine.preview.token-secret</b>：二者都是「同域文件访问」的凭据，
 * 语义一致；但刻意<b>不</b>复用 OnlyOffice 的 JWT 密钥——那个密钥管的是 DS 与本服务之间的
 * 报文完整性，混用会让两套凭据的轮换互相牵制。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Component
public class OfficeDownloadSigner {

    /**
     * 20261025-chenweihua：源码内的公开兜底值，仅用于识别「仍在用默认值」这一状态。
     * 与 OfficeFileDownloadController 的同名常量保持一致。
     */
    private static final String PUBLIC_FALLBACK_SECRET = "flowengine-preview-local-dev-only";

    private final String signSecret;
    private final Environment environment;

    public OfficeDownloadSigner(@Value("${flowengine.preview.token-secret:flowengine-preview-local-dev-only}") String signSecret,
                                Environment environment) {
        this.signSecret = signSecret;
        this.environment = environment;
    }

    /**
     * 20261115-chenweihua：P0-08 生产环境预览签名密钥硬化（fail-fast）。
     * prod profile 下若仍用公开兜底密钥（或空），启动即失败——公开密钥能算出任意 fileId 的合法签名，
     * 等于把「按 fileId 回源下载」的签名通道敞开。dev/test 不受影响。
     */
    @PostConstruct
    public void enforceProdSecret() {
        if (!environment.acceptsProfiles(Profiles.of("prod"))) {
            return;
        }
        if (StrUtil.isBlank(signSecret) || usingPublicFallbackSecret()) {
            throw new IllegalStateException(
                    "[OnlyOffice][安全] 生产环境禁止使用空或公开兜底预览签名密钥 flowengine.preview.token-secret。"
                    + "请通过环境变量注入真实密钥后重启。");
        }
    }

    /**
     * 20261025-chenweihua：对 subject 签名，产出可直接放进 URL 的十六进制串。
     *
     * @param subject 被签内容（本项目用于「fileId:&lt;id&gt;」）
     * @param expires 过期时间戳（秒）
     * @return 十六进制签名；密钥缺失时返回 null（调用方据此判定通道不可用）
     */
    public String sign(String subject, long expires) {
        if (StrUtil.isBlank(signSecret) || StrUtil.isBlank(subject)) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal((subject + ":" + expires).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            // 签名算法不可用属于环境级故障（缺 JCE Provider 等），此处不吞异常：
            // 调用方拿不到签名会直接放弃拼签名 URL，错误信息留在日志里比静默返回 null 好排查。
            log.error("[OnlyOffice] 生成下载签名失败: subject={}, error={}", subject, e.getMessage(), e);
            throw new IllegalStateException("生成 Office 下载签名失败", e);
        }
    }

    /**
     * 20261025-chenweihua：校验回源请求携带的签名。
     *
     * <p>比较用 {@link MessageDigest#isEqual}（常量时间）而不是 {@code String.equals}：
     * 后者逐字符短路比较，攻击者可以通过响应时间差逐位猜出正确签名。</p>
     *
     * @param subject 被签内容，必须与签发时完全一致
     * @param sign    请求携带的签名
     * @param expires 过期时间戳（秒），可为 null 表示不校验有效期
     * @return 签名有效且未过期返回 true
     */
    public boolean verify(String subject, String sign, Long expires) {
        if (StrUtil.isBlank(signSecret)) {
            log.error("[OnlyOffice] flowengine.preview.token-secret 未配置，签名通道不可用");
            return false;
        }
        if (StrUtil.isBlank(subject) || StrUtil.isBlank(sign)) {
            return false;
        }
        if (expires != null && expires < System.currentTimeMillis() / 1000) {
            log.warn("[OnlyOffice] 下载签名已过期: subject={}, expires={}", subject, expires);
            return false;
        }
        String expected = sign(subject, expires == null ? 0L : expires);
        if (expected == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                sign.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 20261025-chenweihua：当前是否仍在使用源码内的公开兜底密钥。
     * 供启动期告警使用——该密钥公开可读，能算出任意 subject 的合法签名。
     */
    public boolean usingPublicFallbackSecret() {
        return PUBLIC_FALLBACK_SECRET.equals(signSecret);
    }
}
