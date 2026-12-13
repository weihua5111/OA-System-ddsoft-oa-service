package org.flowengine.infrastructure.im.config;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.repository.ImWebTransportAppBridge;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 可选真实 WebTransport（HTTP/3/QUIC）服务端启动器。
 * <p>
 * 客户端：{@code new WebTransport("https://host:port/path?token=xxx")}
 * 或首包 {@code {"type":"auth","token":"..."}}。禁止仅靠 userId 伪造身份。
 */
@Slf4j
@Component
public class ImWebTransportServerBootstrap implements org.flowengine.im.domain.repository.ImWebTransportRuntimePort {

    public enum RuntimeStatus {
        DISABLED,
        LIBRARY_MISSING,
        CERT_MISSING,
        STARTING,
        RUNNING,
        FAILED
    }

    private final ImWebTransportSessionRegistry sessionRegistry;
    private final ImClusterPushBridge clusterPushBridge;
    private final ObjectProvider<ImWebTransportAppBridge> appBridgeProvider;

    @Value("${flowengine.im.webtransport-enabled:false}")
    private boolean enabled;

    @Value("${flowengine.im.webtransport.port:4433}")
    private int port;

    @Value("${flowengine.im.webtransport.path:/fe/im/wt}")
    private String path;

    @Value("${flowengine.im.webtransport.ssl-key-path:}")
    private String sslKeyPath;

    @Value("${flowengine.im.webtransport.ssl-cert-path:}")
    private String sslCertPath;

    @Value("${flowengine.im.webtransport.allowed-origins:https://localhost:443,https://127.0.0.1:443}")
    private String allowedOrigins;

    /** 默认强制 token；仅本地调试可关 */
    @Value("${flowengine.im.webtransport.require-token:true}")
    private boolean requireToken;

    @Value("${spring.profiles.active:}")
    private String activeProfiles;

    /**
     * 默认对"平台不支持"直接跳过。
     * 仅当确认自己的 Windows 上 quiche 原生库可用时，才把它置 true 强行尝试（有崩 JVM 风险）。
     */
    @Value("${flowengine.im.webtransport.allow-unsupported-platform:false}")
    private boolean allowUnsupportedPlatform;

    private final AtomicReference<RuntimeStatus> status = new AtomicReference<>(RuntimeStatus.DISABLED);
    private final AtomicReference<String> lastError = new AtomicReference<>("");
    private final Map<String, Object> sessionBindings = new ConcurrentHashMap<>();
    /** G2-15 修复：key -> 本会话 outbound，关闭时精确注销，避免多端并存一端断开清掉全部 WT 会话 */
    private final Map<String, ImWebTransportSessionRegistry.Outbound> sessionOutboundBindings = new ConcurrentHashMap<>();
    /** 尚未鉴权成功的会话，等待首包 auth */
    private final Map<String, Object> pendingSessions = new ConcurrentHashMap<>();

    private Object serverInstance;
    private volatile boolean libraryPresent;

    public ImWebTransportServerBootstrap(ImWebTransportSessionRegistry sessionRegistry,
                                         ImClusterPushBridge clusterPushBridge,
                                         ObjectProvider<ImWebTransportAppBridge> appBridgeProvider) {
        this.sessionRegistry = sessionRegistry;
        this.clusterPushBridge = clusterPushBridge;
        this.appBridgeProvider = appBridgeProvider;
    }

