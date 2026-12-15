package org.flowengine.im.infrastructure.persistence.converter;

import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * M4 im I1 批 9 个手写转换器的 PO↔域模型往返等价与字段集差分锁定
 * （照 studio B1 / HrH2 口径：反射填充互不相同样本值，差分必须为 0）。
 *
 * <p>两处与「纯逐字拷贝」有意分叉的字段（语义均复刻剥离前的运行时行为，测试单列说明）：
 * <ul>
 *   <li>ImGroupMember.role——toDomain 走归一化 setter、toPO 走归一化 getter，与当年
 *       XML resultMap 经 setter 归一化、MP insert/update 经 getter 取值的口径同源；
 *       样本值取归一化不动点（owner/admin/member），null 往返按写入语义落 "member"。</li>
 *   <li>ImGroup.members——聚合根成员集合为 final 字段，toDomain 走 addAll，
 *       与剥离前「resultMap 不触碰该字段、聚合内部集合恒空/自持」行为等值（内容比对）。</li>
 * </ul>
 */
@Tag("dev")
@DisplayName("im I1 九转换器 PO↔域往返等价与字段集差分锁定")
class ImM4PoConverterRoundTripEquivalenceTest {

    private static final String CONV_PKG = "org.flowengine.im.infrastructure.persistence.converter.";
    private static final String PO_PKG = "org.flowengine.im.infrastructure.persistence.po.";
    private static final String AGG_PKG = "org.flowengine.im.domain.model.aggregate.";
    private static final String ENT_PKG = "org.flowengine.im.domain.model.entity.";

    /** 归一化 setter 的字段样本值取不动点集（见类注释）。 */
    private static final String[] ROLE_FIXPOINTS = {"owner", "admin", "member"};

