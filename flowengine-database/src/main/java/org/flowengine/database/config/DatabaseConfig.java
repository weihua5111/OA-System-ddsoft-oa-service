package org.flowengine.database.config;

import org.flowengine.common.core.factory.YmlPropertySourceFactory;
import org.flowengine.common.mybatis.namegenerator.FullyQualifiedBeanNameGenerator;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * 数据库管理模块配置
 *
 * <p>20261013-chenweihua: 本类挂载 {@code @PropertySource} 有两个必要原因，
 * 不是随手加的装饰：</p>
 * <ol>
 *   <li><b>让 application-database.yml 真正生效</b>。Spring Boot 默认只加载
 *       {@code application.yml} 与 {@code application-{profile}.yml}，
 *       模块自带的 {@code application-database.yml} <b>不会被自动读取</b> ——
 *       全项目此前没有任何 {@code spring.config.import} 或 {@code @PropertySource}
 *       引用它。结果是文件里所有配置项都在走 {@code @Value} 的默认值：
 *       <b>改文件不起任何作用</b>。这比「配置没写」更坏，因为读代码的人会以为
 *       自己改过了。</li>
 *   <li><b>与项目既有做法保持一致</b>。{@code common-mybatis.yml}、
 *       {@code common-satoken.yml} 都是用
 *       {@code @PropertySource + YmlPropertySourceFactory} 加载的
 *       （见 {@code MybatisPlusConfig}），这里沿用同一范式，不引入第二种机制。</li>
 * </ol>
 *
 * <p><b>为什么用 {@code @PropertySource} 而不是 {@code spring.config.import}</b>：
 * {@code @PropertySource} 加载的属性源优先级<b>低于</b> profile 专属文件，
 * 因此 {@code application-dev.yml} 里的
 * {@code database.encrypt.allow-default-key: true} 仍能覆盖此文件里的
 * {@code false}（本地降级），而生产不动配置就保持 fail-fast。这个覆盖关系
 * 是我们要的，用 {@code spring.config.import} 反而要额外确认优先级。</p>
 *
 * <p>⚠️ <b>已评估的影响面</b>：该文件当前只有 3 个键被代码真实读取
 * （{@code database.encrypt.key}、{@code database.encrypt.allow-default-key}、
 * {@code database.sql.allow-destructive-ddl}），且这三个键在文件里的值
 * 与 {@code @Value} 的默认值<b>完全一致</b>（空 / false / false）。
 * 因此加载它<b>不改变任何现有行为</b>，只是让后续修改能真正生效。
 * 文件里其余键（{@code max-rows}、{@code query-timeout}、{@code read-only.*} 等）
 * 目前无人读取，属「配置先行」，加载它们不产生副作用。</p>
 *
 * @author 陈伟华
 */
@Configuration
@MapperScan(value = "org.flowengine.database.mapper", nameGenerator = FullyQualifiedBeanNameGenerator.class)
@PropertySource(
        value = "classpath:application-database.yml",
        factory = YmlPropertySourceFactory.class)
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
