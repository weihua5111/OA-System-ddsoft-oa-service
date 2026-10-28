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
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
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
     * 20261026-chenweihua-新增：把回调里带回来的下载地址「归位」到已配置的 Document Server。
     *
     * <p><b>【为什么需要这一步】</b>DS 拼出回调下载地址时，用的是<b>「编辑器页面的来源」</b>
     * （也就是浏览器加载编辑器的那套地址），不是 DS 自己的地址。两种部署形态因此天差地别：
     * <ul>
     *   <li><b>直连部署</b>（浏览器直接打开 DS 的地址）：来源就是 DS ⇒ 地址主机 == DS 主机 ⇒ 直接可用。</li>
     *   <li><b>同源代理部署</b>（本项目）：为了满足 CSP 的 {@code script-src 'self'}，
     *       SDK 与编辑器页面必须由<b>前端站点</b>同源提供（前端把 {@code /onlyofficeds} 反代到 DS），
     *       于是 DS 拼出来的地址变成
     *       {@code http://<前端主机>/<代理前缀>/cache/files/...}，
     *       主机是前端站点、路径里还多了一层代理前缀。</li>
     * </ul>
     * 旧实现只认「主机必须等于 api-url 主机」，于是在同源代理部署下<b>每一次保存都被判为伪造回调</b>
     * （抛「回调下载地址与已配置的 Document Server 主机不一致」），
     * 表现是：文档能打开、能读、能协同，但<b>一改就存不回去</b>。</p>
     *
     * <p><b>【归位怎么做，而不是直接放行】</b>安全底线不变：<b>后端永远只向已配置的 DS 主机发请求</b>。
     * 具体做法是把地址里的 <b>DS 缓存路径</b>（{@code /cache/files} 及其后全部）抠出来，
     * 主机与前缀一律换成 {@code api-url} 的那套，重新拼出一个直连 DS 的地址。
     * 代理前缀只存在于浏览器侧，DS 自己的 nginx 看到的是去掉前缀后的路径，
     * 而 secure_link 的 md5 正是按这个路径算的 ⇒ 换过去之后签名照样有效
     * （已实测：直连 DS 与走代理两条路都返回同一个文件、状态码 200）。</p>
     *
     * <p><b>【为什么不能「放行任意主机」】</b>回调体里的 url 是不可信输入，
     * 一旦放行任意主机，就等于把「任意地址 → 回源下载 → 落盘」的 SSRF 原语交出去。
     * 归位方案把「最终访问的主机」牢牢钉在运维显式配置的 {@code api-url} 上，
     * 比原来只做「同主机比对」更严格。</p>
     *
     * @param downloadUrl 回调体里带回来的下载地址
     * @return 实际应当去下载的地址（一定是已配置的 DS 地址）
     * @throws IllegalArgumentException 地址不可信 / 无法归位时抛出
     */
    public String resolveCallbackDownloadUrl(String downloadUrl) {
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
            // 没有锚点可比对：退回通用 SSRF 守卫，宁可拒绝一次也不能放行任意地址
            log.warn("[OnlyOffice回调] flowengine.onlyoffice.api-url 未配置，无可信主机可比对，回退到通用 SSRF 守卫");
            SsrfGuard.assertUrlAllowed(downloadUrl);
            return downloadUrl;
        }
        if (anchorHost.equalsIgnoreCase(host)) {
            // 已经是配置里的 DS 地址（直连部署），原样使用
            return downloadUrl;
        }

        // 同源代理部署：主机是前端站点，路径里带着代理前缀。把 DS 缓存路径抠出来归位。
        String rawPath = uri.getRawPath() == null ? "" : uri.getRawPath();
        int idx = rawPath.indexOf(DS_CACHE_PATH_MARKER);
        if (idx < 0) {
            throw new IllegalArgumentException("回调下载地址的主机[" + host + "]不是已配置的 Document Server 主机["
                    + anchorHost + "]，且地址里找不到 Document Server 缓存路径[" + DS_CACHE_PATH_MARKER
                    + "]（收到的地址：" + downloadUrl + "）");
        }
        String base = StrUtil.trimToEmpty(properties.getApiUrl()).trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String query = uri.getRawQuery();
        String resolved = base + rawPath.substring(idx) + (StrUtil.isNotBlank(query) ? "?" + query : "");
        log.info("[OnlyOffice回调] 回调下载地址已归位到 Document Server：来源主机[{}] → [{}]，路径[{}]",
                host, anchorHost, rawPath.substring(idx));
        return resolved;
    }

    /**
     * DS 缓存文件的路径标记。
     *
     * <p>DS 的 nginx 里缓存文件走 {@code location ~* ^(\/cache\/files.*)(\/.*)}，
     * 浏览器/后端拿到的下载地址里，这个片段固定出现在 {@code /cache/files} 处；
     * 同源代理部署时它前面会多出一段代理前缀（形如 {@code /onlyofficeds}），
     * 归位时以这个标记为界切开即可。</p>
     */
    private static final String DS_CACHE_PATH_MARKER = "/cache/files";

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
     * 20261025-chenweihua-新增：三个 OnlyOffice 端点的配置自检。
     *
     * <p><b>【为什么要自检】</b>这三个地址一旦配歪，后果是「文档能打开，但怎么改都存不进去」：
     * DS 回调里带回来的下载地址会被 {@link #resolveCallbackDownloadUrl(String)} 归位到
     * {@code api-url} 的主机（归位不了就抛「回调下载地址…主机不一致」之类的异常），
     * 而这个异常只在<b>用户保存文档的那一刻</b>才抛，抛在回调线程里 ——
     * 没人一直盯着日志时，现场几乎查不出来。</p>
     *
     * <p><b>【为什么放在启动时做】</b>配置是启动时读定的，那一刻就能判出对错。
     * 与其等人在生产环境上丢一次文档，不如启动日志里直接把话说清楚：
     * 哪个地址跟哪个地址不一致、该改哪一个。</p>
     *
     * <p><b>【不依赖 DS 可用】</b>这是纯配置自洽性检查，不发任何网络请求 ——
     * DS 挂了它依然有效，因为「地址配错」和「DS 没起来」是两回事，
     * 混在一起报会把人带偏。</p>
     *
     * @return 问题清单；空列表表示配置自洽
     */
    public List<String> checkEndpointConsistency() {
        List<String> issues = new ArrayList<>();
        String apiUrl = StrUtil.trimToEmpty(properties.getApiUrl());
        String callbackUrl = StrUtil.trimToEmpty(properties.getCallbackUrl());
        String downloadUrl = StrUtil.trimToEmpty(properties.getFileDownloadUrl());

        String apiHost = hostOf(apiUrl);
        String callbackHost = hostOf(callbackUrl);
        String downloadHost = hostOf(downloadUrl);

        if (StrUtil.isBlank(apiUrl)) {
            issues.add("未配置 flowengine.onlyoffice.api-url，OnlyOffice 不可用（请用 ONLYOFFICE_API_URL 指定 DS 地址）");
        } else if (apiHost == null) {
            issues.add("flowengine.onlyoffice.api-url 不是合法的 http/https 地址: " + apiUrl);
        }

        if (StrUtil.isBlank(downloadUrl)) {
            issues.add("未配置 flowengine.onlyoffice.file-download-url，DS 无处回源下载文档（请用 ONLYOFFICE_FILE_DOWNLOAD_URL 指定）");
        } else if (downloadHost == null) {
            issues.add("flowengine.onlyoffice.file-download-url 不是合法的 http/https 地址: " + downloadUrl);
        } else if (apiHost != null && !apiHost.equalsIgnoreCase(downloadHost)) {
            // 这条是致命的：它就是 resolveCallbackDownloadUrl 归位失败的那条规则，
            // 只不过这里在启动时就说，而不是等用户保存时才炸。
            issues.add("api-url 主机[" + apiHost + "] 与 file-download-url 主机[" + downloadHost + "] 不一致："
                    + "DS 回调里回传的下载地址会被归位到 api-url 主机，两者不是同一台主机时，"
                    + "回源下载拿不到文件，表现为「文档能打开但永远存不进去」。"
                    + "请把 ONLYOFFICE_API_URL 与 ONLYOFFICE_FILE_DOWNLOAD_URL 改成同一个主机");
        }

        if (StrUtil.isBlank(callbackUrl)) {
            issues.add("未配置 flowengine.onlyoffice.callback-url，DS 保存后无处回调本服务（请用 ONLYOFFICE_CALLBACK_URL 指定）");
        } else if (callbackHost == null) {
            issues.add("flowengine.onlyoffice.callback-url 不是合法的 http/https 地址: " + callbackUrl);
        } else if (downloadHost != null && !callbackHost.equalsIgnoreCase(downloadHost)) {
            issues.add("callback-url 主机[" + callbackHost + "] 与 file-download-url 主机[" + downloadHost + "] 不一致："
                    + "DS 会把文件下载自 A 主机、把保存通知发到 B 主机，两边不是同一个服务实例，"
                    + "落盘反查会对不上。请把 ONLYOFFICE_CALLBACK_URL 与 ONLYOFFICE_FILE_DOWNLOAD_URL 改成同一个主机");
        }
        return issues;
    }

    /**
     * 取地址里的主机名；地址为空或格式非法时返回 null。
     */
    private String hostOf(String url) {
        if (StrUtil.isBlank(url)) {
            return null;
        }
        try {
            URI uri = new URI(url.trim());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                return null;
            }
            return uri.getHost();
        } catch (URISyntaxException e) {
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
