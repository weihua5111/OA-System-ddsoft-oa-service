package org.flowengine.common.mybatis.demo;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.demo.DemoModeGuard;
import org.flowengine.common.core.utils.SpringUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.jdbc.core.PreparedStatementSetter;

import javax.sql.DataSource;
import java.util.Collection;
import java.util.List;

/**
 * 带演示模式守卫的 {@link JdbcTemplate}。
 *
 * <p>20261123-chenweihua：为什么要在 JdbcTemplate 这一层再拦一道。
 * 全仓有 57 处直连 JDBC 的写操作（表单动态表数据 {@code FormDataRepository}、
 * avue 数据、超级表单、oa-office 表格值、SQL 编辑器…），它们完全绕过 MyBatis 的插件链，
 * 而「填一张表单就写进 {@code fe_frm_*}」正是演示站最核心的场景。
 * 逐个改 57 个调用点等于把守卫散到几十个业务类，新增写点还会漏；这里覆盖所有经
 * {@code JdbcTemplate} 的写方法，容器里的实例由 {@link DemoModeJdbcTemplatePostProcessor}
 * 统一换成本类，业务代码零改动。
 *
 * <p>只重写「带 SQL 参数」的写方法：{@code update(PreparedStatementCreator)} 这类拿不到 SQL
 * 的重载无法判表，故意不重写（全仓无调用，已逐个核对 57 处直写点）。
 */
@Slf4j
public class DemoModeJdbcTemplate extends JdbcTemplate {

    private final DemoModeGuard demoModeGuard;

    public DemoModeJdbcTemplate(DataSource dataSource, DemoModeGuard demoModeGuard) {
        super(dataSource);
        this.demoModeGuard = demoModeGuard;
    }

    /** 把调用点自己 new 出来的 JdbcTemplate 换成受守卫版本（守卫 Bean 从这里统一取）。 */
    public static JdbcTemplate wrap(DataSource dataSource) {
        DemoModeGuard guard = lookupGuard();
        return guard == null ? new JdbcTemplate(dataSource) : new DemoModeJdbcTemplate(dataSource, guard);
    }

    /** 替换 Bean 时保留原实例的语句级设置，避免换壳后行为漂移。 */
    public static JdbcTemplate wrap(JdbcTemplate source) {
        DataSource dataSource = source.getDataSource();
        DemoModeGuard guard = dataSource == null ? null : lookupGuard();
        if (guard == null) {
            return source;
        }
        DemoModeJdbcTemplate guarded = new DemoModeJdbcTemplate(dataSource, guard);
        guarded.setFetchSize(source.getFetchSize());
        guarded.setMaxRows(source.getMaxRows());
        guarded.setQueryTimeout(source.getQueryTimeout());
        guarded.setIgnoreWarnings(source.isIgnoreWarnings());
        return guarded;
    }

    private static DemoModeGuard lookupGuard() {
        try {
            return SpringUtils.getBeanFactory().getBeanProvider(DemoModeGuard.class).getIfAvailable();
        } catch (Exception e) {
            // 单测或无 Spring 上下文的场景：没有守卫 Bean 就按原样使用，不阻断调用方
            log.debug("[DemoMode] 未取到 DemoModeGuard Bean，JdbcTemplate 保持原行为: {}", e.getMessage());
            return null;
        }
    }

    private void check(String sql) {
        if (demoModeGuard != null) {
            demoModeGuard.checkWrite(sql, "jdbc");
        }
    }

    @Override
    public void execute(String sql) throws DataAccessException {
        check(sql);
        super.execute(sql);
    }

    @Override
    public <T> T execute(String sql, PreparedStatementCallback<T> action) throws DataAccessException {
        check(sql);
        return super.execute(sql, action);
    }

    @Override
    public int update(String sql) throws DataAccessException {
        check(sql);
        return super.update(sql);
    }

    @Override
    public int update(String sql, Object... args) throws DataAccessException {
        check(sql);
        return super.update(sql, args);
    }

    @Override
    public int update(String sql, Object[] args, int[] argTypes) throws DataAccessException {
        check(sql);
        return super.update(sql, args, argTypes);
    }

    @Override
    public int update(String sql, PreparedStatementSetter pss) throws DataAccessException {
        check(sql);
        return super.update(sql, pss);
    }

    @Override
    public int[] batchUpdate(String... sql) throws DataAccessException {
        if (sql != null) {
            for (String item : sql) {
                check(item);
            }
        }
        return super.batchUpdate(sql);
    }

    @Override
    public int[] batchUpdate(String sql, BatchPreparedStatementSetter pss) throws DataAccessException {
        check(sql);
        return super.batchUpdate(sql, pss);
    }

    @Override
    public int[] batchUpdate(String sql, List<? extends Object[]> batchArgs) throws DataAccessException {
        check(sql);
        return super.batchUpdate(sql, batchArgs);
    }

    @Override
    public int[] batchUpdate(String sql, List<? extends Object[]> batchArgs, int[] argTypes) throws DataAccessException {
        check(sql);
        return super.batchUpdate(sql, batchArgs, argTypes);
    }

    @Override
    public <T> int[][] batchUpdate(String sql, Collection<T> batchArgs, int batchSize,
                                   ParameterizedPreparedStatementSetter<T> pss) throws DataAccessException {
        check(sql);
        return super.batchUpdate(sql, batchArgs, batchSize, pss);
    }
}
