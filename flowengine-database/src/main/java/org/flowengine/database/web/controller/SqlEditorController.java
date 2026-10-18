package org.flowengine.database.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.database.domain.bo.SqlExecuteBo;
import org.flowengine.database.domain.entity.SqlExecuteLog;
import org.flowengine.database.domain.vo.ColumnInfoVo;
import org.flowengine.database.domain.vo.SqlResultVo;
import org.flowengine.database.domain.vo.TableInfoVo;
import org.flowengine.database.security.SqlValidator;
import org.flowengine.database.service.ISqlEditorService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * SQL编辑器控制器
 *
 * <p>提供SQL编辑器的核心功能，包括SQL执行、表结构查询等。
 * 仅超级管理员可用。
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/database/sql")
@RequiredArgsConstructor
public class SqlEditorController {

    private final ISqlEditorService sqlEditorService;

    // 20261013-chenweihua: /query/paged 是对外端点，必须在 Controller 层再卡一道只读校验。
    // 不可依赖 service 内部 —— 分页路径绕开了 executeSql 的校验分支。
    private final SqlValidator sqlValidator;

    // ==================== 元数据查询 ====================

    /**
     * 获取所有数据库
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/databases")
    public R<List<String>> getDatabases(@RequestParam Long connectionId) {
        try {
            return R.ok(sqlEditorService.getDatabases(connectionId));
        } catch (Exception e) {
            log.error("获取数据库列表失败: {}", e.getMessage());
            return R.fail("获取数据库列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取所有Schema
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/schemas")
    public R<List<String>> getSchemas(@RequestParam Long connectionId) {
        try {
            return R.ok(sqlEditorService.getSchemas(connectionId));
        } catch (Exception e) {
            log.error("获取Schema列表失败: {}", e.getMessage());
            return R.fail("获取Schema列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取所有表
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/tables")
    public R<List<TableInfoVo>> getTables(@RequestParam Long connectionId,
                                          @RequestParam(required = false) String schema) {
        try {
            return R.ok(sqlEditorService.getTables(connectionId, schema));
        } catch (Exception e) {
            log.error("获取表列表失败: {}", e.getMessage());
            return R.fail("获取表列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取表字段信息
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/tables/{tableName}/columns")
    public R<List<ColumnInfoVo>> getColumns(@PathVariable String tableName,
                                            @RequestParam Long connectionId,
                                            @RequestParam(required = false) String schema) {
        try {
            return R.ok(sqlEditorService.getColumns(connectionId, schema, tableName));
        } catch (Exception e) {
            log.error("获取字段信息失败: {}", e.getMessage());
            return R.fail("获取字段信息失败: " + e.getMessage());
        }
    }

    /**
     * 获取表索引
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/tables/{tableName}/indexes")
    public R<List<Object>> getIndexes(@PathVariable String tableName,
                                      @RequestParam Long connectionId,
                                      @RequestParam(required = false) String schema) {
        try {
            return R.ok(sqlEditorService.getIndexes(connectionId, schema, tableName));
        } catch (Exception e) {
            log.error("获取索引信息失败: {}", e.getMessage());
            return R.fail("获取索引信息失败: " + e.getMessage());
        }
    }

    /**
     * 获取建表DDL
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/tables/{tableName}/DDL")
    public R<String> getTableDDL(@PathVariable String tableName,
                                  @RequestParam Long connectionId,
                                  @RequestParam(required = false) String schema) {
        try {
            String ddl = sqlEditorService.getTableDDL(connectionId, schema, tableName);
            return R.ok("获取DDL成功", ddl);
        } catch (Exception e) {
            log.error("获取DDL失败: {}", e.getMessage());
            return R.fail("获取DDL失败: " + e.getMessage());
        }
    }

    // ==================== SQL执行 ====================

    /**
     * 执行SQL
     */
    @SaCheckPermission("database:sql:execute")
    @PostMapping("/execute")
    public R<SqlResultVo> executeSql(@Validated @RequestBody SqlExecuteBo bo) {
        Long userId = getCurrentUserId();
        String userName = getCurrentUsername();
        String ipAddress = getClientIp();

        try {
            SqlResultVo result = sqlEditorService.executeSql(bo, userId, userName, ipAddress);
            if (result.getSuccess()) {
                return R.ok(result);
            } else {
                return R.fail(result.getMessage());
            }
        } catch (Exception e) {
            log.error("SQL执行失败: {}", e.getMessage(), e);
            return R.fail("SQL执行失败: " + e.getMessage());
        }
    }

