package org.flowengine.devtools;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 20260801-新增：devtools 时代的「控制台日志」请求追踪器
 * <p>
 * 作用：每个 HTTP 请求进入/离开时在控制台打一行"📥 入参 / 📤 出参"摘要，
 *       让开发者一眼看到「刚刚的请求走到了哪个 controller，返回了什么」。
 *       改完代码 + devtools 重启后，下一次请求的入参出参会自动包含"新代码的特征"
 *       (例如新的字段、新加的 log)，通过肉眼比对就能确认新代码已生效。
 * <p>
 * 默认只对 /workflow/** 和 /admin/devtools/** 路径生效，避免控制台被噪音淹没。
 * 想关闭: application-dev.yml 加 flowengine.devtools.request-trace.enabled=false
 *
 * <p>20261012-陈伟华：默认<b>只输出异常响应</b>（status >= 400）与处理链抛出的异常。
 * 原因：正常请求的「📥 入参 / 📤 出参」会把控制台刷满 —— 打开步骤设置页
 * 一次就是十几对 REQ/RESP，真正的报错（401/404/500）被淹没在噪音里，
 * 排查时不得不先翻日志文件。改为「成功静默、失败才打」后，
 * 控制台直接呈现异常，配合 logs/sys-console.log 里的 INFO 级
 * ModuleLoggingInterceptor 记录，成功请求依然可追溯。
 *
 * <p>如需临时打开全部请求日志：flowengine.devtools.request-trace.all=true
 *
 * @author devtools-auto (20260801)
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class DevToolsRequestTraceFilter extends OncePerRequestFilter {

    private static final String COLOR_PURPLE = "\033[35m";
    private static final String COLOR_CYAN = "\033[36m";
    private static final String COLOR_GREEN = "\033[32m";
    private static final String COLOR_YELLOW = "\033[33m";
    private static final String COLOR_GRAY = "\033[90m";
    private static final String COLOR_RESET = "\033[0m";

    private static final AtomicLong REQ_ID_SEQ = new AtomicLong(0);

    /** 总开关 (默认 true) */
    @Value("${flowengine.devtools.enabled:true}")
    private boolean devtoolsEnabled;

    /** 请求追踪子开关 (默认 true) */
    @Value("${flowengine.devtools.request-trace:true}")
    private boolean requestTraceEnabled;

    /**
     * 是否打印成功请求（2xx/3xx）的 REQ/RESP 摘要。
     *
     * 20261012-陈伟华：默认 false —— 控制台只留异常，避免刷屏淹没真正的报错。
     */
    @Value("${flowengine.devtools.request-trace.all:false}")
    private boolean traceAll;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // 总开关 或 子开关关闭时, 静默通过
        if (!devtoolsEnabled || !requestTraceEnabled) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        // 只打 /workflow/** 的请求,避免控制台噪音;其它路径静默通过
        if (!path.startsWith("/workflow/")) {
            filterChain.doFilter(request, response);
            return;
        }

        long reqId = REQ_ID_SEQ.incrementAndGet();
        long start = System.currentTimeMillis();

        String method = request.getMethod();
        String query = request.getQueryString();
        String user = request.getRemoteUser();

        // 20261012-陈伟华：进入日志改为「延迟打印」——
        // 事先不知道状态码就无法判断是否需要输出，先记下上下文，
        // 待filterChain 执行完再按 status 决定打不打（成功静默、失败才打）。
        String reqLine = new SimpleDateFormat("HH:mm:ss.SSS").format(new Date(start))
                + "  " + method + " " + path
                + (query != null ? "?" + query : "")
                + (user != null ? "  user=" + user : "");

        if (traceAll) {
            System.out.println(COLOR_PURPLE + "📥 [REQ#" + reqId + "] " + reqLine + COLOR_RESET);
        }

        try {
            filterChain.doFilter(request, response);
            long elapsed = System.currentTimeMillis() - start;
            int status = response.getStatus();

            // 20261012-陈伟华：只输出异常响应；traceAll=true 时恢复全量打印
            if (traceAll || status >= 400) {
                String color = status >= 500 ? COLOR_YELLOW : (status >= 400 ? COLOR_YELLOW : COLOR_GREEN);
                // 失败时才补打进入日志，让「哪个请求失败了」在控制台自成一体
                String head = (traceAll ? "" : COLOR_PURPLE + "📥 [REQ#" + reqId + "] " + COLOR_RESET);
                System.out.println(head
                        + color + "📤 [RESP#" + reqId + "] "
                        + new SimpleDateFormat("HH:mm:ss.SSS").format(new Date())
                        + "  HTTP " + status
                        + "  ⏱ " + elapsed + "ms"
                        + (traceAll ? "" : "   ← " + method + " " + path
                        + (query != null ? "?" + query : ""))
                        + COLOR_RESET);
            }
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            System.out.println(COLOR_YELLOW + "❌ [ERR#" + reqId + "] "
                    + new SimpleDateFormat("HH:mm:ss.SSS").format(new Date())
                    + "  " + e.getClass().getSimpleName() + ": " + e.getMessage()
                    + "  ⏱ " + elapsed + "ms" + COLOR_RESET);
            throw e;
        }
    }

    public void setEnabled(boolean enabled) {
        this.devtoolsEnabled = enabled;
    }

    public boolean isEnabled() {
        return devtoolsEnabled && requestTraceEnabled;
    }
}