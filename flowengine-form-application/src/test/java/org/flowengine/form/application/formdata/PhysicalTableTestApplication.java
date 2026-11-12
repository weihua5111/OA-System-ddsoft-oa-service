package org.flowengine.form.application.formdata;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import javax.sql.DataSource;

/**
 * 20261014-chenweihua: A14 集成测试专用的最小 Spring 上下文（测试源内，不进主产物）。
 *
 * <p>开发时间：2026-10-14，作者：chenweihua</p>
 *
 * <p><b>为什么需要它</b>：{@code flowengine-form-application} 是库模块，自身没有
 * {@code @SpringBootApplication}（唯一启动类 {@code org.flowengine.DromaraApplication} 在
 * {@code flowengine-server}，方向相反）。因此本模块内写裸 {@code @SpringBootTest} 必然报
 * 「Unable to find a @SpringBootConfiguration」。这是库模块的固有约束，不是被测代码的问题。</p>
 *
 * <p><b>为什么不直接 import 生产的 MybatisPlusConfig</b>：它带
 * {@code @ComponentScan("org.flowengine.common.mybatis")}，会把 {@code common.translation}
 * 等整套与建表无关的子系统一并拉起；后者依赖 {@code DeptService}/{@code UserService}
 * 这类只有整站才有的 Bean，上下文直接崩。A14 只用两个 Mapper，自己声明一个「只装
 * 必要零件」的 SqlSessionFactory 边界最清晰，也不会随生产配置漂移而被动失败。</p>
 *
 * <p><b>为什么用最小切片而非整站</b>：A14 验证的是「会话级 advisory lock 能否在真实库上把
 * 并发建表串行化」，只需 DataSource + JdbcTemplate + 两个 Mapper +
 * {@code FormTableManagerService}。整站既慢，又会把「锁有没有生效」淹没在噪音里。</p>
 *
 * <p><b>与生产装配对齐的排除</b>（否则测试通过而生产跑不起来，等于没测）：
 * {@code DynamicDataSourceAutoConfiguration}（生产用动态数据源，测试连单一本地 PG）与
 * {@code MybatisPlusAutoConfiguration}（生产手动提供 sqlSessionFactory，两者并存会
 * {@code BeanDefinitionOverrideException}）。事务拦截器的同名冲突由测试属性
 * {@code allow-bean-definition-overriding} 化解，避免硬编码 Spring Boot 4 拆包后的 FQN。</p>
 *
 * <p><b>为什么不用 {@code basePackages = "org.flowengine.form"} 全扫</b>：该包会连带扫描到
 * 兄弟模块 {@code flowengine-form-api} 的 {@code org.flowengine.infrastructure.form} 组件，
 * 其中 {@code FrmPhysicalTableMapperInterceptor} 构造依赖 {@code DeptService}（只有整站才有）
 * ⇒ {@code UnsatisfiedDependencyException}。A14 只验证「锁能否串行化建表」，无关拦截器不得入场，
 * 故把扫描面收窄到 {@code application} + {@code infrastructure} 两个包。</p>
 *
 * <p><b>为啥 Mapper XML 只挂 infrastructure 这一份</b>：{@code classpath*:mapper/**}{@code /*.xml}
 * 会把 {@code flowengine-form-api} 里那批 {@code org.flowengine.infrastructure.form.mapper.*}
 * 的 XML 一并载入，那些接口未被 {@code @MapperScan} 注册 ⇒ 物化时直接
 * {@code IllegalArgumentException: Mapped Statements collection already contains value for ...}。
 * 只挂 {@code mapper/form/FrmPhysicalTableMapper.xml} 这一份即可，其余一概不需要。</p>
 *
 * <p><b>为啥还要排 {@code ResourcesConfig}</b>：它的 {@code dateFormatterRegistry(FormatterRegistry)}
 * 在最小切片里会**自我解析**（参数类型就是这个 Bean 自身，整站靠 WebMvcConfigurationSupport
 * 提供 FormatterRegistry 才不循环）⇒ {@code BeanCurrentlyInCreationException}。
 * 它属于 Web MVC 层，与建表毫无关系，按类排掉即可。</p>
 *
 * <p><b>手搓 SqlSessionFactory 的两个必填项</b>：{@code GlobalConfig} 只设 {@code DbConfig.idType}
 * 是不够的 —— MP 在 INSERT 时会从 {@code GlobalConfig} 取 {@code identifierGenerator} 生成雪花 ID，
 * 该字段为空直接 NPE，且被 Mapper 包装成「Error updating database」形似 SQL 故障，极易误判。
 * 因此还必须 {@code setIdentifierGenerator(new DefaultIdentifierGenerator())}，与生产
 * {@code MybatisPlusConfig} 的兜底逻辑保持一致。</p>
 *
 * <p><b>为什么是反射 put 而不是 {@code GlobalConfigUtils.setGlobalConfig()}</b>：3.5.17 的
 * {@code setGlobalConfig} 内部用 {@code putIfAbsent}，而 {@code factoryBean.getObject()}
 * 构建期间已先放入一份默认 GlobalConfig ⇒ 后设的会被静默忽略（不报错、不覆盖）。
 * 生产 {@code MybatisPlusConfig} 因此改用反射拿静态 map 后直接 put，此处严格对齐。</p>
 */
