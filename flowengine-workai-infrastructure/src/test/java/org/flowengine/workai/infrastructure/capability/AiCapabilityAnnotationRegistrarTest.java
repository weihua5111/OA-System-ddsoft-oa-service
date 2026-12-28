package org.flowengine.workai.infrastructure.capability;

import org.flowengine.workai.infrastructure.capability.handlers.OaAnnotatedCapabilities;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ASM 预筛注册器与旧反射扫描的行为等价性：
 * 直接注解、父类继承、无注解跳过、非项目类跳过。
 */
@Tag("dev")
@Tag("local")
class AiCapabilityAnnotationRegistrarTest {

    static class SubCapabilities extends OaAnnotatedCapabilities {
        SubCapabilities(NamedParameterJdbcTemplate jdbc) {
            super(jdbc);
        }
    }

    static class PlainBean {
        public String hello() {
            return "hi";
        }
    }

    private DefaultListableBeanFactory registryWith(Class<?> beanClass, String beanName) {
        DefaultListableBeanFactory registry = new DefaultListableBeanFactory();
        registry.registerBeanDefinition(beanName,
                BeanDefinitionBuilder.genericBeanDefinition(beanClass).getBeanDefinition());
        return registry;
    }

    @Test
    void registersDirectlyAnnotatedMethod() {
        DefaultListableBeanFactory registry = registryWith(OaAnnotatedCapabilities.class, "oaAnnotatedCapabilities");
        new AiCapabilityAnnotationRegistrar().postProcessBeanDefinitionRegistry(registry);
        assertTrue(registry.containsBeanDefinition("aiCapabilityAnnotation_org.user.detail"));
        var def = registry.getBeanDefinition("aiCapabilityAnnotation_org.user.detail");
        assertEquals("oaAnnotatedCapabilities", def.getPropertyValues().get("targetBeanName"));
        assertEquals("userDetail", def.getPropertyValues().get("methodName"));
        assertEquals(OaAnnotatedCapabilities.class.getName(), def.getPropertyValues().get("targetClassName"));
    }

    @Test
    void registersInheritedAnnotatedMethod() {
        DefaultListableBeanFactory registry = registryWith(SubCapabilities.class, "subCapabilities");
        new AiCapabilityAnnotationRegistrar().postProcessBeanDefinitionRegistry(registry);
        assertTrue(registry.containsBeanDefinition("aiCapabilityAnnotation_org.user.detail"));
        assertEquals(SubCapabilities.class.getName(),
                registry.getBeanDefinition("aiCapabilityAnnotation_org.user.detail")
                        .getPropertyValues().get("targetClassName"));
    }

    @Test
    void skipsUnannotatedProjectBean() {
        DefaultListableBeanFactory registry = registryWith(PlainBean.class, "plainBean");
        new AiCapabilityAnnotationRegistrar().postProcessBeanDefinitionRegistry(registry);
        assertFalse(registry.containsBeanDefinition("aiCapabilityAnnotation_org.user.detail"));
        for (String name : registry.getBeanDefinitionNames()) {
            assertFalse(name.startsWith("aiCapabilityAnnotation_"), "不应注册任何能力: " + name);
        }
    }

    @Test
    void skipsNonProjectBean() {
        DefaultListableBeanFactory registry = registryWith(String.class, "notProject");
        new AiCapabilityAnnotationRegistrar().postProcessBeanDefinitionRegistry(registry);
        assertEquals(1, registry.getBeanDefinitionCount());
    }
}