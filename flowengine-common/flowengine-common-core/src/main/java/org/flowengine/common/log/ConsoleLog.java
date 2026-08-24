package org.flowengine.common.log;

import java.util.Map;

/**
 * Console 输出辅助工具（直接走 {@link System#out}/{@link System#err}）。
 *
 * <p>设计目标：临时排障时，把 spring-boot 工程里 {@code org.slf4j.Logger}
 * 的 {@code log.info/warn/error(msg, args...)} 调用直接输出到控制台，
 * 而无需关心 backend 是 logback 还是 log4j2，无需关心 application.yml 里配没配 console appender。
 *
 * <p>用法（一行替换）：
 *
 * <pre>{@code
 * // 原始
 * private static final org.slf4j.Logger log =
 *     org.slf4j.LoggerFactory.getLogger(ProcessDefinitionApplicationService.class);
 *
 * // 改后
 * private static final ConsoleLog log = ConsoleLog.of(ProcessDefinitionApplicationService.class);
 *
 * // 调用方式完全不变（提供与 slf4j 一致的 info / warn / error 重载）：
 * log.info("查询流程模型列表: name={}, categoryId={}, page={}, size={}", name, categoryId, page, size);
 * log.warn("解析步骤缓存失败: modelId={}", modelId, e);
 * log.error("部署流程模型失败: id=" + id, e);
 * }</pre>
 *
 * <p>实现要点：
 * <ul>
 *   <li>INFO/WARN → {@link System#out}；ERROR → {@link System#err}</li>
 *   <li>支持 slf4j 风格的 {@code {}} 占位符，按出现顺序依次替换</li>
 *   <li>自动检测最后一个参数是否为 {@link Throwable}，若是则 printStackTrace</li>
 *   <li>每行带统一前缀 {@code [类名][级别] 时间戳 线程名}，便于 grep</li>
 *   <li>无外部依赖（仅 java.lang），不引入 logback/log4j2/slf4j</li>
 * </ul>
 *
 * <p>适用场景：本地开发或测试环境的临时排障；线上环境务必改回 slf4j。
 *
 * @author 陈伟华
 * @since 2026-07-10
 */
public final class ConsoleLog {

    /** 默认时间戳格式（System.currentTimeMillis 后缀，可选；本类用 ThreadLocal 时间戳） */
    private static final String LEVEL_INFO = "INFO";
    private static final String LEVEL_WARN = "WARN";
    private static final String LEVEL_ERROR = "ERROR";

    private final String name;

    private ConsoleLog(String name) {
        this.name = name;
    }

    /**
     * 工厂方法：从 Class 对象拿类名（含包名），便于输出时定位。
     */
    public static ConsoleLog of(Class<?> clazz) {
        return new ConsoleLog(clazz.getName());
    }

    /**
     * 工厂方法：直接给类名字符串。
     */
    public static ConsoleLog of(String name) {
        return new ConsoleLog(name);
    }

    /**
     * 工厂方法：用类名简短形式（不含包名）。
     */
    public static ConsoleLog shortOf(Class<?> clazz) {
        return new ConsoleLog(clazz.getSimpleName());
    }

    // ==================== info ====================

    public void info(String msg) {
        println(LEVEL_INFO, msg, null);
    }

    public void info(String msg, Throwable t) {
        println(LEVEL_INFO, msg, t);
    }

    public void info(String msg, Object... args) {
        println(LEVEL_INFO, msg, null, args);
    }

    // ==================== warn ====================

    public void warn(String msg) {
        println(LEVEL_WARN, msg, null);
    }

    public void warn(String msg, Throwable t) {
        println(LEVEL_WARN, msg, t);
    }

    public void warn(String msg, Object... args) {
        println(LEVEL_WARN, msg, null, args);
    }

    // ==================== error ====================

    public void error(String msg) {
        println(LEVEL_ERROR, msg, null);
    }

    public void error(String msg, Throwable t) {
        println(LEVEL_ERROR, msg, t);
    }

