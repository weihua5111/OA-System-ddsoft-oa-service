package org.flowengine.meeting.domain.service;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 预定状态机。终态不再流转；取消为唯一写操作入口。
 */
public final class ReservationStateMachine {

    public static final String CONFIRMED = "confirmed";
    public static final String CHECKED_IN = "checked_in";
    public static final String COMPLETED = "completed";
    public static final String CANCELLED = "cancelled";
    public static final String RELEASED = "released";

    private ReservationStateMachine() {
    }

    public static void requireCancel(String status) {
        if (!CONFIRMED.equals(status) && !CHECKED_IN.equals(status)) {
            throw new ServiceException("该预定当前状态不能取消");
        }
    }
}