    /**
     * 执行查询(只读模式)
     *
     * <p>20261013-chenweihua: 保留旧签名兼容存量调用方，内部转调分页实现。</p>
     */
    @SaCheckPermission("database:sql:query")
    @PostMapping("/query")
    public R<SqlResultVo> executeQuery(@RequestParam Long connectionId,
                                       @RequestParam String sql,
                                       @RequestParam(defaultValue = "1000") Integer maxRows) {
        // 20261018-chenweihua-安全整改：/query 与 /query/paged 同为只读端点，
        // 必须走同一条校验。executeQueryPaged 内部不校验（它由 executeSql 之外的
        // 前端分页链路直接调用），只靠 service 会让本端点退化成任意 SQL 执行口。
        SqlValidator.ValidationResult validation = sqlValidator.validateReadOnly(sql);
        if (!validation.passed()) {
            return R.fail(validation.message());
        }

        Long userId = getCurrentUserId();
        String userName = getCurrentUsername();
        String ipAddress = getClientIp();

        try {
            return R.ok(sqlEditorService.executeQuery(connectionId, sql, maxRows, userId, userName, ipAddress));
        } catch (Exception e) {
            log.error("查询执行失败: {}", e.getMessage());
            return R.fail("查询执行失败: " + e.getMessage());
        }
    }

    /**
     * 分页执行查询【20261013-chenweihua 新增，前端分页表格专用】
     *
     * <p>🔴 与 {@code /query} 的区别：{@code /query} 会被兼容层夹成单页，
     * 而本端点让前端能真正翻页 —— 大结果集不会再一次性返回。</p>
     *
     * <p>返回体中 {@code truncated=true} 表示结果已被 50000 行硬上限截断，
     * <b>前端必须提示用户</b>，否则用户会误以为看到的就是全部数据。</p>
     */
    @SaCheckPermission("database:sql:query")
    @PostMapping("/query/paged")
    public R<SqlResultVo> executeQueryPaged(@RequestBody SqlExecuteBo bo) {
        Long userId = getCurrentUserId();
        String userName = getCurrentUsername();
        String ipAddress = getClientIp();

        try {
            SqlValidator.ValidationResult validation = sqlValidator.validateReadOnly(bo.getSql());
            if (!validation.passed()) {
                return R.fail(validation.message());
            }
            return R.ok(sqlEditorService.executeQueryPaged(
                    bo.getConnectionId(), bo.getSql(),
                    bo.getPageNum(), bo.getPageSize(), bo.getTimeoutSeconds(),
                    userId, userName, ipAddress));
        } catch (Exception e) {
            log.error("分页查询执行失败: {}", e.getMessage());
            return R.fail("分页查询执行失败: " + e.getMessage());
        }
    }

    /**
     * 执行EXPLAIN
     */
    @SaCheckPermission("database:sql:execute")
    @PostMapping("/explain")
    public R<SqlResultVo> executeExplain(@RequestParam Long connectionId,
                                         @RequestParam String sql) {
        try {
            return R.ok(sqlEditorService.executeExplain(connectionId, sql));
        } catch (Exception e) {
            log.error("EXPLAIN执行失败: {}", e.getMessage());
            return R.fail("EXPLAIN执行失败: " + e.getMessage());
        }
    }

