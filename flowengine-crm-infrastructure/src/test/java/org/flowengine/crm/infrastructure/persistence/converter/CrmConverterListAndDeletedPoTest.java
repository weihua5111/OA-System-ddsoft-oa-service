package org.flowengine.crm.infrastructure.persistence.converter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.flowengine.crm.infrastructure.persistence.converter.CrmConverterTestSupport.fillAllFields;
import static org.flowengine.crm.infrastructure.persistence.converter.CrmConverterTestSupport.get;
import static org.flowengine.crm.infrastructure.persistence.converter.CrmConverterTestSupport.instanceFields;

/**
 * 列表转换与逻辑删除 toDeletedPO 的语义锁定。
 *
 * <p>覆盖 Schedule/Task/WorkOrder/WorkReport（toDomainList/toPOList/toDeletedPO）
 * 与 TaskComment（仅 toDomainList）。
 *
 * <p>口径：
 * <ul>
 *   <li>列表版 null 入参返回空列表 List.of()；单对象版（toDomain/toPO/toDeletedPO）null→null。
 *       这是<b>刻意双口径</b>而非无意分叉：单对象缺失映射为 null（无对象），集合缺失映射为空集合
 *       （调用方直接迭代/分页无需判空，如 PageResult.of(toDomainList(...))、
 *       updateBatchById(toPOList(...))）。该约定跨模块一致——证据：im 模块 ImGroupConverterImpl
 *       同样 single null→null / list null→List.of()。故保留双口径，不统一。</li>
 *   <li>toDeletedPO 只带 id + delFlag="1" + updateTime=now，其余列全部 null（单列 UPDATE 防并发覆盖）；</li>
 *   <li>#16 已修复：toDeletedPO 原无 null 守卫（null 入参抛 NPE），现补 null→null，
 *       与单对象版 toDomain/toPO 口径一致。</li>
 * </ul>
 */
@DisplayName("CRM 列表转换与 toDeletedPO 逻辑删除语义锁定")
@Tag("dev")
@Tag("local")
class CrmConverterListAndDeletedPoTest {

    record ListCase(String convName, Class<?> conv, Class<?> po, Class<?> dom, boolean hasDeleted) {
        Object call(String method, Object arg, Class<?> paramType) {
            try {
                Method m = conv.getMethod(method, paramType);
                return m.invoke(null, arg);
            } catch (java.lang.reflect.InvocationTargetException e) {
                // 保留被测方法自身抛出的异常类型
                if (e.getCause() instanceof RuntimeException re) {
                    throw re;
                }
                throw new IllegalStateException(e.getCause());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        Object newPo() {
            return create(po);
        }

        Object newDomain() {
            return create(dom);
        }

        private static Object create(Class<?> c) {
            try {
                return c.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public String toString() {
            return convName;
        }
    }

    private static ListCase lc(String simple, boolean hasDeleted) {
        String base = "org.flowengine.crm.infrastructure.persistence.";
        try {
            return new ListCase(simple + "Converter",
                    Class.forName(base + "converter." + simple + "Converter"),
                    Class.forName(base + simple + "PO"),
                    Class.forName("org.flowengine.crm.domain.entity." + simple),
                    hasDeleted);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    static Stream<ListCase> cases() {
        return Stream.of(
                lc("FeCrmSchedule", true),
                lc("FeCrmTask", true),
                lc("FeCrmWorkOrder", true),
                lc("FeCrmWorkReport", true),
                lc("FeCrmTaskComment", false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    @DisplayName("toDomainList：null 与空列表都返回空列表，单元素与 toDomain 逐字段一致")
    void toDomainList口径锁定(ListCase c) throws Exception {
        assertThat(c.call("toDomainList", null, List.class)).isEqualTo(List.of());
        assertThat(c.call("toDomainList", List.of(), List.class)).isEqualTo(List.of());

        Object po = c.newPo();
        fillAllFields(po);
        @SuppressWarnings("unchecked")
        List<Object> result = (List<Object>) c.call("toDomainList", List.of(po), List.class);
        assertThat(result).hasSize(1);

        Object single = c.conv.getMethod("toDomain", c.po).invoke(null, po);
        for (Field f : instanceFields(c.dom)) {
            assertThat(get(f, result.get(0))).as("%s.toDomainList.%s", c, f.getName()).isEqualTo(get(f, single));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    @DisplayName("toPOList：null 与空列表都返回空列表，单元素与 toPO 逐字段一致（TaskComment 无此方法则跳过）")
    void toPOList口径锁定(ListCase c) throws Exception {
        if (!c.hasDeleted()) {
            // TaskCommentConverter 现状只有 toDomainList，没有 toPOList —— 存在性本身也锁住
            assertThatThrownBy(() -> c.conv.getMethod("toPOList", List.class))
                    .isInstanceOf(NoSuchMethodException.class);
            return;
        }
        assertThat(c.call("toPOList", null, List.class)).isEqualTo(List.of());
        assertThat(c.call("toPOList", List.of(), List.class)).isEqualTo(List.of());

        Object domain = c.newDomain();
        fillAllFields(domain);
        @SuppressWarnings("unchecked")
        List<Object> result = (List<Object>) c.call("toPOList", List.of(domain), List.class);
        assertThat(result).hasSize(1);

        Object single = c.conv.getMethod("toPO", c.dom).invoke(null, domain);
        for (Field f : instanceFields(c.po)) {
            assertThat(get(f, result.get(0))).as("%s.toPOList.%s", c, f.getName()).isEqualTo(get(f, single));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    @DisplayName("toDeletedPO：只带 id、delFlag=1、updateTime≈now，其余列全 null")
    void toDeletedPO只带删除三列(ListCase c) {
        if (!c.hasDeleted()) {
            assertThatThrownBy(() -> c.conv.getMethod("toDeletedPO", c.dom))
                    .isInstanceOf(NoSuchMethodException.class);
            return;
        }
        Object domain = c.newDomain();
        fillAllFields(domain);
        Object expectedId = get(domain, "id");

        LocalDateTime before = LocalDateTime.now();
        Object deleted = c.call("toDeletedPO", domain, c.dom);
        LocalDateTime after = LocalDateTime.now();

        assertThat(get(deleted, "id")).isEqualTo(expectedId);
        assertThat(get(deleted, "delFlag")).isEqualTo("1");
        LocalDateTime updateTime = (LocalDateTime) get(deleted, "updateTime");
        assertThat(updateTime).isBetween(before, after);

        for (Field f : instanceFields(c.po)) {
            if (!List.of("id", "delFlag", "updateTime").contains(f.getName())) {
                assertThat(get(f, deleted)).as("%s.toDeletedPO 不应携带 %s", c, f.getName()).isNull();
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    @DisplayName("toDeletedPO(null)：#16 补 null 守卫，返回 null（与单对象版口径一致）")
    void toDeletedPO_null入参返回null(ListCase c) {
        if (!c.hasDeleted()) {
            return;
        }
        assertThat(c.call("toDeletedPO", null, c.dom)).isNull();
    }

    @Test
    @DisplayName("TaskComment：toDomainList 元素内 replyChildren 等非持久化字段保持 null")
    void taskComment列表转换不造非持久化值() throws Exception {
        ListCase c = lc("FeCrmTaskComment", false);
        Object po = c.newPo();
        fillAllFields(po);
        @SuppressWarnings("unchecked")
        List<Object> result = (List<Object>) c.call("toDomainList", List.of(po), List.class);
        assertThat(get(result.get(0), "likeNum")).isNull();
        assertThat(get(result.get(0), "isZan")).isNull();
        assertThat(get(result.get(0), "replyChildren")).isNull();
    }
}