    @PostConstruct
    public void startIfConfigured() {
        ImRequireTokenPolicy.assertSafeOrWarn(requireToken, "WT", activeProfiles, log);
        libraryPresent = isLibraryPresent();
        if (!enabled) {
            status.set(RuntimeStatus.DISABLED);
            log.info("[WT-Server] 未启用（flowengine.im.webtransport-enabled=false）。"
                    + "WebTransport 可真用：装 webtransport4j + 证书后打开开关即可。 libraryPresent={}", libraryPresent);
            return;
        }
        if (!libraryPresent) {
            status.set(RuntimeStatus.LIBRARY_MISSING);
            lastError.set("classpath 无 webtransport4j；请本地 mvn install 后加入依赖或启用 profile webtransport");
            log.warn("[WT-Server] {}", lastError.get());
            return;
        }
        // 先判平台，再谈证书。
        // 原来直接进 buildSslContext，结果是 Quiche 静态初始化抛 UnsatisfiedLinkError，
        // 被 catch(Throwable) 记成 ERROR 并打印 200 行栈 —— 平台上根本起不来，属必然失败。
        //
        // 为什么不"先试探性 load 一下再决定"：本机实测（JDK 25 + Windows）
        //   System.load(netty_quiche42_windows_x86_64.dll) 直接 EXCEPTION_ACCESS_VIOLATION
        //   崩掉整个 JVM（见 hs_err_pid984.log）。也就是说这个平台的 quiche 原生库一旦被加载，
        //   不是抛异常而是把进程干掉 —— 所以唯一安全的做法是碰都不碰。
        String platformProblem = unsupportedPlatformProblem();
        if (platformProblem != null && !allowUnsupportedPlatform) {
            status.set(RuntimeStatus.LIBRARY_MISSING);
            lastError.set(platformProblem);
            log.warn("[WT-Server] {}；WebTransport 跳过，IM 继续走原有 WS/SSE 通道，功能不受影响。",
                    lastError.get());
            return;
        }
        if (!hasCerts()) {
            status.set(RuntimeStatus.CERT_MISSING);
            lastError.set("缺少 TLS 证书：配置 flowengine.im.webtransport.ssl-key-path / ssl-cert-path（PEM）");
            log.warn("[WT-Server] {}", lastError.get());
            return;
        }
        try {
            status.set(RuntimeStatus.STARTING);
            startServerReflectively();
            status.set(RuntimeStatus.RUNNING);
            log.info("[WT-Server] WebTransport 真实服务已启动: UDP/QUIC port={}, path={}", port, path);
        } catch (Throwable t) {
            // 原生库缺失仍可能在 build 阶段才暴露（预检通过但实际加载失败），按可预期降级处理
            if (isNativeLinkFailure(t)) {
                status.set(RuntimeStatus.LIBRARY_MISSING);
                lastError.set("QUIC 原生库不可用：" + rootCauseBrief(t));
                log.warn("[WT-Server] 启动跳过：{}；IM 继续走原有 WS/SSE 通道", lastError.get());
                return;
            }
            status.set(RuntimeStatus.FAILED);
            lastError.set(t.getClass().getSimpleName() + ": " + t.getMessage());
            log.error("[WT-Server] 启动失败: {}", lastError.get(), t);
        }
    }

    @PreDestroy
    public void stop() {
        Object server = serverInstance;
        if (server == null) return;
        try {
            Method stop = server.getClass().getMethod("stop");
            stop.invoke(server);
            log.info("[WT-Server] 已停止");
        } catch (Exception e) {
            log.debug("[WT-Server] stop: {}", e.getMessage());
        }
        serverInstance = null;
    }

    public boolean isRuntimeReady() {
        return status.get() == RuntimeStatus.RUNNING;
    }

    public RuntimeStatus getStatus() {
        return status.get();
    }

    /** 第二十波 im9：运行态按枚举名透出给应用层端口（status 原子引用恒非 null）。 */
    @Override
    public String getStatusName() {
        return status.get().name();
    }

