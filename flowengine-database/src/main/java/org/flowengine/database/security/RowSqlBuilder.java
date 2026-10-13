package org.flowengine.database.security;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261013-chenweihua: 行内数据编辑的 SQL 构建器（F3.1 / F3.2）。
 *
 * <h2>为什么把 SQL 构建抽成独立类</h2>
 * <p>清单的验收项 A8 要求「预览的 SQL 与实际执行的 SQL <b>完全一致</b>」。
 * 如果预览和执行各写一份拼串逻辑，它们迟早会不一致 ——
 * 而一旦不一致，用户看到的就不是真正会执行的东西，
 * 「先预览再执行」这个功能就<b>从安全网变成了误导</b>。</p>
 *
 * <p>所以本类是<b>唯一</b>的 SQL 生成入口：预览接口调它拿模板，
 * 执行接口调同一个方法拿模板 + 参数。结构上杜绝分叉。</p>
 *
 * <h2>🔴 标识符与值的边界</h2>
 * <p>列名/表名全部经过 {@link IdentifierValidator} 后用 {@code quote} 转义；
 * 值一律走占位符 {@code $n}，<b>绝不拼进 SQL 文本</b>。
 * 这是防注入的最后一道：值来自用户输入，是最不可信的部分。</p>
 *
 * @author chenweihua
 */
public final class RowSqlBuilder {

    private RowSqlBuilder() {
    }

    /**
     * 20261013-chenweihua: 构建 UPDATE 语句。
     *
     * @param quotedTable 已转义的限定表名（{@code "public"."t"}）
     * @param setColumns  要更新的列（已校验顺序）
     * @param setValues   与 setColumns 一一对应的值（<b>会变成占位符，不进文本</b>）
     * @param pkColumns   主键列
     * @param pkValues    主键值（同样变成占位符）
     * @return SQL 文本，值位置为 {@code $1,$2,…}
     */
    public static String buildUpdateSql(String quotedTable,
                                        List<String> setColumns,
                                        List<Object> setValues,
                                        List<String> pkColumns,
                                        List<Object> pkValues) {
        if (setColumns == null || setColumns.isEmpty()) {
            throw new org.flowengine.common.core.exception.ServiceException("没有要更新的列");
        }
        if (pkColumns == null || pkColumns.isEmpty()) {
            throw new org.flowengine.common.core.exception.ServiceException("缺少主键条件，无法定位要更新的行");
        }
        if (setColumns.size() != setValues.size()) {
            throw new org.flowengine.common.core.exception.ServiceException("列数与值数不一致");
        }
        if (pkColumns.size() != pkValues.size()) {
            throw new org.flowengine.common.core.exception.ServiceException("主键列数与值数不一致");
        }

        StringBuilder sql = new StringBuilder("UPDATE ").append(quotedTable).append(" SET ");
        for (int i = 0; i < setColumns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append(IdentifierValidator.quote(setColumns.get(i))).append(" = ?");
        }
        sql.append(" WHERE ");
        for (int i = 0; i < pkColumns.size(); i++) {
            if (i > 0) {
                sql.append(" AND ");
            }
            sql.append(IdentifierValidator.quote(pkColumns.get(i))).append(" = ?");
        }
        sql.append(" RETURNING *");
        return sql.toString();
    }

    /**
     * 20261013-chenweihua: 构建 DELETE 语句。
     */
    public static String buildDeleteSql(String quotedTable,
                                        List<String> pkColumns,
                                        List<Object> pkValues) {
        if (pkColumns == null || pkColumns.isEmpty()) {
            throw new org.flowengine.common.core.exception.ServiceException("缺少主键条件，拒绝执行无 WHERE 的 DELETE");
        }
        if (pkColumns.size() != pkValues.size()) {
            throw new org.flowengine.common.core.exception.ServiceException("主键列数与值数不一致");
        }
        StringBuilder sql = new StringBuilder("DELETE FROM ").append(quotedTable).append(" WHERE ");
        for (int i = 0; i < pkColumns.size(); i++) {
            if (i > 0) {
                sql.append(" AND ");
            }
            sql.append(IdentifierValidator.quote(pkColumns.get(i))).append(" = ?");
        }
        return sql.toString();
    }

    /**
     * 20261013-chenweihua: 构建 INSERT 语句。
     */
    public static String buildInsertSql(String quotedTable,
                                        List<String> columns,
                                        List<Object> values) {
        if (columns == null || columns.isEmpty()) {
            throw new org.flowengine.common.core.exception.ServiceException("没有要插入的列");
        }
        if (columns.size() != values.size()) {
            throw new org.flowengine.common.core.exception.ServiceException("列数与值数不一致");
        }
        StringBuilder sql = new StringBuilder("INSERT INTO ").append(quotedTable).append(" (");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append(IdentifierValidator.quote(columns.get(i)));
        }
        sql.append(") VALUES (");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append("?");
        }
        sql.append(") RETURNING *");
        return sql.toString();
    }

    /**
     * 20261013-chenweihua: 把任意对象渲染成可直接展示给用户的 SQL 字面量。
     *
     * <p><b>仅用于预览展示，绝不用于执行。</b>
     * 执行一律走占位符 —— 这里渲染出的文本只是给人看的，
     * 用途是让用户在点「应用」之前先看到「如果按字面量拼会是这样」。</p>
     *
     * <p>⚠️ 字符串会被转义并加引号，但即便如此，展示文本仍标注为「仅供参考」，
     * 因为它与真实执行的参数化语句不是一回事。</p>
     */
    public static String toLiteral(Object value) {
        if (value == null) {
            return "NULL";
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        String s = String.valueOf(value);
        return "'" + s.replace("'", "''") + "'";
    }

    /**
     * 20261013-chenweihua: 把 Map 按插入顺序转成列名/值两个列表。
     *
     * <p>用 {@link LinkedHashMap} 保序，保证「列名列表」与「值列表」严格对齐 ——
     * 两者顺序错位是这类代码最常见也最难发现的 bug：
     * SQL 语法完全合法，却把值写进了错误的列。</p>
     */
    public static void split(Map<String, Object> map, List<String> outKeys, List<Object> outValues) {
        for (Map.Entry<String, Object> e : map.entrySet()) {
            outKeys.add(e.getKey());
            outValues.add(e.getValue());
        }
    }

    /**
     * 20261013-chenweihua: 生成 {@code (a=1, b='x')} 形态的行描述，用于审计日志。
     */
    public static String describeRow(Map<String, Object> row) {
        if (row == null || row.isEmpty()) {
            return "{}";
        }
        StringBuilder sb = new StringBuilder("(");
        boolean first = true;
        for (Map.Entry<String, Object> e : row.entrySet()) {
            if (!first) {
                sb.append(", ");
            }
            first = false;
            sb.append(e.getKey()).append("=").append(toLiteral(e.getValue()));
        }
        return sb.append(")").toString();
    }

    /** 便捷方法：构造空列表（避免各处 new ArrayList&lt;&gt;()） */
    public static List<Object> newValueList() {
        return new ArrayList<>();
    }

    /** 便捷方法：构造有序 Map */
    public static Map<String, Object> newRow() {
        return new LinkedHashMap<>();
    }
}