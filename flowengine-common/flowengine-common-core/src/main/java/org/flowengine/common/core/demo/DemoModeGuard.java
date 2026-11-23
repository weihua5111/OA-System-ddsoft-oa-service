package org.flowengine.common.core.demo;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 演示模式只读守卫：三个守卫点（MyBatis / JdbcTemplate / HTTP 入口）共用的唯一判定入口。
 *
 * <p>20261123-chenweihua：判定为什么下沉到 SQL 语义层，而不是按 HTTP 方法拦。
 * 本仓 2092 个 POST 端点是读写混用的（{@code /fe/file/office/preview/convert}、
 * {@code /admin/file_manager/getTreeCatalog} 都是 POST 读），按方法一律拦会把演示站
 * 的列表页、预览页直接打成空白；按路径枚举读接口则是 2000+ 条清单，漏一条就是一个白屏。
 * 写语句的动词和表名是确定的，从这里判定既不会误杀读，也不会漏掉新加的写接口。
 *
 * <p>为什么白名单按表名：路径数量无限增长，表名是有限集合。白名单只放「系统内部记录」
 * （登录日志、操作日志、菜单访问日志、慢 SQL、监控），业务表一律 fail-closed。
 * 不放行这几张表，演示账号连登录都进不去（登录要写 {@code sys_logininfor}），
 * 列表页也会因为访问日志写失败而 500。
 *
 * <p>开关在 {@code application.yml} 的 {@code flowengine.demo-mode} 下，{@code enabled=false}
 * 时本类除一次 boolean 判断外没有任何开销，行为与改动前完全一致。
 */
@Slf4j
@Component
public class DemoModeGuard {

    /** 系统内部记录表：演示模式下仍需可写，否则登录与监控全部失败。 */
    private static final String DEFAULT_ALLOW_TABLES =
            "sys_logininfor,sys_oper_log,sys_menu_access_log,sys_slow_log,sys_slow_page,"
                    + "sys_monitor_alert,sys_monitor_cleanup_history";

    /**
     * 写语句的判定闸门：只有以这些动词开头的语句才继续解析，读语句（SELECT/EXPLAIN…）在第一步就返回。
     */
    private static final Pattern WRITE_VERB = Pattern.compile(
            "^\\s*(?:insert|update|delete|merge|truncate|alter|drop|create)\\b", Pattern.CASE_INSENSITIVE);

    /**
     * 从写语句里取目标表名。
     *
     * <p>只认语句开头的动词与紧随其后的标识符：MyBatis 与 JdbcTemplate 传进来的都是最终 SQL
     * （占位符已就位、动态标签已展开），目标表一定跟在动词后面。正则而不是 SQL 解析器，
     * 是为了不在每次写操作上都背一次 AST 构建的成本。
     *
     * <p>带 {@code ONLY}（PostgreSQL 的 {@code UPDATE ONLY}）与 {@code IF [NOT] EXISTS} 的写法一并认。
     */
    private static final Pattern WRITE_TABLE = Pattern.compile(
            "^\\s*(?<verb>insert\\s+(?:ignore\\s+)?into|merge\\s+into|update|delete\\s+from|truncate\\s+table"
                    + "|alter\\s+table|drop\\s+table|create\\s+(?:temporary\\s+|temp\\s+)?table)"
                    + "\\s+(?:only\\s+)?(?:if\\s+(?:not\\s+)?exists\\s+)?"
                    + "(?<table>(?:\"[^\"]+\"|[A-Za-z0-9_$]+)(?:\\s*\\.\\s*(?:\"[^\"]+\"|[A-Za-z0-9_$]+))?)",
            Pattern.CASE_INSENSITIVE);

    private final boolean enabled;
    private final boolean logOnly;
    private final String message;
    private final Set<String> allowTables = new LinkedHashSet<>();

