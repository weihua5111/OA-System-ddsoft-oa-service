package org.flowengine.common.mybatis.diagnostics;

import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 数据库连接失败诊断器。
 * <p>
 * 【为什么需要它】数据库没启动时，Spring 的报错顺序是：
 * dataSource → transactionManager → transactionInterceptor → 一串 BeanPostProcessor
 * → 最后停在 meterRegistryPostProcessor 上报「BeanPostProcessor before instantiation of bean failed」。
 * 最外层这个 bean 名与数据库毫无关系，会把人引向 micrometer / 监控配置的排查死路，
 * 而真正的 {@code Connection refused} 埋在几十层 Caused by 的最底下。
 * <p>
 * 【做法】本类只做两件事：① 在异常链里找出真正属于数据库的那一层；
 * ② 自己再探一次端口确认当前状态，然后输出「一句话结论 + 怎么修」。
 * 全程不碰 DataSource（它已经坏了），只用 Java 标准库，避免诊断过程再抛异常。
 */
public final class DatabaseConnectionDiagnostics {

    /** 探测超时：诊断阶段不能拖，1.5 秒足够判定一个本机/局域网端口 */
    private static final int PROBE_TIMEOUT_MS = 1500;

    /** 异常链最多向下钻这么多层，防止病态循环 */
    private static final int MAX_DEPTH = 30;

    /** dynamic-datasource 报错时会写明是哪个库挂了 */
    private static final Pattern DATASOURCE_NAME = Pattern.compile("create datasource named \\[([^]]+)]");

    private DatabaseConnectionDiagnostics() {
    }

    /**
     * 诊断结果。
     *
     * @param kind    失败分类
     * @param headline 一句话结论
     * @param detail  判断依据
     * @param evidence 服务端/驱动原话
     * @param fixes   修复步骤
     */
    public record Diagnosis(DatabaseFailureKind kind, String headline, String detail,
                            String evidence, List<String> fixes) {
    }

    /**
     * 在异常链里找出最内层的「数据库相关」异常，找不到返回 null。
     * <p>
     * 取最内层是有意的：外层是 Spring 的包装（BeanCreationException），
     * 内层才是 pgjdbc / Hikari 的原话，那里才有 "refused"、"password authentication failed" 这类可直接判断的措辞。
     * <p>
     * 判断依据必须严格限定在 JDBC 语义内：不能只看 "Connection refused"，
     * 因为 Redis 没启动时同样会抛这个文本，一旦误判就会把 Redis 故障报成数据库故障。
     */
    public static Throwable findDatabaseFailure(Throwable root) {
        Throwable matched = null;
        Throwable current = root;
        int depth = 0;
        while (current != null && depth++ < MAX_DEPTH) {
            if (looksLikeDatabaseFailure(current)) {
                matched = current;
            }
            current = current.getCause();
        }
        return matched;
    }

    private static boolean looksLikeDatabaseFailure(Throwable throwable) {
        String className = throwable.getClass().getName();
        if (className.contains("SQLException")
                || className.contains("HikariPool$PoolInitializationException")
                || className.contains("ErrorCreateDataSourceException")
                || className.contains("CannotGetJdbcConnectionException")) {
            return true;
        }
        String message = throwable.getMessage();
        return message != null
                && (message.contains("create datasource named")
                || message.contains("Failed to obtain JDBC Connection"));
    }

    /** 从异常链里取失败的数据源名，取不到返回 null */
    public static String findDatasourceName(Throwable root) {
        Throwable current = root;
        int depth = 0;
        while (current != null && depth++ < MAX_DEPTH) {
            String message = current.getMessage();
            if (message != null) {
                Matcher matcher = DATASOURCE_NAME.matcher(message);
                if (matcher.find()) {
                    return matcher.group(1);
                }
            }
            current = current.getCause();
        }
        return null;
    }

