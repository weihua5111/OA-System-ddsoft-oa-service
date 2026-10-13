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

    // ==================== 20261013-chenweihua: 分页与截断（前端联调冻结契约） ====================

    /**
     * 总行数
     *
     * <p>20261013-chenweihua: 语义已按「诚实优先」修正 ——</p>
     * <ul>
     *   <li><b>正常读完</b>（{@code truncated=false}）：本字段是<b>精确总数</b>，可用于分页器总页数计算</li>
     *   <li><b>触及 50000 硬上限</b>（{@code truncated=true}）：本字段为 <b>-1（未知）</b>，
     *       因为我们根本没读完，硬给一个数字等于撒谎</li>
     * </ul>
     * <p><b>前端用法</b>：{@code total === -1} 时不要渲染总页数，改显示
     * 「结果过多，仅展示前 50000 条，请添加条件缩小范围」。</p>
     */
    private Long total;

    /**
     * 🔴 结果是否被截断
     *
     * <p>20261013-chenweihua: 触及 MAX_RESULT_ROWS(50000) 硬上限时为 true。
     * <b>前端必须据此提示用户</b>，否则用户会以为看到的就是全部数据 ——
     * 在运维场景下这是危险的误解。</p>
     */
    private Boolean truncated = false;

    /**
     * 被截断掉的行数
     *
     * <p>20261013-chenweihua: {@code -1} 表示确切行数未知（驱动只告诉我们「还有更多」）。
     * 前端遇 -1 应显示「结果过多，仅展示前 N 条」而非具体数字。</p>
     */
    private Integer truncatedRows = 0;

    /**
     * 耗时毫秒（前端展示用，语义与 executeTime 一致，此处为联调契约别名）
     */
    private Long elapsedMs;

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
     * 创建成功查询结果（保留旧签名，避免破坏存量调用方）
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
              .setElapsedMs(executeTime)
              .setResultRows(rows != null ? rows.size() : 0)
              .setTotal(rows != null ? (long) rows.size() : 0L)
              .setTruncated(false)
              .setTruncatedRows(0)
              .setColumns(columns)
              .setRows(rows)
              .setTimestamp(System.currentTimeMillis());
        return result;
    }

    /**
     * 20261013-chenweihua: 创建带分页/截断信息的成功查询结果
     *
     * <p>本工厂方法与旧 {@link #successQuery} 的区别：多带 {@code total} /
     * {@code truncated} / {@code truncatedRows}，供前端正确展示分页与截断提示。</p>
     *
     * @param rows          当前页数据
     * @param columns       列信息
     * @param executeTime   耗时毫秒
     * @param total         估算总行数，-1 表示未知
     * @param truncated     是否被硬上限截断
     * @param truncatedRows 被截断行数，-1 表示未知
     */
    public static SqlResultVo successQueryPaged(List<Map<String, Object>> rows, List<ColumnInfo> columns,
                                               Long executeTime, long total,
                                               boolean truncated, int truncatedRows) {
        SqlResultVo result = successQuery(rows, columns, executeTime);
        result.setTotal(total);
        result.setTruncated(truncated);
        result.setTruncatedRows(truncatedRows);
        if (truncated) {
            result.setMessage(truncatedRows > 0
                    ? "查询成功，但结果行数过多已被截断（仅展示前部分数据）"
                    : "查询成功，但结果行数过多已被截断");
        }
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
