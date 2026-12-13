package org.flowengine.configuration.infrastructure.persistence.converter;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.flowengine.configuration.infrastructure.persistence.converter.ConfigurationConverterTestSupport.fillAllFields;
import static org.flowengine.configuration.infrastructure.persistence.converter.ConfigurationConverterTestSupport.get;
import static org.flowengine.configuration.infrastructure.persistence.converter.ConfigurationConverterTestSupport.instanceFields;

/**
 * M4 configuration 批 5 个手写转换器的 PO↔域模型往返等价锁定（口径照 PmPoConverterRoundTripEquivalenceTest）。
 *
 * <ul>
 *   <li>两侧字段集差分必须为 0（SystemConfig 80 列逐字段锁定，防「实体加列转换器漏抄」）；</li>
 *   <li>全字段填互不相同的样本值，双向往返逐字段比对；</li>
 *   <li>null 入参两侧同返回 null；全 null 对象往返后仍全 null；</li>
 *   <li>copyBackToDomain 全字段回填——保持纯化前「MP 直接写实体」的即读语义；</li>
 *   <li>列表转换保持可变 ArrayList，null 列表返回空列表。</li>
 * </ul>
 */
@DisplayName("CONFIGURATION 批 5 转换器 PO↔域往返等价与字段集差分锁定")
@Tag("dev")
class ConfigurationPoConverterRoundTripEquivalenceTest {

    private static final String CONV_PKG =
            "org.flowengine.configuration.infrastructure.configuration.persistence.converter.";
    private static final String PO_PKG =
            "org.flowengine.configuration.infrastructure.configuration.persistence.";
    private static final String DOM_PKG =
            "org.flowengine.configuration.domain.model.configuration.entity.";

    static Stream<String> converters() {
        return Stream.of("AppIcon", "CssSetting", "IndexSetting", "PersonalInformation", "SystemConfig");
    }

    private static Class<?> conv(String name) throws Exception {
        return Class.forName(CONV_PKG + name + "Converter");
    }

    private static Class<?> po(String name) throws Exception {
        return Class.forName(PO_PKG + name + "PO");
    }

    private static Class<?> dom(String name) throws Exception {
        return Class.forName(DOM_PKG + name);
    }

    private static Object invoke(Class<?> conv, String method, Class<?> paramType, Object arg) throws Exception {
        return conv.getMethod(method, paramType).invoke(null, arg);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    void 字段集差分为零且双向往返逐字段相等(String name) throws Exception {
        List<Field> domFields = instanceFields(dom(name));
        List<Field> poFields = instanceFields(po(name));
        assertThat(poFields).as("PO 侧字段集（名/类型/顺序）必须与域实体逐字一致")
                .extracting(f -> f.getName() + ":" + f.getType().getSimpleName())
                .containsExactlyElementsOf(domFields.stream()
                        .map(f -> f.getName() + ":" + f.getType().getSimpleName()).toList());

        Object poInstance = po(name).getDeclaredConstructor().newInstance();
        fillAllFields(poInstance);
        Object domain = invoke(conv(name), "toDomain", po(name), poInstance);
        Object backToPo = invoke(conv(name), "toPO", dom(name), domain);
        for (Field f : poFields) {
            assertThat(get(f, backToPo)).as("PO→域→PO 字段 " + f.getName()).isEqualTo(get(f, poInstance));
        }

        Object domInstance = dom(name).getDeclaredConstructor().newInstance();
        fillAllFields(domInstance);
        Object po2 = invoke(conv(name), "toPO", dom(name), domInstance);
        Object backToDom = invoke(conv(name), "toDomain", po(name), po2);
        for (Field f : domFields) {
            assertThat(get(f, backToDom)).as("域→PO→域 字段 " + f.getName()).isEqualTo(get(f, domInstance));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    void null入参与全null对象语义不变(String name) throws Exception {
        assertThat(invoke(conv(name), "toDomain", po(name), null)).isNull();
        assertThat(invoke(conv(name), "toPO", dom(name), null)).isNull();

        Object emptyPo = po(name).getDeclaredConstructor().newInstance();
        Object domain = invoke(conv(name), "toDomain", po(name), emptyPo);
        for (Field f : instanceFields(dom(name))) {
            assertThat(get(f, domain)).as("全 null PO 转域后字段 " + f.getName() + " 必须仍为 null").isNull();
        }
        Object emptyDom = dom(name).getDeclaredConstructor().newInstance();
        Object po = invoke(conv(name), "toPO", dom(name), emptyDom);
        for (Field f : instanceFields(po(name))) {
            assertThat(get(f, po)).as("全 null 域转 PO 后字段 " + f.getName() + " 必须仍为 null").isNull();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    void 落库回填保持实体就地更新语义(String name) throws Exception {
        Object poInstance = po(name).getDeclaredConstructor().newInstance();
        fillAllFields(poInstance);
        Object domInstance = dom(name).getDeclaredConstructor().newInstance();
        conv(name).getMethod("copyBackToDomain", po(name), dom(name)).invoke(null, poInstance, domInstance);
        for (Field pf : instanceFields(po(name))) {
            Field df = instanceFields(dom(name)).stream()
                    .filter(f -> f.getName().equals(pf.getName()))
                    .findFirst().orElseThrow();
            assertThat(get(df, domInstance)).as("copyBack 字段 " + pf.getName()).isEqualTo(get(pf, poInstance));
        }
        conv(name).getMethod("copyBackToDomain", po(name), dom(name)).invoke(null, null, null);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    @SuppressWarnings("unchecked")
    void 列表转换保持可变且null返回空(String name) throws Exception {
        Method m = conv(name).getMethod("toDomainList", List.class);
        assertThat((List<Object>) m.invoke(null, (Object) null)).isEmpty();

        Object poInstance = po(name).getDeclaredConstructor().newInstance();
        fillAllFields(poInstance);
        List<Object> result = (List<Object>) m.invoke(null, List.of(poInstance));
        assertThat(result).isInstanceOf(ArrayList.class).hasSize(1);
        result.sort((a, b) -> 0);
        List<Field> domFields = instanceFields(dom(name));
        for (Field pf : instanceFields(po(name))) {
            Field df = domFields.stream()
                    .filter(f -> f.getName().equals(pf.getName()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("域实体缺少 PO 字段 " + pf.getName()));
            assertThat(get(df, result.get(0))).as("列表转换字段 " + pf.getName()).isEqualTo(get(pf, poInstance));
        }
    }
}
