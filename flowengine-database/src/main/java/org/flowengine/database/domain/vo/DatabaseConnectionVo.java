package org.flowengine.database.domain.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 数据库连接VO（前端适配）
 *
 * <p>适配前端 types.ts 中的 DatabaseConnection 接口
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class DatabaseConnectionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 连接ID（前端: id）
     */
    private String id;

    /**
     * 连接名称（前端: name）
     */
    private String name;

    /**
     * 数据库类型（前端: type）- mysql, postgresql, oracle, sqlserver
     */
    private String type;

    /**
     * 主机地址（前端: host）
     */
    private String host;

    /**
     * 端口号（前端: port）
     */
    private Integer port;

    /**
     * 数据库名称（前端: database）
     */
    private String database;

    /**
     * 用户名（前端: username）
     */
    private String username;

    /**
     * 密码（前端: password，不返回给前端）
     *
     * <p>20261019-安全审计整改项#33：本注释早就写着「不返回给前端」，但字段上没有任何强制手段，
     * {@code selectPage} 的 {@code VoResultMap} 也照常映射了 {@code password}，
     * 于是 GET /database/conn/list 的每一行都带着加密密文下发。
     * 现在从 SQL 的 SELECT 列表与 resultMap 中一并删除该列，这里再加一道 @JsonIgnore 兜底：
     * 后续任何人把列加回 SELECT，也只会得到一个恒为 null 的字段，不会再次泄露。</p>
     *
     * <p>保留字段本身（而非删掉）是为了不动前端 types.ts 的 {@code DatabaseConnection} 接口形状，
     * 与 {@code DatabaseConnController#getConnection} 里「// 隐藏密码」的既有做法保持一致。</p>
     */
    @JsonIgnore
    private String password;

    /**
     * 连接URL（前端: url）
     */
    private String url;

    /**
     * 编码格式（前端: charset）
     */
    private String charset;

    /**
     * 连接超时时间（秒，前端: connectTimeout）
     */
    private Integer connectTimeout;

    /**
     * Socket超时时间（秒，前端: socketTimeout）
     */
    private Integer socketTimeout;

    /**
     * 是否启用SSL（前端: ssl）
     */
    private Boolean ssl;

    /**
     * 备注（前端: remark）
     */
    private String remark;

    /**
     * 状态（前端: status）- connected, disconnected, error, testing
     */
    private String status;

    /**
     * 创建时间（前端: createTime）
     */
    private String createTime;

    /**
     * 更新时间（前端: updateTime）
     */
    private String updateTime;

    /**
     * 创建人（前端: createBy）
     */
    private String createBy;

    /**
     * 更新人（前端: updateBy）
     */
    private String updateBy;

    /**
     * 数据库版本
     */
    private String version;

    /**
     * 默认端口映射
     */
    public static int getDefaultPort(String type) {
        if (type == null) return 3306;
        return switch (type.toLowerCase()) {
            case "mysql", "mariadb" -> 3306;
            case "postgresql" -> 5432;
            case "oracle" -> 1521;
            case "sqlserver" -> 1433;
            default -> 3306;
        };
    }
}
