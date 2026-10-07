package org.flowengine.reservation.domain.valueobject;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 时段占用项（时段 + 份数）。
 * 20261007-chenweihua：库存端口必须同时知道「占哪个时段」和「占几份」——
 * 只传 slotId 会在团体预约（一次占 5 个名额）时释放错数量，
 * 表现为取消后名额只回来 1 个，而界面上余量数字对不上又查不出原因。
 */
@Getter
@AllArgsConstructor
public final class SlotReservation {

    private final Long slotId;

    /** 占用份数，至少为 1 */
    private final int quantity;
}
