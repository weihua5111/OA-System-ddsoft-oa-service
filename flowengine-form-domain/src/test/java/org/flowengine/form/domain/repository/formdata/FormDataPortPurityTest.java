package org.flowengine.form.domain.repository.formdata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M4（ADR-0006）F3 批锁定测试：formdata 三个仓储端口纯化后，
 * 任何方法签名（参数与返回类型，含泛型实参）都不得再出现
 * {@code com.baomidou} 框架类型——端口泄漏清零的防反弹锁。
 */
@Tag("dev")
class FormDataPortPurityTest {

    private static List<Class<?>> ports() {
        return List.of(FieldMetaStorePort.class, FieldRenameMapStorePort.class,
                PhysicalTableStorePort.class);
    }

    @Test
    @DisplayName("三个 formdata 端口签名不含 MyBatisPlus 类型")
    void 端口签名无框架类型泄漏() {
        for (Class<?> port : ports()) {
            for (Method m : port.getDeclaredMethods()) {
                for (Class<?> p : m.getParameterTypes()) {
                    assertNoBaomidou(port, m, p.getName());
                }
                assertNoBaomidou(port, m, m.getReturnType().getName());
                for (java.lang.reflect.Type t : m.getGenericParameterTypes()) {
                    assertNoBaomidou(port, m, t.getTypeName());
                }
                assertNoBaomidou(port, m, m.getGenericReturnType().getTypeName());
            }
        }
    }

    @Test
    @DisplayName("端口接口自身无框架注解")
    void 端口接口无框架注解() {
        for (Class<?> port : ports()) {
            for (java.lang.annotation.Annotation a : port.getAnnotations()) {
                assertNoBaomidou(port, null, a.annotationType().getName());
            }
            for (Method m : port.getDeclaredMethods()) {
                for (java.lang.annotation.Annotation a : m.getAnnotations()) {
                    assertNoBaomidou(port, m, a.annotationType().getName());
                }
            }
        }
    }

    private static void assertNoBaomidou(Class<?> port, Method m, String typeName) {
        assertTrue(!typeName.contains("com.baomidou"),
                port.getSimpleName() + (m == null ? "" : "#" + m.getName())
                        + " 签名泄漏禁用类型: " + typeName);
    }
}
