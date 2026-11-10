package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.infrastructure.persistence.FeOkrBlockerPO;
import org.flowengine.okr.infrastructure.persistence.FeOkrChangeLogPO;
import org.flowengine.okr.infrastructure.persistence.FeOkrCheckinPO;
import org.flowengine.okr.infrastructure.persistence.FeOkrCyclePO;
import org.flowengine.okr.infrastructure.persistence.FeOkrKeyResultPO;
import org.flowengine.okr.infrastructure.persistence.FeOkrObjectivePO;
import org.flowengine.okr.infrastructure.persistence.FeOkrRelationPO;
import org.flowengine.okr.infrastructure.persistence.FeOkrReportPO;
import org.flowengine.okr.infrastructure.persistence.FeOkrReviewPO;
import org.flowengine.okr.infrastructure.persistence.FeOkrScorePO;
import org.flowengine.okr.infrastructure.persistence.FeOkrTaskLinkPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 转换器<b>字段完整性</b>测试。
 *
 * <p>20261106-chenweihua：本模块的转换器全是手写逐字段赋值（规范 §5.3 不引 MapStruct）。
 * 手写映射最典型的两类缺陷都在这里：
 * <ol>
 *   <li><b>漏字段</b>——加列时只加了 PO 和 DDL，忘了加转换；界面表现为该字段永远为空，
 *       且保存一次就把库里的值洗成 null，属于会丢数据的静默缺陷；</li>
 *   <li><b>接错线</b>——{@code setStartValue(po.getTargetValue())} 这类复制粘贴错误，
 *       单看两行代码都对，合起来是数据错位。</li>
 * </ol>
 * 两类靠人读代码都不靠谱，所以用反射把「PO 每个字段」和「往返一次后的同一字段」
 * 直接比对：每个字段给<b>互不相同</b>的值，错位和漏映射都会立刻显形。
 *
 * <p>新增列时不需要改本测试——反射按当前类的字段集取值，这正是它比手写断言更省事的地方。
 */
@Tag("dev")
@DisplayName("OKR 转换器字段完整性")
class OkrConverterFieldCompletenessTest {

    @Nested
    @Tag("dev")
    @DisplayName("往返保真")
    class RoundTrip {

        @Test
        @Tag("dev")
        @DisplayName("周期：PO → 领域 → PO 全字段一致")
        void cycle() {
            assertRoundTrip(FeOkrCyclePO.class, FeOkrCycleConverter::toDomain, FeOkrCycleConverter::toPO);
        }

        @Test
        @Tag("dev")
        @DisplayName("目标：PO → 领域 → PO 全字段一致")
        void objective() {
            assertRoundTrip(FeOkrObjectivePO.class, FeOkrObjectiveConverter::toDomain, FeOkrObjectiveConverter::toPO);
        }

        @Test
        @Tag("dev")
        @DisplayName("关键结果：PO → 领域 → PO 全字段一致")
        void keyResult() {
            assertRoundTrip(FeOkrKeyResultPO.class, FeOkrKeyResultConverter::toDomain, FeOkrKeyResultConverter::toPO);
        }

        @Test
        @Tag("dev")
        @DisplayName("打卡：PO → 领域 → PO 全字段一致")
        void checkin() {
            assertRoundTrip(FeOkrCheckinPO.class, FeOkrCheckinConverter::toDomain, FeOkrCheckinConverter::toPO);
        }

        @Test
        @Tag("dev")
        @DisplayName("阻塞：PO → 领域 → PO 全字段一致")
        void blocker() {
            assertRoundTrip(FeOkrBlockerPO.class, FeOkrBlockerConverter::toDomain, FeOkrBlockerConverter::toPO);
        }

        @Test
        @Tag("dev")
        @DisplayName("通用关联：PO → 领域 → PO 全字段一致（20261110-chenweihua 随 fe_okr_relation 新增）")
        void relation() {
            assertRoundTrip(FeOkrRelationPO.class, FeOkrRelationConverter::toDomain, FeOkrRelationConverter::toPO);
        }

        @Test
        @Tag("dev")
        @DisplayName("OKR 报告：PO → 领域 → PO 全字段一致（20261110-chenweihua 随 fe_okr_report 新增）")
        void report() {
            assertRoundTrip(FeOkrReportPO.class, FeOkrReportConverter::toDomain, FeOkrReportConverter::toPO);
        }

        @Test
        @Tag("dev")
        @DisplayName("评分：PO → 领域 → PO 全字段一致")
        void score() {
            assertRoundTrip(FeOkrScorePO.class, FeOkrScoreConverter::toDomain, FeOkrScoreConverter::toPO);
        }

        @Test
        @Tag("dev")
        @DisplayName("变更留痕：PO → 领域 → PO 全字段一致")
        void changeLog() {
            assertRoundTrip(FeOkrChangeLogPO.class, FeOkrChangeLogConverter::toDomain, FeOkrChangeLogConverter::toPO);
        }

