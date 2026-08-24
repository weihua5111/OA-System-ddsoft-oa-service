package org.flowengine.database.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * SQL执行日志实体
 *
 * <p>记录所有SQL执行的历史信息，包括执行语句、执行耗时、影响行数、错误信息等。
 * 用于审计追踪和性能分析。
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_sql_execute_log")
public class SqlExecuteLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 日志ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 连接ID
     */
    private Long connectionId;

    /**
     * 连接名称
     */
    private String connectionName;

    /**
     * SQL语句内容
     */
    private String sqlContent;

    /**
     * SQL类型: SELECT, INSERT, UPDATE, DELETE, DDL, OTHER
     */
    private String sqlType;

    /**
     * 执行类型: QUERY-查询, DDL-建删改表, DML-增删改数据
     */
    private String executeType;

    /**
     * 执行耗时(毫秒)
     */
    private Long executeTime;

    /**
     * 影响行数
     */
    private Integer affectedRows;

    /**
     * 返回行数(查询时)
     */
    private Integer resultRows;

    /**
     * 执行结果状态: 1-成功, 2-失败
     */
    private Integer resultStatus;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户名称
     */
    private String userName;

    /**
     * IP地址
     */
    private String ipAddress;

    /**
     * 用户代理
     */
    private String userAgent;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    /**
     * 租户ID
     */
    private Long tenantId;

    // ==================== 枚举定义 ====================

    /**
     * SQL类型枚举
     */
    public enum SqlType {
        SELECT("SELECT", "查询"),
        INSERT("INSERT", "插入"),
        UPDATE("UPDATE", "更新"),
        DELETE("DELETE", "删除"),
        DDL("DDL", "表结构"),
        OTHER("OTHER", "其他");

        private final String code;
        private final String desc;

        SqlType(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public String getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }

        public static SqlType getByCode(String sql) {
            if (sql == null || sql.isBlank()) {
                return OTHER;
            }
            String upperSql = sql.trim().toUpperCase();
            if (upperSql.startsWith("SELECT")) {
                return SELECT;
            } else if (upperSql.startsWith("INSERT")) {
                return INSERT;
            } else if (upperSql.startsWith("UPDATE")) {
                return UPDATE;
            } else if (upperSql.startsWith("DELETE")) {
                return DELETE;
            } else if (isDDL(upperSql)) {
                return DDL;
            }
            return OTHER;
        }

        private static boolean isDDL(String sql) {
            return sql.startsWith("CREATE") || sql.startsWith("ALTER") ||
                   sql.startsWith("DROP") || sql.startsWith("TRUNCATE") ||
                   sql.startsWith("RENAME");
        }
    }

    /**
     * 执行类型枚举
     */
    public enum ExecuteType {
        QUERY("QUERY", "查询"),
        DDL("DDL", "表结构操作"),
        DML("DML", "数据操作");

        private final String code;
        private final String desc;

        ExecuteType(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public String getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }

        public static ExecuteType fromSqlType(SqlType sqlType) {
            return switch (sqlType) {
                case SELECT -> QUERY;
                case DDL -> DDL;
                default -> DML;
            };
        }
    }

    /**
     * 执行结果状态枚举
     */
    public enum ResultStatus {
        SUCCESS(1, "成功"),
        FAILURE(2, "失败");

        private final int code;
        private final String desc;

        ResultStatus(int code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public int getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }

        public static ResultStatus getByCode(int code) {
            for (ResultStatus status : values()) {
                if (status.code == code) {
                    return status;
                }
            }
            return null;
        }

        public static ResultStatus fromBoolean(boolean success) {
            return success ? SUCCESS : FAILURE;
        }
    }

    // ==================== 静态工厂方法 ====================

    /**
     * 创建成功日志
     */
    public static SqlExecuteLog createSuccess(Long connectionId, String connectionName,
                                               String sql, Long executeTime,
                                               Integer affectedRows, Integer resultRows,
                                               Long userId, String userName,
                                               String ipAddress) {
        SqlType sqlType = SqlType.getByCode(sql);
        return new SqlExecuteLog()
                .setConnectionId(connectionId)
                .setConnectionName(connectionName)
                .setSqlContent(sql)
                .setSqlType(sqlType.code)
                .setExecuteType(ExecuteType.fromSqlType(sqlType).code)
                .setExecuteTime(executeTime)
                .setAffectedRows(affectedRows)
                .setResultRows(resultRows)
                .setResultStatus(ResultStatus.SUCCESS.code)
                .setUserId(userId)
                .setUserName(userName)
                .setIpAddress(ipAddress);
    }

    /**
     * 创建失败日志
     */
    public static SqlExecuteLog createFailure(Long connectionId, String connectionName,
                                               String sql, Long executeTime,
                                               String errorMessage,
                                               Long userId, String userName,
                                               String ipAddress) {
        SqlType sqlType = SqlType.getByCode(sql);
        return new SqlExecuteLog()
                .setConnectionId(connectionId)
                .setConnectionName(connectionName)
                .setSqlContent(sql)
                .setSqlType(sqlType.code)
                .setExecuteType(ExecuteType.fromSqlType(sqlType).code)
                .setExecuteTime(executeTime)
                .setResultStatus(ResultStatus.FAILURE.code)
                .setErrorMessage(errorMessage)
                .setUserId(userId)
                .setUserName(userName)
                .setIpAddress(ipAddress);
    }
}
