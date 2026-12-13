package org.flowengine.infrastructure.carousel.persistence.converter;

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
import static org.flowengine.infrastructure.carousel.persistence.converter.CarouselConverterTestSupport.fillAllFields;
import static org.flowengine.infrastructure.carousel.persistence.converter.CarouselConverterTestSupport.get;
import static org.flowengine.infrastructure.carousel.persistence.converter.CarouselConverterTestSupport.instanceFields;

/**
 * M4 carousel 批 2 个手写转换器的 PO↔域模型往返等价锁定（口径照 PmPoConverterRoundTripEquivalenceTest）。
 *
 * <p>car1 先例口径：创建初始化 null 覆盖语义在实体方法里，转换器只保证「差分=0 的全字段搬运」，
 * 不引入任何 null/默认值加工——round-trip 与全 null 往返逐字段锁定。
 */
@DisplayName("CAROUSEL 批 2 转换器 PO↔域往返等价与字段集差分锁定")
@Tag("dev")
class CarouselPoConverterRoundTripEquivalenceTest {

    private static final String CONV_PKG = "org.flowengine.infrastructure.carousel.persistence.converter.";
    private static final String PO_PKG = "org.flowengine.infrastructure.carousel.persistence.";
    private static final String DOM_PKG = "org.flowengine.domain.model.carousel.entity.";

    static Stream<String> converters() {
        return Stream.of("Carousel", "CarouselImage");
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
        assertThat(poFields).as("PO 侧字段集（名/类型）必须与域实体逐字一致")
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
