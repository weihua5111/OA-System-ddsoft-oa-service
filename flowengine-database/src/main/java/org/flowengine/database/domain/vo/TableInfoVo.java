package org.flowengine.database.domain.vo;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 表信息VO
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class TableInfoVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 表名称
     */
    private String tableName;

    /**
     * 表所属Schema
     */
    private String schema;

    /**
     * 表注释/描述
     */
    private String comment;

    /**
     * 表类型: TABLE, VIEW, SYSTEM_TABLE
     */
    private String tableType;

    /**
     * 引擎 (MySQL)
     */
    private String engine;

    /**
     * 字符集 (MySQL)
     */
    private String charset;

    /**
     * 行数
     */
    private Long rowCount;

    /**
     * 数据大小(字节)
     */
    private Long dataLength;

    /**
     * 索引大小(字节)
     */
    private Long indexLength;

    /**
     * 创建时间
     */
    private String createTime;

    /**
     * 修改时间
     */
    private String updateTime;

    /**
     * 字段数量
     */
    private Integer columnCount;

    /**
     * 索引数量
     */
    private Integer indexCount;
}
