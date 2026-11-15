package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.infrastructure.persistence.FePartnerPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261115-chenweihua：FePartnerConverter 字段完整性与日期口径测试。
 *
 * <p>手写逐字段映射最典型的两类缺陷（与 okr 的 OkrConverterFieldCompletenessTest 同口径）：
 * <ol>
 *   <li><b>漏字段</b>——加列时只加了 PO 和 DDL，忘了加转换；保存一次就把库里的值洗成 null；</li>
 *   <li><b>接错线</b>——{@code setA(po.getB())} 这类复制粘贴错误，单看两行都对，合起来数据错位。</li>
 * </ol>
 * 用反射给每个字段填<b>互不相同</b>的值再往返比对，两类缺陷都会立刻显形；新增列无需改本测试。
 *
 * <p>日期口径在边界显式转换（契约 00 卷：日期 yyyy-MM-dd、时间戳 yyyy-MM-dd HH:mm:ss），
 * 非法格式必须翻译成中文业务异常，不能让 DateTimeParseException 泄漏成 500。
 */
@Tag("dev")
@Tag("local")
@DisplayName("伙伴主档转换器字段完整性")
class FePartnerConverterTest {

    @Test
    @DisplayName("PO → 领域 → PO 全字段往返一致")
    void 往返保真() {
        assertRoundTrip(FePartnerPO.class, FePartnerConverter::toDomain, FePartnerConverter::toPO);
    }

    @Test
    @DisplayName("toDomain(null) / toPO(null) 返回 null 而不是抛 NPE")
    void 空值入参() {
        // 仓储在「查不到」时返回 null，转换器若抛 NPE 会把「没有数据」变成 500
        assertNull(FePartnerConverter.toDomain(null));
        assertNull(FePartnerConverter.toPO(null));
    }

    @Test
    @DisplayName("日期格式：领域 String ↔ PO LocalDate/LocalDateTime 按契约口径互转")
    void 日期口径() {
        FePartner entity = new FePartner();
        entity.setEstablishDate("2026-01-15");
        entity.setLastFollowTime("2026-11-15 09:30:00");
        FePartnerPO po = FePartnerConverter.toPO(entity);
        assertEquals(LocalDate.of(2026, 1, 15), po.getEstablishDate());
        assertEquals(LocalDateTime.of(2026, 11, 15, 9, 30, 0), po.getLastFollowTime());

        FePartner back = FePartnerConverter.toDomain(po);
        assertEquals("2026-01-15", back.getEstablishDate());
        assertEquals("2026-11-15 09:30:00", back.getLastFollowTime());
    }

    @Test
    @DisplayName("非法日期格式报中文业务异常，不泄漏 DateTimeParseException")
    void 非法日期() {
        FePartner badDate = new FePartner();
        badDate.setEstablishDate("2026/01/15");
        assertEquals("成立日期格式不正确，应为 yyyy-MM-dd",
                assertThrows(ServiceException.class, () -> FePartnerConverter.toPO(badDate)).getMessage());

        FePartner badTime = new FePartner();
        badTime.setLastFollowTime("2026-11-15");
        assertEquals("最后跟进时间格式不正确，应为 yyyy-MM-dd HH:mm:ss",
                assertThrows(ServiceException.class, () -> FePartnerConverter.toPO(badTime)).getMessage());
    }

    // ==================== 反射往返工具（与 okr 同手法） ====================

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
                Object before = field.get(original);
                Object after = field.get(back);
                if (!Objects.equals(before, after)) {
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
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) {
                continue;
            }
            field.setAccessible(true);
            fields.add(field);
        }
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

    /** 取值随字段名变化：所有字段都填同一个值时，接错线看不出来 */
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