    /**
     * 格式化SQL
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/format")
    public R<String> formatSql(@RequestParam String sql) {
        try {
            String formatted = sqlEditorService.formatSql(sql);
            return R.ok("格式化成功", formatted);
        } catch (Exception e) {
            log.error("SQL格式化失败: {}", e.getMessage());
            return R.fail("SQL格式化失败: " + e.getMessage());
        }
    }

    // ==================== 历史记录 ====================

    /**
     * 获取SQL执行历史
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/history")
    public R<List<SqlExecuteLog>> getHistory(@RequestParam(required = false) Long connectionId,
                                              @RequestParam(required = false) Integer limit) {
        try {
            List<SqlExecuteLog> history;
            if (connectionId != null) {
                history = sqlEditorService.getHistory(connectionId, limit);
            } else {
                history = sqlEditorService.getRecentHistory(limit);
            }
            return R.ok(history);
        } catch (Exception e) {
            log.error("获取历史记录失败: {}", e.getMessage());
            return R.fail("获取历史记录失败: " + e.getMessage());
        }
    }

    /**
     * 获取用户执行历史
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/history/user")
    public R<List<SqlExecuteLog>> getUserHistory(@RequestParam(required = false) Integer limit) {
        try {
            return R.ok(sqlEditorService.getHistoryByUser(getCurrentUserId(), limit));
        } catch (Exception e) {
            log.error("获取用户历史记录失败: {}", e.getMessage());
            return R.fail("获取用户历史记录失败: " + e.getMessage());
        }
    }

    // ==================== 私有方法 ====================

    private Long getCurrentUserId() {
        try {
            Object loginId = cn.dev33.satoken.stp.StpUtil.getLoginId();
            if (loginId instanceof Long) {
                return (Long) loginId;
            }
            if (loginId instanceof Integer) {
                return ((Integer) loginId).longValue();
            }
            if (loginId instanceof String) {
                try {
                    return Long.parseLong((String) loginId);
                } catch (NumberFormatException e) {
                    return 0L;
                }
            }
            return 0L;
        } catch (Exception e) {
            return 0L;
        }
    }

    private String getCurrentUsername() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }

    /**
     * 20261013-chenweihua: 取真实来源 IP。
     *
     * <p>🔴 此前这个方法<b>名不副实</b>：方法名叫 {@code getClientIp}，
     * 实际返回的是 {@code StpUtil.getTokenValue()} —— 把<b>登录令牌</b>
     * 写进了 sys_sql_execute_log.ip_address。两个后果：</p>
     * <ol>
     *   <li><b>审计完全失效</b>：JWT 令牌长 500+ 字符，而该列是
     *       {@code varchar(50)} ⇒ 每条日志插入都报「值太长了(50)」。
     *       实测该表 0 行 —— SQL 执行日志一条都没存下来。</li>
     *   <li><b>凭据落库</b>：令牌属于凭据，写进日志表即扩大泄露面。</li>
     * </ol>
     *
     * <p>修法与 {@code TableDataController.clientIp()} 保持一致（那边已修，
     * 本方法是当时漏改的孪生代码）。X-Forwarded-For 取第一段 —— 多级代理下
     * 后面几段是代理自己，不是客户端。</p>
     */
    private String getClientIp() {
        try {
            var request = org.springframework.web.context.request.RequestContextHolder
                    .getRequestAttributes();
            if (request instanceof org.springframework.web.context.request.ServletRequestAttributes attrs) {
                var http = attrs.getRequest();
                String forwarded = http.getHeader("X-Forwarded-For");
                if (forwarded != null && !forwarded.isBlank()) {
                    // X-Forwarded-For 可能是「客户端, 代理1, 代理2」，第一段才是客户端
                    return forwarded.split(",")[0].trim();
                }
                String realIp = http.getHeader("X-Real-IP");
                if (realIp != null && !realIp.isBlank()) {
                    return realIp.trim();
                }
                return http.getRemoteAddr();
            }
        } catch (Exception e) {
            log.debug("获取客户端 IP 失败: {}", e.getMessage());
        }
        return "127.0.0.1";
    }
}
