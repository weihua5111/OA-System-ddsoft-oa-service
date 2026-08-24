package org.flowengine.common.core.utils;

import org.springframework.aop.framework.AopContext;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

/**
 * Spring 工具类
 *
 * @author 陈伟华
 */
@Component("flowEngineSpringUtils")
public class SpringUtils implements ApplicationContextAware {

    private static ApplicationContext applicationContext;

    /**
     * 设置应用上下文
     */
    @Override
    public void setApplicationContext(ApplicationContext context) throws BeansException {
        applicationContext = context;
    }

    /**
     * 获取 ApplicationContext
     */
    public static ApplicationContext getApplicationContext() {
        return applicationContext;
    }

    /**
     * 获取 Bean 实例
     *
     * @param name Bean 名称
     * @return Bean 实例
     */
    public static Object getBean(String name) {
        try {
            return applicationContext.getBean(name);
        } catch (NoSuchBeanDefinitionException e) {
            return null;
        }
    }

    /**
     * 获取 Bean 实例
     *
     * @param clazz Bean 类型
     * @param <T>   Bean 类型
     * @return Bean 实例
     */
    public static <T> T getBean(Class<T> clazz) {
        try {
            return applicationContext.getBean(clazz);
        } catch (NoSuchBeanDefinitionException e) {
            return null;
        }
    }

    /**
     * 获取 Bean 实例
     *
     * @param name Bean 名称
     * @param clazz Bean 类型
     * @param <T>  Bean 类型
     * @return Bean 实例
     */
    public static <T> T getBean(String name, Class<T> clazz) {
        try {
            return applicationContext.getBean(name, clazz);
        } catch (NoSuchBeanDefinitionException e) {
            return null;
        }
    }

    /**
     * 判断是否包含 Bean
     *
     * @param name Bean 名称
     * @return 是否包含
     */
    public static boolean containsBean(String name) {
        return applicationContext != null && applicationContext.containsBean(name);
    }

    /**
     * 判断是否为单例 Bean
     *
     * @param name Bean 名称
     * @return 是否为单例
     */
    public static boolean isSingleton(String name) {
        try {
            return applicationContext.isSingleton(name);
        } catch (NoSuchBeanDefinitionException e) {
            return false;
        }
    }

    /**
     * 判断 Bean 类型
     *
     * @param name Bean 名称
     * @return Bean 类型
     */
    public static Class<?> getType(String name) {
        try {
            return applicationContext.getType(name);
        } catch (NoSuchBeanDefinitionException e) {
            return null;
        }
    }

    /**
     * 获取所有 Bean 名称
     *
     * @return Bean 名称数组
     */
    public static String[] getBeanDefinitionNames() {
        return applicationContext != null ? applicationContext.getBeanDefinitionNames() : new String[0];
    }

    /**
     * 获取指定类型的所有 Bean
     *
     * @param clazz Bean 类型
     * @param <T>   Bean 类型
     * @return Bean 数组
     */
    public static <T> T[] getBeansOfType(Class<T> clazz) {
        if (applicationContext == null) {
            return null;
        }
        return null;
    }

    /**
     * 获取 AOP 代理对象
     *
     * @param bean Bean 实例
     * @return 代理对象
     */
    @SuppressWarnings("unchecked")
    public static <T> T getAopProxy(T bean) {
        if (bean == null) {
            return null;
        }
        try {
            return (T) AopContext.currentProxy();
        } catch (IllegalStateException e) {
            // 如果无法获取当前代理，尝试从 ApplicationContext 获取
            if (applicationContext != null) {
                String[] beanNames = applicationContext.getBeanNamesForType(bean.getClass());
                if (beanNames.length > 0) {
                    // 返回 Spring 托管的 bean（已包含代理）
                    return (T) applicationContext.getBean(beanNames[0]);
                }
            }
            return bean; // 返回原始对象
        }
    }

    /**
     * 获取当前代理对象
     *
     * @param <T> Bean 类型
     * @return 代理对象
     */
    @SuppressWarnings("unchecked")
    public static <T> T currentProxy() {
        try {
            return (T) AopContext.currentProxy();
        } catch (IllegalStateException e) {
            return null;
        }
    }

    /**
     * 发布事件
     *
     * @param event 事件对象
     */
    public static void publishEvent(Object event) {
        if (applicationContext != null) {
            applicationContext.publishEvent(event);
        }
    }

    /**
     * 获取环境变量
     *
     * @param key 环境变量名称
     * @return 环境变量值
     */
    public static String getProperty(String key) {
        if (applicationContext != null) {
            return applicationContext.getEnvironment().getProperty(key);
        }
        return null;
    }

    /**
     * 获取环境变量（带默认值）
     *
     * @param key          环境变量名称
     * @param defaultValue 默认值
     * @return 环境变量值
     */
    public static String getProperty(String key, String defaultValue) {
        if (applicationContext != null) {
            return applicationContext.getEnvironment().getProperty(key, defaultValue);
        }
        return defaultValue;
    }

    /**
     * 获取环境变量（带类型转换）
     *
     * @param key        环境变量名称
     * @param targetType 目标类型
     * @param <T>        类型参数
     * @return 环境变量值
     */
    public static <T> T getProperty(String key, Class<T> targetType) {
        if (applicationContext != null) {
            return applicationContext.getEnvironment().getProperty(key, targetType);
        }
        return null;
    }

    /**
     * 获取环境变量（带默认值和类型转换）
     *
     * @param key          环境变量名称
     * @param targetType   目标类型
     * @param defaultValue 默认值
     * @param <T>          类型参数
     * @return 环境变量值
     */
    public static <T> T getProperty(String key, Class<T> targetType, T defaultValue) {
        if (applicationContext != null) {
            return applicationContext.getEnvironment().getProperty(key, targetType, defaultValue);
        }
        return defaultValue;
    }

    /**
     * 获取 ApplicationContext 的静态引用
     * 用于在非Spring管理的类中获取Bean
     */
    public static SpringUtils context() {
        return new SpringUtils();
    }

    /**
     * 获取 BeanFactory
     *
     * @return BeanFactory 实例
     */
    public static BeanFactory getBeanFactory() {
        if (applicationContext instanceof org.springframework.beans.factory.BeanFactory) {
            return (org.springframework.beans.factory.BeanFactory) applicationContext;
        }
        throw new IllegalStateException("ApplicationContext is not an instance of BeanFactory");
    }

    /**
     * 获取应用名称
     *
     * @return 应用名称，默认 "flowengine"
     */
    public static String getApplicationName() {
        if (applicationContext != null) {
            return applicationContext.getApplicationName();
        }
        return "flowengine";
    }

}
