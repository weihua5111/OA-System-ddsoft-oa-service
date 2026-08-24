package org.dromara.common.mybatis.config;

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
import org.dromara.common.core.factory.YmlPropertySourceFactory;
import org.dromara.common.core.utils.SpringUtils;
import org.dromara.common.mybatis.aspect.DataPermissionPointcutAdvisor;
import org.dromara.common.mybatis.handler.InjectionMetaObjectHandler;
import org.dromara.common.mybatis.handler.JsonObjectListTypeHandler;
import org.dromara.common.mybatis.handler.JsonStringListTypeHandler;
import org.dromara.common.mybatis.handler.MybatisExceptionHandler;
import org.dromara.common.mybatis.handler.PlusPostInitTableInfoHandler;
import org.dromara.common.mybatis.interceptor.PlusDataPermissionInterceptor;
import org.dromara.common.mybatis.namegenerator.FullyQualifiedBeanNameGenerator;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanDefinition;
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
 * @author 陈伟华
 */
@Slf4j
@Configuration
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
@EnableTransactionManagement(proxyTargetClass = true)
@MapperScan(value = {"org.dromara.**.mapper", "org.flowengine.**.mapper", "org.flowengine.**.readmodel"},
        nameGenerator = FullyQualifiedBeanNameGenerator.class)
