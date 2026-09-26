package org.flowengine.common.core.utils;

/**
 * SQL 标识符安全工具类
 * <p>动态 SQL 中若必须拼接表名 / 列名 / 排序字段等「标识符」（这部分无法用 PreparedStatement 参数化），
 * 一律经此处白名单校验，避免 SQL 注入。业务侧禁止把请求参数直接拼入 SQL 字符串。
 */
public final class SqlIdentifierUtils {

    private SqlIdentifierUtils() {
    }

    /**
     * 校验标识符（表名 / 列名 / 排序字段）合法性：仅允许字母、数字、下划线。
     * 用于 ORDER BY / GROUP BY 的列名、动态表名等无法参数化的场景。
     *
     * @throws IllegalArgumentException 当标识符含非法字符（如空格、引号、括号、运算符）时抛出
     */
    public static String requireSafeIdentifier(String identifier, String fieldName) {
        if (identifier == null || !identifier.matches("^[A-Za-z0-9_]+$")) {
            throw new IllegalArgumentException("非法的 SQL 标识符 " + fieldName + ": " + identifier);
        }
        return identifier;
    }
}
