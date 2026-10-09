package org.flowengine.common.tenant.handle;

import cn.hutool.core.collection.ListUtil;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.StringValue;
import net.sf.jsqlparser.schema.Column;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.tenant.properties.TenantProperties;

import java.util.List;

/**
 * 自定义租户处理器
 *
 * @author 陈伟华
 */
@Slf4j
@AllArgsConstructor
public class PlusTenantLineHandler implements TenantLineHandler {

    private final TenantProperties tenantProperties;

    /**
     * 取当前租户号，取不到时落到配置的兜底租户。
     *
     * <p>开发时间：2026-10-05，作者：chenweihua</p>
     *
     * <p>此前取不到租户号就返回 NullValue()：条件写成 {@code tenant_code = NULL}
     * 恒不成立，而 INSERT 会真的把 NULL 写进列里，于是数据写进去就再也查不出来。
     * 兜底租户号与初始化数据里的默认租户一致，行为可预期；
     * 多租户部署用环境变量 TENANT_DEFAULT_TENANT_ID 覆盖即可。</p>
     */
    @Override
    public Expression getTenantId() {
        String tenantId = TenantHelper.getTenantId();
        if (StringUtils.isBlank(tenantId)) {
            // 走到这里说明请求没有登录态（开放接口、异步线程等）。
            // 用兜底租户而不是 NULL，保证写入的数据租户号确定、后续能按条件查到。
            String fallback = tenantProperties.getDefaultTenantId();
            log.warn("[Tenant] 当前上下文无登录态，租户条件回落到默认租户: {}", fallback);
            return new StringValue(fallback);
        }
        return new StringValue(tenantId);
    }

    @Override
    public boolean ignoreTable(String tableName) {
        // 判断是否有租户
        if (StringUtils.isNotBlank(TenantHelper.getTenantId())) {
            // 不需要过滤租户的表
            List<String> excludes = tenantProperties.getExcludes();
            // 非业务表
            List<String> tables = ListUtil.toList(
                "gen_table",
                "gen_table_column"
            );
            tables.addAll(excludes);
            return StringUtils.equalsAnyIgnoreCase(tableName, tables.toArray(new String[0]));
        }
        // 开发时间：2026-10-05，作者：chenweihua
        // 无登录态时不再一律放行。放行等于整表不过滤，跨租户数据互相可见；
        // 而 getTenantId() 回落到 NullValue() 时，INSERT 又会把 tenant_code 写成 NULL，
        // 导致数据写得进、查不出来。
        //
        // 但不能对所有表都收紧：sys_carousel、sys_configuration 等门户表虽有 tenant_code 列，
        // 存量数据却全未初始化租户号，一旦开始过滤，首页轮播与站点配置会直接查不到。
        // 因此这里只对显式列入 tenant.strict-tables 的表启用兜底过滤，
        // 该清单当前只含已回填租户号的 filemanager 业务表，其余表行为保持不变。
        if (!isStrictTable(tableName)) {
            return true;
        }
        List<String> tables = ListUtil.toList("gen_table", "gen_table_column");
        List<String> excludes = tenantProperties.getExcludes();
        if (excludes != null) {
            tables.addAll(excludes);
        }
        return StringUtils.equalsAnyIgnoreCase(tableName, tables.toArray(new String[0]));
    }

    /**
     * 判断表是否属于「必须严格按租户隔离」的清单。
     *
     * <p>开发时间：2026-10-05，作者：chenweihua</p>
     *
     * <p>只包含存量数据已完成租户号回填的表。未回填的表若开始过滤会立刻查不到数据，
     * 属于改一处坏一处，故必须由配置显式开启而非默认全开。</p>
     */
    private boolean isStrictTable(String tableName) {
        List<String> strictTables = tenantProperties.getStrictTables();
        return strictTables != null && StringUtils.equalsAnyIgnoreCase(tableName, strictTables.toArray(new String[0]));
    }

    /**
     * 判断是否跳过 INSERT 的租户列处理。
     *
     * <p>开发时间：2026-10-09，作者：chenweihua</p>
     *
     * <p>【关键修复】MP 3.5.x 的 TenantLineInnerInterceptor.processInsert 内部用
     * {@code columns.indexOf(tenantIdColumn)} 查找列，但 columns 是 {@link Column}
     * 对象列表，tenantIdColumn 是 String，两者永远不会 equals，因此 indexOf 永远返回 -1。
     * 若 ignoreInsert 返回 false（接管），拦截器会误判为"列不存在"，于是再添加一次
     * tenant_id，导致 SQL 报错 "字段 tenant_id 被指定多次"。</p>
     *
     * <p>正确做法：INSERT 已含租户列时返回 true（跳过），让拦截器完全不碰该语句。
     * 实体类中已含 tenantId 字段的表，应在 Service 层确保赋值，而不是依赖拦截器覆盖。
     * 未含租户列的 INSERT 返回 false，由拦截器自动追加列与值。</p>
     *
     * @param columns     INSERT 语句的列清单
     * @param tenantIdColumn  租户列名
     * @return 列清单中已含租户列时返回 true（跳过），否则返回 false（由拦截器追加）
     */
    @Override
    public boolean ignoreInsert(List<Column> columns, String tenantIdColumn) {
        if (columns == null || tenantIdColumn == null) {
            return true;
        }
        // true = 跳过（不处理），false = 由拦截器追加
        return columns.stream().anyMatch(column -> StringUtils.equalsIgnoreCase(tenantIdColumn, column.getColumnName()));
    }

}
