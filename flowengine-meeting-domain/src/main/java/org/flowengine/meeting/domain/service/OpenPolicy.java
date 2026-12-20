package org.flowengine.meeting.domain.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingRoom;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 会议室开放校验：顺序与文案严格对齐前端 store.roomAvailable。
 */
public final class OpenPolicy {

    private static final String[] DAY_NAMES = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};

    private OpenPolicy() {
    }

    /**
     * 校验不通过直接抛 ServiceException，文案即前端可直接展示的中文短句。
     * now 由应用层传入，保证领域层无时钟依赖、可测。
     */
    public static void check(MeetingRoom room, LocalDate date, LocalTime start, LocalTime end, LocalDateTime now) {
        if (!start.isBefore(end)) {
            throw new ServiceException("开始时间必须早于结束时间");
        }
        if (!MeetingRoom.ENABLED.equals(room.getStatus())) {
            throw new ServiceException("会议室当前为" + (MeetingRoom.MAINTENANCE.equals(room.getStatus()) ? "维护中" : "停用") + "状态");
        }
        if (date.atTime(start).isBefore(now)) {
            throw new ServiceException("不能预定已经过去的时间，请选择当前时刻之后的时段");
        }
        int day = date.getDayOfWeek().getValue() % 7; // Java 周一=1..周日=7 → 前端 0=周日..6=周六
        List<Integer> openDays = room.getOpenDays();
        if (openDays == null || !openDays.contains(day)) {
            String openText = openDays == null ? "" : openDays.stream().sorted()
                    .map(d -> DAY_NAMES[d].replace("周", "")).reduce((a, b) -> a + "、" + b).orElse("");
            throw new ServiceException(DAY_NAMES[day] + "不开放（开放日：" + openText + "）");
        }
        String openBeginText = room.getOpenBegin();
        String openEndText = room.getOpenEnd();
        if (openBeginText == null || openBeginText.isBlank()
                || openEndText == null || openEndText.isBlank()) {
            throw new ServiceException("会议室未配置开放时段，无法预定");
        }
        LocalTime openBegin = LocalTime.parse(openBeginText);
        LocalTime openEnd = LocalTime.parse(openEndText);
        if (start.isBefore(openBegin) || end.isAfter(openEnd)) {
            throw new ServiceException("超出开放时段 " + room.getOpenBegin() + "-" + room.getOpenEnd());
        }
    }

    /** 周几的中文名，供校验文案复用。 */
    public static String dayName(LocalDate date) {
        DayOfWeek dow = date.getDayOfWeek();
        return DAY_NAMES[dow.getValue() % 7];
    }
}
