package org.flowengine.database.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 数据库连接配置实体
 *
 * <p>用于管理多数据源的连接配置信息，支持MySQL、PostgreSQL、Oracle、SQLServer等数据库。
 * 密码采用AES加密存储，确保安全性。
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_database_connection")
public class DatabaseConnection implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键和名称 ====================

    /**
     * 连接ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 连接名称（前端字段: name）
     */
    private String connectionName;

    /**
     * 连接类型: MySQL, PostgreSQL, Oracle, SQLServer（前端字段: type）
     */
    private String connectionType;

    // ==================== 连接信息 ====================

    /**
     * 主机地址（前端字段: host）
     */
    private String host;

    /**
     * 端口号（前端字段: port）
     */
    private Integer port;

    /**
     * 数据库名称（前端字段: database）
     */
    private String databaseName;

    /**
     * Schema名称 (主要用于PostgreSQL)
     */
    private String schema;

    /**
     * 用户名（前端字段: username）
     */
    private String username;

    /**
     * 密码 (AES加密存储，前端字段: password)
     */
    private String password;

    /**
     * JDBC完整URL (可选，用于特殊连接场景，前端字段: url)
     */
    private String jdbcUrl;

    // ==================== 高级配置 ====================

    /**
     * 编码格式（前端字段: charset）
     */
    private String charset;

    /**
     * 最大连接池大小
     */
    private Integer maxPoolSize;

    /**
     * 连接超时时间(毫秒，前端字段: connectTimeout)
     */
    private Integer connectionTimeout;

    /**
     * 查询超时时间(毫秒)
     */
    private Integer queryTimeout;

    /**
     * Socket超时时间(毫秒，前端字段: socketTimeout)
     */
    private Integer socketTimeout;

    /**
     * 是否启用SSL（前端字段: ssl）
     */
    private Boolean ssl;

    // ==================== 状态管理 ====================

    /**
     * 连接状态: 1-启用, 2-禁用（前端字段: status）
     */
    private Integer status;

    /**
     * 是否默认连接: 0-否, 1-是
     */
    private Integer isDefault;

    /**
     * 描述/备注（前端字段: remark/description）
     */
    private String description;

    // ==================== 审计字段 ====================

    /**
     * 删除标志: 0-未删除, 1-已删除
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 创建者
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    /**
     * 更新者
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    /**
     * 租户ID
     */
    private Long tenantId;

    /**
     * 备注
     */
    private String remark;

    // ==================== 枚举定义 ====================

    /**
     * 数据库连接类型枚举
     */
    public enum ConnectionType {
        MySQL("MySQL", 3306, "jdbc:mysql://%s:%d/%s?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"),
        PostgreSQL("PostgreSQL", 5432, "jdbc:postgresql://%s:%d/%s"),
        Oracle("Oracle", 1521, "jdbc:oracle:thin:@%s:%d:%s"),
        SQLServer("SQLServer", 1433, "jdbc:sqlserver://%s:%d;DatabaseName=%s");

        private final String code;
        private final int defaultPort;
        private final String urlTemplate;

        ConnectionType(String code, int defaultPort, String urlTemplate) {
            this.code = code;
            this.defaultPort = defaultPort;
            this.urlTemplate = urlTemplate;
        }

        public String getCode() {
            return code;
        }

        public int getDefaultPort() {
            return defaultPort;
        }

        public String getUrlTemplate() {
            return urlTemplate;
        }

        public static ConnectionType getByCode(String code) {
            for (ConnectionType type : values()) {
                if (type.code.equalsIgnoreCase(code)) {
                    return type;
                }
            }
            return null;
        }
    }

    /**
     * 连接状态枚举
     */
    public enum Status {
        ENABLED(1, "启用"),
        DISABLED(2, "禁用");

        private final int code;
        private final String desc;

        Status(int code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public int getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }

        public static Status getByCode(int code) {
            for (Status status : values()) {
                if (status.code == code) {
                    return status;
                }
            }
            return null;
        }
    }

    // ==================== 静态方法 ====================

    /**
     * 构建JDBC URL
     *
     * @param type        连接类型
     * @param host        主机
     * @param port        端口
     * @param databaseName 数据库名称
     * @param schema      Schema名称(Oracle使用)
     * @return JDBC URL
     */
    public static String buildJdbcUrl(ConnectionType type, String host, int port, String databaseName, String schema) {
        return switch (type) {
            case MySQL -> String.format(type.urlTemplate, host, port, databaseName);
            case PostgreSQL -> String.format(type.urlTemplate, host, port, databaseName);
            case Oracle -> String.format(type.urlTemplate, host, port, schema != null ? schema : databaseName);
            case SQLServer -> String.format(type.urlTemplate, host, port, databaseName);
        };
    }
}
