package org.flowengine.common.mybatis.namegenerator;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.io.Resources;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.aop.scope.ScopedProxyFactoryBean;
import org.springframework.aop.scope.ScopedProxyUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanDefinitionHolder;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.beans.factory.config.RuntimeBeanReference;
import org.springframework.beans.factory.support.AbstractBeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Role;
import org.springframework.core.env.Environment;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.StringUtils;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * MyBatis Mapper 扫描器 - 使用全限定类名作为 Bean 名称
 *
 * <p>实现 BeanDefinitionRegistryPostProcessor，在 Spring 容器早期执行扫描
 *
 * <p>解决不同模块间同名 Mapper 接口的 Bean 冲突问题
 */
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
public class FullyQualifiedMapperScanner implements BeanDefinitionRegistryPostProcessor {

    private final Environment environment;
    private Class<?> annotationClass = Mapper.class;
    private Class<?> markerInterface = null;
    private boolean addToConfig = true;
    private boolean lazyInitialization = false;
    private String defaultScope = null;
    private String sqlSessionFactoryBeanName = null;
    private String sqlSessionTemplateBeanName = null;

    public FullyQualifiedMapperScanner(Environment environment) {
        this.environment = environment;
    }

    public void setAnnotationClass(Class<?> annotationClass) {
        this.annotationClass = annotationClass;
    }

    public void setMarkerInterface(Class<?> markerInterface) {
        this.markerInterface = markerInterface;
    }

    public void setSqlSessionFactoryBeanName(String sqlSessionFactoryBeanName) {
        this.sqlSessionFactoryBeanName = sqlSessionFactoryBeanName;
    }

    public void setSqlSessionTemplateBeanName(String sqlSessionTemplateBeanName) {
        this.sqlSessionTemplateBeanName = sqlSessionTemplateBeanName;
    }

    public void setAddToConfig(boolean addToConfig) {
        this.addToConfig = addToConfig;
    }

    public void setLazyInitialization(boolean lazyInitialization) {
        this.lazyInitialization = lazyInitialization;
    }

    public void setDefaultScope(String defaultScope) {
        this.defaultScope = defaultScope;
    }

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) throws BeansException {
        LinkedHashSet<BeanDefinition> candidates = new LinkedHashSet<>();

        ClassPathScanningCandidateComponentProvider provider = createComponentProvider();
        for (String basePackage : new String[]{"org.flowengine.**.mapper", "org.flowengine.**.mapper"}) {
            Set<BeanDefinition> found = provider.findCandidateComponents(basePackage);
            candidates.addAll(found);
        }

        if (!candidates.isEmpty()) {
            processBeanDefinitions(registry, candidates);
        }
    }

    public void postProcessBeanFactory(String beanName) throws BeansException {
        // 无需处理
    }

    private ClassPathScanningCandidateComponentProvider createComponentProvider() {
        return new ClassPathScanningCandidateComponentProvider(false, environment) {
            {
                // 添加 @Mapper 注解过滤
                addIncludeFilter(new AnnotationTypeFilter(Mapper.class));
            }

            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition beanDefinition) {
                return beanDefinition.getMetadata().isInterface()
                    && beanDefinition.getMetadata().isIndependent();
            }
        };
    }

    private String determineBeanName(BeanDefinition definition) {
        String beanClassName = definition.getBeanClassName();
        if (beanClassName != null) {
            return beanClassName; // 使用全限定类名作为 beanName
        }
        return beanClassName;
    }

    private void processBeanDefinitions(BeanDefinitionRegistry registry, Set<BeanDefinition> beanDefinitions) {
        for (BeanDefinition beanDefinition : beanDefinitions) {
            AbstractBeanDefinition definition = (AbstractBeanDefinition) beanDefinition;
            String beanClassName = definition.getBeanClassName();

            // 处理 scoped proxy
            boolean scopedProxy = false;
            if (ScopedProxyFactoryBean.class.getName().equals(beanClassName)) {
                definition = (AbstractBeanDefinition) Optional
                        .ofNullable(((RootBeanDefinition) definition).getDecoratedDefinition())
                        .map(BeanDefinitionHolder::getBeanDefinition)
                        .orElseThrow(() -> new IllegalStateException(
                                "The target bean definition of scoped proxy bean not found."));
                scopedProxy = true;
            }

            String originalClassName = definition.getBeanClassName();
            String beanName = determineBeanName(definition);

            // 设置 mapperInterface 作为构造参数
            definition.getConstructorArgumentValues().addGenericArgumentValue(originalClassName);
            try {
                Class<?> beanClass = Resources.classForName(originalClassName);
                definition.setAttribute("factoryBeanObjectType", beanClass);
                definition.getPropertyValues().add("mapperInterface", beanClass);
            } catch (ClassNotFoundException ignore) {
                // ignore
            }

            definition.setBeanClass(MapperFactoryBean.class);
            definition.getPropertyValues().add("addToConfig", addToConfig);

            boolean explicitFactoryUsed = false;
            if (StringUtils.hasText(sqlSessionFactoryBeanName)) {
                definition.getPropertyValues().add("sqlSessionFactory",
                        new RuntimeBeanReference(sqlSessionFactoryBeanName));
                explicitFactoryUsed = true;
            }

            if (StringUtils.hasText(sqlSessionTemplateBeanName)) {
                definition.getPropertyValues().add("sqlSessionTemplate",
                        new RuntimeBeanReference(sqlSessionTemplateBeanName));
                explicitFactoryUsed = true;
            }

            definition.setLazyInit(lazyInitialization);

            if (scopedProxy) {
                continue;
            }

            if (ConfigurableBeanFactory.SCOPE_SINGLETON.equals(definition.getScope())
                    && defaultScope != null) {
                definition.setScope(defaultScope);
            }

            if (!definition.isSingleton()) {
                BeanDefinitionHolder holder = new BeanDefinitionHolder(definition, beanName);
                var proxyHolder = ScopedProxyUtils.createScopedProxy(holder, registry, true);
                if (registry.containsBeanDefinition(proxyHolder.getBeanName())) {
                    registry.removeBeanDefinition(proxyHolder.getBeanName());
                }
                registry.registerBeanDefinition(proxyHolder.getBeanName(), proxyHolder.getBeanDefinition());
            } else {
                if (registry.containsBeanDefinition(beanName)) {
                    // 跳过已存在的定义（不同模块的同名 Mapper 会有不同的全限定类名，不会冲突）
                } else {
                    registry.registerBeanDefinition(beanName, definition);
                }
            }
        }
    }
}