    public void error(String msg, Object... args) {
        println(LEVEL_ERROR, msg, null, args);
    }

    // ==================== 内部实现 ====================

    /**
     * 格式化输出（手动指定 Throwable 重载）。
     */
    private void println(String level, String msg, Throwable t) {
        PrintStreamLike out = "ERROR".equals(level) ? PrintStreamLike.ERR : PrintStreamLike.OUT;
        out.println(format(level, msg, null, 0));
        if (t != null) {
            t.printStackTrace(out.toPrintStream());
        }
    }

    /**
     * 格式化输出（slf4j 占位符风格，自动识别最后一个 Throwable 参数）。
     */
    private void println(String level, String msg, Object ignored, Object[] args) {
        if (args == null || args.length == 0) {
            println(level, msg, (Throwable) null);
            return;
        }
        PrintStreamLike out = "ERROR".equals(level) ? PrintStreamLike.ERR : PrintStreamLike.OUT;

        // 检测最后一个参数是否为 Throwable，若是则单独处理
        Throwable throwable = null;
        int argLimit = args.length;
        if (args[args.length - 1] instanceof Throwable) {
            throwable = (Throwable) args[args.length - 1];
            argLimit = args.length - 1;
        }

        out.println(format(level, msg, args, argLimit));

        // 剩余无占位符匹配的 args
        if (argLimit > 0) {
            int placeholders = countPlaceholders(msg);
            if (placeholders < argLimit) {
                StringBuilder extra = new StringBuilder();
                extra.append('[').append(name).append(']').append(' ').append(level)
                        .append("  extra-args:");
                for (int i = placeholders; i < argLimit; i++) {
                    extra.append(' ').append(args[i]);
                }
                out.println(extra.toString());
            }
        }

        if (throwable != null) {
            throwable.printStackTrace(out.toPrintStream());
        }
    }

    /**
     * 拼装一行日志。
     *
     * @param msg      原始消息
     * @param args     占位符参数（最后一个 Throwable 已经被外层剥除）
     * @param argLimit args 数组有效长度
     */
    private String format(String level, String msg, Object[] args, int argLimit) {
        StringBuilder sb = new StringBuilder(128);
        sb.append('[').append(name).append(']')
                .append(' ').append(level)
                .append(' ').append(System.currentTimeMillis())
                .append(" [").append(Thread.currentThread().getName()).append("] ")
                .append(' ');

        if (args == null || argLimit == 0) {
            sb.append(msg == null ? "null" : msg);
            return sb.toString();
        }

        if (msg == null) msg = "null";
        int idx = 0;
        int cur = 0;
        int argIdx = 0;
        while ((idx = msg.indexOf("{}", cur)) >= 0) {
            sb.append(msg, cur, idx);
            if (argIdx < argLimit) {
                Object v = args[argIdx++];
                sb.append(v == null ? "null" : v.toString());
            } else {
                sb.append("{}");
            }
            cur = idx + 2;
        }
        sb.append(msg, cur, msg.length());
        return sb.toString();
    }

    private static int countPlaceholders(String msg) {
        if (msg == null) return 0;
        int count = 0;
        int idx = 0;
        while ((idx = msg.indexOf("{}", idx)) >= 0) {
            count++;
            idx += 2;
        }
        return count;
    }

    /**
     * 简易的 PrintStream 容器（避免在 println 里反复判断 System.out / System.err）。
     */
    private enum PrintStreamLike {
        OUT(System.out),
        ERR(System.err);

        private final java.io.PrintStream ps;

        PrintStreamLike(java.io.PrintStream ps) {
            this.ps = ps;
        }

        void println(String s) {
            ps.println(s);
        }

        java.io.PrintStream toPrintStream() {
            return ps;
        }
    }

    /**
     * 当前实例的快照（用于测试或诊断）。
     */
    public Map<String, Object> asMap() {
        return java.util.Collections.singletonMap("name", (Object) name);
    }
}
