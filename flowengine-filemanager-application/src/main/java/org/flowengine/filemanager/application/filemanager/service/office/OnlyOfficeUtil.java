package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.StrUtil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.SsrfGuard;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 20260405-OnlyOffice 工具类
 * 处理 JWT Token 生成和验证
 */
@Slf4j
@Service
public class OnlyOfficeUtil {
    
    private final OnlyOfficeProperties properties;

    public OnlyOfficeUtil(OnlyOfficeProperties properties) {
        this.properties = properties;
    }

    /**
     * 编辑器页面路径
     */
    public static final String OFFICE_EDIT_PAGE = "onlyoffice/editor";

    /**
     * 创建 JWT Token
     */
    public String createToken(Map<String, Object> payloadClaims) {
        if (!properties.isEnabled() || StrUtil.isBlank(properties.getJwtSecret())) {
            return null;
        }

        try {
            SecretKey key = Keys.hmacShaKeyFor(properties.getJwtSecret().getBytes(StandardCharsets.UTF_8));
            Date now = new Date();
            Date expiry = new Date(now.getTime() + properties.getTokenExpireSeconds() * 1000);

            return Jwts.builder()
                    .claims(payloadClaims)
                    .issuedAt(now)
                    .expiration(expiry)
                    .signWith(key)
                    .compact();
        } catch (Exception e) {
            log.error("JWT Token创建失败", e);
            return null;
        }
    }

    /**
     * 验证 JWT Token
     */
    public boolean verifyToken(String token) {
        if (StrUtil.isBlank(token) || StrUtil.isBlank(properties.getJwtSecret())) {
            return false;
        }

        try {
            SecretKey key = Keys.hmacShaKeyFor(properties.getJwtSecret().getBytes(StandardCharsets.UTF_8));
            Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            log.warn("JWT Token验证失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 解析 JWT Token
     */
    public Map<String, Object> parseToken(String token) {
        if (StrUtil.isBlank(token) || StrUtil.isBlank(properties.getJwtSecret())) {
            return null;
        }

        try {
            SecretKey key = Keys.hmacShaKeyFor(properties.getJwtSecret().getBytes(StandardCharsets.UTF_8));
            var claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return new HashMap<>(claims);
        } catch (Exception e) {
            log.warn("JWT Token解析失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 是否启用 Token
     */
    public boolean isTokenEnabled() {
        return properties.isEnabled() && StrUtil.isNotBlank(properties.getJwtSecret());
    }

    /**
     * 20261018-chenweihua-新增：入站回调是否要做强制 JWT 校验。
     *
     * <p>与 {@link #isTokenEnabled()} 区分开：后者只说明「本端有密钥、能签名」，
     * 推不出「回调里一定有 token 可验」—— 那是 DS 侧 token 开关决定的。
     * 把两者混为一谈会落到两种坏结果之一：DS 没开 token 却强制校验，
     * 所有保存回调全被拒（文档存不进去）；或者 DS 开了 token 却不校验，等于形同虚设。
     */
    public boolean isCallbackTokenRequired() {
        return isTokenEnabled() && properties.isRequireCallbackToken();
    }

    /**
     * 20261018-chenweihua-新增：校验回调里待下载的 url 是否可信。
     *
     * <p><b>【为什么不能直接按内网段拦截】</b>OnlyOffice Document Server 的主流部署方式
     * 就是内网甚至单机，{@code flowengine.onlyoffice.api-url} 本身就指向内网地址。
     * 无差别拦内网会把正常集成直接打断 —— 这类「为了安全把功能打死」的修复不能做。</p>
     *
     * <p><b>【信任锚点】</b>{@code api-url} 是运维显式配置的，属于可信输入；
     * 回调体里的 {@code url} 不可信。两者不必相同，但必须同主机 ——
     * DS 只可能把文件放在自己身上，主机对不上就说明有人在伪造回调。
     * 主机相同即视为可信，此时不再叠加网段判定。</p>
     *
     * <p><b>【api-url 未配置时】</b>没有锚点可比对，退回通用 SSRF 守卫：
     * 宁可拒绝一次下载，也不能在没有锚点的情况下放行任意地址。</p>
     *
     * @param downloadUrl 回调体里带回来的下载地址
     * @throws IllegalArgumentException 地址不可信时抛出
     */
    public void assertCallbackDownloadAllowed(String downloadUrl) {
        if (StrUtil.isBlank(downloadUrl)) {
            throw new IllegalArgumentException("回调下载地址为空");
        }
        URI uri;
        try {
            uri = new URI(downloadUrl.trim());
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("回调下载地址格式非法");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new IllegalArgumentException("回调下载地址仅支持 http/https");
        }
        String host = uri.getHost();
        if (StrUtil.isBlank(host)) {
            throw new IllegalArgumentException("回调下载地址缺少主机名");
        }

        String anchorHost = configuredApiHost();
        if (anchorHost == null) {
            log.warn("[OnlyOffice回调] flowengine.onlyoffice.api-url 未配置，无可信主机可比对，回退到通用 SSRF 守卫");
            SsrfGuard.assertUrlAllowed(downloadUrl);
            return;
        }
        if (!anchorHost.equalsIgnoreCase(host)) {
            throw new IllegalArgumentException("回调下载地址与已配置的 Document Server 主机不一致");
        }
    }

    /**
     * 取已配置的 Document Server 主机名；api-url 缺失或解析不出主机时返回 null。
     */
    private String configuredApiHost() {
        String apiUrl = properties.getApiUrl();
        if (StrUtil.isBlank(apiUrl)) {
            return null;
        }
        try {
            return new URI(apiUrl.trim()).getHost();
        } catch (URISyntaxException e) {
            log.warn("[OnlyOffice] api-url 格式非法，无法取主机: {}", apiUrl);
            return null;
        }
    }

    /**
     * 获取回调URL
     */
    public String buildCallbackUrl(String documentKey, String fileId, String fileName, String fileType) {
        StringBuilder url = new StringBuilder(properties.getCallbackUrl());
        if (url.indexOf("?") == -1) {
            url.append("?");
        } else {
            url.append("&");
        }
        url.append("key=").append(documentKey);
        url.append("&fileId=").append(fileId);
        if (StrUtil.isNotBlank(fileName)) {
            url.append("&fileName=").append(fileName);
        }
        if (StrUtil.isNotBlank(fileType)) {
            url.append("&fileType=").append(fileType);
        }
        return url.toString();
    }
}
