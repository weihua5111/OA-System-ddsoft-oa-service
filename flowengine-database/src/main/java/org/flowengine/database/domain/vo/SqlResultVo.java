package org.flowengine.database.domain.vo;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * SQL执行结果VO
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class SqlResultVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 是否成功
     */
    private Boolean success;

    /**
     * 执行结果状态码
     */
    private Integer code;

    /**
     * 消息
     */
    private String message;

    /**
     * SQL类型: SELECT, INSERT, UPDATE, DELETE, DDL, OTHER
     */
    private String sqlType;

    /**
     * 执行类型: QUERY, DML, DDL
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
     * 列信息
     */
    private List<ColumnInfo> columns;

    /**
     * 结果数据(查询结果)
     */
    private List<Map<String, Object>> rows;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 日志ID
     */
    private Long logId;

    /**
     * 执行时间戳
     */
    private Long timestamp;

    /**
     * 列信息内部类
     */
    @Data
    public static class ColumnInfo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        /**
         * 列名
         */
        private String name;

        /**
         * 列类型
         */
        private String type;

        /**
         * JDBC类型
         */
        private String jdbcType;

        /**
         * 是否可为空
         */
        private Boolean nullable;

        /**
         * 是否主键
         */
        private Boolean primaryKey;

        /**
         * 默认值
         */
        private String defaultValue;

        /**
         * 注释
         */
        private String comment;

        /**
         * 精度(decimal)
         */
        private Integer precision;

        /**
         * 刻度(decimal)
         */
        private Integer scale;
    }

    // ==================== 静态工厂方法 ====================

    /**
     * 创建成功查询结果
     */
    public static SqlResultVo successQuery(List<Map<String, Object>> rows, List<ColumnInfo> columns,
                                            Long executeTime) {
        SqlResultVo result = new SqlResultVo();
        result.setSuccess(true)
              .setCode(200)
              .setMessage("查询成功")
              .setSqlType("SELECT")
              .setExecuteType("QUERY")
              .setExecuteTime(executeTime)
              .setResultRows(rows != null ? rows.size() : 0)
              .setColumns(columns)
              .setRows(rows)
              .setTimestamp(System.currentTimeMillis());
        return result;
    }

    /**
     * 创建成功更新结果
     */
    public static SqlResultVo successUpdate(String sqlType, int affectedRows, Long executeTime) {
        SqlResultVo result = new SqlResultVo();
        result.setSuccess(true)
              .setCode(200)
              .setMessage("执行成功，影响 " + affectedRows + " 行")
              .setSqlType(sqlType)
              .setExecuteTime(executeTime)
              .setAffectedRows(affectedRows)
              .setTimestamp(System.currentTimeMillis());
        return result;
    }

    /**
     * 创建DDL执行成功结果
     */
    public static SqlResultVo successDDL(String message, Long executeTime) {
        SqlResultVo result = new SqlResultVo();
        result.setSuccess(true)
              .setCode(200)
              .setMessage(message)
              .setSqlType("DDL")
              .setExecuteType("DDL")
              .setExecuteTime(executeTime)
              .setTimestamp(System.currentTimeMillis());
        return result;
    }

    /**
     * 创建失败结果
     */
    public static SqlResultVo failure(String errorMessage, Long executeTime) {
        SqlResultVo result = new SqlResultVo();
        result.setSuccess(false)
              .setCode(500)
              .setMessage("SQL执行失败")
              .setErrorMessage(errorMessage)
              .setExecuteTime(executeTime)
              .setTimestamp(System.currentTimeMillis());
        return result;
    }
}
