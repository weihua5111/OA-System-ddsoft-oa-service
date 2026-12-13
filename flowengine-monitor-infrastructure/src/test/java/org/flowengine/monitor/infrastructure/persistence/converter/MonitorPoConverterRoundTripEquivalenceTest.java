package org.flowengine.monitor.infrastructure.persistence.converter;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.monitor.domain.model.aggregate.MonitorWebSocketLog;
import org.flowengine.monitor.infrastructure.persistence.po.MonitorWebSocketLogPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * M4 monitor 批 MonitorWebSocketLog 转换器的 PO↔域模型往返等价锁定（口径照 PmPoConverterRoundTripEquivalenceTest）。
 *
 * <p>字段集差分=0、双向往返逐字段相等、null 入参返回 null、全 null 往返仍全 null、
 * copyBackToDomain 全字段回填（保持纯化前「MP 直接写实体」即读语义）、
 * 列表转换可变且 null 返回空。域↔PO 字段各自按声明类 Field 读取（pm ec8d155cc 修正点）。
 */
@DisplayName("MONITOR 批转换器 PO↔域往返等价与字段集差分锁定")
@Tag("dev")
class MonitorPoConverterRoundTripEquivalenceTest {

    private static final Class<?> DOM;
    private static final Class<?> PO;

    static {
        try {
            DOM = Class.forName("org.flowengine.monitor.domain.model.aggregate.MonitorWebSocketLog");
            PO = Class.forName("org.flowengine.monitor.infrastructure.persistence.po.MonitorWebSocketLogPO");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 声明的全部实例字段（排除 static / synthetic）。 */
    private static List<Field> instanceFields(Class<?> type) {
        List<Field> out = new ArrayList<>();
        for (Field f : type.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
                f.setAccessible(true);
                out.add(f);
            }
        }
        return out;
    }

    private static Object get(Field f, Object target) {
        try {
            return f.get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 按字段类型生成互不相同的非空样本值（String 带字段名盐值），与 Notice/Carousel 支持类口径一致。 */
    private static Object sampleValue(Field f, int seq) {
        Class<?> t = f.getType();
        if (t == String.class) {
            return f.getName() + "-v" + seq;
        }
        if (t == Long.class) {
            return 10_000L + seq;
        }
        if (t == Integer.class) {
            return seq;
        }
        if (t == Date.class) {
            return new Date(1_767_225_600_000L + seq * 60_000L);
        }
        throw new IllegalStateException("未支持的字段类型: " + t + " (" + f.getName() + ")，请扩展样本值生成器");
    }

    private static void fillAllFields(Object target) {
        int seq = 0;
        for (Field f : instanceFields(target.getClass())) {
            seq++;
            try {
                f.set(target, sampleValue(f, seq));
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @Test
    void 字段集差分为零且双向往返逐字段相等() throws Exception {
        List<Field> domFields = instanceFields(DOM);
        List<Field> poFields = instanceFields(PO);
        assertThat(poFields).as("PO 侧字段集（名/类型/顺序）必须与域聚合逐字一致")
                .extracting(f -> f.getName() + ":" + f.getType().getSimpleName())
                .containsExactlyElementsOf(domFields.stream()
                        .map(f -> f.getName() + ":" + f.getType().getSimpleName()).collect(Collectors.toList()));

        Object poInstance = PO.getDeclaredConstructor().newInstance();
        fillAllFields(poInstance);
        Object domain = MonitorWebSocketLogConverter.toDomain((MonitorWebSocketLogPO) (poInstance));
        Object backToPo = MonitorWebSocketLogConverter.toPO((MonitorWebSocketLog) (domain));
        for (Field f : poFields) {
            assertThat(get(f, backToPo)).as("PO→域→PO 字段 " + f.getName()).isEqualTo(get(f, poInstance));
        }

        Object domInstance = DOM.getDeclaredConstructor().newInstance();
        fillAllFields(domInstance);
        Object po2 = MonitorWebSocketLogConverter.toPO((MonitorWebSocketLog) (domInstance));
        Object backToDom = MonitorWebSocketLogConverter.toDomain((MonitorWebSocketLogPO) (po2));
        for (Field f : domFields) {
            assertThat(get(f, backToDom)).as("域→PO→域 字段 " + f.getName()).isEqualTo(get(f, domInstance));
        }
    }

    @Test
    void null入参与全null对象语义不变() throws Exception {
        assertThat(MonitorWebSocketLogConverter.toDomain(null)).isNull();
        assertThat(MonitorWebSocketLogConverter.toPO(null)).isNull();

        Object emptyPo = PO.getDeclaredConstructor().newInstance();
        Object domain = MonitorWebSocketLogConverter.toDomain((MonitorWebSocketLogPO) (emptyPo));
        for (Field f : instanceFields(DOM)) {
            assertThat(get(f, domain)).as("全 null PO 转域后字段 " + f.getName() + " 必须仍为 null").isNull();
        }
        Object emptyDom = DOM.getDeclaredConstructor().newInstance();
        Object po = MonitorWebSocketLogConverter.toPO((MonitorWebSocketLog) (emptyDom));
        for (Field f : instanceFields(PO)) {
            assertThat(get(f, po)).as("全 null 域转 PO 后字段 " + f.getName() + " 必须仍为 null").isNull();
        }
    }

    @Test
    void 落库回填保持实体就地更新语义() throws Exception {
        Object poInstance = PO.getDeclaredConstructor().newInstance();
        fillAllFields(poInstance);
        Object domInstance = DOM.getDeclaredConstructor().newInstance();
        MonitorWebSocketLogConverter.copyBackToDomain((MonitorWebSocketLogPO) (poInstance), (MonitorWebSocketLog) (domInstance));
        for (Field pf : instanceFields(PO)) {
            Field df = instanceFields(DOM).stream()
                    .filter(f -> f.getName().equals(pf.getName()))
                    .findFirst().orElseThrow();
            assertThat(get(df, domInstance)).as("copyBack 字段 " + pf.getName()).isEqualTo(get(pf, poInstance));
        }
        Method m = MonitorWebSocketLogConverter.class.getMethod("copyBackToDomain", PO, DOM);
        m.invoke(null, null, null);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 列表转换保持可变且null返回空() throws Exception {
        Method m = MonitorWebSocketLogConverter.class.getMethod("toDomainList", List.class);
        assertThat((List<Object>) m.invoke(null, (Object) null)).isEmpty();

        Object poInstance = PO.getDeclaredConstructor().newInstance();
        fillAllFields(poInstance);
        List<Object> result = (List<Object>) m.invoke(null, List.of(poInstance));
        assertThat(result).isInstanceOf(ArrayList.class).hasSize(1);
        result.sort((a, b) -> 0);
        List<Field> domFields = instanceFields(DOM);
        for (Field pf : instanceFields(PO)) {
            Field df = domFields.stream()
                    .filter(f -> f.getName().equals(pf.getName()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("域聚合缺少 PO 字段 " + pf.getName()));
            assertThat(get(df, result.get(0))).as("列表转换字段 " + pf.getName()).isEqualTo(get(pf, poInstance));
        }
    }
}
