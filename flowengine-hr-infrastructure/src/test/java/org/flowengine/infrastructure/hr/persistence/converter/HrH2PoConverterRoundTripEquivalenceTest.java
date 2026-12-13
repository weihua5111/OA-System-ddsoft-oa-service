package org.flowengine.infrastructure.hr.persistence.converter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.flowengine.infrastructure.hr.persistence.converter.HrH1ConverterTestSupport.fillAllFields;
import static org.flowengine.infrastructure.hr.persistence.converter.HrH1ConverterTestSupport.get;
import static org.flowengine.infrastructure.hr.persistence.converter.HrH1ConverterTestSupport.instanceFields;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M4 hr H2 批 10 个手写转换器的 PO↔域模型往返等价与字段集差分锁定
 * （照 HrH1PoConverterRoundTripEquivalenceTest 口径，复用同一反射工具箱）。
 *
 * <ul>
 *   <li>全字段填互不相同的样本值，PO→域→PO 与 域→PO→域 两个方向逐字段比对；</li>
 *   <li>两侧字段集差分（poOnly / domainOnly）必须为 0，任何一侧新增/删除字段都会红；</li>
 *   <li>null 入参两侧同返回 null；全 null 字段往返后仍为 null（转换器不注入默认值，
 *       createTime 等审计列的补齐语义只在仓储实现里，不在转换器里）。</li>
 * </ul>
 */
@DisplayName("hr H2 十转换器 PO↔域往返等价与字段集差分锁定")
@Tag("dev")
class HrH2PoConverterRoundTripEquivalenceTest {

    private static final String CONV_PKG = "org.flowengine.infrastructure.hr.persistence.converter.";
    private static final String PO_PKG = "org.flowengine.infrastructure.hr.persistence.";
    private static final String DOM_ROOT = "org.flowengine.hr.domain.";

    static Stream<Arguments> converters() {
        return Stream.of(
                Arguments.of("HrReminder", "core"),
                Arguments.of("HrCertificate", "core"),
                Arguments.of("HrChangeLog", "core"),
                Arguments.of("HrHeadcount", "core"),
                Arguments.of("HrTalent", "core"),
                Arguments.of("HrRegularization", "core"),
                Arguments.of("HrOffboarding", "core"),
                Arguments.of("HrCourse", "talent"),
                Arguments.of("HrTrainingPlan", "talent"),
                Arguments.of("HrSocialEnrollment", "payroll"));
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

    private static Fixture fixture(String name, String domPkg) {
        try {
            Class<?> po = Class.forName(PO_PKG + name + "PO");
            Class<?> dom = Class.forName(DOM_ROOT + domPkg + ".entity." + name);
            Class<?> conv = Class.forName(CONV_PKG + name + "Converter");
            return new Fixture(po, dom, conv.getMethod("toDomain", po), conv.getMethod("toPO", dom));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    void po到域到po_全字段往返相等(String name, String domPkg) {
        Fixture f = fixture(name, domPkg);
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
    void 域到po到域_全字段往返相等(String name, String domPkg) {
        Fixture f = fixture(name, domPkg);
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
    void 字段集差分为零_两侧字段名与类型一致(String name, String domPkg) {
        Fixture f = fixture(name, domPkg);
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
    void null入参双向返回null(String name, String domPkg) {
        Fixture f = fixture(name, domPkg);
        assertNull(f.toDomain(null));
        assertNull(f.toPO(null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    void 全null字段往返后仍为null(String name, String domPkg) {
        Fixture f = fixture(name, domPkg);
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
