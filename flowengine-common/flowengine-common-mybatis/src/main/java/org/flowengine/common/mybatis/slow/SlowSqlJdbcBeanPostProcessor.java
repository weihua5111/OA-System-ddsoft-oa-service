package org.flowengine.common.mybatis.slow;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.config.BeanPostProcessor;

import javax.sql.DataSource;

/**
 * 20261219-chenweihua 给容器里的 {@link DataSource} Bean 挂上裸 JDBC 慢 SQL 采集代理。
 *
 * <p>：用 BeanPostProcessor 而不是在配置类里声明 DataSource，保证所有 DataSource（含动态数据源、
 * 业务自建池）都被覆盖且业务代码零改动。
 *
 * <p><b>失败绝不阻断启动</b>：代理创建/挂载过程出现任何异常时回退成原始 DataSource 并打 warn 日志，
 * 慢 SQL 采集属旁路观测，不能因为它让应用起不来。
 */
@Slf4j
public class SlowSqlJdbcBeanPostProcessor implements BeanPostProcessor {

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (!(bean instanceof DataSource dataSource) || SlowSqlJdbcDataSourceProxy.isWrapped(dataSource)) {
            return bean;
        }
        try {
            DataSource wrapped = SlowSqlJdbcDataSourceProxy.wrap(dataSource);
            if (wrapped != dataSource) {
                log.info("[慢SQL] DataSource「{}」已挂上裸 JDBC 采集代理（原始类型={}）",
                        beanName, dataSource.getClass().getSimpleName());
            }
            return wrapped;
        } catch (Throwable t) {
            log.warn("[慢SQL] 为 DataSource「{}」挂载裸 JDBC 采集代理失败，回退为原始 DataSource（不影响启动）: {}",
                    beanName, t.getMessage(), t);
            return bean;
        }
    }
}
