import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flowengine.system.domain.SysD9IdentityLink;
import org.flowengine.system.domain.SysD9LoginChallenge;
import org.flowengine.system.domain.SysD9MobileWorkbench;
import org.flowengine.system.domain.SysD9OpenAgentLink;
import org.flowengine.system.domain.SysD9OpenPlugin;
import org.flowengine.system.domain.SysD9OpenWebhookSub;
import org.flowengine.system.domain.SysD9PaymentCallback;
import org.flowengine.system.domain.SysD9PaymentOrder;
import org.flowengine.system.domain.SysD9Reconciliation;
import org.flowengine.system.domain.SysD9ReplayGuard;
import org.flowengine.system.domain.SysOpenApiKey;
import org.flowengine.system.mapper.SysD9IdentityLinkMapper;
import org.flowengine.system.mapper.SysD9LoginChallengeMapper;
import org.flowengine.system.mapper.SysD9MobileWorkbenchMapper;
import org.flowengine.system.mapper.SysD9OpenAgentLinkMapper;
import org.flowengine.system.mapper.SysD9OpenPluginMapper;
import org.flowengine.system.mapper.SysD9OpenWebhookSubMapper;
import org.flowengine.system.mapper.SysD9PaymentCallbackMapper;
import org.flowengine.system.mapper.SysD9PaymentOrderMapper;
import org.flowengine.system.mapper.SysD9ReconciliationMapper;
import org.flowengine.system.mapper.SysD9ReplayGuardMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.mapper.SysOpenApiKeyMapper;
import org.flowengine.system.mapper.SysWebhookDeadLetterMapper;
import org.flowengine.system.service.impl.D8ActionSupport;
import org.flowengine.system.service.impl.D9ActionSupport;
import org.flowengine.system.service.impl.D9IdentityActionService;
import org.flowengine.system.service.impl.D9MobileActionService;
import org.flowengine.system.service.impl.D9OpenPlatformActionService;
import org.flowengine.system.service.impl.D9PaymentActionService;
import org.flowengine.system.service.impl.OpenApiGovernanceActionService;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** D9 真实 HTTP + 真实 PostgreSQL 可执行验收夹具：直接调用四卡生产 ActionService。 */
public class D9HttpHarness {