    /**
     * 诊断失败原因。
     *
     * @param target  连接目标
     * @param failure 由 {@link #findDatabaseFailure} 找到的那层异常
     */
    public static Diagnosis diagnose(DatabaseTarget target, Throwable failure) {
        String text = collectText(failure);
        String sqlState = collectSqlState(failure);
        String evidence = failure == null ? "" : String.valueOf(failure.getMessage());

        DatabaseFailureKind kind = classify(text, sqlState);

        // 端口通不通是最有说服力的旁证：异常说「连不上」，但端口此刻其实是通的，
        // 说明故障可能已自愈（比如用户看到报错后刚把数据库起来）。此时必须改写结论，
        // 不能再让他去重启一个已经跑着的数据库。
        Boolean reachable = probe(target.host(), target.port());
        boolean revived = kind == DatabaseFailureKind.PORT_UNREACHABLE && Boolean.TRUE.equals(reachable);

        String headline = revived
                ? "数据库连接曾被拒绝，但端口 " + target.address() + " 现在已经是通的 —— "
                + "数据库可能刚被启动，直接重启应用即可"
                : headline(kind, target, reachable);

        return new Diagnosis(kind, headline, detail(kind, target, reachable), evidence, fixes(kind, target));
    }

    private static DatabaseFailureKind classify(String text, String sqlState) {
        if (text.contains("unknownhost") || text.contains("nodename nor servname")
                || text.contains("name or service not known") || text.contains("no such host")) {
            return DatabaseFailureKind.HOST_UNKNOWN;
        }
        if (text.contains("refused") || text.contains("could not connect to server")
                || text.contains("connection attempt failed")) {
            return DatabaseFailureKind.PORT_UNREACHABLE;
        }
        // pgjdbc 用 28P01 / 28000，MySQL 用 28000
        if (sqlState != null && sqlState.startsWith("28")) {
            return DatabaseFailureKind.AUTH_FAILED;
        }
        if (text.contains("password authentication failed") || text.contains("access denied for user")
                || text.contains("login failed") || text.contains("authentication failed")
                || text.contains("invalid password")) {
            return DatabaseFailureKind.AUTH_FAILED;
        }
        // pgjdbc 用 3D000，MySQL 报 "Unknown database"
        if ("3D000".equals(sqlState)
                || (text.contains("does not exist") && text.contains("database"))
                || text.contains("unknown database")) {
            return DatabaseFailureKind.DATABASE_NOT_FOUND;
        }
        if (text.contains("ssl") && (text.contains("error") || text.contains("does not support")
                || text.contains("sslmode") || text.contains("handshake"))) {
            return DatabaseFailureKind.SSL_MISMATCH;
        }
        if (text.contains("no suitable driver")
                || (text.contains("classnotfoundexception") && text.contains("driver"))) {
            return DatabaseFailureKind.DRIVER_MISSING;
        }
        if (text.contains("connection is not available") || text.contains("request timed out after")) {
            return DatabaseFailureKind.POOL_TIMEOUT;
        }
        if (text.contains("timed out") || text.contains("timeout")) {
            return DatabaseFailureKind.TIMEOUT;
        }
        return DatabaseFailureKind.UNKNOWN;
    }

