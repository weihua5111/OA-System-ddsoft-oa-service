package org.flowengine.database.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import org.flowengine.database.domain.entity.DatabaseConnection;

import java.io.Serial;
import java.io.Serializable;

/**
 * SQL执行请求BO
 *
 * @author 陈伟华
 */
@Data
public class SqlExecuteBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 连接ID
     */
    @NotNull(message = "连接ID不能为空")
    private Long connectionId;

    /**
     * SQL语句
     */
    @NotBlank(message = "SQL语句不能为空")
    private String sql;

    /**
     * 最大返回行数 (默认1000)
     *
     * @deprecated 20261013-chenweihua: 已被 {@link #pageSize} 取代。保留仅为兼容旧前端，
     * service 层会优先用 pageSize，为空时回退到本字段。
     */
    @Deprecated
    private Integer maxRows = 1000;

    // ==================== 20261013-chenweihua: 分页与超时 ====================

    /**
     * 页码，从 1 开始
     *
     * <p>20261013-chenweihua: 原实现无分页，结果集全量进内存。新增此字段后，
     * service 层用 {@code setMaxRows(offset + pageSize)} 让驱动只取需要的行。</p>
     */
    private Integer pageNum;

    /**
     * 每页条数
     *
     * <p>20261013-chenweihua: 为空取默认 100；service 层夹在 [1, 1000] 内，
     * 防止前端传 {@code pageSize=1000000} 绕过硬上限。</p>
     */
    private Integer pageSize;

    /**
     * 超时秒数
     *
     * <p>20261013-chenweihua: 为空时取连接配置，再为空取默认 30 秒。</p>
     */
    private Integer timeoutSeconds;


    /**
     * 执行类型: QUERY-查询, DML-增删改, DDL-表结构
     */
    private String executeType;

    /**
     * 是否只读模式 (只允许SELECT)
     */
    private Boolean readOnly = false;

    /**
     * 是否格式化SQL
     */
    private Boolean formatSql = false;

    /**
     * SQL执行类型枚举
     */
    public enum SqlExecuteType {
        QUERY("QUERY", "查询"),
        DML("DML", "数据操作"),
        DDL("DDL", "表结构操作");

        private final String code;
        private final String desc;

        SqlExecuteType(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public String getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }

        public static SqlExecuteType fromSql(String sql) {
            if (sql == null || sql.isBlank()) {
                return QUERY;
            }
            String upperSql = sql.trim().toUpperCase();
            if (upperSql.startsWith("SELECT")) {
                return QUERY;
            } else if (upperSql.startsWith("CREATE") || upperSql.startsWith("ALTER") ||
                       upperSql.startsWith("DROP") || upperSql.startsWith("TRUNCATE") ||
                       upperSql.startsWith("RENAME")) {
                return DDL;
            }
            return DML;
        }
    }
}
