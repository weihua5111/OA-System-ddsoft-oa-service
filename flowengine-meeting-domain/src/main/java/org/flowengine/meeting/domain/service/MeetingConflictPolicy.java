package org.flowengine.meeting.domain.service;

import java.time.LocalTime;

/**
 * 时段冲突判定：半开区间 [start,end)，首尾相接不算冲突。
 * 无状态纯函数，口径必须与前端 store.isOverlap 逐字一致。
 */
public final class MeetingConflictPolicy {

    private MeetingConflictPolicy() {
    }

    public static boolean isOverlap(LocalTime aStart, LocalTime aEnd, LocalTime bStart, LocalTime bEnd) {
        return aStart.compareTo(bEnd) < 0 && bStart.compareTo(aEnd) < 0;
    }
}
