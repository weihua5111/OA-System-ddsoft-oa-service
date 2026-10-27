package org.flowengine.appfa.compat.common;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa兼容层通用行映射。
 * srjeeping 是 MySQL+下划线列名经实体转 camelCase 输出；新库 PG 列名同为下划线，
 * 这里统一把 JDBC 行转成 camelCase 键的 LinkedHashMap，保持与旧后台 JSON 字段名一致，
 * 避免每张表再手写映射。时间戳统一格式化为旧后台的 "yyyy-MM-dd HH:mm:ss" 字符串
 * （appfa 端 new Date(string) 直接消费，且 PG timestamp 的 ISO 串带 T 分隔，旧端不兼容）。
 */
public final class FaSql {

    private static final java.time.format.DateTimeFormatter TS_FMT =
        java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final java.time.format.DateTimeFormatter DATE_FMT =
        java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FaSql() {}

    /** snake_case 列名转 camelCase */
    public static String toCamel(String column) {
        StringBuilder sb = new StringBuilder(column.length());
        boolean upper = false;
        for (char c : column.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else {
                sb.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return sb.toString();
    }

    /** JDBC 行 → camelCase Map。
     * bigint 主键/外键列转字符串输出，防止 JS 精度丢失（appfa 拿 ID 回传查询，
     * 旧后台 varchar64 主键无此问题，新库 bigint 需对齐行为）；计数/排序类数字保持数字。 */
    public static Map<String, Object> rowToCamelMap(ResultSet rs) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        int cols = meta.getColumnCount();
        Map<String, Object> row = new LinkedHashMap<>(cols);
        for (int i = 1; i <= cols; i++) {
            String column = meta.getColumnLabel(i).toLowerCase();
            String key = toCamel(column);
            Object val = rs.getObject(i);
            if (val instanceof Timestamp ts) {
                val = ts.toLocalDateTime().format(TS_FMT);
            } else if (val instanceof java.sql.Date d) {
                val = d.toLocalDate().format(DATE_FMT);
            } else if (val instanceof java.time.LocalDateTime ldt) {
                val = ldt.format(TS_FMT);
            } else if (val instanceof java.time.LocalDate ld) {
                val = ld.format(DATE_FMT);
            } else if (val instanceof java.time.OffsetDateTime odt) {
                val = odt.toLocalDateTime().format(TS_FMT);
            } else if (val instanceof Long l && isIdColumn(column)) {
                val = String.valueOf(l);
            }
            row.put(key, val);
        }
        return row;
    }

    /** ID 列判定：xxx_id 或就叫 id —— 新库里的 bigint 主外键都符合这个形态 */
    public static boolean isIdColumn(String column) {
        return column.equals("id") || column.endsWith("_id");
    }
}
