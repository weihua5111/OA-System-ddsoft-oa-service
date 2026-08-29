package org.flowengine.common.mybatis.handler;

import com.fasterxml.jackson.core.type.TypeReference;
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
 * JSON 字符串 ↔ {@code List<String>} 的 MyBatis 类型转换器。
 * <p>
 * 适用场景：数据库列定义为 JSON 数组字符串（{@code varchar / text}），Java 实体/VO 字段声明为
 * {@code List<String>}。本处理器既支持 XML resultMap 显式映射，也支持 MyBatis-Plus 实体自动映射。
 * </p>
 * <p>
 * 行为约定：
 * <ul>
 *   <li>读：列值 NULL → 空 List；非 JSON 字符串（普通逗号分隔或单值）→ 自动 fallback 解析为单元素 List，
 *       以兼容历史脏数据；JSON 数组 → 按数组元素反序列化。</li>
 *   <li>写：List 为空或 null → 写入 {@code "[]"}（非 NULL，便于后续 JSON 解析对称）；非空 → 序列化为 JSON 数组字符串。</li>
 * </ul>
 * <p>
 * 注册位置：在 {@code MybatisPlusConfig.sqlSessionFactory()} 中通过
 * {@code factoryBean.setTypeHandlers(...)} 显式注册，避免依赖 MyBatis 自动扫描。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public class JsonStringListTypeHandler extends BaseTypeHandler<List<String>> {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<String>> TYPE_REF = new TypeReference<>() {};
    private static final List<String> EMPTY_LIST = Collections.emptyList();

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, List<String> parameter, JdbcType jdbcType) throws SQLException {
        // 入库一律写 JSON 数组：空集合 → "[]"，非空 → 标准 JSON 序列化
        try {
            String json = parameter.isEmpty() ? "[]" : MAPPER.writeValueAsString(parameter);
            ps.setString(i, json);
        } catch (Exception e) {
            log.error("List<String> → JSON 序列化失败, fallback 写入空数组: {}", e.getMessage());
            ps.setString(i, "[]");
        }
    }

    @Override
    public List<String> getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return parse(rs.getString(columnName));
    }

    @Override
    public List<String> getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return parse(rs.getString(columnIndex));
    }

    @Override
    public List<String> getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return parse(cs.getString(columnIndex));
    }

    /**
     * 字符串 → List<String> 的统一解析入口。
     * <p>
     * 防御性处理：
     * <ul>
     *   <li>NULL / 空白 → 空 List；</li>
     *   <li>JSON 数组（{@code [...]}）→ 标准解析；</li>
     *   <li>其他字符串 → 视为"逗号分隔的标签串"，按 {@code ,} 拆分为 List；</li>
     *   <li>解析异常 → 返回单元素 List（含原始字符串），避免启动期错误蔓延到运行时。</li>
     * </ul>
     *
     * @param raw 数据库原始字符串
     * @return List<String>；永不为 null
     */
    private List<String> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return EMPTY_LIST;
        }
        String trimmed = raw.trim();
        // JSON 数组：标准路径
        if (trimmed.startsWith("[")) {
            try {
                List<String> parsed = MAPPER.readValue(trimmed, TYPE_REF);
                return parsed == null ? EMPTY_LIST : parsed;
            } catch (Exception e) {
                log.warn("JSON 数组解析失败, 尝试 fallback: raw={}, err={}", trimmed, e.getMessage());
                // fallback：去掉首尾 [ ] 按 , 拆分
                return fallbackSplit(trimmed);
            }
        }
        // 兼容历史脏数据：普通字符串视为逗号分隔标签串
        return fallbackSplit(trimmed);
    }

    /**
     * 去掉括号后按逗号拆分的兜底逻辑。
     *
     * @param trimmed 已 trim 的原始字符串
     * @return 拆分后的 List
     */
    private List<String> fallbackSplit(String trimmed) {
        String inner = trimmed;
        if (inner.startsWith("[") && inner.endsWith("]") && inner.length() >= 2) {
            inner = inner.substring(1, inner.length() - 1);
        }
        if (inner.isEmpty()) {
            return EMPTY_LIST;
        }
        String[] parts = inner.split(",");
        return java.util.Arrays.stream(parts)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.startsWith("\"") && s.endsWith("\"") && s.length() >= 2
                        ? s.substring(1, s.length() - 1)
                        : s)
                .collect(java.util.stream.Collectors.toList());
    }
}