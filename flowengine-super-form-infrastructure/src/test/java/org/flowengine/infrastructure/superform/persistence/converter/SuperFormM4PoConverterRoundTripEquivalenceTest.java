package org.flowengine.infrastructure.superform.persistence.converter;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.flowengine.infrastructure.superform.persistence.converter.SuperFormConverterTestSupport.fillAllFields;
import static org.flowengine.infrastructure.superform.persistence.converter.SuperFormConverterTestSupport.get;
import static org.flowengine.infrastructure.superform.persistence.converter.SuperFormConverterTestSupport.instanceFields;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M4 super-form 批 7 个手写转换器的 PO↔域模型往返等价与字段集差分锁定
 * （口径同 studio B1–B3 批，反射工具箱额外支持 List 瞬态列样本）。
 */
@DisplayName("super-form 七转换器 PO↔域往返等价与字段集差分锁定")
@Tag("dev")
class SuperFormM4PoConverterRoundTripEquivalenceTest {

    private static final String CONV_PKG = "org.flowengine.infrastructure.superform.persistence.converter.";
    private static final String PO_PKG = "org.flowengine.infrastructure.superform.persistence.";
    private static final String DOM_PKG = "org.flowengine.superform.domain.model.entity.";

    static Stream<Arguments> converters() {
        return Stream.of(
                Arguments.of("SuperFormConfig"),
                Arguments.of("SuperFormInstance"),
                Arguments.of("SuperFormComment"),
                Arguments.of("SuperFormInstanceLog"),
                Arguments.of("SuperFormInstanceRecord"),
                Arguments.of("SuperFormInstanceShare"),
                Arguments.of("SuperFormTableDef"));
    }

    private record Fixture(Class<?> po, Class<?> dom, Method toDomain, Method toPO) {
        Object newPo() {
            try {
                return po.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        Object newDom() {
            try {
                return dom.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        Object toDomain(Object poInstance) {
            try {
                return toDomain.invoke(null, poInstance);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        Object toPO(Object domInstance) {
            try {
                return toPO.invoke(null, domInstance);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static Fixture fixture(String name) {
        try {
            Class<?> po = Class.forName(PO_PKG + name + "PO");
            Class<?> dom = Class.forName(DOM_PKG + name);
            Class<?> conv = Class.forName(CONV_PKG + name + "Converter");
            return new Fixture(po, dom, conv.getMethod("toDomain", po), conv.getMethod("toPO", dom));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    void po到域到po_全字段往返相等(String name) {
        Fixture f = fixture(name);
        Object po = f.newPo();
        fillAllFields(po);
        Object back = f.toPO(f.toDomain(po));
        for (Field field : instanceFields(f.po())) {
            assertEquals(get(field, po), get(field, back),
                    name + " PO→域→PO 字段丢失或串线：" + field.getName());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    void 域到po到域_全字段往返相等(String name) {
        Fixture f = fixture(name);
        Object dom = f.newDom();
        fillAllFields(dom);
        Object back = f.toDomain(f.toPO(dom));
        for (Field field : instanceFields(f.dom())) {
            assertEquals(get(field, dom), get(field, back),
                    name + " 域→PO→域 字段丢失或串线：" + field.getName());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    void 字段集差分为零_两侧字段名与类型一致(String name) {
        Fixture f = fixture(name);
        Map<String, Class<?>> poFields = fieldMap(f.po());
        Map<String, Class<?>> domFields = fieldMap(f.dom());
        Map<String, Class<?>> poOnly = new LinkedHashMap<>(poFields);
        poOnly.keySet().removeAll(domFields.keySet());
        Map<String, Class<?>> domOnly = new LinkedHashMap<>(domFields);
        domOnly.keySet().removeAll(poFields.keySet());
        assertTrue(poOnly.isEmpty(), name + " poOnly 差分必须为 0：" + poOnly.keySet());
        assertTrue(domOnly.isEmpty(), name + " domainOnly 差分必须为 0：" + domOnly.keySet());
        assertEquals(poFields, domFields, name + " 同名两侧字段类型必须一致");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    void null入参双向返回null(String name) {
        Fixture f = fixture(name);
        assertNull(f.toDomain(null));
        assertNull(f.toPO(null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    void 全null字段往返后仍为null(String name) {
        Fixture f = fixture(name);
        Object dom = f.toDomain(f.newPo());
        for (Field field : instanceFields(f.dom())) {
            assertNull(get(field, dom), name + " 转换器不得给域侧注入默认值：" + field.getName());
        }
        Object po = f.toPO(f.newDom());
        for (Field field : instanceFields(f.po())) {
            assertNull(get(field, po), name + " 转换器不得给 PO 侧注入默认值：" + field.getName());
        }
    }

    private static Map<String, Class<?>> fieldMap(Class<?> type) {
        Map<String, Class<?>> out = new LinkedHashMap<>();
        for (Field f : instanceFields(type)) {
            out.put(f.getName(), f.getType());
        }
        return out;
    }
}