@Configuration
@EnableAutoConfiguration(exclude = {
        com.baomidou.dynamic.datasource.spring.boot.autoconfigure.DynamicDataSourceAutoConfiguration.class,
        com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration.class,
        // 翻译模块：imports 把下面 6 个类全注册成自动配置，逐个排除。
        // 只排 TranslationConfig 不够 —— DeptNameTranslationImpl 会单独实例化并在构造期要 DeptService。
        org.flowengine.common.translation.config.TranslationConfig.class,
        org.flowengine.common.translation.core.impl.DeptNameTranslationImpl.class,
        org.flowengine.common.translation.core.impl.DictTypeTranslationImpl.class,
        org.flowengine.common.translation.core.impl.OssUrlTranslationImpl.class,
        org.flowengine.common.translation.core.impl.UserNameTranslationImpl.class,
        org.flowengine.common.translation.core.impl.NicknameTranslationImpl.class,
        // 生产版 MyBatis-Plus 配置：它通过 AutoConfiguration.imports 自动生效，会再注册一套
        // FQN 命名的 Mapper（与下面 @MapperScan 的默认命名并存）⇒ NoUniqueBeanDefinitionException；
        // 且它自带 @ComponentScan("org.flowengine.common.mybatis")，会连带拉起无关子系统。
        // 本测试改用下面自定义的最小 sqlSessionFactory，因此按类排除它最干净。
        org.flowengine.common.mybatis.config.MybatisPlusConfig.class,
        // common-web 的 Web MVC 配置：dateFormatterRegistry(FormatterRegistry) 在无 WebMvc
        // 装配的最小切片里自我解析（参数类型即该 Bean 自身）⇒ BeanCurrentlyInCreationException。
        // 建表不碰 MVC，直接排。
        org.flowengine.common.web.config.ResourcesConfig.class,
        // Redisson：它的自动配置会在启动期连 Redis（实测本机 6379 需 NOAUTH 认证）⇒ 连接失败即崩。
        // A14 只验「advisory lock 能否串行化建表」，用的是 PG 会话锁，与 Redis 无关，两个版本类都排掉。
        org.redisson.spring.starter.RedissonAutoConfigurationV2.class,
        org.redisson.spring.starter.RedissonAutoConfigurationV4.class,
        // common-security 的 Sa-Token 装配：构造依赖 UserPresenceService 等整站 Bean，
        // 建表切片用不到鉴权，按类排掉（与上面 ResourcesConfig 同理）。
        org.flowengine.common.security.config.SecurityConfig.class
})
@ComponentScan(
        // 只扫本模块真正需要的两个包：application（服务）与 infrastructure（适配器/Mapper）
        basePackages = {
                "org.flowengine.form.application",
                "org.flowengine.form.infrastructure"
        },
        // domain 无 Bean 语义；form-api 侧组件（如 FrmPhysicalTableMapperInterceptor）依赖整站 Bean
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.REGEX,
                pattern = "org\\.flowengine\\.form\\.domain\\..*")
)
@MapperScan("org.flowengine.form.infrastructure.mapper")
public class PhysicalTableTestApplication {

