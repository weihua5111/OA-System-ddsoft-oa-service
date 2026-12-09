package org.flowengine.database.security;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.database.domain.dto.ColumnDefineDTO;

import java.util.List;

/**
 * 动态建表的租户列注入。
 *
 * <p>为什么独立成类：租户列口径此前散在三处（表单建表链路、TenantColumnBootstrap、
 * 以及 DBA 建表工具），各自硬编码 {@code VARCHAR(20) NOT NULL DEFAULT '000000'}。
 * 收在一处后，改口径只需改这里，且 DBA 建表工具的类体量不会因这段逻辑继续膨胀。
 *
 * <p>为什么必须强制注入而不是指望调用方记得加：{@code PlusTenantLineHandler} 对未列入
 * excludes 的表一律拼 {@code tenant_id} 条件。表里没有这一列，查询会在运行期报
 * 「column tenant_id does not exist」；而把表加进 excludes 绕过检查，等于让这张表
 * 对所有租户可见 —— 那是越权，不是隔离。
 */
@Slf4j
public final class TenantColumnDdl {

    /** 租户列名，与表单建表链路及 TenantColumnBootstrap 一致。 */
    public static final String COLUMN = "tenant_id";

    /**
     * 列定义。与 {@code FormSubTableManagerService} 和 {@code TenantColumnBootstrap.COLUMN_DEF}
     * 同口径；改这里必须同步那两处，否则同一库里动态表的租户语义会分叉。
     */
    private static final String COLUMN_TYPE = "VARCHAR(20) NOT NULL DEFAULT '";

    /** 读不到配置时的内置兜底，与 tenant.default-tenant-id 的默认值同源。 */
    private static final String FALLBACK_TENANT_ID = "000000";

    private TenantColumnDdl() {
    }

    /**
     * 校验用户没有自行声明租户列。
     *
     * <p>拒绝而不是静默跳过：用户自定义的类型或默认值一旦与拦截器预期不符，
     * 故障要等到跨租户查询时才暴露，排查成本远高于建表时就报错。
     */
    public static void rejectUserDeclared(List<ColumnDefineDTO> columns) {
        for (ColumnDefineDTO col : columns) {
            if (COLUMN.equalsIgnoreCase(col.getColumnName())) {
                throw new ServiceException("列名 " + COLUMN + " 为租户保留列，"
                        + "由建表链路自动注入，请勿在列定义中自行声明");
            }
        }
    }

    /**
     * 生成追加到列定义末尾的租户列 DDL 片段（含前导逗号与换行）。
     *
     * <p>缺省租户号从 {@code tenant.default-tenant-id} 读，与 {@code TenantHelper} 同一个键，
     * 不再新增硬编码副本。必须兜住异常与空值：把 null 拼进 DEFAULT 会直接语法错误，
     * 拼成空串会让新表默认租户与拦截器查询值不一致，表现为「数据写进去查不出来」。
     */
    public static String appendFragment() {
        return ",\n  " + IdentifierValidator.quote(COLUMN) + " " + COLUMN_TYPE
                + resolveDefaultTenantId() + "'";
    }

    private static String resolveDefaultTenantId() {
        try {
            String v = SpringUtils.getProperty("tenant.default-tenant-id", FALLBACK_TENANT_ID);
            return (v == null || v.isBlank()) ? FALLBACK_TENANT_ID : v;
        } catch (Exception e) {
            // 无 Spring 上下文（单测、启动早期）时 Hutool 实现可能抛错或返回 null
            log.warn("[建表] 读取 tenant.default-tenant-id 失败，使用内置兜底 {}: {}",
                    FALLBACK_TENANT_ID, e.getMessage());
            return FALLBACK_TENANT_ID;
        }
    }
}
