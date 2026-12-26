package org.flowengine.common.mybatis.config;

import cn.hutool.core.net.NetUtil;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.core.handlers.PostInitTableInfoHandler;
import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.session.SqlSessionFactory;
import org.flowengine.common.core.factory.YmlPropertySourceFactory;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.mybatis.aspect.DataPermissionPointcutAdvisor;
import org.flowengine.common.mybatis.aspect.ScheduledDataSourceAdvisor;
import org.flowengine.common.mybatis.handler.InjectionMetaObjectHandler;
import org.flowengine.common.mybatis.handler.JsonObjectListTypeHandler;
import org.flowengine.common.mybatis.handler.JsonStringListTypeHandler;
import org.flowengine.common.mybatis.handler.MybatisExceptionHandler;
import org.flowengine.common.mybatis.handler.PlusPostInitTableInfoHandler;
import org.flowengine.common.mybatis.interceptor.PlusDataPermissionInterceptor;
import org.flowengine.common.core.demo.DemoModeGuard;
import org.flowengine.common.mybatis.demo.DemoModeJdbcTemplatePostProcessor;
import org.flowengine.common.mybatis.demo.DemoWriteGuardInterceptor;
import org.flowengine.common.mybatis.slow.SlowSqlInterceptor;
import org.flowengine.common.mybatis.slow.SlowSqlStatementInterceptor;
import org.flowengine.common.mybatis.namegenerator.FullyQualifiedBeanNameGenerator;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.annotation.Role;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.interceptor.TransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;

import javax.sql.DataSource;
import java.io.IOException;

/**
 * mybatis-plus配置类
 * <p>
 * Spring Boot 4 + MyBatis-Plus 3.5.17 适配说明：
 * <ul>
 *   <li>{@code MybatisSqlSessionFactoryBean} 已在 3.5.13+ 移除，改用 MyBatis-Spring 4.0 的 {@link SqlSessionFactoryBean}</li>
 *   <li>MyBatis-Plus 特性（{@link MybatisPlusInterceptor}、{@link com.baomidou.mybatisplus.core.config.GlobalConfig}）通过显式配置 {@link MybatisConfiguration} 注入</li>
 *   <li>Spring 7.0 的 {@code ProxyTransactionManagementConfiguration} 使用 {@code proxyBeanMethods=false}，
 *       必须在容器中显式声明 {@link DataSourceTransactionManager} 与 {@link TransactionInterceptor} 两个 Bean，
 *       以满足 {@code transactionAdvisor(...)} 的依赖注入，并使 {@code @Transactional} 生效</li>
 * </ul>
 *
 */
@Slf4j
@Configuration
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
@EnableTransactionManagement(proxyTargetClass = true)
@MapperScan(value = {"org.flowengine.**.mapper", "org.flowengine.**.mapper", "org.flowengine.**.readmodel"},
        nameGenerator = FullyQualifiedBeanNameGenerator.class)
