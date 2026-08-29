package org.flowengine.common.mybatis.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;

/**
 * JSON 字符串 ↔ {@code List<Object>} 的通用 MyBatis 类型转换器（兜底）。
 * <p>
 * 与 {@link JsonStringListTypeHandler} 的差异：本类把数组元素反序列化为 {@code Object}（实际为
 * {@code LinkedHashMap} / {@code String} / {@code Integer} 等 Jackson 推断出的类型），
 * 主要用于 VO 字段类型为 {@code List<Object>} / {@code List<Map<String, Object>>} 等场景。
 * </p>
 * <p>
 * 行为约定：
 * <ul>
 *   <li>读：列值 NULL / 空白 → 空 List；非 JSON → 视为单字符串元素的 List（与 {@link JsonStringListTypeHandler} 一致）；</li>
 *   <li>写：List 为空或 null → 写入 {@code "[]"}；非空 → 序列化为 JSON 数组字符串。</li>
 * </ul>
 * <p>
 * 启用条件：本类需要在 {@code MybatisPlusConfig.sqlSessionFactory()} 中显式注册，
 * 详见 {@link org.flowengine.common.mybatis.config.MybatisPlusConfig}。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public class JsonObjectListTypeHandler extends BaseTypeHandler<List<Object>> {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final List<Object> EMPTY_LIST = Collections.emptyList();

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, List<Object> parameter, JdbcType jdbcType) throws SQLException {
        try {
            String json = parameter.isEmpty() ? "[]" : MAPPER.writeValueAsString(parameter);
            ps.setString(i, json);
        } catch (Exception e) {
            log.error("List<Object> → JSON 序列化失败, fallback 写入空数组: {}", e.getMessage());
            ps.setString(i, "[]");
        }
    }

    @Override
    public List<Object> getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return parse(rs.getString(columnName));
    }

    @Override
    public List<Object> getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return parse(rs.getString(columnIndex));
    }

    @Override
    public List<Object> getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return parse(cs.getString(columnIndex));
    }

    /**
     * 字符串 → List<Object> 的统一解析入口。
     *
     * @param raw 数据库原始字符串
     * @return List<Object>；永不为 null（COLUMN NULL 时返回空 List）
     */
    private List<Object> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return EMPTY_LIST;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("[")) {
            try {
                List<Object> parsed = MAPPER.readValue(trimmed, new com.fasterxml.jackson.core.type.TypeReference<>() {});
                return parsed == null ? EMPTY_LIST : parsed;
            } catch (Exception e) {
                log.warn("JSON 数组解析失败, fallback 为单元素: raw={}, err={}", trimmed, e.getMessage());
                // 兼容历史脏数据：去掉首尾 [ ] 后整体作为单字符串保留
                String inner = (trimmed.length() >= 2 && trimmed.startsWith("[") && trimmed.endsWith("]"))
                        ? trimmed.substring(1, trimmed.length() - 1).trim()
                        : trimmed;
                return inner.isEmpty() ? EMPTY_LIST : Collections.singletonList(inner);
            }
        }
        // 非 JSON：作为单元素 List
        return Collections.singletonList(trimmed);
    }
}