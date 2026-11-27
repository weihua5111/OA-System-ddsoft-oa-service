package org.flowengine.wiki.infrastructure.repository.impl;

/**
 * 20261127-chenweihua
 * LIKE/ILIKE 参数转义。
 * 用户输入里的 \ % _ 是 LIKE 通配语法，不转义会让关键词退化成任意匹配甚至全表扫；
 * PostgreSQL 默认转义符是反斜杠，反斜杠本身必须先转，否则 "\%" 会被再解释一次。
 */
final class SqlLikeEscapes {

    private SqlLikeEscapes() {
    }

    static String escape(String keyword) {
        return keyword.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
