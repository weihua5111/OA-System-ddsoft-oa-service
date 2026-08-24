package org.flowengine.common.mybatis.enums;

/**
 * 数据库类型枚举
 *
 * @author 陈伟华
 * @since JDK 25
 */
public enum DataBaseType {

    MY_SQL("MySQL"),
    ORACLE("Oracle"),
    SQL_SERVER("Microsoft SQL Server"),
    POSTGRE_SQL("PostgreSQL"),
    DB2("DB2"),
    DM("DM"),
    KINGBASE("Kingbase"),
    SHENTONG("ShenTong"),
    XIGUAMD("XiGuAMD"),
    H2("H2"),
    SQLITE("SQLite"),
    OCEANBASE("OceanBase"),
    OTHER("Other");

    private final String name;

    DataBaseType(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public static DataBaseType find(String databaseName) {
        for (DataBaseType type : values()) {
            if (type.getName().equalsIgnoreCase(databaseName)) {
                return type;
            }
        }
        return OTHER;
    }
}