        @Test
        @Tag("dev")
        @DisplayName("复盘：PO → 领域 → PO 全字段一致")
        void review() {
            assertRoundTrip(FeOkrReviewPO.class, FeOkrReviewConverter::toDomain, FeOkrReviewConverter::toPO);
        }

        @Test
        @Tag("dev")
        @DisplayName("任务关联：PO → 领域 → PO 全字段一致")
        void taskLink() {
            assertRoundTrip(FeOkrTaskLinkPO.class, FeOkrTaskLinkConverter::toDomain, FeOkrTaskLinkConverter::toPO);
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("空值入参")
    class NullInput {

        @Test
        @Tag("dev")
        @DisplayName("toDomain(null) / toPO(null) 返回 null 而不是抛 NPE")
        void shouldReturnNullForNull() {
            // 仓储层在「查不到」时返回 null，转换器若抛 NPE 会把「没有数据」变成 500
            assertNull(FeOkrCycleConverter.toDomain(null), "toDomain(null) 应返回 null");
            assertNull(FeOkrCycleConverter.toPO(null), "toPO(null) 应返回 null");
            assertNull(FeOkrKeyResultConverter.toDomain(null));
            assertNull(FeOkrKeyResultConverter.toPO(null));
            assertNull(FeOkrCheckinConverter.toDomain(null));
            assertNull(FeOkrCheckinConverter.toPO(null));
        }
    }

    /**
     * 反射往返比对。
     *
     * @param poClass   PO 类型
     * @param toDomain  PO → 领域实体
     * @param toPO      领域实体 → PO
     */
    private static <P, D> void assertRoundTrip(Class<P> poClass,
                                               java.util.function.Function<P, D> toDomain,
                                               java.util.function.Function<D, P> toPO) {
        try {
            P original = populate(poClass);
            D domain = toDomain.apply(original);
            assertNotNull(domain, poClass.getSimpleName() + " 的 toDomain 不应返回 null");
            P back = toPO.apply(domain);
            assertNotNull(back, poClass.getSimpleName() + " 的 toPO 不应返回 null");

            List<String> broken = new ArrayList<>();
            for (Field field : persistentFields(poClass)) {
                Object before = read(field, original);
                Object after = read(field, back);
                if (!java.util.Objects.equals(before, after)) {
                    broken.add(field.getName() + "：转换前=" + before + "，往返后=" + after);
                }
            }
            assertTrue(broken.isEmpty(), poClass.getSimpleName() + " 有 " + broken.size()
                    + " 个字段在往返中丢失或被接错（漏映射会让该列每次保存都被洗成 null）：\n"
                    + String.join("\n", broken));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("反射构造 " + poClass.getSimpleName() + " 失败", e);
        }
    }

    /** 实例化并给每个可写属性填入互不相同的非空值 */
    private static <P> P populate(Class<P> poClass) throws ReflectiveOperationException {
        P instance = poClass.getDeclaredConstructor().newInstance();
        int index = 0;
        for (Field field : persistentFields(poClass)) {
            Method setter = setterOf(poClass, field);
            if (setter == null) {
                continue;
            }
            setter.invoke(instance, sampleValue(field.getType(), field.getName(), index++));
        }
        return instance;
    }

    private static List<Field> persistentFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Field field : type.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) {
                continue;
            }
            field.setAccessible(true);
            fields.add(field);
        }
        // 固定顺序，让失败信息的字段列表在两次运行间可比
        fields.sort(Comparator.comparing(Field::getName));
        return fields;
    }

    private static Method setterOf(Class<?> type, Field field) {
        String name = "set" + Character.toUpperCase(field.getName().charAt(0)) + field.getName().substring(1);
        try {
            return type.getMethod(name, field.getType());
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static Object read(Field field, Object target) throws ReflectiveOperationException {
        return field.get(target);
    }

    /**
     * 按「类型 + 字段名」生成确定性的非空样本值。
     *
     * <p>取值随字段名变化是关键：所有字段都填 1L 时，{@code setA(getB())} 这类接错线看不出来。
     */
    private static Object sampleValue(Class<?> type, String fieldName, int index) {
        int seed = Math.abs(fieldName.hashCode() % 1000) + index;
        Map<Class<?>, Object> byType = new LinkedHashMap<>();
        byType.put(String.class, "V_" + fieldName + "_" + index);
        byType.put(Long.class, (long) seed + 9_000_000_000L);
        byType.put(Integer.class, seed + 100);
        byType.put(BigDecimal.class, new BigDecimal(seed + ".50"));
        byType.put(LocalDateTime.class, LocalDateTime.of(2026, 1, 1, 8, 0).plusDays(seed));
        byType.put(LocalDate.class, LocalDate.of(2026, 1, 1).plusDays(seed));
        Object value = byType.get(type);
        assertNotNull(value, "样本值未覆盖的类型：" + type.getName() + "（字段 " + fieldName + "）");
        return value;
    }
}
