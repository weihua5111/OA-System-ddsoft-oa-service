package org.flowengine.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 数据库类型
 *
 * @author flowengine
 */
@Getter
@AllArgsConstructor
public enum DataBaseType {

    MY_SQL("MySQL"),
    ORACLE("Oracle"),
    POSTGRE_SQL("PostgreSQL"),
    SQL_SERVER("Microsoft SQL Server");

    private final String type;

    public static DataBaseType find(String databaseProductName) {
        if (databaseProductName == null || databaseProductName.isBlank()) {
            return MY_SQL;
        }
        for (DataBaseType type : values()) {
            if (type.getType().equals(databaseProductName)) {
                return type;
            }
        }
        return MY_SQL;
    }

    public boolean isMySql() {
        return this == MY_SQL;
    }

    public boolean isOracle() {
        return this == ORACLE;
    }

    public boolean isPostgreSql() {
        return this == POSTGRE_SQL;
    }

    public boolean isSqlServer() {
        return this == SQL_SERVER;
    }
}