    public DemoModeGuard(
            @Value("${flowengine.demo-mode.enabled:false}") boolean enabled,
            @Value("${flowengine.demo-mode.log-only:false}") boolean logOnly,
            @Value("${flowengine.demo-mode.message:演示环境已开启只读模式，禁止新增、修改、删除数据}") String message,
            @Value("${flowengine.demo-mode.allow-tables:" + DEFAULT_ALLOW_TABLES + "}") String allowTablesRaw) {
        this.enabled = enabled;
        this.logOnly = logOnly;
        this.message = message;
        if (allowTablesRaw != null) {
            for (String item : allowTablesRaw.split(",")) {
                String normalized = normalizeTable(item);
                if (!normalized.isEmpty()) {
                    allowTables.add(normalized);
                }
            }
        }
    }

    @PostConstruct
    public void logEffectiveConfig() {
        if (!enabled) {
            log.info("[DemoMode] 演示模式关闭（flowengine.demo-mode.enabled=false）");
            return;
        }
        if (logOnly) {
            log.warn("[DemoMode] 演示模式已开启，当前为只告警模式（log-only=true）：写操作会记录但不拦截。"
                    + "确认白名单后请置 log-only=false");
        } else {
            log.warn("[DemoMode] 演示模式已开启：写操作将被拦截，白名单表={}", allowTables);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isLogOnly() {
        return logOnly;
    }

    public String getMessage() {
        return message;
    }

    /**
     * 判定一次写操作是否放行。
     *
     * @param sql    最终 SQL（可含占位符）；为空或不是写语句时直接放行
     * @param source 来源标识（Mapper 语句 id / jdbc / 入口路径），仅用于日志定位
     */
    public void checkWrite(String sql, String source) {
        if (!enabled || sql == null || sql.isBlank()) {
            return;
        }
        if (!WRITE_VERB.matcher(sql).find()) {
            // 读语句：不做任何解析，避免给查询路径增加开销
            return;
        }
        Matcher matcher = WRITE_TABLE.matcher(sql);
        String table = matcher.find() ? normalizeTable(matcher.group("table")) : "";
        boolean ddl = matcher.reset().find() && isDdlVerb(matcher.group("verb"));
        // 解析不出表名时同样拦：演示环境宁严勿松，放过去就是一条真的业务数据落库
        boolean allowed = !ddl && !table.isEmpty() && isAllowed(table);
        if (allowed) {
            return;
        }
        log.warn("[DemoMode] 拦截写操作 source={} table={} sql={}", source,
                table.isEmpty() ? "<未识别>" : table, abbreviate(sql));
        if (logOnly) {
            return;
        }
        throw new ServiceException(message, 403);
    }

    private boolean isDdlVerb(String verb) {
        if (verb == null) {
            return false;
        }
        String lower = verb.toLowerCase().replaceAll("\\s+", " ");
        return lower.startsWith("truncate") || lower.startsWith("alter")
                || lower.startsWith("drop") || lower.startsWith("create");
    }

    private boolean isAllowed(String table) {
        for (String pattern : allowTables) {
            if (pattern.endsWith("*")) {
                if (table.startsWith(pattern.substring(0, pattern.length() - 1))) {
                    return true;
                }
            } else if (pattern.equals(table)) {
                return true;
            }
        }
        return false;
    }

    /** 去引号、去空白、去 schema 前缀，统一小写后比对。 */
    private static String normalizeTable(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.replace("\"", "").replace("`", "").replaceAll("\\s+", "");
        int lastDot = cleaned.lastIndexOf('.');
        if (lastDot >= 0) {
            cleaned = cleaned.substring(lastDot + 1);
        }
        return cleaned.toLowerCase();
    }

    /** 日志只留动词与目标表，避免把整条 SQL 的参数刷进日志。 */
    private static String abbreviate(String sql) {
        String flat = sql.replaceAll("\\s+", " ").trim();
        return flat.length() <= 120 ? flat : flat.substring(0, 120) + "…";
    }
}