@ComponentScan(basePackages = "org.flowengine.common.mybatis")
@PropertySource(value = "classpath:common-mybatis.yml", factory = YmlPropertySourceFactory.class)
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        registerTenantLineInterceptor(interceptor);
        interceptor.addInnerInterceptor(dataPermissionInterceptor());
        interceptor.addInnerInterceptor(paginationInnerInterceptor());
        interceptor.addInnerInterceptor(optimisticLockerInnerInterceptor());
        return interceptor;
    }

    /**
     * 把租户拦截器挂到插件链上
     *
     * <p>：取不到拦截器时必须 fail-fast，不能吞掉。
     * TenantConfig 上带 {@code @ConditionalOnProperty("tenant.enable", havingValue = "true")}，
     * 配置写着启用多租户却没挂上插件时，若静默跳过，应用照常启动、全站功能照常可用，
     * 唯独租户隔离整个不生效：所有跨租户的读写全部放行，且启动日志里没有任何线索。
     * 这类故障在测试环境（单租户）永远看不出来，等到生产多租户才暴露。
     * 因此这里按 {@code tenant.enable} 的实际取值分两种处置：声明启用就抛异常让启动失败。</p>
     */
    private void registerTenantLineInterceptor(MybatisPlusInterceptor interceptor) {
        // 与 @ConditionalOnProperty 的判定口径保持一致：字面量 equalsIgnoreCase("true")
        boolean tenantEnabled = "true".equalsIgnoreCase(SpringUtils.getProperty("tenant.enable"));
        try {
            TenantLineInnerInterceptor tenant = SpringUtils.getBean(TenantLineInnerInterceptor.class);
            interceptor.addInnerInterceptor(tenant);
            log.info("[MyBatis] 租户拦截器已注册（tenant.enable={}）", tenantEnabled);
        } catch (BeansException e) {
            if (tenantEnabled) {
                log.error("[MyBatis] tenant.enable=true 但未取到 TenantLineInnerInterceptor，租户隔离未挂载", e);
                throw new IllegalStateException(
                    "tenant.enable=true 但 TenantLineInnerInterceptor 未注册，租户隔离未生效，拒绝启动", e);
            }
            log.info("[MyBatis] tenant.enable 未开启，跳过租户拦截器注册", e);
        }
    }

    /**
     * SqlSessionFactory Bean
     * <p>
     * 排除 MybatisPlusAutoConfiguration 后手动提供，结合 @MapperScan(nameGenerator) 彻底解决同名 Mapper Bean 冲突。
     * <p>
     * 使用 MyBatis-Spring 4.0 的 {@link SqlSessionFactoryBean}，配合 {@link MybatisConfiguration} 启用 MyBatis-Plus。
     *
     * @param dataSource 数据源
     * @return SqlSessionFactory 实例
     * @throws Exception 创建失败时抛出
     */
    @Bean
    public SqlSessionFactory sqlSessionFactory(DataSource dataSource, IdentifierGenerator identifierGenerator,
            org.springframework.beans.factory.ObjectProvider<MetaObjectHandler> metaObjectHandlerProvider,
            ObjectProvider<DemoModeGuard> demoModeGuardProvider) throws Exception {
        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);

        // 使用 MyBatis-Plus 的 Configuration 子类（启用 MP 的 BaseMapper 等能力）
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        factoryBean.setConfiguration(configuration);

        // 注册 MyBatis-Plus 拦截器链（多租户/数据权限/分页/乐观锁）
        // 慢 SQL 采集拦截器挂在插件链上（未注册实现时零成本短路），
        // 只记耗时不改 SQL —— 与分页/租户插件同处 Executor 层，属纯旁路观测。
        // StatementHandler 层只计 JDBC 语句本身的执行耗时，
        // Executor 层再以此为准，避免把拿连接/线程调度算成「SQL 慢」。
        //
        // 演示模式写拦截挂在 Executor 层，与 MP 插件链并列。
        // 用 ObjectProvider 而不是强制依赖：单测/窄上下文里没有 DemoModeGuard Bean 时保持原行为，
        // 真实应用里该 Bean 由 common-core 的 @Component 扫描注册。
        DemoModeGuard demoModeGuard = demoModeGuardProvider.getIfAvailable();
        java.util.List<org.apache.ibatis.plugin.Interceptor> plugins = new java.util.ArrayList<>();
        plugins.add(mybatisPlusInterceptor());
        plugins.add(new SlowSqlInterceptor());
        plugins.add(new SlowSqlStatementInterceptor());
        if (demoModeGuard == null) {
            log.warn("[DemoMode] 未装配 DemoModeGuard Bean，演示模式写拦截不生效");
        } else {
            plugins.add(new DemoWriteGuardInterceptor(demoModeGuard));
        }
        // GS-02 WP-6 故障注入 DB 拦截器：按 bean 名懒查（common-mybatis 不反向依赖 system 模块）。
        // 未装配（默认配置/窄上下文）时插件链与改动前完全一致。
        try {
            Object faultDb = SpringUtils.getBean("faultDbInterceptor");
            if (faultDb instanceof org.apache.ibatis.plugin.Interceptor fi) {
                plugins.add(fi);
            }
        } catch (RuntimeException e) {
            log.debug("[MyBatis] faultDbInterceptor 未装配，故障注入 DB 拦截不生效");
        }
        factoryBean.setPlugins(plugins.toArray(new org.apache.ibatis.plugin.Interceptor[0]));

        // 注册 Mapper XML 文件位置
        factoryBean.setMapperLocations(resolveMapperLocations());

        // 显式注册 JSON List TypeHandler：解决 QuestionVO.tagList 等字段映射时
        // MyBatis 找不到 List<Type> 处理器的历史问题（com.baomidou.mybatisplus-spring-boot
        // 默认不扫描 org.flowengine.* 包内的 TypeHandler）。
        // - JsonStringListTypeHandler：List<String>
        // - JsonObjectListTypeHandler：List<Object> / List<Map> 兜底
        factoryBean.setTypeHandlers(new JsonStringListTypeHandler(), new JsonObjectListTypeHandler());

        SqlSessionFactory sqlSessionFactory = factoryBean.getObject();
        org.apache.ibatis.session.Configuration cfg = sqlSessionFactory.getConfiguration();
        // 启动自检：插件链是"配了但没挂上"的高发区（尤其手工装配 SqlSessionFactory 时），
        // 一行日志换掉一次线上排障。
        log.info("[MyBatis] 插件链：{}", cfg.getInterceptors().stream()
                .map(i -> i.getClass().getSimpleName()).toList());

        // 用反射拿到静态 GLOBAL_CONFIG map
        @SuppressWarnings("unchecked")
        java.util.Map<String, com.baomidou.mybatisplus.core.config.GlobalConfig> globalConfigMap;
        try {
            java.lang.reflect.Field globalConfigMapField = com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils.class
                    .getDeclaredField("GLOBAL_CONFIG");
            globalConfigMapField.setAccessible(true);
            globalConfigMap = (java.util.Map<String, com.baomidou.mybatisplus.core.config.GlobalConfig>) globalConfigMapField.get(null);
        } catch (Exception e) {
            globalConfigMap = null;
        }

        // 计算 key
        String key = Integer.toHexString(cfg.hashCode());

        // 如果 identifierGenerator Bean 没注入，兜底 new 一个
        com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator realIdentifierGenerator = identifierGenerator;
        if (realIdentifierGenerator == null) {
            realIdentifierGenerator = new com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator();
        }

        com.baomidou.mybatisplus.core.config.GlobalConfig globalConfig = null;
        if (globalConfigMap != null) {
            globalConfig = globalConfigMap.get(key);

            if (globalConfig == null) {
                // map 里没有 → 新建一个，但必须同时配置 dbConfig，否则 initTableName 会 NPE
                globalConfig = new com.baomidou.mybatisplus.core.config.GlobalConfig();
                com.baomidou.mybatisplus.core.config.GlobalConfig.DbConfig dbConfig =
                        new com.baomidou.mybatisplus.core.config.GlobalConfig.DbConfig();
                dbConfig.setIdType(com.baomidou.mybatisplus.annotation.IdType.ASSIGN_ID);
                dbConfig.setLogicDeleteValue("1");
                dbConfig.setLogicNotDeleteValue("0");
                dbConfig.setInsertStrategy(com.baomidou.mybatisplus.annotation.FieldStrategy.NOT_NULL);
                dbConfig.setUpdateStrategy(com.baomidou.mybatisplus.annotation.FieldStrategy.NOT_NULL);
                dbConfig.setWhereStrategy(com.baomidou.mybatisplus.annotation.FieldStrategy.NOT_NULL);
                globalConfig.setDbConfig(dbConfig);
            } else if (globalConfig.getDbConfig() == null) {
                // map 里有 GlobalConfig 但 dbConfig 丢失 → 补齐 dbConfig
                com.baomidou.mybatisplus.core.config.GlobalConfig.DbConfig dbConfig =
                        new com.baomidou.mybatisplus.core.config.GlobalConfig.DbConfig();
                dbConfig.setIdType(com.baomidou.mybatisplus.annotation.IdType.ASSIGN_ID);
                dbConfig.setLogicDeleteValue("1");
                dbConfig.setLogicNotDeleteValue("0");
                dbConfig.setInsertStrategy(com.baomidou.mybatisplus.annotation.FieldStrategy.NOT_NULL);
                dbConfig.setUpdateStrategy(com.baomidou.mybatisplus.annotation.FieldStrategy.NOT_NULL);
                dbConfig.setWhereStrategy(com.baomidou.mybatisplus.annotation.FieldStrategy.NOT_NULL);
                globalConfig.setDbConfig(dbConfig);
            }
            // 只设 identifierGenerator，保留原有 dbConfig（关键修复！）
            globalConfig.setIdentifierGenerator(realIdentifierGenerator);
            // 20261019 修复：本类排除了 MybatisPlusAutoConfiguration 手动装配 SqlSessionFactory，
            // 但漏了把 MetaObjectHandler 挂进 GlobalConfig——Bean 在容器里却从未被 MP 调用，
            // 全库 @TableField(fill=...) 审计字段（createTime/updateTime/createBy 等）
            // 都以显式 NULL 写入，连列默认值都被跳过。此处补挂接。
            MetaObjectHandler metaObjectHandler = metaObjectHandlerProvider.getIfAvailable();
            if (metaObjectHandler != null) {
                globalConfig.setMetaObjectHandler(metaObjectHandler);
                log.info("[MyBatis] MetaObjectHandler 已挂载：{}（审计字段自动填充恢复）",
                        metaObjectHandler.getClass().getSimpleName());
            } else {
                log.warn("[MyBatis] 容器中无 MetaObjectHandler Bean，审计字段自动填充不会生效");
            }
            globalConfigMap.put(key, globalConfig);
        }

        // 把 SqlSessionFactory 回填给 MP 的 GlobalConfig。
        // MyBatis-Plus 原本是在自带的 MybatisSqlSessionFactoryBean 里做 globalConfig.setSqlSessionFactory(...)，
        // 本项目为了接管 Mapper 命名冲突改用 MyBatis-Spring 的原生 SqlSessionFactoryBean 手工装配，
        // 这一步就没人做了 —— GlobalConfig.sqlSessionFactory 始终为 null。
        // 后果不是「批量写得慢一点」，而是所有走批量通道的写操作在运行期直接崩：
        //   Db.updateBatchById / Db.saveBatch / Db.saveOrUpdateBatch
        //   BaseMapperPlus.updateBatchById / insertBatch / insertOrUpdateBatch
        //   BaseMapper.updateById(Collection)
        // 它们最终都走 SqlHelper.sqlSession(entityClass) → GlobalConfigUtils.currentSessionFactory(entityClass)
        // → factory 为 null → SqlSessionUtils.getSqlSession(null) → NPE（sessionFactory is null）。
        // 编译期、启动期、单元测试全都发现不了，只有真的执行批量写才炸；
        // 且炸的是「批量编辑客户」这类已在用的功能，不是新增代码。
        //
        // 为什么要放在 globalConfigMap.put 之后：GlobalConfigUtils.getGlobalConfig(cfg) 内部是 computeIfAbsent，
        // 先调用会新建一份默认 GlobalConfig，随后上面的 put 会把它整个覆盖掉、回填就丢了。
        // getGlobalConfig 的 key 是 Integer.toHexString(configuration.hashCode())；
        // Configuration 没有覆写 hashCode（走身份哈希），同一实例的 key 稳定，能和上面的 put 命中同一份。
        com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils
                .getGlobalConfig(cfg)
                .setSqlSessionFactory(sqlSessionFactory);

        return sqlSessionFactory;
    }

    /**
     * 解析 MyBatis Mapper XML 文件路径
     */
    private Resource[] resolveMapperLocations() {
        try {
            ResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            java.util.List<Resource> resources = new java.util.ArrayList<>();

            // 收集所有 Mapper XML 文件
            java.util.Collections.addAll(resources, resolver.getResources("classpath*:mapper/**/*.xml"));
            // flowengine 模块统一扫描
            java.util.Collections.addAll(resources, resolver.getResources("classpath*:org/flowengine/**/mapper/**/*.xml"));

            return resources.toArray(new Resource[0]);
        } catch (IOException e) {
            log.error("解析 Mapper XML 路径失败", e);
            return new Resource[0];
        }
    }

    /**
     * DataSourceTransactionManager Bean
     * <p>
     * Spring Boot 4 下必须显式声明 {@link PlatformTransactionManager}，{@code @EnableTransactionManagement}
     * 不会自动创建。
     *
     * @param dataSource 数据源（与 SqlSessionFactory 共用）
     * @return DataSourceTransactionManager 实例
     */
    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    public DataSourceTransactionManager transactionManager(DataSource dataSource) {
        DataSourceTransactionManager transactionManager = new DataSourceTransactionManager();
        transactionManager.setDataSource(dataSource);
        return transactionManager;
    }

    /**
     * TransactionInterceptor Bean（显式注册）
     * <p>
     * Spring 7.0 中 {@code ProxyTransactionManagementConfiguration} 使用
     * {@code @Configuration(proxyBeanMethods = false)}，这导致 {@code transactionAdvisor(...)} 方法的
     * 第二个参数 {@link TransactionInterceptor} 不再走 {@code @Configuration} 内部的 Bean 工厂缓存，
     * 而是被当作外部依赖从容器中查找——若容器中没有 {@code TransactionInterceptor} Bean，启动失败：
     * <pre>
     * Parameter 1 of method transactionAdvisor in ProxyTransactionManagementConfiguration
     * required a bean of type 'org.springframework.transaction.interceptor.TransactionInterceptor'
     * that could not be found.
     * </pre>
     * 因此必须显式提供。
     *
     * @param transactionManager 事务管理器
     * @return TransactionInterceptor 实例
     */
    @Bean(name = "transactionInterceptor")
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    public TransactionInterceptor transactionInterceptor(PlatformTransactionManager transactionManager) {
        TransactionInterceptor interceptor = new TransactionInterceptor();
        TransactionAttributeSource attributeSource = new AnnotationTransactionAttributeSource();
        interceptor.setTransactionAttributeSource(attributeSource);
        interceptor.setTransactionManager(transactionManager);
        return interceptor;
    }

    public PlusDataPermissionInterceptor dataPermissionInterceptor() {
        return new PlusDataPermissionInterceptor();
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    public DataPermissionPointcutAdvisor dataPermissionPointcutAdvisor() {
        return new DataPermissionPointcutAdvisor();
    }

    /**
     * 定时任务数据源隔离。
     * 把 @Scheduled 方法切到独立的 scheduler 连接池，避免 Web 请求占满 master 池时定时任务饿死。
     * 连接池配置见 application-dev.yml / application-prod.yml 的 spring.datasource.dynamic.datasource.scheduler。
     */
    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    public ScheduledDataSourceAdvisor scheduledDataSourceAdvisor() {
        return new ScheduledDataSourceAdvisor();
    }

    public PaginationInnerInterceptor paginationInnerInterceptor() {
        PaginationInnerInterceptor paginationInnerInterceptor = new PaginationInnerInterceptor();
        paginationInnerInterceptor.setOverflow(true);
        // 单页硬上限（20261204 容量治理）：原来只设了 overflow，没有上限，
        // 一个 pageSize=100000 的请求就能让服务端一次性装配十万行对象 —— 既是 OOM 入口，
        // 也是压测期最容易触发的"自杀式"请求（前端下拉框误传、脚本遍历、慢接口探测器都会踩到）。
        // 500 覆盖了系统内所有列表页的实际需要（明细导出走异步导出，不走分页接口）。
        // 注意：overflow=true 时超过总页数的请求会回落到最后一页，仍会执行 count，
        // 深分页成本依旧随 offset 增长，翻页需求请改用游标（seek）方式。
        paginationInnerInterceptor.setMaxLimit(500L);
        return paginationInnerInterceptor;
    }

    public OptimisticLockerInnerInterceptor optimisticLockerInnerInterceptor() {
        return new OptimisticLockerInnerInterceptor();
    }

    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new InjectionMetaObjectHandler();
    }

    /**
     * 把容器里所有 JdbcTemplate（含 {@code @Bean("auditJdbcTemplate")} 这类额外实例）
     * 换成受演示模式守卫的版本，业务代码零改动。
     *
     * <p>：必须是 static——后处理器要在其它 Bean 初始化之前注册，
     * 否则它自己的 Bean 跟本配置类创建的 Bean 都会漏掉。
     */
    @Bean
    public static BeanPostProcessor demoModeJdbcTemplatePostProcessor() {
        return new DemoModeJdbcTemplatePostProcessor();
    }

    @Bean
    public IdentifierGenerator idGenerator() {
        return new DefaultIdentifierGenerator(NetUtil.getLocalhost());
    }

    @Bean
    public MybatisExceptionHandler mybatisExceptionHandler() {
        return new MybatisExceptionHandler();
    }

    @Bean
    public PostInitTableInfoHandler postInitTableInfoHandler() {
        return new PlusPostInitTableInfoHandler();
    }
}