    private static final ObjectMapper JSON = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule())
            .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final ThreadLocal<String> ROLE = new ThreadLocal<>();
    private static String harnessApiKey;

    @SuppressWarnings("unchecked")
    private static <T> T mapperProxy(SqlSessionFactory factory, Class<T> iface) {
        return (T) java.lang.reflect.Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface},
                (proxy, method, args) -> {
                    try (org.apache.ibatis.session.SqlSession session = factory.openSession(true)) {
                        try {
                            return method.invoke(session.getMapper(iface), args);
                        } catch (java.lang.reflect.InvocationTargetException e) {
                            throw e.getCause();
                        }
                    }
                });
    }

    public static void main(String[] args) throws Exception {
        String password = System.getenv("D9_PG_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("D9_PG_PASSWORD 未设置");
        }
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 18083;
        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl("jdbc:postgresql://127.0.0.1:5432/oa_d9_e2e_20261225?sslmode=disable");
        hc.setUsername("postgres");
        hc.setPassword(password);
        hc.setMaximumPoolSize(8);
        HikariDataSource ds = new HikariDataSource(hc);

        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setMapUnderscoreToCamelCase(true);
        cfg.setEnvironment(new Environment("d9-e2e", new JdbcTransactionFactory(), ds));
        Class<?>[] mappers = {
            SysD9MobileWorkbenchMapper.class, SysD9ReplayGuardMapper.class,
            SysD9IdentityLinkMapper.class, SysD9LoginChallengeMapper.class,
            SysD9PaymentOrderMapper.class, SysD9PaymentCallbackMapper.class,
            SysD9ReconciliationMapper.class, SysD9OpenPluginMapper.class,
            SysD9OpenAgentLinkMapper.class, SysD9OpenWebhookSubMapper.class,
            SysOpenApiKeyMapper.class, SysWebhookDeadLetterMapper.class,
            SysEventOutboxMapper.class
        };
        for (Class<?> m : mappers) cfg.addMapper(m);
        SqlSessionFactory factory = new MybatisSqlSessionFactoryBuilder().build(cfg);
        Map<Class<?>, Object> beans = new LinkedHashMap<>();
        for (Class<?> m : mappers) beans.put(m, mapperProxy(factory, m));

        SysEventOutboxMapper outbox = (SysEventOutboxMapper) beans.get(SysEventOutboxMapper.class);
        D8ActionSupport d8 = new D8ActionSupport(outbox, JSON) {
            @Override
            public String requirePermission(String permission) {
                if (!"admin".equals(ROLE.get())) {
                    throw new org.flowengine.common.core.exception.ServiceException("[D9_FORBIDDEN] 缺少权限 " + permission);
                }
                return "000000";
            }
            @Override
            public String requireAnyPermission(String... permissions) {
                return requirePermission(String.join(" 或 ", permissions));
            }
            @Override
            public Long actorId() { return 1L; }
        };
        D9ActionSupport support = new D9ActionSupport(d8);

        D9MobileActionService mobile = new D9MobileActionService(
            (SysD9MobileWorkbenchMapper) beans.get(SysD9MobileWorkbenchMapper.class),
            (SysD9ReplayGuardMapper) beans.get(SysD9ReplayGuardMapper.class), support);
        D9IdentityActionService identity = new D9IdentityActionService(
            (SysD9IdentityLinkMapper) beans.get(SysD9IdentityLinkMapper.class),
            (SysD9LoginChallengeMapper) beans.get(SysD9LoginChallengeMapper.class), support);
        D9PaymentActionService payment = new D9PaymentActionService(
            (SysD9PaymentOrderMapper) beans.get(SysD9PaymentOrderMapper.class),
            (SysD9PaymentCallbackMapper) beans.get(SysD9PaymentCallbackMapper.class),
            (SysD9ReconciliationMapper) beans.get(SysD9ReconciliationMapper.class), support);
        OpenApiGovernanceActionService openApi = new OpenApiGovernanceActionService(
            (SysOpenApiKeyMapper) beans.get(SysOpenApiKeyMapper.class),
            (SysWebhookDeadLetterMapper) beans.get(SysWebhookDeadLetterMapper.class));
        D9OpenPlatformActionService open = new D9OpenPlatformActionService(
            (SysD9OpenPluginMapper) beans.get(SysD9OpenPluginMapper.class),
            (SysD9OpenAgentLinkMapper) beans.get(SysD9OpenAgentLinkMapper.class),
            (SysD9OpenWebhookSubMapper) beans.get(SysD9OpenWebhookSubMapper.class),
            support, openApi);

        // API Key 明文仅驻留本测试进程内存，数据库按生产口径只存 SHA-256 哈希
        harnessApiKey = "oa_" + java.util.UUID.randomUUID().toString().replace("-", "");
        SysOpenApiKey keyRow = new SysOpenApiKey();
        keyRow.setTenantId("000000");
        keyRow.setKeyPrefix(harnessApiKey.substring(0, 11));
        keyRow.setKeyHash(sha256(harnessApiKey));
        keyRow.setName("d9-harness");
        keyRow.setStatus("ACTIVE");
        keyRow.setCreatedBy(1L);
        keyRow.setCreatedAt(java.time.LocalDateTime.now());
        keyRow.setExpiresAt(java.time.LocalDateTime.now().plusDays(1));
        ((SysOpenApiKeyMapper) beans.get(SysOpenApiKeyMapper.class)).insert(keyRow);
        for (Class<?> entity : new Class<?>[]{SysD9MobileWorkbench.class, SysD9ReplayGuard.class,
                SysD9IdentityLink.class, SysD9LoginChallenge.class, SysD9PaymentOrder.class,
                SysD9PaymentCallback.class, SysD9Reconciliation.class, SysD9OpenPlugin.class,
                SysD9OpenAgentLink.class, SysD9OpenWebhookSub.class}) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), entity);
        }

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", ex -> {
            ROLE.set("admin".equals(ex.getRequestHeaders().getFirst("X-D9-Role")) ? "admin" : "none");
            try {
                handle(ex, mobile, identity, payment, open, openApi);
            } catch (Exception e) {
                write(ex, 200, Map.of("code", 500, "msg", String.valueOf(e.getMessage())));
            } finally {
                ROLE.remove();
            }
        });
        server.start();
        System.out.println("D9_HARNESS_READY port=" + port);
    }

    private static void handle(HttpExchange ex, D9MobileActionService mobile,
                               D9IdentityActionService identity, D9PaymentActionService payment,
                               D9OpenPlatformActionService open, OpenApiGovernanceActionService openApi) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        Map<String, Object> body = "GET".equals(method) ? Map.of() : readBody(ex);
        Map<String, String> query = query(ex.getRequestURI().getRawQuery());
        Object data = null;
        switch (path) {
            case "/__d9/health" -> data = Map.of("status", "UP", "database", "oa_d9_e2e_20261225");
            case "/__d9/shutdown" -> {
                write(ex, 200, Map.of("code", 200, "msg", "shutdown"));
                new Thread(() -> {
                    try { Thread.sleep(100); } catch (InterruptedException ignored) { }
                    System.exit(0);
                }).start();
                return;
            }
            case "/__d9/apikey" -> data = Map.of("apiKey", harnessApiKey);
            case "/d9/mobile/workbench" -> data = mobile.workbench(q(query, "channel", "MOBILE"),
                    q(query, "deviceId", ""), query.get("entryType"), query.get("syncCursor"));
            case "/d9/mobile/wecom/verify" -> data = mobile.verifyWecomTicket(s(body, "ticket"), s(body, "timestamp"),
                    s(body, "nonce"), s(body, "signature"), s(body, "secret"));
            case "/d9/mobile/sync/ack" -> data = mobile.ackSync(s(body, "deviceId"), s(body, "syncCursor"),
                    s(body, "requestKey"));
            case "/d9/identity/challenge" -> data = identity.createChallenge(s(body, "provider"),
                    s(body, "target"), s(body, "secret"));
            case "/d9/identity/verify" -> data = identity.verifyChallenge(s(body, "challengeId"),
                    s(body, "code"), s(body, "secret"));
            case "/d9/identity/link" -> data = identity.link(s(body, "provider"), s(body, "externalId"),
                    l(body, "userId"), s(body, "challengeId"), s(body, "code"), s(body, "secret"),
                    s(body, "requestKey"));
            case "/d9/identity/unlink" -> data = identity.unlink(s(body, "provider"),
                    s(body, "externalId"), s(body, "requestKey"));
            case "/d9/identity/resolve" -> data = identity.resolve(query.get("provider"), query.get("externalId"));
            case "/d9/payment/orders" -> {
                data = "GET".equals(method)
                    ? payment.queryOrders(query.get("status"))
                    : payment.createOrder(s(body, "orderNo"), l(body, "amountCents"),
                        s(body, "channel"), s(body, "requestKey"), Boolean.TRUE.equals(body.get("aiOriginated")));
            }
            case "/d9/payment/callbacks" -> data = payment.handleCallback(s(body, "callbackId"),
                    s(body, "orderNo"), s(body, "eventType"), s(body, "payload"), s(body, "timestamp"),
                    s(body, "signature"), s(body, "secret"));
            case "/d9/payment/refunds" -> data = payment.requestRefund(s(body, "orderNo"),
                    l(body, "amountCents"), s(body, "requestKey"), Boolean.TRUE.equals(body.get("aiOriginated")),
                    Boolean.TRUE.equals(body.get("humanApproved")));
            case "/d9/payment/reconcile" -> data = payment.reconcile(s(body, "batchNo"), s(body, "orderNo"),
                    l(body, "expectedCents"), l(body, "actualCents"));
            case "/d9/open/plugins" -> data = open.listPlugins();
            case "/d9/open/plugins/install" -> data = open.installPlugin(s(body, "pluginCode"),
                    s(body, "version"), s(body, "manifest"), s(body, "signature"), s(body, "secret"),
                    strList(body.get("scopes")), s(body, "requestKey"));
            case "/d9/open/plugins/upgrade" -> data = open.upgradePlugin(s(body, "pluginCode"),
                    s(body, "version"), s(body, "manifest"), s(body, "signature"), s(body, "secret"),
                    s(body, "requestKey"));
            case "/d9/open/plugins/uninstall" -> data = open.uninstallPlugin(s(body, "pluginCode"),
                    s(body, "requestKey"));
            case "/d9/open/webhooks/subscribe" -> data = open.subscribeWebhook(s(body, "webhookId"),
                    s(body, "eventTypes"), s(body, "targetUrl"), s(body, "secret"));
            case "/d9/open/agents/register" -> data = open.registerAgent(s(body, "protocol"),
                    s(body, "agentId"), strList(body.get("allowedActions")), i(body, "quotaPerMin"),
                    s(body, "apiKey"));
            case "/d9/open/mcp/invoke" -> data = open.invokeMcp(s(body, "apiKey"), s(body, "agentId"),
                    s(body, "action"), map(body.get("params")));
            case "/d9/open/a2a/delegate" -> data = open.delegateA2a(s(body, "apiKey"), s(body, "agentId"),
                    s(body, "action"), map(body.get("params")));
            default -> throw new IllegalStateException("[D9_HARNESS_ROUTE_NOT_FOUND] " + path);
        }
        write(ex, 200, Map.of("code", 200, "msg", "ok", "data", data));
    }

    private static String sha256(String value) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, Object> readBody(HttpExchange ex) throws IOException {
        String raw = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (raw.isBlank()) return Map.of();
        return JSON.readValue(raw, Map.class);
    }

    private static void write(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = JSON.writeValueAsBytes(payload);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    private static Map<String, String> query(String raw) {
        Map<String, String> out = new LinkedHashMap<>();
        if (raw == null) return out;
        for (String part : raw.split("&")) {
            int i = part.indexOf('=');
            if (i > 0) out.put(java.net.URLDecoder.decode(part.substring(0, i), StandardCharsets.UTF_8),
                    java.net.URLDecoder.decode(part.substring(i + 1), StandardCharsets.UTF_8));
        }
        return out;
    }

    private static String q(Map<String, String> q, String key, String def) {
        return q.getOrDefault(key, def);
    }
    private static String s(Map<String, Object> b, String key) {
        Object v = b.get(key);
        return v == null ? null : String.valueOf(v);
    }
    private static long l(Map<String, Object> b, String key) {
        Object v = b.get(key);
        return v == null ? 0L : Long.parseLong(String.valueOf(v));
    }
    private static Integer i(Map<String, Object> b, String key) {
        Object v = b.get(key);
        return v == null ? null : Integer.valueOf(String.valueOf(v));
    }
    @SuppressWarnings("unchecked")
    private static java.util.List<String> strList(Object v) {
        return v instanceof java.util.List<?> list
                ? list.stream().map(String::valueOf).toList() : java.util.List.of();
    }
    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object v) {
        return v instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }
}
