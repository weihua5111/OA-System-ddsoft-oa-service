package org.flowengine.workai.infrastructure.capability;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.List;

import org.flowengine.workai.domain.service.AiCapability;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;

/** 启动扫描所有 Spring Bean 类上带 @AiCapability 的方法，并注册为 WaCapabilityHandler Bean。 */
@Component
public class AiCapabilityAnnotationRegistrar implements BeanDefinitionRegistryPostProcessor, Ordered {

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) throws BeansException {
        String[] names = registry.getBeanDefinitionNames();
        for (String beanName : names) {
            String className = registry.getBeanDefinition(beanName).getBeanClassName();
            if (className == null || className.contains("$$") || !className.startsWith("org.flowengine.")) {
                continue;
            }
            Class<?> beanClass;
            try {
                beanClass = ClassUtils.forName(className, getClass().getClassLoader());
            } catch (Throwable ignore) {
                continue;
            }
            ReflectionUtils.doWithMethods(beanClass, method -> register(registry, beanName, beanClass, method),
                    ReflectionUtils.USER_DECLARED_METHODS);
        }
    }

    private void register(BeanDefinitionRegistry registry, String beanName, Class<?> beanClass, Method method) {
        AiCapability ann = AnnotationUtils.findAnnotation(method, AiCapability.class);
        if (ann == null) {
            return;
        }
        String beanDefName = "aiCapabilityAnnotation_" + ann.code();
        if (registry.containsBeanDefinition(beanDefName)) {
            return;
        }
        StringBuilder types = new StringBuilder();
        for (Parameter p : method.getParameters()) {
            if (types.length() > 0) {
                types.append(',');
            }
            types.append(typeName(p.getType()));
        }
        BeanDefinitionBuilder b = BeanDefinitionBuilder.genericBeanDefinition(AnnotatedCapabilityHandler.class)
                .addPropertyValue("targetBeanName", beanName)
                .addPropertyValue("targetClassName", beanClass.getName())
                .addPropertyValue("methodName", method.getName())
                .addPropertyValue("parameterTypeNames", types.toString())
                .addPropertyValue("code", ann.code())
                .addPropertyValue("name", ann.name())
                .addPropertyValue("description", ann.description())
                .addPropertyValue("category", ann.category())
                .addPropertyValue("sideEffect", ann.sideEffect())
                .addPropertyValue("schema", ann.parametersSchema());
        registry.registerBeanDefinition(beanDefName, b.getBeanDefinition());
    }

    private static String typeName(Class<?> type) {
        if (type.isArray()) {
            return type.getCanonicalName();
        }
        return type.isPrimitive() ? type.getName() : type.getName();
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        // no-op
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}