    /** 把异常链上的消息拼起来做关键词判断，最多看 6 层（再深就进入网络库内部了） */
    private static String collectText(Throwable failure) {
        StringBuilder sb = new StringBuilder();
        Throwable current = failure;
        int depth = 0;
        while (current != null && depth++ < 6) {
            if (current.getMessage() != null) {
                sb.append(current.getMessage()).append(' ');
            }
            current = current.getCause();
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private static String collectSqlState(Throwable failure) {
        Throwable current = failure;
        int depth = 0;
        while (current != null && depth++ < MAX_DEPTH) {
            if (current instanceof SQLException sqlException) {
                String state = sqlException.getSQLState();
                if (state != null && !state.isBlank()) {
                    return state;
                }
            }
            current = current.getCause();
        }
        return null;
    }

    /**
     * 探一次 TCP 端口。
     *
     * @return true 可连、false 不可连、null 地址无法解析（无从判断）
     */
    private static Boolean probe(String host, int port) {
        if (host == null || host.isBlank() || port <= 0) {
            return null;
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getByName(host), port), PROBE_TIMEOUT_MS);
            return true;
        } catch (UnknownHostException e) {
            return null;
        } catch (SocketTimeoutException e) {
            return false;
        } catch (ConnectException e) {
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private static String headline(DatabaseFailureKind kind, DatabaseTarget target, Boolean reachable) {
        return switch (kind) {
            case PORT_UNREACHABLE -> "数据库没有启动 —— " + target.address()
                    + " 上没有服务在监听，" + target.product() + " 拒绝连接（也可能是端口或地址写错）";
            case HOST_UNKNOWN -> "数据库主机名解析不了 —— '" + target.host() + "' 这个地址不存在";
            case TIMEOUT -> "连不上数据库 —— " + target.address() + " 在 "
                    + PROBE_TIMEOUT_MS + " 毫秒内没有响应（网络不通或被防火墙拦截）";
            case AUTH_FAILED -> "数据库密码/账号不对 —— " + target.product()
                    + " 拒绝了用户 '" + target.username() + "' 的认证";
            case DATABASE_NOT_FOUND -> "数据库 '" + target.database() + "' 不存在 —— "
                    + target.product() + " 里没有这个库";
            case SSL_MISMATCH -> "数据库 TLS 协商失败 —— 连接串里的 sslmode 与服务端配置对不上";
            case POOL_TIMEOUT -> "连接池拿不到连接 —— connectionTimeout 内始终没有可用连接"
                    + "（底层数据库不可用，或连接被占满）";
            case DRIVER_MISSING -> "缺少 JDBC 驱动 —— classpath 上找不到 " + target.product() + " 的 Driver";
            case UNKNOWN -> "数据库连接失败，但原因不在常见的启动/密码/库名问题上"
                    + (Boolean.TRUE.equals(reachable) ? "（当前端口是通的）" : "");
        };
    }

    private static String detail(DatabaseFailureKind kind, DatabaseTarget target, Boolean reachable) {
        String probeNote = switch (String.valueOf(reachable)) {
            case "true" -> "诊断程序刚重新探测：" + target.address() + " 可以建立 TCP 连接。";
            case "false" -> "诊断程序刚重新探测：" + target.address() + " 仍无法建立 TCP 连接。";
            default -> "诊断程序未能完成端口探测（地址无法解析）。";
        };
        return switch (kind) {
            case PORT_UNREACHABLE -> "原始异常最内层是「连接被拒绝（Connection refused）」—— 操作系统回了 RST，"
                    + "说明报错那一刻 " + target.address() + " 上没有进程在监听，不是密码问题。" + probeNote;
            case HOST_UNKNOWN -> "操作系统无法把 '" + target.host() + "' 解析成 IP 地址。" + probeNote;
            case TIMEOUT -> "TCP 握手在超时时间内没有完成，通常是网络不通、防火墙丢包，"
                    + "或数据库进程卡死不再 accept。" + probeNote;
            case AUTH_FAILED -> "TCP 已经通了，是数据库在认证阶段拒绝了这次登录"
                    + "（pgjdbc 的 SQLState 28P01/28000）。" + probeNote;
            case DATABASE_NOT_FOUND -> "认证已通过，但服务端里找不到 '" + target.database() + "' 这个库"
                    + "（SQLState 3D000）。" + probeNote;
            case SSL_MISMATCH -> "连接串要求的 TLS 模式与服务端实际支持的不一致。" + probeNote;
            case POOL_TIMEOUT -> "Hikari 在 connectionTimeout 内没能从池里取到连接，"
                    + "本质上仍然是底层连不上数据库，只是错误被连接池包装了一层。" + probeNote;
            case DRIVER_MISSING -> "JDBC URL 的协议前缀找不到对应的驱动实现。" + probeNote;
            case UNKNOWN -> "已检查启动/密码/库名/超时等常见原因，均不匹配。" + probeNote;
        };
    }

    private static List<String> fixes(DatabaseFailureKind kind, DatabaseTarget target) {
        List<String> fixes = new ArrayList<>();
        String address = target.address();
        switch (kind) {
            case PORT_UNREACHABLE -> {
                if (target.isLocalHost()) {
                    fixes.add("启动本机数据库服务（Windows，服务名以实际为准）："
                            + "PowerShell 执行 Get-Service *postgres* 查到服务名后 net start <服务名>；"
                            + "本机默认是 net start postgresql-x64-18");
                    fixes.add("Linux / 容器：systemctl start postgresql，或 docker start <容器名>");
                    fixes.add("确认端口在监听：netstat -ano | findstr " + target.port()
                            + "（Windows）／ ss -tlnp | grep " + target.port() + "（Linux）");
                } else {
                    fixes.add("确认 " + target.host() + " 上数据库服务在运行，且端口 " + target.port() + " 已放行");
                    fixes.add("检查数据库的监听配置：postgresql.conf 的 listen_addresses、pg_hba.conf 是否允许本机 IP");
                    fixes.add("从应用所在机器验证连通性：telnet " + target.host() + " " + target.port());
                }
                fixes.add("若端口/地址确实写错了，改配置后重启应用："
                        + "当前读到的连接串是 " + (target.jdbcUrl().isEmpty() ? "（未读到）" : target.jdbcUrl()));
            }
            case HOST_UNKNOWN -> {
                fixes.add("把连接串里的主机名改成正确的地址（IP 更稳妥）：当前是 '" + target.host() + "'");
                fixes.add("检查本机 hosts 文件 / DNS 能否解析该主机名：ping " + target.host());
            }
            case TIMEOUT -> {
                fixes.add("从应用所在机器验证网络：ping " + target.host() + " 与 telnet "
                        + target.host() + " " + target.port());
                fixes.add("检查防火墙 / 安全组是否放行 " + target.port() + " 端口");
                fixes.add("若数据库就在本机却超时，检查数据库进程是否卡死（看它的日志与 CPU 占用）");
            }
            case AUTH_FAILED -> {
                fixes.add("核对账号密码：当前用户 '" + target.username() + "'，密码"
                        + (target.hasPassword() ? "已配置(" + target.maskedPassword() + ")" : "为空"));
                fixes.add("注意环境变量优先级更高：若设置了 SPRING_DATASOURCE_PASSWORD / "
                        + "SPRING_DATASOURCE_URL，它会覆盖 yml 里的配置，先确认它在当前终端里是什么值");
                fixes.add("用命令行直连验证：psql -h " + target.host() + " -p " + target.port()
                        + " -U " + target.username() + " -d " + target.database());
                fixes.add("PostgreSQL 还要看 pg_hba.conf 的认证方式（scram-sha-256 / md5 / trust），"
                        + "改完需 reload 才生效");
            }
            case DATABASE_NOT_FOUND -> {
                fixes.add("确认库名：当前连接串里写的是 '" + target.database() + "'");
                fixes.add("列出已有库：psql -U " + target.username() + " -l；"
                        + "缺库则先建：createdb -U " + target.username() + " " + target.database());
                fixes.add("若连的是初始化脚本还没跑的库，先执行项目的建库脚本（oa-service/db 目录）");
            }
            case SSL_MISMATCH -> {
                fixes.add("本机 / 内网库通常不开 TLS：连接串加 ?sslmode=disable");
                fixes.add("云端库要求加密：改成 ?sslmode=require 或 verify-full，并确认证书链可用");
            }
            case POOL_TIMEOUT -> {
                fixes.add("先确认数据库本身可用：本次异常链里通常还带着最内层的连接错误，以那条为准");
                fixes.add("检查是否连接泄漏：Hikari 日志里的 active 数是否长期顶到 maxPoolSize");
                fixes.add("必要时调大 spring.datasource.dynamic.hikari.maxPoolSize 与 connectionTimeout");
            }
            case DRIVER_MISSING -> {
                fixes.add("在 pom 里补上对应驱动依赖（PostgreSQL 为 org.postgresql:postgresql）");
                fixes.add("确认连接串前缀与驱动匹配：当前是 " + target.jdbcUrl());
            }
            case UNKNOWN -> {
                fixes.add("请按下面的原始堆栈定位：本次已排除「服务未启动 / 主机名错 / 密码错 / 库不存在 / 超时」");
                fixes.add("常见残余原因：驱动版本与数据库版本不兼容、连接串参数非法、"
                        + "网络策略只放行了部分来源、数据库已达最大连接数");
            }
        }
        return fixes;
    }
}
