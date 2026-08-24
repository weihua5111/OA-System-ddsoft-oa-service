package org.flowengine.database.domain.vo;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 数据库连接信息VO
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class DatabaseInfoVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 连接ID
     */
    private Long id;

    /**
     * 连接名称
     */
    private String connectionName;

    /**
     * 连接类型: MySQL, PostgreSQL, Oracle, SQLServer
     */
    private String connectionType;

    /**
     * 主机地址
     */
    private String host;

    /**
     * 端口号
     */
    private Integer port;

    /**
     * 数据库名称
     */
    private String databaseName;

    /**
     * Schema名称
     */
    private String schema;

    /**
     * 用户名
     */
    private String username;

    /**
     * JDBC URL
     */
    private String jdbcUrl;

    /**
     * 最大连接池大小
     */
    private Integer maxPoolSize;

    /**
     * 连接状态: 1-启用, 2-禁用
     */
    private Integer status;

    /**
     * 状态描述
     */
    private String statusDesc;

    /**
     * 是否默认连接
     */
    private Integer isDefault;

    /**
     * 描述
     */
    private String description;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 最后更新时间
     */
    private Date updateTime;

    /**
     * 测试连接结果
     */
    private Boolean testResult;

    /**
     * 数据库版本
     */
    private String databaseVersion;

    /**
     * 数据库大小(字节)
     */
    private Long databaseSize;

    /**
     * 连接数
     */
    private Integer connectionCount;
}
