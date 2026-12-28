package org.flowengine.workai.infrastructure.capability;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.flowengine.workai.domain.service.AiCapability;
import org.springframework.asm.ClassReader;
import org.springframework.asm.ClassVisitor;
import org.springframework.asm.MethodVisitor;
import org.springframework.asm.Opcodes;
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

/**
 * 启动扫描所有 Spring Bean 类上带 @AiCapability 的方法，并注册为 WaCapabilityHandler Bean。
 *
 * <p>性能：先用 spring-core 内置 ASM 读字节码预筛（不加载类、不触发静态初始化、不做反射），
 * 只有真正含 @AiCapability 方法的类才走原来的 Class.forName + 反射注册路径。
 * 此前对全部 org.flowengine Bean 逐个 Class.forName + doWithMethods，启动期多耗 4~5 秒。
 *
 * <p>预筛与反射语义保持等价：覆盖父类/接口继承链（仅 org.flowengine 内，注解为本项目定义，
 * 外部类不可能携带），并支持 @AiCapability 作为元注解的组合注解（递归读注解类字节码判定）。
 */
@Component
public class AiCapabilityAnnotationRegistrar implements BeanDefinitionRegistryPostProcessor, Ordered {

    private static final String CAPABILITY_DESC = "Lorg/flowengine/workai/domain/service/AiCapability;";
    private static final String PROJECT_PREFIX = "org.flowengine.";
    private static final int MAX_META_DEPTH = 8;

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) throws BeansException {
        ClassLoader cl = getClass().getClassLoader();
        Map<String, Boolean> metaCache = new HashMap<>();
        String[] names = registry.getBeanDefinitionNames();
        for (String beanName : names) {
            String className = registry.getBeanDefinition(beanName).getBeanClassName();
            if (className == null || className.contains("$$") || !className.startsWith(PROJECT_PREFIX)) {
                continue;
            }
            if (!hasCapabilityMethod(cl, className, metaCache)) {
                continue;
            }
            Class<?> beanClass;
            try {
                beanClass = ClassUtils.forName(className, cl);
            } catch (Throwable ignore) {
                continue;
            }
            ReflectionUtils.doWithMethods(beanClass, method -> register(registry, beanName, beanClass, method),
                    ReflectionUtils.USER_DECLARED_METHODS);
        }
    }

    /** ASM 预筛：本类及 org.flowengine 父类/接口的方法上是否存在 @AiCapability（含元注解）。 */
    private boolean hasCapabilityMethod(ClassLoader cl, String className, Map<String, Boolean> metaCache) {
        Deque<String> queue = new ArrayDeque<>();
        Set<String> visited = new HashSet<>();
        queue.add(className);
        while (!queue.isEmpty()) {
            String name = queue.poll();
            if (!visited.add(name)) {
                continue;
            }
            byte[] bytes = readClassBytes(cl, name);
            if (bytes == null) {
                // 字节码不可读（罕见：动态生成类等）：退回反射判定，宁可慢不可漏
                return hasCapabilityViaReflection(cl, name);
            }
            Probe probe = new Probe(cl, metaCache);
            new ClassReader(bytes).accept(probe,
                    ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            if (probe.found) {
                return true;
            }
            if (probe.superName != null && probe.superName.startsWith(PROJECT_PREFIX)) {
                queue.add(probe.superName);
            }
            for (String itf : probe.interfaces) {
                if (itf.startsWith(PROJECT_PREFIX)) {
                    queue.add(itf);
                }
            }
        }
        return false;
    }

    private boolean hasCapabilityViaReflection(ClassLoader cl, String className) {
        try {
            Class<?> clazz = ClassUtils.forName(className, cl);
            boolean[] hit = {false};
            ReflectionUtils.doWithMethods(clazz, m -> {
                if (AnnotationUtils.findAnnotation(m, AiCapability.class) != null) {
                    hit[0] = true;
                }
            }, ReflectionUtils.USER_DECLARED_METHODS);
            return hit[0];
        } catch (Throwable ignore) {
            return false;
        }
    }

    private static byte[] readClassBytes(ClassLoader cl, String className) {
        String path = className.replace('.', '/') + ".class";
        try (InputStream is = cl.getResourceAsStream(path)) {
            return is == null ? null : is.readAllBytes();
        } catch (Exception e) {
            return null;
        }
    }

    /** 判定注解描述符是否为 @AiCapability 本身或携带它的组合注解（结果缓存）。 */
    private static boolean isCapabilityAnnotation(String desc, ClassLoader cl, Map<String, Boolean> metaCache, int depth) {
        if (CAPABILITY_DESC.equals(desc)) {
            return true;
        }
        if (depth >= MAX_META_DEPTH || !desc.startsWith("Lorg/flowengine/")) {
            return false;
        }
        Boolean cached = metaCache.get(desc);
        if (cached != null) {
            return cached;
        }
        String annotationClass = desc.substring(1, desc.length() - 1).replace('/', '.');
        byte[] bytes = readClassBytes(cl, annotationClass);
        boolean result = false;
        if (bytes != null) {
            ClassReader reader = new ClassReader(bytes);
            boolean[] hit = {false};
            reader.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public org.springframework.asm.AnnotationVisitor visitAnnotation(String d, boolean visible) {
                    if (isCapabilityAnnotation(d, cl, metaCache, depth + 1)) {
                        hit[0] = true;
                    }
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            result = hit[0];
        }
        metaCache.put(desc, result);
        return result;
    }

    private static class Probe extends ClassVisitor {
        final ClassLoader cl;
        final Map<String, Boolean> metaCache;
        boolean found;
        String superName;
        final List<String> interfaces = new ArrayList<>();

        Probe(ClassLoader cl, Map<String, Boolean> metaCache) {
            super(Opcodes.ASM9);
            this.cl = cl;
            this.metaCache = metaCache;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] itfs) {
            this.superName = superName == null ? null : superName.replace('/', '.');
            if (itfs != null) {
                for (String itf : itfs) {
                    interfaces.add(itf.replace('/', '.'));
                }
            }
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public org.springframework.asm.AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                    if (isCapabilityAnnotation(desc, cl, metaCache, 0)) {
                        found = true;
                    }
                    return null;
                }
            };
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