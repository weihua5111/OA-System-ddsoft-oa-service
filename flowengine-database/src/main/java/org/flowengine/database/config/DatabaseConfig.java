package org.flowengine.database.config;

import org.flowengine.common.mybatis.namegenerator.FullyQualifiedBeanNameGenerator;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * 数据库管理模块配置
 *
 * @author 陈伟华
 */
@Configuration
@MapperScan(value = "org.flowengine.database.mapper", nameGenerator = FullyQualifiedBeanNameGenerator.class)
public class DatabaseConfig {

    /**
     * 20261013-chenweihua: 数据编辑审计专用的 JdbcTemplate。
     *
     * <p><b>🔴 为什么单独定义一个而不是复用默认 JdbcTemplate</b>：
     * 审计写入必须与被操作的业务连接<b>物理隔离</b>。批量更新失败时要整批回滚，
     * 若审计与业务共享连接/事务，回滚会把审计记录一并抹掉 ——
     * 而「谁试图改了什么但没改成」恰恰是最需要留痕的信息。</p>
     *
     * <p>本Bean 使用 Spring 容器里的默认数据源（主库），
     * 与 {@code DynamicDataSourceRegistry} 里按连接 ID 动态创建的业务数据源互不影响。</p>
     *
     * <p>⚠️ 标记为 {@code @Primary=false}（默认）并用限定名注入，
     * 避免与容器里可能存在的其他 JdbcTemplate Bean 冲突。</p>
     */
    @Bean("auditJdbcTemplate")
    public JdbcTemplate auditJdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }
}
