package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - 接口/SQL配置实体
 * 
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_interface_config")
public class InterfaceConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 配置信息 ====================
    /** 配置名称 */
    private String configName;

    /** 配置类型：api-API接口，sql-SQL查询，http-HTTP请求 */
    private String configType;

    // ==================== 启用状态 ====================
    /** 是否启用：0-禁用，1-启用 */
    private String isEnabled;

    // ==================== API接口配置 ====================
    /** API地址 */
    private String apiUrl;

    /** 请求方法 */
    private String apiMethod;

    /** 请求头（JSON） */
    private String apiHeaders;

    /** 请求参数（JSON） */
    private String apiParams;

    /** 请求体（JSON） */
    private String apiBody;

    /** 响应映射（JSON） */
    private String apiResponseMapping;

    // ==================== SQL查询配置 ====================
    /** 数据库连接名称 */
    private String dbConnection;

    /** SQL语句 */
    private String sqlContent;

    /** SQL参数（JSON） */
    private String sqlParams;

    /** SQL超时时间（秒） */
    private Integer sqlTimeout;

    /** 最大返回行数 */
    private Integer sqlMaxRows;

    // ==================== HTTP请求配置 ====================
    /** HTTP请求地址 */
    private String httpUrl;

    /** HTTP方法 */
    private String httpMethod;

    /** HTTP请求头（JSON） */
    private String httpHeaders;

    /** HTTP请求体 */
    private String httpBody;

    /** HTTP超时时间（秒） */
    private Integer httpTimeout;

    // ==================== 认证配置 ====================
    /** 认证类型：none-无，basic-Basic，bearer-Bearer，apiKey-API Key */
    private String authType;

    /** 认证用户名 */
    private String authUsername;

    /** 认证密码（加密存储） */
    private String authPassword;

    /** 认证Token */
    private String authToken;

    /** API Key */
    private String authApiKey;

    // ==================== 返回配置 ====================
    /** 响应类型：json，xml，text */
    private String responseType;

    /** 是否启用缓存 */
    private Integer cacheEnabled;

    /** 缓存TTL（秒） */
    private Integer cacheTtl;

    // ==================== 测试配置 ====================
    /** 测试参数（JSON） */
    private String testParams;

    /** 最后测试时间 */
    private LocalDateTime lastTestTime;

    /** 最后测试结果 */
    private String lastTestResult;

    // ==================== 使用配置 ====================
    /** 允许使用此接口的用户列表（JSON） */
    private String allowedUsers;

    /** 使用次数 */
    private Integer usageCount;

    // ==================== 通用字段 ====================
    /** 内容/备注 */
    private String content;

    /** 排序 */
    private Integer sort;

    /** 租户ID */
    private Long tenantId;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志：0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================
    public static final String CONFIG_TYPE_API = "api";
    public static final String CONFIG_TYPE_SQL = "sql";
    public static final String CONFIG_TYPE_HTTP = "http";

    public static final String AUTH_TYPE_NONE = "none";
    public static final String AUTH_TYPE_BASIC = "basic";
    public static final String AUTH_TYPE_BEARER = "bearer";
    public static final String AUTH_TYPE_API_KEY = "apiKey";

    public static final String RESPONSE_TYPE_JSON = "json";
    public static final String RESPONSE_TYPE_XML = "xml";
    public static final String RESPONSE_TYPE_TEXT = "text";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}

