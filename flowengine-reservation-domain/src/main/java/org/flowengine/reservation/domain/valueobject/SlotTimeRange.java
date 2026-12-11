package org.flowengine.reservation.domain.valueobject;

import java.time.LocalTime;

/**
 * 时段起止区间（起含止不含的滚动切分产物，或固定场次的一档）。
 * 由 {@code FeRsvSlotRule#expandRanges} 展开产出，应用层据此铺库存时段行。
 * 不落库——它是规则展开的中间值对象，真正的持久化形态是 fe_rsv_slot。
 */
public record SlotTimeRange(LocalTime start, LocalTime end) {
}