    public boolean isLibraryPresent() {
        try {
            Class.forName("io.github.webtransport4j.server.WebTransportServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public Map<String, Object> getStats() {
        return Map.of(
                "enabled", enabled,
                "libraryPresent", libraryPresent,
                "status", status.get().name(),
                "lastError", lastError.get() == null ? "" : lastError.get(),
                "port", port,
                "path", path,
                "sessions", sessionRegistry.getStats(),
                "requireToken", requireToken,
                "clientHint", "new WebTransport('https://<host>:" + port + path + "?token=<satoken>')"
        );
    }

    private boolean hasCerts() {
        return sslKeyPath != null && !sslKeyPath.isBlank()
                && sslCertPath != null && !sslCertPath.isBlank()
                && new File(sslKeyPath).isFile()
                && new File(sslCertPath).isFile();
    }

    /**
     * 平台可用性判定。
     * <p>
     * 依据实测（不是猜测）：JDK 25 + Windows 下直接 {@code System.load} 该 dll 会
     * {@code EXCEPTION_ACCESS_VIOLATION} 崩 JVM。因此 Windows 一律不启动，
     * 且不做任何预加载探测（探测本身就会崩进程）。
     * 生产实际部署在 Linux，那边 quiche 有官方构建，原有启动路径不变。
     *
     * @return {@code null} 表示平台可用；否则返回一句可直接进日志的原因
     */
    private String unsupportedPlatformProblem() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        if (os.contains("win")) {
            return "Windows 平台不支持 WebTransport：netty_quiche42_windows_x86_64.dll 在本机加载即"
                    + " EXCEPTION_ACCESS_VIOLATION（会让 JVM 直接崩溃），故不在 Windows 上尝试启动";
        }
        return null;
    }

    /** 抛出的异常链里是否含原生库加载失败（平台放行但依赖缺分类器时命中） */
    private boolean isNativeLinkFailure(Throwable t) {
        Throwable cur = t;
        while (cur != null) {
            if (cur instanceof UnsatisfiedLinkError) {
                return true;
            }
            if (cur.getCause() == cur) {
                break;
            }
            cur = cur.getCause();
        }
        return false;
    }

    /** 取最内层原因的一句话描述：日志与 /stats 只留这一句，不打印栈 */
    private String rootCauseBrief(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String msg = root.getMessage();
        String os = System.getProperty("os.name", "?");
        String arch = System.getProperty("os.arch", "?");
        return root.getClass().getSimpleName() + ": " + (msg == null ? os + "/" + arch : msg);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void startServerReflectively() throws Exception {
        Class<?> serverClass = Class.forName("io.github.webtransport4j.server.WebTransportServer");
        Method builderMethod = serverClass.getMethod("builder");
        Object builder = builderMethod.invoke(null);

        invokeBuilder(builder, "port", new Class[]{int.class}, port);
        invokeBuilder(builder, "ssl", new Class[]{String.class, String.class}, sslKeyPath, sslCertPath);
        // 底层 allowedOrigins(List) 是「赋值」而非累加（javap 确认 putfield 直接
        // 覆盖 allowedOrigins 字段），循环里 N 次调用只有最后一个来源真正生效——
        // 配了 6~10 个来源，实际只认最后一个，表现是「明明配了却仍被判非法跨域」。
        // 变参重载 allowedOrigins(String...) 一次接收全部，语义才与配置相符。
        List<String> origins = new ArrayList<>();
        for (String origin : allowedOrigins.split(",")) {
            String o = origin.trim();
            if (!o.isEmpty()) {
                origins.add(o);
            }
        }
        if (origins.isEmpty()) {
            // 一个来源都不给 = 拒绝所有跨域握手，与 cors 的 fail-closed 口径一致。
            // 不静默放过：WebTransport 默认关闭，此处只影响显式启用后的跨域访问。
            log.warn("[WT-Server] flowengine.im.webtransport.allowed-origins 为空，"
                    + "将拒绝所有跨域握手（Origin 不匹配的客户端连不上）。");
        } else {
            invokeBuilder(builder, "allowedOrigins",
                new Class[]{String[].class}, (Object) origins.toArray(new String[0]));
        }

        Class<?> handlerClass = Class.forName("io.github.webtransport4j.api.WebTransportHandler");
        Object handler = Proxy.newProxyInstance(
                handlerClass.getClassLoader(),
                new Class[]{handlerClass},
                (proxy, method, args) -> dispatchHandler(method.getName(), args)
        );

        // builder.handler(path, handler)
        Method handlerMethod = null;
        for (Method m : builder.getClass().getMethods()) {
            if ("handler".equals(m.getName()) && m.getParameterCount() == 2) {
                handlerMethod = m;
                break;
            }
        }
        if (handlerMethod == null) {
            throw new IllegalStateException("WebTransportServer.builder().handler(path, handler) 未找到");
        }
        handlerMethod.invoke(builder, path, handler);

        Method build = builder.getClass().getMethod("build");
        Object server = build.invoke(builder);
        serverInstance = server;

        // 非阻塞 start；若只有 startAndAwait 则丢到守护线程
        try {
            Method start = server.getClass().getMethod("start");
            start.invoke(server);
        } catch (NoSuchMethodException e) {
            Method startAndAwait = server.getClass().getMethod("startAndAwait");
            Thread t = new Thread(() -> {
                try {
                    startAndAwait.invoke(server);
                } catch (Exception ex) {
                    status.set(RuntimeStatus.FAILED);
                    lastError.set(ex.getMessage());
                    log.error("[WT-Server] startAndAwait 异常: {}", ex.getMessage(), ex);
                }
            }, "im-webtransport-server");
            t.setDaemon(true);
            t.start();
        }
    }

    private Object invokeBuilder(Object builder, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = builder.getClass().getMethod(name, types);
        return m.invoke(builder, args);
    }

    private Object dispatchHandler(String methodName, Object[] args) {
        try {
            switch (methodName) {
                case "onSessionReady" -> onSessionReady(args[0]);
                case "onSessionClosed", "onSessionClose" -> onSessionClosed(args[0]);
                case "onIncomingStream" -> onIncomingStream(args[0], args[1]);
                case "onDatagramReceived" -> { /* IM 主通道用可靠流，数据报可后续扩展 */ }
                default -> { /* equals/hashCode/toString */ }
            }
        } catch (Exception e) {
            log.warn("[WT-Server] handler {}: {}", methodName, e.getMessage());
        }
        if ("toString".equals(methodName)) return "ImWebTransportHandler";
        if ("hashCode".equals(methodName)) return System.identityHashCode(this);
        if ("equals".equals(methodName)) return false;
        return null;
    }

    private void onSessionReady(Object session) {
        String key = sessionKey(session);
        String token = extractQueryParam(session, "token");
        if (token == null || token.isBlank()) {
            token = extractHeader(session, "satoken");
            if (token == null) token = extractHeader(session, "Authorization");
            if (token != null && token.regionMatches(true, 0, "Bearer ", 0, 7)) {
                token = token.substring(7).trim();
            }
        }
        String claimed = extractQueryParam(session, "userId");

        if (token != null && !token.isBlank()) {
            if (bindAuthenticated(session, key, token, claimed)) {
                return;
            }
            closeSession(session);
            return;
        }

        if (requireToken) {
            // 允许首包 auth；先挂起
            pendingSessions.put(key, session);
            log.info("[WT-Server] 等待首包 auth(token=...): session={}", key);
            return;
        }

        // 非生产：允许仅 userId（不安全，仅调试）
        if (claimed != null && !claimed.isBlank()) {
            log.warn("[WT-Server] require-token=false，使用明文 userId（勿用于生产）: {}", claimed);
            finishBind(session, key, claimed);
            return;
        }
        log.warn("[WT-Server] 无 token/userId，关闭会话");
        closeSession(session);
    }

    private boolean bindAuthenticated(Object session, String key, String token, String claimedUserId) {
        ImWebTransportAppBridge bridge = appBridgeProvider.getIfAvailable();
        if (bridge == null) {
            log.error("[WT-Server] ImWebTransportAppBridge 未装配，无法鉴权");
            return false;
        }
        String userId = bridge.authenticate(token, claimedUserId);
        if (userId == null) {
            log.warn("[WT-Server] token 鉴权失败");
            return false;
        }
        finishBind(session, key, userId);
        try {
            bridge.onSessionAuthenticated(userId);
        } catch (Exception e) {
            log.warn("[WT-Server] onSessionAuthenticated: {}", e.getMessage());
        }
        return true;
    }

    private void finishBind(Object session, String key, String userId) {
        pendingSessions.remove(key);
        ImWebTransportSessionRegistry.Outbound outbound = json -> pushText(session, json);
        sessionRegistry.register(userId, outbound);
        sessionBindings.put(key, userId);
        // G2-15 修复：记录 key -> outbound，供 onSessionClosed 精确注销本会话
        sessionOutboundBindings.put(key, outbound);
        clusterPushBridge.markOnline(userId);
        pushText(session, "{\"type\":\"open\",\"userId\":\"" + userId + "\",\"timestamp\":" + System.currentTimeMillis() + "}");
        log.info("[WT-Server] 会话就绪: userId={}", userId);
    }

    private void onSessionClosed(Object session) {
        String key = sessionKey(session);
        pendingSessions.remove(key);
        Object bound = sessionBindings.remove(key);
        ImWebTransportSessionRegistry.Outbound outbound = sessionOutboundBindings.remove(key);
        String userId = bound instanceof String s ? s : null;
        if (userId != null) {
            if (outbound != null) {
                // G2-15 修复：只注销本会话，不再用 null 清空该用户全部 WT 会话
                sessionRegistry.unregister(userId, outbound);
            } else {
                // 兼容：未记录 outbound 的历史路径，退回旧行为
                sessionRegistry.unregister(userId, null);
            }
            // 仅当本机已无任何 WT 会话时，才可能将用户置为离线
            if (!sessionRegistry.isOnline(userId)) {
                clusterPushBridge.markOffline(userId);
            }
        }
    }

    private void onIncomingStream(Object session, Object stream) {
        try {
            Method onData = null;
            for (Method m : stream.getClass().getMethods()) {
                if ("onData".equals(m.getName()) && m.getParameterCount() == 1) {
                    onData = m;
                    break;
                }
            }
            if (onData == null) return;
            Class<?> consumerType = onData.getParameterTypes()[0];
            Object consumer = Proxy.newProxyInstance(
                    consumerType.getClassLoader(),
                    new Class[]{consumerType},
                    (p, m, a) -> {
                        if (a != null && a.length > 0) {
                            handleIncomingBuffer(session, a[0]);
                        }
                        return null;
                    }
            );
            onData.invoke(stream, consumer);
        } catch (Exception e) {
            log.debug("[WT-Server] onIncomingStream: {}", e.getMessage());
        }
    }

    private void handleIncomingBuffer(Object session, Object buffer) {
        try {
            byte[] data = readBufferBytes(buffer);
            if (data == null || data.length == 0) return;
            String text = new String(data, StandardCharsets.UTF_8).trim();
            String key = sessionKey(session);
            String userId = (String) sessionBindings.get(key);

            // 未绑定：只接受 auth
            if (userId == null) {
                if (text.startsWith("{") && text.contains("\"auth\"")) {
                    String token = extractJsonField(text, "token");
                    String claimed = extractJsonField(text, "userId");
                    if (token == null || token.isBlank()) {
                        pushText(session, "{\"type\":\"error\",\"message\":\"auth requires token\"}");
                        closeSession(session);
                        return;
                    }
                    if (!bindAuthenticated(session, key, token, claimed)) {
                        pushText(session, "{\"type\":\"error\",\"message\":\"auth failed\"}");
                        closeSession(session);
                    }
                } else {
                    log.debug("[WT-Server] 未鉴权会话忽略非 auth 包");
                }
                return;
            }

            ImWebTransportAppBridge bridge = appBridgeProvider.getIfAvailable();
            if (bridge == null) return;
            String reply = bridge.handleInbound(userId, text);
            if (reply != null && !reply.isBlank()) {
                pushText(session, reply);
            }
        } catch (Exception e) {
            log.debug("[WT-Server] inbound: {}", e.getMessage());
        }
    }

    private boolean pushText(Object session, String json) {
        try {
            // 优先 writeText；否则 createBiStream + writeText
            try {
                Method writeText = session.getClass().getMethod("writeText", String.class);
                Object r = writeText.invoke(session, json);
                if (r instanceof CompletableFuture<?> cf) {
                    cf.exceptionally(ex -> {
                        log.debug("[WT-Server] writeText fail: {}", ex.getMessage());
                        return null;
                    });
                }
                return true;
            } catch (NoSuchMethodException ignored) {
            }
            Method createBi = session.getClass().getMethod("createBiStream");
            Object future = createBi.invoke(session);
            if (future instanceof CompletableFuture<?> cf) {
                cf.thenAccept(stream -> {
                    try {
                        Method wt = stream.getClass().getMethod("writeText", String.class);
                        wt.invoke(stream, json);
                    } catch (Exception e) {
                        try {
                            Method write = stream.getClass().getMethod("write", byte[].class);
                            write.invoke(stream, json.getBytes(StandardCharsets.UTF_8));
                        } catch (Exception e2) {
                            log.debug("[WT-Server] stream write fail: {}", e2.getMessage());
                        }
                    }
                });
                return true;
            }
            return false;
        } catch (Exception e) {
            log.warn("[WT-Server] pushText 失败: {}", e.getMessage());
            return false;
        }
    }

    private String extractQueryParam(Object session, String key) {
        try {
            for (String getter : new String[]{"getRequestPath", "path", "getPath", "getUri", "uri"}) {
                try {
                    Method m = session.getClass().getMethod(getter);
                    Object v = m.invoke(session);
                    if (v != null) {
                        String found = queryParam(String.valueOf(v), key);
                        if (found != null) return found;
                    }
                } catch (NoSuchMethodException ignored) {
                }
            }
        } catch (Exception e) {
            log.debug("[WT-Server] extractQueryParam: {}", e.getMessage());
        }
        return null;
    }

    private String extractHeader(Object session, String headerName) {
        try {
            for (String getter : new String[]{"getHeaders", "headers"}) {
                try {
                    Method m = session.getClass().getMethod(getter);
                    Object headers = m.invoke(session);
                    if (headers instanceof Map<?, ?> map) {
                        Object v = map.get(headerName);
                        if (v == null) {
                            for (Map.Entry<?, ?> e : map.entrySet()) {
                                if (e.getKey() != null && headerName.equalsIgnoreCase(String.valueOf(e.getKey()))) {
                                    v = e.getValue();
                                    break;
                                }
                            }
                        }
                        if (v != null) return String.valueOf(v);
                    }
                } catch (NoSuchMethodException ignored) {
                }
            }
        } catch (Exception e) {
            log.debug("[WT-Server] extractHeader: {}", e.getMessage());
        }
        return null;
    }



    private static String queryParam(String pathOrUri, String key) {
        int q = pathOrUri.indexOf('?');
        if (q < 0) return null;
        String query = pathOrUri.substring(q + 1);
        for (String part : query.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && key.equals(kv[0])) {
                return java.net.URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static String extractJsonField(String json, String field) {
        String needle = "\"" + field + "\"";
        int i = json.indexOf(needle);
        if (i < 0) return null;
        int colon = json.indexOf(':', i + needle.length());
        if (colon < 0) return null;
        int start = json.indexOf('"', colon + 1);
        if (start < 0) return null;
        int end = json.indexOf('"', start + 1);
        if (end < 0) return null;
        return json.substring(start + 1, end);
    }

    private byte[] readBufferBytes(Object buffer) throws Exception {
        try {
            Method readable = buffer.getClass().getMethod("readableBytes");
            int n = ((Number) readable.invoke(buffer)).intValue();
            byte[] data = new byte[n];
            Method readBytes = buffer.getClass().getMethod("readBytes", byte[].class);
            readBytes.invoke(buffer, data);
            return data;
        } catch (NoSuchMethodException e) {
            if (buffer instanceof byte[] b) return b;
            return String.valueOf(buffer).getBytes(StandardCharsets.UTF_8);
        }
    }

    private void closeSession(Object session) {
        try {
            Method close = session.getClass().getMethod("close");
            close.invoke(session);
        } catch (Exception ignored) {
        }
    }

    private String sessionKey(Object session) {
        try {
            Method m = session.getClass().getMethod("getSessionStreamId");
            Object id = m.invoke(session);
            if (id != null) return String.valueOf(id);
        } catch (Exception ignored) {
        }
        return String.valueOf(System.identityHashCode(session));
    }
}
