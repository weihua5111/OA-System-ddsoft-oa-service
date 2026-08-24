package org.flowengine.database.domain.bo;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 测试数据库连接请求参数
 *
 * <p>用于新建连接时的连接测试
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class TestConnectionBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 数据库类型 - mysql, postgresql, oracle, sqlserver
     */
    private String type;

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
    private String database;

    /**
     * 用户名
     */
    private String username;

    /**
     * 密码
     */
    private String password;

    /**
     * 连接URL（可选）
     */
    private String url;

    /**
     * 连接超时时间（秒）
     */
    private Integer connectTimeout;

    /**
     * Schema名称（PostgreSQL）
     */
    private String schema;
}
