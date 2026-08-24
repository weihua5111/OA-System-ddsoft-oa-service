package org.flowengine.database.domain.vo;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 字段信息VO
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class ColumnInfoVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 表名称
     */
    private String tableName;

    /**
     * Schema
     */
    private String schema;

    /**
     * 列名
     */
    private String columnName;

    /**
     * 列顺序
     */
    private Integer ordinalPosition;

    /**
     * 默认值
     */
    private String columnDefault;

    /**
     * 是否可为空: YES/NO
     */
    private String isNullable;

    /**
     * 数据类型
     */
    private String dataType;

    /**
     * JDBC类型
     */
    private String jdbcType;

    /**
     * 字符最大长度
     */
    private Integer characterMaximumLength;

    /**
     * 数值精度
     */
    private Integer numericPrecision;

    /**
     * 数值刻度
     */
    private Integer numericScale;

    /**
     * 日期时间精度
     */
    private Integer datetimePrecision;

    /**
     * 列注释
     */
    private String columnComment;

    /**
     * 是否为主键: PRI/UNI/MUL
     */
    private String columnKey;

    /**
     * 额外信息: auto_increment, etc
     */
    private String extra;

    /**
     * 是否自增
     */
    private Boolean autoIncrement;

    /**
     * 是否主键
     */
    private Boolean primaryKey;

    /**
     * 是否唯一
     */
    private Boolean uniqueKey;

    /**
     * 是否为外键
     */
    private Boolean foreignKey;

    /**
     * 外键引用表
     */
    private String referencedTableName;

    /**
     * 外键引用列
     */
    private String referencedColumnName;
}
