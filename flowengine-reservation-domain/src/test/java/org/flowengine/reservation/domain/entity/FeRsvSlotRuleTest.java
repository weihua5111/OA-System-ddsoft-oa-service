package org.flowengine.reservation.domain.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.reservation.domain.valueobject.SlotTimeRange;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 时段规则实体的展开与生效期测试。
 *
 * <p>规则原在 SlotInventoryApplicationService 的私有方法里，只能隔着生成流程间接测。
 * 搬进实体后逐条钉住：生效期闭区间、固定场次优先、滚动切分的间隔缺省链、
 * 末档收口与 runaway 上限。这些算法写错不抛异常，只会让运营看到
 * 「今天多了几个奇怪的时段」，属于必须钉住的那类问题。
 */
@Tag("dev")
class FeRsvSlotRuleTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 12);
    private final ObjectMapper objectMapper = new ObjectMapper();

    private FeRsvSlotRule rolling(LocalTime from, LocalTime to) {
        return new FeRsvSlotRule().setId(1L).setTimeFrom(from).setTimeTo(to);
    }

    // ---------- isEffectiveOn ----------

    @Test
    void 起止日期均不限时任何一天都生效() {
        assertTrue(rolling(null, null).isEffectiveOn(DAY));
    }

    @Test
    void 生效期是闭区间边界当天生效() {
        FeRsvSlotRule rule = rolling(null, null).setDateFrom(DAY).setDateTo(DAY);
        assertTrue(rule.isEffectiveOn(DAY));
        assertFalse(rule.isEffectiveOn(DAY.minusDays(1)));
        assertFalse(rule.isEffectiveOn(DAY.plusDays(1)));
    }

    @Test
    void 只配起始或只配截止时另一侧不限() {
        assertFalse(rolling(null, null).setDateFrom(DAY.plusDays(1)).isEffectiveOn(DAY));
        assertTrue(rolling(null, null).setDateFrom(DAY.minusDays(1)).isEffectiveOn(DAY));
        assertFalse(rolling(null, null).setDateTo(DAY.minusDays(1)).isEffectiveOn(DAY));
        assertTrue(rolling(null, null).setDateTo(DAY.plusDays(1)).isEffectiveOn(DAY));
    }

    // ---------- expandRanges：滚动切分 ----------

    @Test
    void 按间隔滚动切分且末档按实际结束时间收口() {
        FeRsvSlotRule rule = rolling(LocalTime.of(9, 0), LocalTime.of(10, 10)).setIntervalMin(30);
        List<SlotTimeRange> ranges = rule.expandRanges(objectMapper);
        assertEquals(3, ranges.size());
        assertEquals(new SlotTimeRange(LocalTime.of(9, 0), LocalTime.of(9, 30)), ranges.get(0));
        assertEquals(new SlotTimeRange(LocalTime.of(9, 30), LocalTime.of(10, 0)), ranges.get(1));
        assertEquals(new SlotTimeRange(LocalTime.of(10, 0), LocalTime.of(10, 10)), ranges.get(2),
                "末档必须收口到 10:10，不得越界到截止时间之后");
    }

    @Test
    void 间隔缺省链先取时段长度再兜底三十分钟() {
        // intervalMin 非正 → 用 slotMinutes
        List<SlotTimeRange> byLength = rolling(LocalTime.of(9, 0), LocalTime.of(10, 0))
                .setIntervalMin(0).setSlotMinutes(60).expandRanges(objectMapper);
        assertEquals(1, byLength.size());
        assertEquals(new SlotTimeRange(LocalTime.of(9, 0), LocalTime.of(10, 0)), byLength.get(0));
        // 两者都没配 → 30 分钟
        List<SlotTimeRange> byDefault = rolling(LocalTime.of(9, 0), LocalTime.of(10, 0))
                .expandRanges(objectMapper);
        assertEquals(2, byDefault.size());
        assertEquals(LocalTime.of(9, 30), byDefault.get(0).end());
    }

    @Test
    void 间隔为正时优先于时段长度() {
        List<SlotTimeRange> ranges = rolling(LocalTime.of(9, 0), LocalTime.of(10, 0))
                .setIntervalMin(15).setSlotMinutes(60).expandRanges(objectMapper);
        assertEquals(4, ranges.size());
    }

    @Test
    void 缺时间范围且无固定场次时返回空不抛异常() {
        assertTrue(rolling(null, null).expandRanges(objectMapper).isEmpty());
        assertTrue(rolling(LocalTime.of(9, 0), null).expandRanges(objectMapper).isEmpty());
        // to 不晚于 from 同样视为没配完整
        assertTrue(rolling(LocalTime.of(10, 0), LocalTime.of(9, 0)).expandRanges(objectMapper).isEmpty());
        assertTrue(rolling(LocalTime.of(9, 0), LocalTime.of(9, 0)).expandRanges(objectMapper).isEmpty());
    }

    @Test
    void 展开档数被五百上限截断() {
        // 00:00-23:59 每 1 分钟一档 = 1439 档，必须截到 500
        List<SlotTimeRange> ranges = rolling(LocalTime.MIDNIGHT, LocalTime.of(23, 59))
                .setIntervalMin(1).expandRanges(objectMapper);
        assertEquals(500, ranges.size());
        assertEquals(FeRsvSlotRule.MAX_RANGES_PER_RULE, ranges.size());
    }

    // ---------- expandRanges：固定场次 ----------

    @Test
    void 固定场次优先于滚动切分且允许不等长() {
        FeRsvSlotRule rule = rolling(LocalTime.of(9, 0), LocalTime.of(12, 0)).setIntervalMin(60)
                .setSessions("[{\"start\":\"09:30\",\"end\":\"09:45\"},{\"start\":\"10:00\",\"end\":\"11:00\"}]");
        List<SlotTimeRange> ranges = rule.expandRanges(objectMapper);
        assertEquals(2, ranges.size());
        assertEquals(new SlotTimeRange(LocalTime.of(9, 30), LocalTime.of(9, 45)), ranges.get(0));
        assertEquals(new SlotTimeRange(LocalTime.of(10, 0), LocalTime.of(11, 0)), ranges.get(1));
    }

    @Test
    void 场次时间兼容秒数写法() {
        FeRsvSlotRule rule = rolling(null, null)
                .setSessions("[{\"start\":34200,\"end\":36000}]");
        List<SlotTimeRange> ranges = rule.expandRanges(objectMapper);
        assertEquals(1, ranges.size());
        assertEquals(new SlotTimeRange(LocalTime.of(9, 30), LocalTime.of(10, 0)), ranges.get(0));
    }

    @Test
    void 起止缺失或倒挂的场次被跳过() {
        FeRsvSlotRule rule = rolling(null, null).setSessions(
                "[{\"start\":\"09:00\"},{\"end\":\"10:00\"},"
                        + "{\"start\":\"11:00\",\"end\":\"10:00\"},"
                        + "{\"start\":\"10:00\",\"end\":\"10:00\"},"
                        + "{\"start\":\"09:00\",\"end\":\"09:30\"}]");
        List<SlotTimeRange> ranges = rule.expandRanges(objectMapper);
        assertEquals(1, ranges.size());
        assertEquals(new SlotTimeRange(LocalTime.of(9, 0), LocalTime.of(9, 30)), ranges.get(0));
    }

    @Test
    void 非法JSON退回滚动切分不中断生成() {
        FeRsvSlotRule rule = rolling(LocalTime.of(9, 0), LocalTime.of(10, 0))
                .setIntervalMin(60).setSessions("这不是 JSON");
        List<SlotTimeRange> ranges = rule.expandRanges(objectMapper);
        assertEquals(1, ranges.size());
        assertEquals(new SlotTimeRange(LocalTime.of(9, 0), LocalTime.of(10, 0)), ranges.get(0));
    }

    @Test
    void 非数组或空数组的场次同样退回滚动切分() {
        for (String sessions : new String[]{"{\"start\":\"09:00\"}", "[]"}) {
            FeRsvSlotRule rule = rolling(LocalTime.of(9, 0), LocalTime.of(10, 0))
                    .setIntervalMin(60).setSessions(sessions);
            List<SlotTimeRange> ranges = rule.expandRanges(objectMapper);
            assertEquals(1, ranges.size(), "sessions=" + sessions + " 应退回滚动切分");
        }
    }

    @Test
    void 空白场次直接走滚动切分() {
        FeRsvSlotRule rule = rolling(LocalTime.of(9, 0), LocalTime.of(10, 0))
                .setIntervalMin(60).setSessions("   ");
        assertEquals(1, rule.expandRanges(objectMapper).size());
    }
}