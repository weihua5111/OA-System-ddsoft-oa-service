package org.flowengine.common.mybatis.handler;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/**
 * PostgreSQL {@code jsonb} 列与 Java {@link String} 之间的类型转换器。
 *
 * <p><b>存在理由</b>：MyBatis 默认用 {@link PreparedStatement#setString(int, String)} 绑定参数，
 * 而 PostgreSQL 的 jsonb 列不接受 character varying 参数，实测直接报
 * {@code column "xxx" is of type jsonb but expression is of type character varying}。
 * 常规规避手段是在 XML 里对每个 jsonb 列手写 {@code ::jsonb} cast，
 * 本项目的 {@code fe_rsv_portal} 一张表就有九个 jsonb 列，九个 cast 漏一个整条语句就失败，
 * 表一多（预约域有二十余张含 jsonb 的表）这种 XML 本身成为错误来源。
 *
 * <p><b>解法</b>：改用 {@code setObject(i, value, Types.OTHER)} 绑定。
 * 驱动会把它当 unknown/other 类型下发给服务端，由 PG 自行完成到 jsonb 的转换，
 * 已在本机 PG 18 上实测通过。配合
 * {@code @TableField(typeHandler = JsonbTypeHandler.class)} 即可让
 * MyBatis-Plus 的自动 insert/update 也正确写入 jsonb，无需任何手写 XML。
 *
 * <p><b>为什么不直接用 JacksonTypeHandler</b>：它序列化出来的是紧凑 JSON，
 * 而这里的字段一律以 String 承接（结构随需求演进，刻意不强类型化），
 * 用一个只改绑定方式、不碰内容原样的 handler 更贴合。
 *
 * <p><b>读路径</b>：用 {@code rs.getString()}。驱动对 jsonb 列的 getString 会返回规范化后的
 * JSON 文本（键排序、空白规整），对应用层用 ObjectMapper 解析后取值的场景无影响。
 *
 * <p>本 handler <b>刻意不加 {@code @MappedTypes}</b>，也不注册进
 * {@code MybatisPlusConfig#setTypeHandlers}：一旦被全局注册，
 * 它会以 {@code String} 为键劫持全库所有 String 字段的绑定方式。
 * 只允许在 jsonb 字段上用 {@code @TableField(typeHandler = JsonbTypeHandler.class)}
 * 逐个显式声明。
 */
public class JsonbTypeHandler extends BaseTypeHandler<String> {

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, String parameter, JdbcType jdbcType)
            throws SQLException {
        // 走 OTHER 而非 VARCHAR：PG 收到 character varying 时不做隐式转换到 jsonb，
        // 收到 unknown/other 才转换。这是本 handler 存在的全部意义。
        ps.setObject(i, parameter, Types.OTHER);
    }

    @Override
    public String getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return rs.getString(columnName);
    }

    @Override
    public String getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return rs.getString(columnIndex);
    }

    @Override
    public String getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return cs.getString(columnIndex);
    }
}