    static Stream<Arguments> pairs() {
        return Stream.of(
                Arguments.of("ImGroup", AGG_PKG),
                Arguments.of("ImGroupMember", AGG_PKG),
                Arguments.of("ImGroupInvite", AGG_PKG),
                Arguments.of("ImGroupAnnouncement", ENT_PKG),
                Arguments.of("ImGroupAnnouncementRead", ENT_PKG),
                Arguments.of("ImMessageAuditLog", ENT_PKG),
                Arguments.of("ImMessageReport", ENT_PKG),
                Arguments.of("ImSensitiveWord", ENT_PKG),
                Arguments.of("ImUserBlacklist", ENT_PKG));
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

        Object toDomain(Object v) {
            try {
                return toDomain.invoke(null, v);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        Object toPO(Object v) {
            try {
                return toPO.invoke(null, v);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static Fixture fixture(String name, String domPkg) {
        try {
            Class<?> po = Class.forName(PO_PKG + name + "PO");
            Class<?> dom = Class.forName(domPkg + name);
            Class<?> conv = Class.forName(CONV_PKG + name + "Converter");
            return new Fixture(po, dom, conv.getMethod("toDomain", po), conv.getMethod("toPO", dom));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<Field> instanceFields(Class<?> type) {
        return java.util.Arrays.stream(type.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
                .peek(f -> f.setAccessible(true))
                .collect(Collectors.toList());
    }

    private static Object get(Field f, Object target) {
        try {
            return f.get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Field f, Object target, Object value) {
        try {
            f.set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 全字段填互不相同的样本值；role 取归一化不动点（见类注释）。 */
    private static void fillAllFields(Object target) {
        int seq = 0;
        for (Field f : instanceFields(target.getClass())) {
            seq++;
            set(f, target, sampleValue(f, seq));
        }
    }

    private static Object sampleValue(Field f, int seq) {
        if (f.getName().equals("role")) {
            return ROLE_FIXPOINTS[seq % ROLE_FIXPOINTS.length];
        }
        Class<?> t = f.getType();
        if (t == String.class) {
            return f.getName() + "-v" + seq;
        }
        if (t == Long.class || t == long.class) {
            return 10_000L + seq;
        }
        if (t == Integer.class || t == int.class) {
            return seq;
        }
        if (t == Boolean.class) {
            return seq % 2 == 0;
        }
        if (t == boolean.class) {
            return seq % 2 == 0;
        }
        if (t == LocalDateTime.class) {
            return LocalDateTime.of(2026, 1, 1, 8, 0).plusMinutes(seq);
        }
        if (t == List.class) {
            return new ArrayList<>();
        }
        throw new IllegalStateException("未支持的字段类型: " + t + " (" + f.getName() + ")，请扩展样本值生成器");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairs")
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
    @MethodSource("pairs")
    void 域到po到域_全字段往返相等(String name, String domPkg) {
        Fixture f = fixture(name, domPkg);
        Object dom = f.newDom();
        fillAllFields(dom);
        Object back = f.toDomain(f.toPO(dom));
        for (Field field : instanceFields(f.dom())) {
            if (field.getType() == List.class) {
                // ImGroup.members：toDomain 走 addAll（final 字段不可整体替换），比内容不比引用
                assertEquals(get(field, dom), get(field, back),
                        name + " 域→PO→域 列表内容不一致：" + field.getName());
            } else {
                assertEquals(get(field, dom), get(field, back),
                        name + " 域→PO→域 字段丢失或串线：" + field.getName());
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairs")
    void 字段集两侧差分等于零(String name, String domPkg) {
        Fixture f = fixture(name, domPkg);
        List<String> domNames = instanceFields(f.dom()).stream().map(Field::getName).collect(Collectors.toList());
        List<String> poNames = instanceFields(f.po()).stream().map(Field::getName).collect(Collectors.toList());
        List<String> domOnly = domNames.stream().filter(n -> !poNames.contains(n)).collect(Collectors.toList());
        List<String> poOnly = poNames.stream().filter(n -> !domNames.contains(n)).collect(Collectors.toList());
        assertEquals(List.of(), domOnly, name + " 领域侧独有字段（PO 未承接）");
        assertEquals(List.of(), poOnly, name + " PO 侧独有字段（实体已无对应）");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairs")
    void null入参两侧均返回null(String name, String domPkg) {
        Fixture f = fixture(name, domPkg);
        assertNull(f.toDomain(null));
        assertNull(f.toPO(null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairs")
    void 全null字段往返后仍为null(String name, String domPkg) {
        Fixture f = fixture(name, domPkg);
        // ImGroupMember.role 走归一化 setter（null→member），ImGroupAnnouncement.deleted
        // 保留域侧 false 默认值，ImGroup.members 是 final 空列表（剥离前 resultMap 也不触碰）——
        // 三处即剥离前的写入/装载语义，豁免清单与 behaviorLock 注释一致。
        List<String> exempt = switch (name) {
            case "ImGroupMember" -> List.of("role");
            case "ImGroupAnnouncement" -> List.of("deleted");
            case "ImGroup" -> List.of("members");
            default -> List.of();
        };
        Object dom = f.toDomain(f.newPo());
        Object poBack = f.toPO(dom);
        for (Field field : instanceFields(f.po())) {
            if (!field.getType().isPrimitive() && !exempt.contains(field.getName())) {
                assertNull(get(field, poBack), name + " 全 null PO 往返后字段被注入默认值：" + field.getName());
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairs")
    void toPO瞬态字段引用透传不重建(String name, String domPkg) {
        if (!name.equals("ImGroup")) {
            return;
        }
        Fixture f = fixture(name, domPkg);
        ImGroup dom = (ImGroup) f.newDom();
        dom.getMembers().add(new ImGroupMember());
        Object po = f.toPO(dom);
        assertSame(dom.getMembers(), get(instanceFields(f.po()).stream()
                .filter(x -> x.getName().equals("members")).findFirst().orElseThrow(), po));
    }
}