    /** 表元数据与字段元数据两个 Mapper 需要的基础 SqlSessionFactory */
    @Bean
    public SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);

        // 与生产一致：下划线转驼峰，启用 MyBatis-Plus 的 BaseMapper 能力
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        factoryBean.setConfiguration(configuration);

        // 只挂需要的这一份 XML：它定义了 insertWithJsonb / selectByFormKeyVersion 两个手写语句，
        // A14 的并发插入路径必经。整目录通配会连带载入 form-api 的 XML 导致重复物化。
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        factoryBean.setMapperLocations(resolver.getResources(
                "classpath*:mapper/form/FrmPhysicalTableMapper.xml"));

        SqlSessionFactory sqlSessionFactory = factoryBean.getObject();
        if (sqlSessionFactory == null) {
            throw new IllegalStateException("测试用 SqlSessionFactory 构建失败：factoryBean.getObject() 返回 null");
        }

        // 与生产 MybatisPlusConfig 的最小对齐：ASSIGN_ID 主键策略 + 雪花 ID 生成器。
        //
        // 🔴 这里必须用「反射直接 put 静态 GLOBAL_CONFIG map」而不是 GlobalConfigUtils.setGlobalConfig()：
        //    3.5.17 的 setGlobalConfig 内部是 putIfAbsent —— 而 factoryBean.getObject() 在
        //    构建过程中已经把一份「不带 identifierGenerator」的默认 GlobalConfig 放了进去，
        //    于是我们的调用被静默忽略（putIfAbsent 返回旧值、不报错）。
        //    表现是：配置看起来设了，INSERT 时仍然
        //    "Cannot invoke IdentifierGenerator.assignId(Object) because identifierGenerator is null"，
        //    且被 Mapper 包装成「Error updating database」，极像 SQL 故障。
        //    生产 MybatisPlusConfig（同为 3.5.17）正是因此改成反射拿 map + 直接 put，此处严格对齐。
        org.apache.ibatis.session.Configuration cfg = sqlSessionFactory.getConfiguration();
        String globalConfigKey = Integer.toHexString(cfg.hashCode());
        GlobalConfig globalConfig = new GlobalConfig();
        GlobalConfig.DbConfig dbConfig = new GlobalConfig.DbConfig();
        dbConfig.setIdType(com.baomidou.mybatisplus.annotation.IdType.ASSIGN_ID);
        globalConfig.setDbConfig(dbConfig);
        globalConfig.setIdentifierGenerator(
                new com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator());
        try {
            java.lang.reflect.Field mapField = com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils.class
                    .getDeclaredField("GLOBAL_CONFIG");
            mapField.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.util.Map<String, GlobalConfig> globalConfigMap =
                    (java.util.Map<String, GlobalConfig>) mapField.get(null);
            // 直接 put（覆盖 factoryBean 已放入的那份），而不是 putIfAbsent
            globalConfigMap.put(globalConfigKey, globalConfig);
        } catch (Exception e) {
            // 反射失败必须显式抛出：否则测试会以「看起来正常、INSERT 全 NPE」的方式失败，
            // 排查成本远高于在这里直接报错。
            throw new IllegalStateException("测试用 GlobalConfig 注入失败（反射 GLOBAL_CONFIG 未成功）", e);
        }

        return sqlSessionFactory;
    }
}