@ComponentScan(basePackages = "org.dromara.common.mybatis")
@PropertySource(value = "classpath:common-mybatis.yml", factory = YmlPropertySourceFactory.class)
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        try {
            TenantLineInnerInterceptor tenant = SpringUtils.getBean(TenantLineInnerInterceptor.class);
            interceptor.addInnerInterceptor(tenant);
        } catch (BeansException ignore) {
        }
        interceptor.addInnerInterceptor(dataPermissionInterceptor());
        interceptor.addInnerInterceptor(paginationInnerInterceptor());
        interceptor.addInnerInterceptor(optimisticLockerInnerInterceptor());
        return interceptor;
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
    public SqlSessionFactory sqlSessionFactory(DataSource dataSource, IdentifierGenerator identifierGenerator) throws Exception {
        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);

        // 使用 MyBatis-Plus 的 Configuration 子类（启用 MP 的 BaseMapper 等能力）
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        factoryBean.setConfiguration(configuration);

        // 注册 MyBatis-Plus 拦截器链（多租户/数据权限/分页/乐观锁）
        factoryBean.setPlugins(mybatisPlusInterceptor());

        // 注册 Mapper XML 文件位置
        factoryBean.setMapperLocations(resolveMapperLocations());

        // 显式注册 JSON List TypeHandler：解决 QuestionVO.tagList 等字段映射时
        // MyBatis 找不到 List<Type> 处理器的历史问题（com.baomidou.mybatisplus-spring-boot
        // 默认不扫描 org.dromara.* 包内的 TypeHandler）。
        // - JsonStringListTypeHandler：List<String>
        // - JsonObjectListTypeHandler：List<Object> / List<Map> 兜底
        factoryBean.setTypeHandlers(new JsonStringListTypeHandler(), new JsonObjectListTypeHandler());

        SqlSessionFactory sqlSessionFactory = factoryBean.getObject();
        org.apache.ibatis.session.Configuration cfg = sqlSessionFactory.getConfiguration();

        // === 全链路诊断日志：每个关键节点都打印，便于一次定位问题 ===
        // 同时使用 System.out + log 双通道，避免日志级别被过滤看不到
        StringBuilder diag = new StringBuilder();
        diag.append("\n========== MyBatis-Plus GlobalConfig 注入诊断 START ==========\n");
        diag.append("[诊断1] 传入的 identifierGenerator 参数: ")
                .append(identifierGenerator == null ? "<<NULL>>" : identifierGenerator.getClass().getName()).append("\n");

        // 用反射拿到静态 GLOBAL_CONFIG map
        java.util.Map<String, com.baomidou.mybatisplus.core.config.GlobalConfig> globalConfigMap = null;
        try {
            java.lang.reflect.Field globalConfigMapField = com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils.class
                    .getDeclaredField("GLOBAL_CONFIG");
            globalConfigMapField.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.util.Map<String, com.baomidou.mybatisplus.core.config.GlobalConfig> m =
                    (java.util.Map<String, com.baomidou.mybatisplus.core.config.GlobalConfig>) globalConfigMapField.get(null);
            globalConfigMap = m;
        } catch (Exception e) {
            diag.append("[诊断2] 反射 GLOBAL_CONFIG 失败: ").append(e.getMessage()).append("\n");
        }
        diag.append("[诊断2] 反射拿到 GLOBAL_CONFIG map: ")
                .append(globalConfigMap == null ? "<<NULL>>" : globalConfigMap.getClass().getName())
                .append(" (size=").append(globalConfigMap == null ? -1 : globalConfigMap.size()).append(")\n");

        // 计算 key 并打印 map 中已有的 key 列表
        String key = Integer.toHexString(cfg.hashCode());
        diag.append("[诊断3] 当前 Configuration 的 hashCode key = ").append(key)
                .append(", class = ").append(cfg.getClass().getName()).append("\n");

        // 如果 identifierGenerator Bean 没注入（被排除 MybatisPlusAutoConfiguration 后可能没注册），
        // 兜底 new 一个 DefaultIdentifierGenerator，避免 GlobalConfig.identifierGenerator 为 null
        com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator realIdentifierGenerator = identifierGenerator;
        if (realIdentifierGenerator == null) {
            realIdentifierGenerator = new com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator();
            diag.append("[诊断6] ⚠️ Spring 容器中无 IdentifierGenerator Bean，使用兜底 DefaultIdentifierGenerator\n");
        }

        com.baomidou.mybatisplus.core.config.GlobalConfig globalConfig = null;
        if (globalConfigMap != null) {
            diag.append("[诊断4] GLOBAL_CONFIG map 当前 keys = ").append(globalConfigMap.keySet()).append("\n");
            globalConfig = globalConfigMap.get(key);
            diag.append("[诊断5] key=").append(key).append(" 对应的现有 GlobalConfig: ")
                    .append(globalConfig == null ? "<<不存在>>" : globalConfig.getClass().getName())
                    .append(" (identifierGenerator=")
                    .append(globalConfig == null ? "N/A" : (globalConfig.getIdentifierGenerator() == null ? "<<NULL>>" : globalConfig.getIdentifierGenerator().getClass().getName()))
                    .append(", dbConfig=")
                    .append(globalConfig == null ? "N/A" : (globalConfig.getDbConfig() == null ? "<<NULL>>" : globalConfig.getDbConfig().getClass().getName()))
                    .append(")\n");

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
                diag.append("[诊断6] map 里无 GlobalConfig，新建并补齐 dbConfig\n");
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
                diag.append("[诊断6] 现有 GlobalConfig 缺少 dbConfig，已补齐\n");
            }
            // 只设 identifierGenerator，保留原有 dbConfig（关键修复！）
            globalConfig.setIdentifierGenerator(realIdentifierGenerator);
            globalConfigMap.put(key, globalConfig);
            diag.append("[诊断7] 强制 put 完成 -> key=").append(key)
                    .append(", value.identifierGenerator=")
                    .append(globalConfig.getIdentifierGenerator().getClass().getName())
                    .append(", value.dbConfig.idType=").append(globalConfig.getDbConfig().getIdType()).append("\n");
        }

        // 立即回读校验
        com.baomidou.mybatisplus.core.config.GlobalConfig verified = com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils
                .getGlobalConfig(cfg);
        diag.append("[诊断8] 立即回读 GlobalConfig.getIdentifierGenerator() = ")
                .append(verified == null ? "<<NULL>>" : (verified.getIdentifierGenerator() == null ? "<<NULL>>" : verified.getIdentifierGenerator().getClass().getName())).append("\n");
        diag.append("[诊断9] 立即回读 GlobalConfig.getDbConfig() = ")
                .append(verified == null || verified.getDbConfig() == null ? "<<NULL>>" : verified.getDbConfig().getClass().getName())
                .append(", idType=").append(verified == null || verified.getDbConfig() == null ? "N/A" : verified.getDbConfig().getIdType()).append("\n");
        diag.append("========== MyBatis-Plus GlobalConfig 注入诊断 END ==========");

        if (log.isDebugEnabled()) {
            log.debug(diag.toString());
        }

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
            java.util.Collections.addAll(resources, resolver.getResources("classpath*:org/dromara/**/mapper/**/*.xml"));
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

    public PaginationInnerInterceptor paginationInnerInterceptor() {
        PaginationInnerInterceptor paginationInnerInterceptor = new PaginationInnerInterceptor();
        paginationInnerInterceptor.setOverflow(true);
        return paginationInnerInterceptor;
    }

    public OptimisticLockerInnerInterceptor optimisticLockerInnerInterceptor() {
        return new OptimisticLockerInnerInterceptor();
    }

    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new InjectionMetaObjectHandler();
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
