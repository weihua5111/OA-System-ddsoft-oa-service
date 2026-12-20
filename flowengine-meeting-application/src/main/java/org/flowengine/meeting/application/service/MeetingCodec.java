package org.flowengine.meeting.application.service;

import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.meeting.domain.model.meeting.valueobject.MeetingFile;
import org.flowengine.meeting.domain.model.meeting.valueobject.MinutesFile;
import org.flowengine.meeting.domain.model.meeting.valueobject.RoomImage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 应用层纯函数集合：前端字符串 ↔ 领域时间类型、JSON Object ↔ 值对象列表、会议编号生成。
 * 无状态、无依赖，集中一处避免各 AppService 重复解析逻辑。
 */
public final class MeetingCodec {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private MeetingCodec() {
    }

    public static LocalDate date(String value) {
        return value == null || value.isBlank() ? null : LocalDate.parse(value);
    }

    public static LocalTime time(String value) {
        return value == null || value.isBlank() ? null : LocalTime.parse(value);
    }

    public static LocalDateTime dateTime(String value) {
        return value == null || value.isBlank() ? null : LocalDateTime.parse(value, DATE_TIME);
    }

    /** 前端 images 经 JSON 反序列化后是 Object（List<Map>），统一转成领域值对象列表。 */
    public static List<RoomImage> images(Object value) {
        return value == null ? List.of() : JsonUtils.parseArray(JsonUtils.toJsonString(value), RoomImage.class);
    }

    public static List<MeetingFile> files(Object value) {
        return value == null ? List.of() : JsonUtils.parseArray(JsonUtils.toJsonString(value), MeetingFile.class);
    }

    public static List<MinutesFile> minutesFiles(Object value) {
        return value == null ? List.of() : JsonUtils.parseArray(JsonUtils.toJsonString(value), MinutesFile.class);
    }

    /** 会议编号 MT+yyyyMMdd+3 位序号，序号由调用方按当日已存在编号递增。 */
    public static String code(LocalDate day, int seq) {
        return "MT" + day.format(DateTimeFormatter.BASIC_ISO_DATE) + String.format("%03d", seq);
    }
}
