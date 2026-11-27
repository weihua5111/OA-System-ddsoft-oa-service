package org.flowengine.answer.infrastructure.repository.impl;

/**
 * LIKE/ILIKE 参数转义。
 * 20261127-chenweihua：用户输入中的 \ % _ 是 LIKE 通配语法，不转义会让关键词退化为任意匹配
 * （"%"/"_" 甚至触发全表扫）；PostgreSQL 默认转义符为反斜杠，
 * 反斜杠本身必须先转，否则 "\%" 会被再解释。
 */
final class SqlLikeEscapes {

    private SqlLikeEscapes() {
    }

    /** 转义 LIKE 特殊字符（\\ 先于 % 和 _），返回可安全拼接两侧 % 的关键词 */
    static String escape(String keyword) {
        return keyword.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}