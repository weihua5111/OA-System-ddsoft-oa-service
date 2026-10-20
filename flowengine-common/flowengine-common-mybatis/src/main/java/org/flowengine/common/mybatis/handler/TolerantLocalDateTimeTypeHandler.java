package org.flowengine.common.mybatis.handler;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Date;

/**
 * 兼容 {@code timestamp} 与 {@code timestamp with time zone} 两种列型的
 * {@link LocalDateTime} 类型转换器。
 *
 * <p>20261020-chenweihua-为什么需要它：</p>
 * <p>MyBatis 自带的 {@code LocalDateTimeTypeHandler} 读列走的是
 * {@code rs.getObject(columnName, LocalDateTime.class)}。这个重载在 PostgreSQL 驱动上
 * <b>只对 {@code timestamp without time zone} 有效</b>；列是 {@code timestamptz} 时直接抛：</p>
 * <pre>
 * Cannot convert the column of type TIMESTAMPTZ to requested type java.time.LocalDateTime.
 * </pre>
 * <p>本机实测（dev 库 PostgreSQL，JDBC 42.7.11）的转换矩阵：</p>
 * <table border="1">
 *   <caption>读取方式 x 列类型</caption>
 *   <tr><th>读取方式</th><th>timestamp</th><th>timestamptz</th></tr>
 *   <tr><td>getObject()</td><td>java.sql.Timestamp</td><td>java.sql.Timestamp</td></tr>
 *   <tr><td>getObject(LocalDateTime.class)</td><td>OK</td><td>抛异常</td></tr>
 *   <tr><td>getObject(OffsetDateTime.class)</td><td>OK</td><td>OK</td></tr>
 *   <tr><td>getObject(Instant.class)</td><td>抛异常</td><td>抛异常</td></tr>
 *   <tr><td>getTimestamp()</td><td>OK</td><td>OK</td></tr>
 * </table>
 * <p>即：{@code rs.getObject()}（不带类型）对两种列型都返回 {@code java.sql.Timestamp}，
 * 再调 {@code toLocalDateTime()} 即可，两种列型通吃，且不需要改表结构。</p>
 *
 * <p>20261020-chenweihua-为什么不全局注册：全局替换会改变所有
 * {@code LocalDateTime} 字段的读取路径，影响面远超本次问题。
 * 本转换器只在确实需要容错的字段上用
 * {@code @TableField(typeHandler = ...)} 局部挂载，
 * 并配合 {@code @TableName(autoResultMap = true)} 让 MyBatis-Plus 生效。</p>
 *
 * <p>20261020-chenweihua-与 DDL 修正的关系：{@code newtab_recent_app.last_use_time}
 * 的列型根因已由 {@code db/migration/20261020_newtab_last_use_time_timezone_fix.sql}
 * 转成 {@code timestamp without time zone}，与全库其余表对齐。
 * 本转换器保留，作用有两层：
 * 一是给尚未执行该迁移的环境（老库、别人本地库）兜底，避免同一个 500；
 * 二是给以后万一再出现带时区的业务时间列提供现成可用的字段级容错，
 * 不必等到排查出转换矩阵才动手。</p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TolerantLocalDateTimeTypeHandler extends BaseTypeHandler<LocalDateTime> {

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, LocalDateTime parameter, JdbcType jdbcType)
            throws SQLException {
        // 与 MyBatis 默认 LocalDateTimeTypeHandler 一致：
        // 交给驱动按列类型做隐式转换（timestamptz 列按会话时区换算）。
        ps.setObject(i, parameter);
    }

    @Override
    public LocalDateTime getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return toLocalDateTime(rs.getObject(columnName));
    }

    @Override
    public LocalDateTime getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return toLocalDateTime(rs.getObject(columnIndex));
    }

    @Override
    public LocalDateTime getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return toLocalDateTime(cs.getObject(columnIndex));
    }

    /**
     * 各种 JDBC 原始值 -> LocalDateTime 的统一收敛。
     *
     * @param raw {@code rs.getObject(...)} 的原始返回值
     * @return LocalDateTime；raw 为 null 时返回 null
     */
    private LocalDateTime toLocalDateTime(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (raw instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (raw instanceof OffsetDateTime odt) {
            return odt.toLocalDateTime();
        }
        if (raw instanceof java.time.Instant instant) {
            return LocalDateTime.ofInstant(instant, java.time.ZoneId.systemDefault());
        }
        if (raw instanceof Date date) {
            return new Timestamp(date.getTime()).toLocalDateTime();
        }
        // 兜底：按 ISO 文本解析，失败就返回 null 而不是抛异常把整个查询带崩
        try {
            return LocalDateTime.parse(raw.toString());
        } catch (Exception e) {
            return null;
        }
    }
}
