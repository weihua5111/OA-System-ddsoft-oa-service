package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261025-chenweihua-新增：OnlyOffice 引擎可用性服务。
 *
 * <p><b>它解决什么问题</b>：前端要实现「启用了 OnlyOffice 就全局走 OnlyOffice，
 * 没启用/DS 挂了就走原来的预览链」，就必须先知道「OnlyOffice 现在能不能用」。</p>
 *
 * <p><b>为什么不复用 OnlyOfficeUtil</b>：那个类管的是 token 与回调地址的可信性，
 * 掺进探活会让两件事的失败原因混在一起，排查时分不清是「密钥不对」还是「服务没起」。</p>
 *
 * <p><b>为什么用 JDK 的 HttpClient 而不是 RestTemplate</b>：探活必须<b>自带超时</b>。
 * 共享的 RestTemplate Bean 没有设超时，DS 所在主机被防火墙丢包（而不是拒绝连接）时，
 * 请求会挂到操作系统的 TCP 超时（分钟级），前端就会一直转圈。
 * 这里用 {@link HttpClient} 显式设置连接与读取超时，超时即视为不可用。</p>
 *
 * <p><b>为什么需要缓存</b>：探活是一次真实的网络往返。DS 不可用时每次打开文件都探一次，
 * 用户要先多等一个超时时间才等到回退提示。缓存把这段等待摊薄到每 30 秒一次。</p>
 */
@Slf4j
@Service
public class OnlyOfficeEngineService {

    /** DS 8.x 的健康检查返回纯文本 true/false，两种情况 HTTP 状态码都是 200。 */
    private static final String HEALTHY_BODY = "true";

    private final OnlyOfficeProperties properties;
    private final OnlyOfficeUtil onlyOfficeUtil;
    private final HttpClient httpClient;

    /** 探活结果缓存；null 表示还没探过。 */
    private volatile Boolean cachedAvailable;
    private volatile long cacheExpireAt;
    private volatile String lastMessage = "";
    /**
     * 20261025-chenweihua-抖动抑制：连续失败次数。
     *
     * <p><b>为什么需要它</b>：DS 的健康检查是一次真实网络往返，
     * 文档正在转换时它会明显变慢（实测能顶到秒级），偶尔一次超时就翻脸的话，
     * 表现是「用户点文件有时进 OnlyOffice、有时进旧预览链」，而且完全看不出原因。
     * 改成「连续失败 N 次才判死」，单次抖动沿用上次结论，真挂了才回落。</p>
     */
    private final java.util.concurrent.atomic.AtomicInteger consecutiveFailures =
            new java.util.concurrent.atomic.AtomicInteger(0);
    /**
     * 20261025-chenweihua-抖动抑制：上一次真实探活结论。
     *
     * <p>探活失败但未达阈值时沿用它（不把用户从 OnlyOffice 踢出去）。</p>
     */
    private volatile Boolean lastConclusion;
    /** 20261025-chenweihua：上一次真正发出探活请求的时刻（毫秒）。 */
    private volatile long lastProbeAt;
    /** 20261025-chenweihua：上一次探活的结果；null 表示还没探过。 */
    private volatile Boolean lastProbeResult;
    /**
     * 20261025-chenweihua：端点配置自检结果缓存。
     *
     * <p>配置是启动时读定的，不会中途变，所以算一次就够 ——
     * 而这个方法会被前端的引擎状态接口频繁调用，每次都重算三遍 URI 解析纯属浪费。</p>
     */
    private volatile List<String> endpointIssues;

