package org.flowengine.common.mybatis.namegenerator;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanNameGenerator;

/**
 * MyBatis Mapper Bean 名称生成器 - 使用全限定类名
 *
 * <p>解决不同模块间同名 Mapper 接口的 Bean 冲突问题
 */
public class FullyQualifiedBeanNameGenerator implements BeanNameGenerator {

    @Override
    public String generateBeanName(BeanDefinition definition, BeanDefinitionRegistry registry) {
        String beanClassName = definition.getBeanClassName();
        if (beanClassName != null) {
            return beanClassName; // 使用全限定类名作为 beanName
        }
        return beanClassName;
    }
}
