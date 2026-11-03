package org.flowengine.common.mybatis.diagnostics;

import org.springframework.core.env.Environment;

import java.util.Locale;

/**
 * 数据库连接目标：把 dynamic-datasource 的配置还原成「地址 / 端口 / 库名 / 账号」这类人话字段。
 * <p>
 * 为什么不用 DataSource 对象：启动失败时 DataSource 本身就是坏的那个 bean，
 * 去碰它只会抛二次异常。这里只读 {@link Environment} 里的原始配置，不依赖任何连接。
 * <p>
 * 为什么按数据源名分别读：本项目用 dynamic-datasource，配置在
 * {@code spring.datasource.dynamic.datasource.<name>.*} 下，报错里会写明失败的是哪个库
 * （如 "create datasource named [master]"），只有按名字取才能对上号。
 */
public record DatabaseTarget(String name, String jdbcUrl, String host, int port,
                             String database, String username, String password, String product) {

    /** 各数据库的默认端口，URL 里省略端口时用来兜底 */
    private static final int DEFAULT_POSTGRESQL_PORT = 5432;

    /**
     * 从 Spring 环境读取指定数据源的连接信息。
     *
     * @param environment    环境（可空，为空时全部走兜底值）
     * @param datasourceName 数据源名，从异常里解析出来的那个；空则取 dynamic.primary，再空则 master
     */
    public static DatabaseTarget from(Environment environment, String datasourceName) {
        String name = (datasourceName == null || datasourceName.isBlank()) ? "master" : datasourceName;
        if (environment == null) {
            return new DatabaseTarget(name, "", "localhost", DEFAULT_POSTGRESQL_PORT, "", "", "", "PostgreSQL");
        }
        String url = environment.getProperty("spring.datasource.dynamic.datasource." + name + ".url");
        if (url == null || url.isBlank()) {
            // 没用 dynamic-datasource 的单数据源工程走这里
            url = environment.getProperty("spring.datasource.url", "");
        }
        String username = environment.getProperty("spring.datasource.dynamic.datasource." + name + ".username");
        if (username == null) {
            username = environment.getProperty("spring.datasource.username", "");
        }
        String password = environment.getProperty("spring.datasource.dynamic.datasource." + name + ".password");
        if (password == null) {
            password = environment.getProperty("spring.datasource.password", "");
        }
        return parse(name, url, username, password);
    }

    /**
     * 解析 JDBC URL。解析失败不抛异常 —— 诊断器必须比被诊断的东西更结实，
     * 拿不到就返回空字段，后续报告里只显示能拿到的部分。
     */
    static DatabaseTarget parse(String name, String jdbcUrl, String username, String password) {
        String url = jdbcUrl == null ? "" : jdbcUrl.trim();
        String scheme = "";
        String body = "";
        int firstColon = url.indexOf(':');
        int secondColon = firstColon < 0 ? -1 : url.indexOf(':', firstColon + 1);
        if (firstColon >= 0 && "jdbc".equalsIgnoreCase(url.substring(0, firstColon)) && secondColon > 0) {
            scheme = url.substring(firstColon + 1, secondColon).toLowerCase(Locale.ROOT);
            body = url.substring(secondColon + 1);
        }
        String product = productOf(scheme);
        String rest = body;
        // Oracle 的写法是 jdbc:oracle:thin:@//host:port/service
        if (rest.startsWith("thin:@")) {
            rest = rest.substring("thin:@".length());
        }
        int slashes = rest.indexOf("//");
        if (slashes >= 0) {
            rest = rest.substring(slashes + 2);
        }
        int questionMark = rest.indexOf('?');
        if (questionMark >= 0) {
            rest = rest.substring(0, questionMark);
        }
        // SQL Server 用分号分隔属性：//host:port;databaseName=xxx
        String database = "";
        int semicolon = rest.indexOf(';');
        if (semicolon >= 0) {
            String params = rest.substring(semicolon + 1);
            rest = rest.substring(0, semicolon);
            for (String param : params.split(";")) {
                int eq = param.indexOf('=');
                if (eq > 0 && "databasename".equals(param.substring(0, eq).trim().toLowerCase(Locale.ROOT))) {
                    database = param.substring(eq + 1).trim();
                }
            }
        }
        int slash = rest.indexOf('/');
        if (slash >= 0) {
            if (database.isEmpty()) {
                database = rest.substring(slash + 1);
            }
            rest = rest.substring(0, slash);
        }
        String host = rest;
        int port = defaultPortOf(scheme);
        int portColon = rest.lastIndexOf(':');
        if (portColon > 0) {
            host = rest.substring(0, portColon);
            try {
                port = Integer.parseInt(rest.substring(portColon + 1).trim());
            } catch (NumberFormatException e) {
                port = defaultPortOf(scheme);
            }
        }
        return new DatabaseTarget(name, url, host.isEmpty() ? "localhost" : host, port,
                database, username == null ? "" : username, password == null ? "" : password, product);
    }

    private static String productOf(String scheme) {
        return switch (scheme) {
            case "postgresql", "postgres" -> "PostgreSQL";
            case "mysql" -> "MySQL";
            case "mariadb" -> "MariaDB";
            case "oracle" -> "Oracle";
            case "sqlserver", "jtds" -> "SQL Server";
            case "dm" -> "达梦";
            case "kingbase8", "kingbase" -> "人大金仓";
            case "gaussdb", "opengauss" -> "openGauss";
            case "h2" -> "H2";
            case "" -> "未知类型";
            default -> scheme;
        };
    }

    private static int defaultPortOf(String scheme) {
        return switch (scheme) {
            case "mysql", "mariadb" -> 3306;
            case "oracle" -> 1521;
            case "sqlserver", "jtds" -> 1433;
            case "dm" -> 5236;
            case "kingbase8", "kingbase" -> 54321;
            case "h2" -> 0;
            default -> DEFAULT_POSTGRESQL_PORT;
        };
    }

    public String address() {
        return host + ":" + port;
    }

    /** 本机库才能给出「去启动服务」这类本地建议，远端库给了也没用 */
    public boolean isLocalHost() {
        return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "::1".equals(host);
    }

    public boolean hasPassword() {
        return password != null && !password.isEmpty();
    }

    /** 密码脱敏，诊断信息会进日志，不打明文 */
    public String maskedPassword() {
        if (!hasPassword()) {
            return "";
        }
        int len = password.length();
        if (len <= 4) {
            return "*".repeat(len);
        }
        return password.substring(0, 2) + "*".repeat(len - 4) + password.substring(len - 2);
    }
}
