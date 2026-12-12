package org.flowengine.crm.infrastructure.persistence.converter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.flowengine.crm.infrastructure.persistence.converter.CrmConverterTestSupport.get;
import static org.flowengine.crm.infrastructure.persistence.converter.CrmConverterTestSupport.set;

/**
 * target_ids / expense_ids 三个 jsonb↔List&lt;String&gt; 转换器的解析语义锁定。
 *
 * <p>现状口径（只锁不改）：
 * <ul>
 *   <li>toDomain：null/空白 → 空列表（非 null）；脏 JSON（非数组文本）→ 空列表不抛异常；
 *       数组内 null 元素跳过，数字元素 String.valueOf 字符串化；</li>
 *   <li>toPO：null 列表 → 文本 "[]"（不是 null）；空列表 → "[]"；有值 → hutool 紧凑 JSON。</li>
 * </ul>
 */
@DisplayName("EmailTask/SmsTask/Reimbursement jsonb 列表解析语义锁定")
@Tag("dev")
@Tag("local")
class CrmConverterJsonListSemanticsTest {

    record JsonCase(String convName, Class<?> conv, Class<?> po, Class<?> dom, String poField, String domField) {
        Object toDomain(Object poArg) {
            return invoke("toDomain", poArg, po);
        }

        Object toPO(Object domArg) {
            return invoke("toPO", domArg, dom);
        }

        private Object invoke(String method, Object arg, Class<?> paramType) {
            try {
                return conv.getMethod(method, paramType).invoke(null, arg);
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
            return convName + "." + poField;
        }
    }

    private static JsonCase jc(String simple, String poField, String domField) {
        String base = "org.flowengine.crm.infrastructure.persistence.";
        try {
            return new JsonCase(simple,
                    Class.forName(base + "converter." + simple + "Converter"),
                    Class.forName(base + simple + "PO"),
                    Class.forName("org.flowengine.crm.domain.entity." + simple),
                    poField, domField);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    static Stream<JsonCase> cases() {
        return Stream.of(
                jc("FeCrmEmailTask", "targetIds", "targetIds"),
                jc("FeCrmSmsTask", "targetIds", "targetIds"),
                jc("FeCrmReimbursement", "expenseIds", "expenseIds"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    @DisplayName("合法 JSON 数组：文本 → 列表 → 文本逐字往返")
    void 合法数组文本往返等价(JsonCase c) {
        Object po = c.newPo();
        set(po, c.poField(), "[\"1001\",\"1002\"]");

        Object domain = c.toDomain(po);
        assertThat(get(domain, c.domField())).isEqualTo(List.of("1001", "1002"));

        Object back = c.toPO(domain);
        assertThat(get(back, c.poField())).isEqualTo("[\"1001\",\"1002\"]");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    @DisplayName("混合数组：数字元素字符串化、null 元素跳过")
    void 混合数组数字字符串化null跳过(JsonCase c) {
        Object po = c.newPo();
        set(po, c.poField(), "[1001,null,\"1002\"]");

        Object domain = c.toDomain(po);
        assertThat(get(domain, c.domField())).isEqualTo(List.of("1001", "1002"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    @DisplayName("null 与空白文本：解析为空列表而非 null")
    void null与空白解析为空列表(JsonCase c) {
        for (String text : new String[]{null, "", "   "}) {
            Object po = c.newPo();
            set(po, c.poField(), text);
            Object domain = c.toDomain(po);
            assertThat(get(domain, c.domField()))
                    .as("%s 输入 [%s] 应为空列表", c, text)
                    .isEqualTo(new ArrayList<String>());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    @DisplayName("脏 JSON：解析失败按空列表兜底，不抛异常")
    void 脏JSON兜底空列表(JsonCase c) {
        for (String text : new String[]{"not-json", "{\"a\":1}", "[broken"}) {
            Object po = c.newPo();
            set(po, c.poField(), text);
            Object domain = c.toDomain(po);
            assertThat(get(domain, c.domField()))
                    .as("%s 脏输入 [%s] 应兜底空列表", c, text)
                    .isEqualTo(new ArrayList<String>());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    @DisplayName("toPO：null 列表与空列表都写为文本 []，而非 null")
    void null与空列表写为空数组文本(JsonCase c) {
        Object domain = c.newDomain();
        set(domain, c.domField(), null);
        assertThat(get(c.toPO(domain), c.poField())).isEqualTo("[]");

        set(domain, c.domField(), new ArrayList<String>());
        assertThat(get(c.toPO(domain), c.poField())).isEqualTo("[]");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    @DisplayName("全 null 语义：空 PO → 域列表为空；新建域（列表默认空）→ PO 文本为 []")
    void 全null对象两侧默认值锁定(JsonCase c) {
        Object domain = c.toDomain(c.newPo());
        assertThat(get(domain, c.domField())).isEqualTo(new ArrayList<String>());

        Object po = c.toPO(c.newDomain());
        assertThat(get(po, c.poField())).isEqualTo("[]");
    }
}