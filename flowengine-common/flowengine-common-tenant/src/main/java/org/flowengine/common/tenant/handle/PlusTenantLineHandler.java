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

    /** 表单物理表统一前缀（与 FormTableManagerService.TABLE_PREFIX 保持一致） */
    private static final String FORM_DATA_TABLE_PREFIX = "fe_frm_";

    /**
     * fe_frm_* 中的元数据表前缀黑名单。
     * 这些表走 MyBatis-Plus、有正常的 tenant_id varchar(20)，必须保留租户隔离；
     * 只有 fe_frm_&lt;formKey&gt;_v&lt;n&gt; 形态的数据表才豁免。
     */
    private static final List<String> FRM_META_TABLE_PREFIXES = List.of(
        "fe_frm_physical_table",
        "fe_frm_field_meta",
        "fe_frm_sub_table",
        "fe_frm_ddl_log",
        "fe_frm_migration_log",
        "fe_frm_index_meta",
        "fe_frm_field_rename"
    );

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
        // 20261013-新增：表单动态物理表前缀豁免（必须在所有分支之前判断）。
        //
        // 【为什么必须前缀豁免，不能靠 yml 的 tenant.excludes】
        // 动态表名是运行期生成的（fe_frm_<formKey>_v<n>），而 application.yml 的
        // tenant.excludes 是启动期静态清单。原理上就穷举不到 —— 表是用户保存表单时
        // 才建出来的，配置文件里不可能预先列出。
        // 前车之鉴：fe_rsv_* 系列因此漏配，导致 51 张表全部 500。
        //
        // 【为什么必须豁免而不是过滤】
        // 动态表的读写走 JdbcTemplate + 字段白名单（FormDataRepository），
        // 本就不经过 MP 租户拦截器链；而一旦将来有代码路径让这些表进入 MP 视野，
        // 拦截器会注入 StringValue('000000')，与历史 bigint 类型冲突
        // （invalid input syntax for type bigint）。
        // 20261129 P0-4：租户隔离不再依赖 form_key + dept_id 的间接保证，
        // 所有访问 fe_frm_* 的 JdbcTemplate 路径必须在 SQL 中显式带 tenant_id 谓词，
        // 并在写入时落库 tenant_id（见 FormDataRepository / AvueDataService /
        // FormDataReportService / FormDataFieldLineageService）。新增动态表访问路径时
        // 必须同步补租户条件，不能依赖本拦截器兜底。
        if (isFormDataTable(tableName)) {
            return true;
        }

        // 20261018-chenweihua-安全整改（M-8）：取消「无登录态时按表逐个放行」的 fail-open。
        //
        // 【原行为与它的代价】
        // 原实现分两条路：有登录态走 tenant.excludes；无登录态则只对 tenant.strict-tables
        // 里的 9 张表走 excludes，其余整表不过滤。也就是「没有登录态 = 看到所有租户的数据」。
        // 而该分支的日志是 debug 级，生产环境默认不输出，等于这条放行既没有声音也没有闸门。
        //
        // 【为什么现在可以无条件收紧 —— 实测依据】
        // 2026-10-18 在 dev 库逐表普查：带 tenant_id 列的表共 693 张，其中有数据的 169 张。
        //   · 168 张的全部行 tenant_id 都已是 '000000'（与 default-tenant-id 一致）；
        //   · 仅 fe_form_market 例外（4 行，且 tenant_id 未回填），它是表单模板市场，
        //     属于全局共享内容，已在 application.yml 的 tenant.excludes 中显式登记。
        // 换句话说，按 '000000' 过滤与原先的整表放行对现存数据是等价结果，
        // 差别只体现在「别的租户写进来的新数据不再对匿名请求可见」——这正是收紧的目的。
        //
        // 【此后新增表的约定】
        // 新表上线前先回填 tenant_id，再（如果确实需要匿名可见）登记进 tenant.excludes。
        // 既没回填又没登记的表，匿名读将只能看到 default-tenant 的数据；
        // 这个变化会在下面的 WARN 日志里显式点名，不会静默发生。
        List<String> tables = ListUtil.toList("gen_table", "gen_table_column");
        List<String> excludes = tenantProperties.getExcludes();
        if (excludes != null) {
            tables.addAll(excludes);
        }
        boolean ignored = StringUtils.equalsAnyIgnoreCase(tableName, tables.toArray(new String[0]));
        if (!ignored && StringUtils.isBlank(TenantHelper.getTenantId())) {
            // 提到 warn：生产默认会输出。表名直接写进日志，门户页查不到数据时能一眼定位。
            log.warn("[Tenant] 无登录态访问表 {}，已按默认租户 {} 过滤；若该表本应全局共享，请回填 tenant_id 后登记到 tenant.excludes",
                    tableName, tenantProperties.getDefaultTenantId());
        }
        return ignored;
    }

    /**
     * 判断是否为表单动态物理数据表。
     *
     * <p>开发时间：2026-10-13，作者：chenweihua</p>
     *
     * <p>识别规则：表名以 {@code fe_frm_} 开头但<b>不是</b> fe_frm_ 元数据表。
     * 元数据表（fe_frm_physical_table / fe_frm_field_meta / fe_frm_sub_table /
     * fe_frm_ddl_log / fe_frm_migration_log）走MP，有正常的 tenant_id varchar(20)，
     * 应当参与租户隔离；只有 {@code fe_frm_<formKey>_v<n>} 形态的数据表才豁免。</p>
     *
     * <p>不能简单地 startsWith("fe_frm_") 就全部放行——那等于把元数据表的租户隔离
     * 也关掉了，属于权限事故。这里用「白名单式排除」精确只放过数据表。</p>
     */
    private boolean isFormDataTable(String tableName) {
        if (StringUtils.isBlank(tableName)) {
            return false;
        }
        String lower = tableName.toLowerCase();
        if (!lower.startsWith(FORM_DATA_TABLE_PREFIX)) {
            return false;
        }
        // 元数据表前缀黑名单：这些是普通业务表，必须保留租户过滤
        for (String meta : FRM_META_TABLE_PREFIXES) {
            if (lower.startsWith(meta)) {
                return false;
            }
        }
        return true;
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