    public OnlyOfficeEngineService(OnlyOfficeProperties properties, OnlyOfficeUtil onlyOfficeUtil) {
        this.properties = properties;
        this.onlyOfficeUtil = onlyOfficeUtil;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.max(200, properties.getHealthCheckTimeoutMs())))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /**
     * 20261025-chenweihua：OnlyOffice 引擎当前是否可用。
     *
     * <p>结果带缓存，缓存未过期时直接复用，避免每次打开文件都打一次网络。</p>
     *
     * @return true 表示 DS 已启用且健康检查通过
     */
    public boolean isEngineAvailable() {
        if (!properties.isEnabled()) {
            setCache(false, "OnlyOffice 未启用");
            return false;
        }
        String apiUrl = properties.getApiUrl();
        if (StrUtil.isBlank(apiUrl)) {
            setCache(false, "未配置 flowengine.onlyoffice.api-url");
            return false;
        }

        long now = System.currentTimeMillis();
        if (cachedAvailable != null && now < cacheExpireAt) {
            return cachedAvailable;
        }
        return probe(apiUrl);
    }

    /**
     * 20261025-chenweihua-新增：真正去 DS 打一次健康检查。
     */
    private boolean probe(String apiUrl) {
        String healthPath = StrUtil.blankToDefault(properties.getHealthCheckPath(), "/healthcheck");
        String url = StrUtil.removeSuffix(apiUrl.trim(), "/") + (healthPath.startsWith("/") ? healthPath : "/" + healthPath);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(Math.max(200, properties.getHealthCheckTimeoutMs())))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return handleProbeFailure(url, "HTTP " + response.statusCode());
            }
            String body = response.body() == null ? "" : response.body().trim();
            // 【为什么不能只看状态码】DS 的 /healthcheck 在「还没就绪」时也返回 200，
            // 响应体是 false。只判状态码会把未就绪的 DS 当成可用，前端就会把它推到前台，
            // 用户看到的是一个转圈后报错的编辑器 —— 这正是「打开很慢/打不开」的来源之一。
            if (HEALTHY_BODY.equalsIgnoreCase(body)) {
                consecutiveFailures.set(0);
                lastConclusion = Boolean.TRUE;
                setCache(true, "ok");
                return true;
            }
            return handleProbeFailure(url, "healthcheck=" + body);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return handleProbeFailure(url, "探活被中断");
        } catch (Exception e) {
            String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            // 20261110-chenweihua-交叉验证：/healthcheck 会真去查 DS 内部的 postgres / redis / 转换器，
            // 它超时只能证明「DS 这会儿答得慢」，不能证明「用户打不开文档」。
            // 实测本机 OA 数据库连接池被耗尽的那三分钟里，/healthcheck 连续 18 轮超时，
            // 旧逻辑据此判「DS 真故障」并广播不可用，日志还建议重启容器 ——
            // 而 nginx 与 docservice 一直活着，编辑器完全正常，误报连方向都是错的。
            // 于是改成：超时这类网络层失败后，再打一次浏览器打开编辑器时**必须加载**的 SDK 脚本，
            // 它可达就等价于「用户此刻点文件，SDK 下载得下来」，判可用并只留一条 WARN 说明慢在哪。
            // 【为什么 healthcheck=false / 非 200 不做交叉验证】那是 DS 自己答了「我没就绪」，
            // 网关活着恰恰证明 docservice 未就绪，必须照它的答复判不可用。
            if (isSdkReachable(apiUrl)) {
                consecutiveFailures.set(0);
                lastConclusion = Boolean.TRUE;
                log.warn("OnlyOffice 健康检查超时: healthUrl={}, reason={}，但 SDK 脚本可达 —— DS 网关活着，判定引擎可用"
                        + "（多半是 DS 侧 postgres/redis/转换器变慢，不是 DS 挂了）", url, reason);
                setCache(true, "健康检查超时(" + reason + ")，SDK 脚本可达，判定引擎可用");
                return true;
            }
            return handleProbeFailure(url, reason);
        }
    }

    /**
     * 20261110-chenweihua-新增：DS 的 SDK 脚本此刻能否下载（探活超时后的交叉验证）。
     *
     * <p><b>为什么能当判据</b>：这份 {@code api.js} 是前端加载编辑器的第一块砖 ——
     * {@code office-sdk.ts#getOnlyOfficeSdkUrl} 拼的就是同一个地址。
     * 容器没起、端口没映射、网关 502 时它一样失败，所以用它「洗白」超时不会把真故障藏起来。</p>
     *
     * <p><b>为什么只看状态码</b>：脚本有 1MB 上下，探活用不上它的内容，
     * 响应体直接丢弃（{@link HttpResponse.BodyHandlers#discarding()}），不占内存也不缓冲。</p>
     *
     * @param apiUrl DS 基地址（与探活同源，含子路径前缀时同样适用）
     * @return true 表示返回 2xx；配置留空、地址非法或请求失败都返回 false（= 不洗白）
     */
    private boolean isSdkReachable(String apiUrl) {
        String sdkPath = properties.getSdkCheckPath();
        if (StrUtil.isBlank(sdkPath)) {
            return false;
        }
        String sdkUrl = StrUtil.removeSuffix(apiUrl.trim(), "/")
                + (sdkPath.startsWith("/") ? sdkPath : "/" + sdkPath);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(sdkUrl))
                    .timeout(Duration.ofMillis(Math.max(200, properties.getHealthCheckTimeoutMs())))
                    .GET()
                    .build();
            int status = httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            return status >= 200 && status < 300;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            log.debug("OnlyOffice SDK 交叉验证请求失败: url={}, reason={}", sdkUrl, e.getMessage());
            return false;
        }
    }

    /**
     * 20261025-chenweihua-抖动抑制：探活失败的处理。
     *
     * <p><b>为什么要「连续失败 N 次」才判死</b>：单次超时不能等同于 DS 挂了。
     * DS 正在转换文档时 {@code /healthcheck} 会慢到超过阈值，
     * 这时若立刻翻脸，后台会广播「引擎不可用」，前端随即把所有人踢回旧预览链 ——
     * 而用户只是碰巧在那几秒里打开了一个文件。
     * 于是：未达阈值时沿用上一次结论（用户照常用 OnlyOffice），
     * 达到阈值才判定引擎真的不可用并广播；恢复时一次成功就立刻切回。</p>
     *
     * @param url 探活地址（仅用于日志）
     * @param reason 失败原因
     * @return 引擎当前是否可用
     */
    private boolean handleProbeFailure(String url, String reason) {
        int failures = consecutiveFailures.incrementAndGet();
        int threshold = Math.max(1, properties.getHealthCheckFailureThreshold());
        if (failures < threshold && lastConclusion != null) {
            String message = "探测失败(" + failures + "/" + threshold + ")，沿用上次结论：" + reason;
            log.warn("OnlyOffice 健康检查失败: url={}, reason={}，{}", url, reason, message);
            // 沿用上次结论，但把这次失败写进 message —— 排查时能看到「最近探活失败过」
            setCache(lastConclusion, message);
            return lastConclusion;
        }
        log.warn("OnlyOffice 健康检查失败: url={}, reason={}（连续失败 {} 次，判定引擎不可用）", url, reason, failures);
        lastConclusion = Boolean.FALSE;
        setCache(false, reason);
        return false;
    }

    /**
     * 20261025-chenweihua-新增：强制打一次探活，忽略缓存。
     *
     * <p><b>谁在用</b>：① 后台监控线程（要的是「此刻的真实状态」，不能用缓存）；
     * ② 前端在用户<b>正要打开文件</b>时（此时最该立刻知道 DS 能不能用，
     * 哪怕探活要花 2 秒也比让用户点开一个打不开的编辑器强）。</p>
     *
     * <p>注意本方法<b>会真的发一次网络请求</b>，调用方要自己控制频率。</p>
     *
     * @return true 表示 DS 已启用且健康检查通过
     */
    public boolean probeNow() {
        if (!properties.isEnabled()) {
            setCache(false, "OnlyOffice 未启用");
            lastProbeAt = System.currentTimeMillis();
            lastProbeResult = Boolean.FALSE;
            return false;
        }
        String apiUrl = properties.getApiUrl();
        if (StrUtil.isBlank(apiUrl)) {
            setCache(false, "未配置 flowengine.onlyoffice.api-url");
            lastProbeAt = System.currentTimeMillis();
            lastProbeResult = Boolean.FALSE;
            return false;
        }
        boolean result = probe(apiUrl);
        lastProbeAt = System.currentTimeMillis();
        lastProbeResult = result;
        return result;
    }

    /**
     * 20261025-chenweihua-新增：上一次探活的结果（不触发新探活）。
     *
     * <p>给后台监控线程判断「状态是否变化」用：只有本次结果与上次不同才值得
     * 记日志、通知前端 —— 否则每 10 秒一条日志会把日志刷爆。</p>
     */
    public Boolean getLastProbeResult() {
        return lastProbeResult;
    }

    /** 20261025-chenweihua-新增：上一次真正发出探活请求的时刻（毫秒），没探过是 0。 */
    public long getLastProbeAt() {
        return lastProbeAt;
    }

    /**
     * 20261025-chenweihua-新增：供前端查询的引擎状态快照。
     *
     * <p>前端靠这一份数据决定「走 OnlyOffice 还是走原来的预览链」，
     * 以及「哪些扩展名归 OnlyOffice 管」。扩展名清单来自后端配置，
     * 前端不另写一份 —— 两份清单必然漂移，漂移的表现是「某个格式在配置里禁了，
     * 前端却仍然往 OnlyOffice 送，结果打不开」。</p>
     */
    public Map<String, Object> getEngineStatus() {
        return getEngineStatus(false);
    }

    /**
     * 20261025-chenweihua-新增：引擎状态快照，可要求绕过缓存重新探活。
     *
     * @param forceRefresh true 时忽略缓存，真正去打一次 DS 健康检查。
     *        <p>【为什么要这个口子】前端拿到的是「若干秒前的结论」。
     *        如果 DS 恰好在这期间被修好，前端会拿着旧的「不可用」把用户挡在
     *        原预览链上，而用户明明已经能用了 —— 这是最让人困惑的一种故障。
     *        用户正要打开文件的那一刻，是最该确认一次真实状态的时机。</p>
     */
    public Map<String, Object> getEngineStatus(boolean forceRefresh) {
        boolean enabled = properties.isEnabled();
        boolean available = enabled && (forceRefresh ? probeNow() : isEngineAvailable());

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("enabled", enabled);
        map.put("available", available);
        map.put("apiUrl", properties.getApiUrl());
        map.put("editableTypes", Arrays.asList(properties.getEditedDocsArray()));
        map.put("viewableTypes", Arrays.asList(properties.getViewedDocsArray()));
        map.put("message", lastMessage == null ? "" : lastMessage);
        map.put("cached", cachedAvailable != null && System.currentTimeMillis() < cacheExpireAt);
        map.put("expireAt", cacheExpireAt);
        // 20261025-chenweihua：把「上次真实探活时刻」也带上，
        // 前端能据此判断手上这份结论有多旧（排查「为什么明明修好了却还不行」）。
        map.put("lastProbeAt", lastProbeAt);
        // 20261025-chenweihua-新增：把端点配置自检结论一并带出去。
        // 【为什么前端也要知道】地址配歪时 DS 是「健康」的（/healthcheck 返回 true），
        // 于是 available 会是 true，前端照常把用户推进 OnlyOffice 编辑器 ——
        // 用户能打开、能编辑，就是存不进去。自检结论能让前端有机会提前提示。
        map.put("endpointConsistent", getEndpointIssues().isEmpty());
        map.put("endpointIssues", getEndpointIssues());
        return map;
    }

    /**
     * 20261025-chenweihua-新增：三个 OnlyOffice 端点的配置自检结论。
     *
     * <p>结果只算一次就缓存：配置启动时读定，不存在中途变化，
     * 而这个方法会被前端的引擎状态接口频繁调用。</p>
     *
     * @return 问题清单；空列表表示配置自洽
     */
    public List<String> getEndpointIssues() {
        List<String> cached = endpointIssues;
        if (cached == null) {
            synchronized (this) {
                cached = endpointIssues;
                if (cached == null) {
                    cached = onlyOfficeUtil.checkEndpointConsistency();
                    endpointIssues = cached;
                }
            }
        }
        return cached;
    }

    /**
     * 20261025-chenweihua-新增：判断某个扩展名归不归 OnlyOffice 管。
     *
     * <p>供后端自身在别处判断时使用；前端走 {@link #getEngineStatus()} 拿清单。</p>
     */
    public boolean supportsType(String extension) {
        if (StrUtil.isBlank(extension)) {
            return false;
        }
        String ext = extension.startsWith(".") ? extension.substring(1) : extension;
        List<String> supported = new java.util.ArrayList<>();
        supported.addAll(Arrays.asList(properties.getEditedDocsArray()));
        supported.addAll(Arrays.asList(properties.getViewedDocsArray()));
        return supported.stream().anyMatch(item -> item.equalsIgnoreCase(ext));
    }

    /**
     * 写入探活缓存。
     *
     * <p>【为什么失败也缓存】DS 没起来时，每次打开文件都探一次会直接让用户多等一个超时；
     * 缓存期内沿用上次的失败结论，用户立刻回退到原来的预览链，而不是干等。</p>
     */
    private void setCache(boolean available, String message) {
        cachedAvailable = available;
        cacheExpireAt = System.currentTimeMillis() + Math.max(1, properties.getStatusCacheSeconds()) * 1000L;
        lastMessage = message == null ? "" : message;
    }
}
