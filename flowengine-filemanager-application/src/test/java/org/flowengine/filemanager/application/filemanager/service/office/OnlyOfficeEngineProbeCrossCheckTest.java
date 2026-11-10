package org.flowengine.filemanager.application.filemanager.service.office;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261110-chenweihua-新增：探活「超时」与「引擎真的不可用」的区分测试（需求 10 后台报错）。
 *
 * <p><b>要钉住的实际故障</b>：本机 {@code logs/sys-error.log} 里 11:07–11:10 连续 18 轮
 * {@code 【OnlyOffice】引擎连续 3 轮探活失败…原因=request timed out}，
 * 同一分钟还伴着 {@code Failed to obtain JDBC Connection} ——
 * 根因是 OA 侧连接池被耗尽，而 DS 的 {@code /healthcheck} 要真去查它自己的 postgres/redis，
 * 于是跟着一起变慢。旧逻辑把「答得慢」直接判成「DS 真故障」并广播不可用，
 * 用户被静默踢回旧预览链，日志还建议重启一个根本没坏的容器。</p>
 *
 * <p><b>修法</b>：网络层失败（超时/拒绝连接/IO 异常）后，再打一次浏览器打开编辑器时
 * <b>必须加载</b>的那份 {@code api.js}。它可达就说明「用户此刻点文件是能用的」，判可用；
 * 两者都失败才判死。DS 自己答 {@code false} 或非 200 时<b>不</b>做交叉验证 ——
 * 那是它明确说「我没就绪」，网关活着恰恰证明 docservice 未就绪。</p>
 *
 * <p><b>为什么用手搭 {@link HttpServer} 而不是 mock</b>：这条链路的判据就是
 * 「超时 / 状态码 / 响应体」三种真实网络语义，用 Mockito 假造 {@code HttpResponse}
 * 只能证明我把 if 写成了 if，换不到任何真实覆盖。
 * 端口取 0（系统随机分配），超时压到 300ms 让用例秒级完成。</p>
 *
 * @author chenweihua
 */
@Tag("dev")
@Tag("local")
class OnlyOfficeEngineProbeCrossCheckTest {

    /** 探活超时阈值（毫秒）：测试里取小值，「超时」几乎瞬时发生，不靠长等待复现。 */
    private static final int TIMEOUT_MS = 300;

    /** 慢响应时长（毫秒）：必须明显大于 {@link #TIMEOUT_MS}，客户端才会真的超时。 */
    private static final long SLOW_MS = 1_000L;

    private HttpServer server;
    /**
     * 处理假 DS 请求的线程池。
     * 🔴 必须显式给：{@code HttpServer.create()} 默认 executor 为 null，所有请求都在同一条分发线程上串行处理，
     * 「/healthcheck 慢」会把并发的 SDK 请求一起拖死，于是<b>所有</b>用例都变成「两条都超时」——
     * 第一轮跑出来时「超时但 SDK 可达 → 可用」这条正是这样假失败的。
     */
    private ExecutorService serverExecutor;
    private OnlyOfficeEngineService service;

    /** {@code /healthcheck} 的行为：SLOW=拖到超时、FALSE=DS 答未就绪、其余=答 true。 */
    private volatile String healthMode = "SLOW";
    /** SDK 脚本的行为：OK=200、MISSING=404、SLOW=拖到超时。 */
    private volatile String sdkMode = "OK";

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serverExecutor = Executors.newCachedThreadPool();
        server.setExecutor(serverExecutor);
        server.createContext("/healthcheck", exchange -> {
            try {
                if ("SLOW".equals(healthMode)) {
                    Thread.sleep(SLOW_MS);
                }
                write(exchange, 200, "FALSE".equals(healthMode) ? "false" : "true");
            } catch (Exception ignored) {
                // 客户端已在 300ms 断开，写不出去是预期内的
            } finally {
                exchange.close();
            }
        });
        server.createContext("/web-apps/apps/api/documents/api.js", exchange -> {
            try {
                if ("SLOW".equals(sdkMode)) {
                    Thread.sleep(SLOW_MS);
                }
                write(exchange, "MISSING".equals(sdkMode) ? 404 : 200, "window.DocsAPI={};");
            } catch (Exception ignored) {
                // 同上
            } finally {
                exchange.close();
            }
        });
        server.start();

        OnlyOfficeProperties properties = new OnlyOfficeProperties();
        properties.setEnabled(true);
        properties.setApiUrl("http://127.0.0.1:" + server.getAddress().getPort());
        properties.setHealthCheckTimeoutMs(TIMEOUT_MS);
        properties.setHealthCheckFailureThreshold(2);
        // 交叉验证只看网络语义，用不到 token/回调地址自检，故传 null
        service = new OnlyOfficeEngineService(properties, null);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
        serverExecutor.shutdownNow();
    }

    private void write(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Test
    void healthcheck超时但SDK可达_判定可用() {
        healthMode = "SLOW";
        sdkMode = "OK";

        assertTrue(service.probeNow(), "DS 网关活着、编辑器加载得下来，不能因为 /healthcheck 慢就判死");
    }

    @Test
    void healthcheck超时且SDK也超时_判定不可用() {
        healthMode = "SLOW";
        sdkMode = "SLOW";

        assertFalse(service.probeNow(), "整台 DS 都答不上来（容器没起/端口没映射），必须照旧判死");
    }

    @Test
    void healthcheck超时且SDK四零四_判定不可用() {
        healthMode = "SLOW";
        sdkMode = "MISSING";

        assertFalse(service.probeNow(), "静态脚本都取不到，用户点开只会是转圈后报错，不能洗白");
    }

    @Test
    void ds自己答未就绪_SDK可达也不洗白() {
        healthMode = "FALSE";
        sdkMode = "OK";

        assertFalse(service.probeNow(),
                "DS 明确答 healthcheck=false 时网关活着恰恰证明 docservice 未就绪，必须判不可用");
    }

    @Test
    void healthcheck正常返回true_判定可用() {
        healthMode = "TRUE";
        sdkMode = "MISSING";

        assertTrue(service.probeNow(), "健康检查通过时不该多发一次 SDK 请求，结论也不能被它带偏");
    }
}
